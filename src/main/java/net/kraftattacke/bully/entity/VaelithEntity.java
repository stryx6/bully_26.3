package net.kraftattacke.bully.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.ModSounds;
import net.kraftattacke.bully.config.BullyConfig;
import net.kraftattacke.bully.effect.ShockwaveFx;
import net.kraftattacke.bully.entity.ai.SeraphAttackGoal;
import net.kraftattacke.bully.entity.ai.SeraphStateGoal;
import net.kraftattacke.bully.entity.attack.SeraphClockEntity;
import net.minecraft.world.entity.Entity;
import net.kraftattacke.bully.item.ModItems;
import net.kraftattacke.bully.network.SpellFxPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Endgame boss. Hovers, dashes every 2-4 s, three phases. All attacks only hurt entities, never blocks.
 * Phase 1: Halo Throw + Wing Sweep. Phase 2 (below 66%): + Feather Rain + Dive Strike. Phase 3 (below 33%): + Collapse (black hole pull).
 */
public class VaelithEntity extends Monster implements GeoEntity {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "vaelith"));
	public static final EntityType<VaelithEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.<VaelithEntity>of(VaelithEntity::new, MobCategory.MONSTER).sized(1.4F, 3.7F).fireImmune().clientTrackingRange(16).build(KEY));

	/** Highest damage any single attack of the boss deals to a player. */
	public static final float MAX_HIT = 50.0F;
	private static final int STUN_TICKS = 60;
	private static final int STAGGER_TICKS = 20;
	/**
	 * Phase change cutscene hook. While it runs, TRANSITION (synced, see transitionTick()) counts 1..PHASE_CHANGE_TICKS, otherwise 0.
	 * 1..SWITCH: boss charges up, bar stays empty. At SWITCH: model/phase and bar colour switch, boss rises ~4 blocks while the bar refills. At SHOCK: shockwave throws every player out.
	 * SWITCH..SHOCK: bar refills. SHOCK..PHASE_CHANGE_TICKS: boss stays invulnerable, then the fight goes on.
	 */
	public static final int PHASE_CHANGE_TICKS = 140, TRANSITION_SWITCH = 50, TRANSITION_SHOCK = 100;
	private int phaseTicks;
	/** Total damage each player dealt; players above fighterDamageShare count for health scaling and loot. Not saved: a reload starts a fresh count. */
	private final java.util.Map<java.util.UUID, Float> damageBy = new java.util.HashMap<>();
	private int recover;
	/** Punish window: while > 0 the boss takes full damage, otherwise punishDamageFactor of it. */
	private int punishTicks;
	private boolean retreating;
	private int staggerCooldown;
	/** Ticks until the boss may heal from a wounded hit again, and until a crit arrow may break the feather shield again. */
	private int healCooldown, shieldBreakCooldown;

	private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> SCYTHE = net.minecraft.network.syncher.SynchedEntityData.defineId(VaelithEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
	/** Stance (phase 2+): true = gold (swords and axes hit 50 %), false = black (scythes and mace hit 50 %); flips every STANCE_TICKS. Synced for the model. */
	private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> STANCE_GOLD = net.minecraft.network.syncher.SynchedEntityData.defineId(VaelithEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
	private static final int STANCE_TICKS = 400;
	private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> PUNISH = net.minecraft.network.syncher.SynchedEntityData.defineId(VaelithEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
	private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> TRANSITION = net.minecraft.network.syncher.SynchedEntityData.defineId(VaelithEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
	private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> PHASE = net.minecraft.network.syncher.SynchedEntityData.defineId(VaelithEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);

	/** Attack state (SeraphState ids, 0 = idle). Synced: the GeckoLib controller plays the clip of the current state. */
	private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> ATTACK_STATE = net.minecraft.network.syncher.SynchedEntityData.defineId(VaelithEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
	/** Entity id of whoever the bow attacks aim at (-1 = none): the client needs it for the aim lines of the bow telegraphs. */
	private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> AIM_TARGET = net.minecraft.network.syncher.SynchedEntityData.defineId(VaelithEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
	/** Ticks since the state started; counts up while the state is not idle. Hit frames key on it. */
	public int attackTicks;
	/** The boss faces the target while attackTicks is below this; after it the strike is committed. */
	public int trackUntil = Integer.MAX_VALUE;
	/** Special states without a goal end by themselves after this many ticks (0 = none). */
	private int stateLimit;
	private int lastAnimState = -1;

	// hit frames (ticks into the state), from the clip timing
	private static final int ARROW_RELEASE = 39, FAN_FIRST = 27, FAN_STEP = 10, SWITCH_AT = 14;
	private static final int[] VOLLEY_RELEASE = {29, 41, 53};
	private static final int LEAP_WIND = 10, COMBO_C_HIT2 = 20;

	/** seeTick / first hit tick per combo state (timing table): A 12/19, B 14/22, C 9/16 (second hit 20), D replays A. */
	private static int comboWind(int state) {
		return state == SeraphState.COMBO_B ? 14 : state == SeraphState.COMBO_C ? 9 : 12;
	}

	private static int comboHit(int state) {
		return state == SeraphState.COMBO_B ? 22 : state == SeraphState.COMBO_C ? 16 : 19;
	}
	private static final double LEAP_RANGE = 8.0;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private final ServerBossEvent bossEvent = new ServerBossEvent(java.util.UUID.randomUUID(), Component.translatable("entity.bully.vaelith"), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);

	private int stun;
	/** Poise Break: melee hits fill the meter (decays 5/s); full = long stun with x1.5 damage, then faster combos for a while. */
	private float poise;
	private int hastenTicks;
	private boolean poiseStun;
	/** Wing Clip Cage: ticks the target has stayed more than 12 blocks away (only counted while the boss is free). */
	private int farTicks, cageCooldown;
	private static final int CAGE_FAR_TICKS = 100;
	private static final double CAGE_FAR_DIST = 12.0;
	/** Judgement Chain (P2+): a player who stays airborne for 30 ticks or runs 8+ blocks away within a second gets chained (cooldown 150). */
	private int evadeTicks, jchainCooldown, distCheck, retreatTicks;
	private double distRef;
	private boolean evading;
	/** Feather Reflection (all phases): 4+ ranged hits within 6 s make the boss raise a screen that reflects arrows as feathers; a charged shot breaks it. */
	private final java.util.ArrayDeque<Integer> rangedHits = new java.util.ArrayDeque<>();
	private int reflectTicks, reflectCooldown;
	/** Combo branching (phase 2+): where the target stood when combo A began, and how it dodged by combo B (0 stayed, 1 sideways, 2 retreated). */
	private Vec3 comboRef = Vec3.ZERO;
	private Vec3 comboFwd = new Vec3(0, 0, 1); // boss -> target direction when combo A started
	private int comboBranch;
	private double comboSide;
	public boolean isReflecting() {
		return reflectTicks > 0;
	}
	private static final float POISE_MAX = 100.0F;
	private static final int POISE_STUN_TICKS = 50;
	private static final int HASTEN_TICKS = 200;
	private int dashCooldown = 40;
	private int dashTicks;
	private Vec3 dashDir = Vec3.ZERO;
	private int attackCooldown = 60;
	private int diveTicks;
	private int rainTicks;
	private int collapseTicks;
	private int collapseCooldown = 200;
	/** Spawn animation: ticks left (invulnerable + passive meanwhile), the ground point it lights up, and who triggered it. */
	// 0-50 crystal hovers over the altar, 50 it shatters, 50-65 the boss falls, 65 impact, 85 grabs the bow, 100 fight starts.
	private static final int SPAWN_TICKS = 100;
	private static final int CRYSTAL_END = 50, FALL_END = 65, GRAB_AT = 85;
	private static final double CRYSTAL_HEIGHT = 10.0;
	private static final int DEATH_TICKS = 120;
	private int spawnTicks;
	private int dyingTicks;
	private DamageSource deathSource;
	private Vec3 spawnGround = Vec3.ZERO;
	private BlockPos altarPos;
	private java.util.UUID activatorId;
	private final SeraphAdvancements fightAdvancements = new SeraphAdvancements();

	public VaelithEntity(EntityType<? extends VaelithEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		setPersistenceRequired();
		this.xpReward = 3000;
		setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0.0F); // the bow comes from dropCustomDeathLoot
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(TYPE, Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 250.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.FOLLOW_RANGE, 64.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.ARMOR, 10.0));
	}

	@Override
	protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(PHASE, 1);
		builder.define(TRANSITION, 0);
		builder.define(SCYTHE, false);
		builder.define(PUNISH, false);
		builder.define(STANCE_GOLD, true);
		builder.define(ATTACK_STATE, 0);
		builder.define(AIM_TARGET, -1);
	}

	/** Phase 1-3 as the client sees it; picks the model. */
	public int syncedPhase() {
		return entityData.get(PHASE);
	}

	/** True while the boss is in the gold stance (phase 2+); false = black stance. */
	public boolean isGoldStance() {
		return entityData.get(STANCE_GOLD);
	}

	/** True while the boss is in a punish window (takes full damage). Synced to clients; no model glow, effects only. */
	/** True while the scythe is in hand (phase 2, and in phase 3 during melee attacks); false = bow. Synced: the model switches the bone visibility. */
	public boolean holdsScythe() {
		return entityData.get(SCYTHE);
	}

	public boolean isPunishWindow() {
		return entityData.get(PUNISH);
	}

	/** Ticks into the phase change cutscene (1..PHASE_CHANGE_TICKS), 0 when none is running. Synced to clients. */
	public int transitionTick() {
		return entityData.get(TRANSITION);
	}

	@Override
	protected void registerGoals() {
		targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
		int idle = SeraphState.IDLE;
		// entry goals (idle -> state, picked by cooldown, range and phase weight) and runners (state -> end after maxTick, tracking until seeTick)
		attack(Atk.ARROW, SeraphState.ARROW, idle, 64, ARROW_RELEASE, 0, 100);
		attack(Atk.VOLLEY, SeraphState.VOLLEY, idle, 80, VOLLEY_RELEASE[0], 0, 100);
		attack(Atk.FAN, SeraphState.FAN, idle, 80, FAN_FIRST, 0, 100);
		attack(Atk.CHARGE, SeraphState.CHARGE, idle, 84, 0, 0, 100);
		attack(Atk.HALO, SeraphState.HALO, idle, SeraphState.length(SeraphState.HALO), 12, 0, 100);
		attack(Atk.HALO_LASER, SeraphState.HALO_LASER, idle, SeraphState.length(SeraphState.HALO_LASER), 25, 0, 100);
		attack(Atk.SWEEP, SeraphState.SWEEP, idle, 32, 0, 0, 100);
		attack(Atk.RAIN, SeraphState.RAIN, idle, 60, 0, 0, 100);
		attack(Atk.DASH_SWEEP, SeraphState.DASH_SWEEP, idle, 28, 0, 0, 100);
		attack(Atk.COLLAPSE, SeraphState.COLLAPSE, idle, 120, 0, 0, 100);
		attack(Atk.FEATHER_WAVE, SeraphState.FEATHER_WAVE, idle, SeraphState.length(SeraphState.FEATHER_WAVE), 6, 0, 100);
		attack(Atk.CHAIN, SeraphState.CHAIN, idle, SeraphState.length(SeraphState.CHAIN), 9, 0, 100);
		attack(Atk.BLADE_CIRCLE, SeraphState.BLADE_CIRCLE, idle, 60, 0, 0, 100);
		attack(Atk.LIGHT_BLADES, SeraphState.LIGHT_BLADES, idle, 140, 0, 0, 100);
		attack(Atk.HOLY_PILLARS, SeraphState.HOLY_PILLARS, idle, SeraphState.length(SeraphState.HOLY_PILLARS), 0, 0, 60);
		attack(Atk.BEAM_FAN, SeraphState.BEAM_FAN, idle, SeraphState.length(SeraphState.BEAM_FAN), 0, 0, 30);
		attack(Atk.MERCY_CHAIN, SeraphState.MERCY_CHAIN, idle, SeraphState.length(SeraphState.MERCY_CHAIN), 18, 5, 24);
		// dive: leap in when the target is far, otherwise straight down; the dive sweep variant uses the same state
		entry(Atk.DIVE, SeraphState.LEAP_DIVE, LEAP_RANGE, 100);
		entry(Atk.DIVE, SeraphState.DIVE, 0, LEAP_RANGE);
		entry(Atk.DIVE_SWEEP, SeraphState.DIVE, 0, 100);
		// Nimbus Shockring: the same dive, but the landing sends a ring along the ground instead of the instant blast
		entry(Atk.NIMBUS_RING, SeraphState.LEAP_DIVE, LEAP_RANGE, 100);
		entry(Atk.NIMBUS_RING, SeraphState.DIVE, 0, LEAP_RANGE);
		runner(SeraphState.LEAP_DIVE, SeraphState.DIVE, SeraphState.length(SeraphState.LEAP_DIVE), 0);
		runner(SeraphState.DIVE, idle, 52, 16);
		// combo: leap in when far, then A -> B -> A (-> B in phase 3) -> end clip (the punish window)
		entry(Atk.COMBO, SeraphState.LEAP_COMBO, LEAP_RANGE, 100);
		entry(Atk.COMBO, SeraphState.COMBO_A, 0, LEAP_RANGE);
		runner(SeraphState.LEAP_COMBO, SeraphState.COMBO_A, SeraphState.length(SeraphState.LEAP_COMBO), 0);
		runner(SeraphState.COMBO_A, SeraphState.COMBO_B, SeraphState.length(SeraphState.COMBO_A), comboWind(SeraphState.COMBO_A));
		goalSelector.addGoal(0, new SeraphAttackGoal(this, SeraphState.COMBO_B, SeraphState.COMBO_B, () -> comboBranch == 2 ? SeraphState.LEAP_COMBO : SeraphState.COMBO_C, SeraphState.length(SeraphState.COMBO_B), comboWind(SeraphState.COMBO_B), 0, 0, -1));
		goalSelector.addGoal(0, new SeraphAttackGoal(this, SeraphState.COMBO_C, SeraphState.COMBO_C, () -> phase() == 3 ? SeraphState.COMBO_D : SeraphState.COMBO_END, SeraphState.length(SeraphState.COMBO_C), comboWind(SeraphState.COMBO_C), 0, 0, -1));
		runner(SeraphState.COMBO_D, SeraphState.COMBO_END, SeraphState.length(SeraphState.COMBO_D), comboWind(SeraphState.COMBO_D));
		runner(SeraphState.COMBO_END, idle, 60, 0);
		// phase 3 swaps the weapon to match the distance
		// Wing Clip Cage: punishes a target that stays away; 60 ticks, 24 telegraph + 36 contract
		goalSelector.addGoal(1, new SeraphStateGoal(this, idle, SeraphState.CAGE, idle, 60, 0, () -> farTicks >= CAGE_FAR_TICKS && cageCooldown <= 0 && attackCooldown <= 0 && isFree()));
		goalSelector.addGoal(1, new SeraphStateGoal(this, idle, SeraphState.JCHAIN, idle, 52, 0, () -> evading && phase() >= 2 && jchainCooldown <= 0 && isFree()));
		goalSelector.addGoal(1, new SeraphStateGoal(this, idle, SeraphState.REFLECT, idle, 50, 0, () -> reflectCooldown <= 0 && recentRangedHits() >= 4 && isFree()));
		goalSelector.addGoal(1, new SeraphStateGoal(this, idle, SeraphState.WEAPON_SWITCH, idle, SeraphState.length(SeraphState.WEAPON_SWITCH), 0, () -> wantsSwitch(true)));
		goalSelector.addGoal(1, new SeraphStateGoal(this, idle, SeraphState.WEAPON_SWITCH_BOW, idle, SeraphState.length(SeraphState.WEAPON_SWITCH_BOW), 0, () -> wantsSwitch(false)));
	}

	private void entry(Atk a, int state, double minRange, double maxRange) {
		goalSelector.addGoal(1, new SeraphAttackGoal(this, SeraphState.IDLE, state, state, 0, 0, minRange, maxRange, a.ordinal()));
	}

	private void runner(int state, int end, int maxTick, int seeTick) {
		goalSelector.addGoal(0, new SeraphAttackGoal(this, state, state, end, maxTick, seeTick, 0, 0, -1));
	}

	private void attack(Atk a, int state, int end, int maxTick, int seeTick, double minRange, double maxRange) {
		entry(a, state, minRange, maxRange);
		runner(state, end, maxTick, seeTick);
	}

	// ---------------------------------------------------------------- attack state machine

	public int getAttackState() {
		return entityData.get(ATTACK_STATE);
	}

	public int aimTargetId() {
		return entityData.get(AIM_TARGET);
	}

	/** One vanilla AnimationState per clip name (like Cataclysm's Maledictus_Entity); the Java model reads them via animation(clip). */
	private final java.util.Map<String, net.minecraft.world.entity.AnimationState> clipStates = new java.util.LinkedHashMap<>();

	{
		clipStates.put("idle", new net.minecraft.world.entity.AnimationState());
		clipStates.put("idle_scythe", new net.minecraft.world.entity.AnimationState());
		for (String c : new String[] {"dash_start", "dash_loop", "dash_end", "dive_start", "dive_fall", "dive_land", "feather_rain_start", "feather_rain_loop", "feather_rain_end", "blade_circle_start", "blade_circle_loop", "blade_circle_end", "stun_loop", "stun_end"}) {
			clipStates.put(c, new net.minecraft.world.entity.AnimationState());
		}
		for (int s = 1; s < 40; s++) {
			String c = SeraphState.clip(s);
			if (c != null) {
				clipStates.computeIfAbsent(c, k -> new net.minecraft.world.entity.AnimationState());
			}
		}
	}

	/** The AnimationState of a clip (client side use); null for an unknown clip name. */
	public net.minecraft.world.entity.AnimationState animation(String clip) {
		return clipStates.get(clip);
	}

	/** Client: keeps exactly the AnimationState of the current clip running (idle clip while state 0; chains switch by ticks into the state). */
	private void syncAnimationStates() {
		int st = getAttackState();
		if (st != lastAnimStateClient) {
			lastAnimStateClient = st;
			animStateStart = tickCount;
			lastClip = null;
		}
		String want = st == SeraphState.IDLE ? (holdsScythe() ? "idle_scythe" : "idle") : SeraphState.clipAt(st, tickCount - animStateStart);
		if (want == null || want.equals(lastClip)) {
			return;
		}
		lastClip = want;
		clipStates.forEach((name, a) -> {
			if (name.equals(want)) {
				a.start(tickCount);
			} else {
				a.stop();
			}
		});
	}

	private int lastAnimStateClient = -1, animStateStart;
	private String lastClip;

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			syncAnimationStates();
		} else if (isAlive() && tickCount % 20 == 0) {
			fightAdvancements.noteFighters((ServerLevel) level(), position());
		}
	}

	@Override
	public void onSyncedDataUpdated(net.minecraft.network.syncher.EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (level().isClientSide() && (ATTACK_STATE.equals(key) || SCYTHE.equals(key))) {
			syncAnimationStates();
		}
	}

	/** Switches the state, restarts attackTicks and the target lock. A state that must end by itself gets stateLimit afterwards (legacyState). */
	public void setAttackState(int state) {
		entityData.set(ATTACK_STATE, state);
		attackTicks = 0;
		trackUntil = Integer.MAX_VALUE;
		stateLimit = 0;
	}

	/** A special state driven by its own counter (dash, nova, judgment): it plays its clip and returns to idle after ticks. */
	private void legacyState(int state, int ticks) {
		setAttackState(state);
		stateLimit = ticks;
	}

	private void beginStun(int ticks) {
		stun = ticks;
		cancelAttacks();
		if (spawnTicks == 0 && phaseTicks == 0) {
			setAttackState(SeraphState.STUN);
		}
	}

	/** True when no special mode (spawn, phase change, stun, ultimates, dash, dive, rain, charge) is running and a target exists. */
	public boolean isFree() {
		LivingEntity t = getTarget();
		return t != null && t.isAlive() && isAlive() && !isDeadOrDying() && spawnTicks == 0 && phaseTicks == 0 && stun == 0 && novaTicks == 0
				&& judgmentTicks == 0 && collapseTicks == 0 && diveTicks == 0 && dashTicks == 0 && rainTicks == 0 && chargeTicks == 0 && rewindTicks == 0;
	}

	/** Entry check of an attack goal: boss free, global and own cooldown over, right weapon, target in range, then a phase-weighted chance. */
	public boolean canBegin(int slot, double minRange, double maxRange) {
		if (attackCooldown > 0 || atkCooldown[slot] > 0 || !isFree()) {
			return false;
		}
		Atk a = Atk.values()[slot];
		LivingEntity t = getTarget();
		double flat = Math.hypot(t.getX() - getX(), t.getZ() - getZ());
		if (a == lastAttack || flat < minRange || flat > maxRange || !weaponFits(a)) {
			return false;
		}
		double w = weight(a, phase(), distanceTo(t) < 6.0F);
		return w > 0 && random.nextDouble() < w / 16.0;
	}

	/** Sets the cooldowns of the attack that just began. */
	public void markBegun(int slot) {
		Atk a = Atk.values()[slot];
		attackCooldown = switch (phase()) { case 1 -> 50; case 2 -> 32; default -> 20; } + random.nextInt(15);
		atkCooldown[slot] = a.cooldown;
		lastAttack = a;
		pendingSweep = a == Atk.DIVE_SWEEP;
		pendingRing = a == Atk.NIMBUS_RING;
	}

	/** Bow attacks need the bow in hand, scythe attacks the scythe; the feather wave works with both. */
	private boolean weaponFits(Atk a) {
		if (a == Atk.FEATHER_WAVE || a == Atk.NIMBUS_RING || a == Atk.HOLY_PILLARS || a == Atk.BEAM_FAN || a == Atk.MERCY_CHAIN) {
			return true;
		}
		boolean bow = switch (a) { case ARROW, VOLLEY, FAN, CHARGE, HALO, HALO_LASER -> true; default -> false; };
		return bow != holdsScythe();
	}

	/** Phase 3: the scythe up close, the bow from afar. */
	private boolean wantsSwitch(boolean toScythe) {
		LivingEntity t = getTarget();
		if (phase() != 3 || attackCooldown > 0 || rewindTicks > 0 || t == null || holdsScythe() == toScythe) {
			return false;
		}
		boolean near = distanceTo(t) < LEAP_RANGE;
		return toScythe ? near && random.nextDouble() < 0.3 : !near && random.nextDouble() < 0.15;
	}

	/** Test hook: the state that runs the named attack (an entry goal would pick it with the same ids). */
	private int stateFor(String name, LivingEntity target) {
		boolean far = Math.hypot(target.getX() - getX(), target.getZ() - getZ()) > LEAP_RANGE;
		return switch (name) {
			case "ARROW" -> SeraphState.ARROW;
			case "VOLLEY" -> SeraphState.VOLLEY;
			case "FAN" -> SeraphState.FAN;
			case "CHARGE" -> SeraphState.CHARGE;
			case "HALO" -> SeraphState.HALO;
			case "HALO_LASER" -> SeraphState.HALO_LASER;
			case "SWEEP" -> SeraphState.SWEEP;
			case "RAIN" -> SeraphState.RAIN;
			case "DASH_SWEEP" -> SeraphState.DASH_SWEEP;
			case "COLLAPSE" -> SeraphState.COLLAPSE;
			case "FEATHER_WAVE" -> SeraphState.FEATHER_WAVE;
			case "CHAIN" -> SeraphState.CHAIN;
			case "BLADE_CIRCLE" -> SeraphState.BLADE_CIRCLE;
			case "CAGE" -> SeraphState.CAGE;
			case "LIGHT_BLADES" -> SeraphState.LIGHT_BLADES;
			case "COMBO" -> far ? SeraphState.LEAP_COMBO : SeraphState.COMBO_A;
			case "DIVE" -> far ? SeraphState.LEAP_DIVE : SeraphState.DIVE;
			case "SWITCH" -> SeraphState.WEAPON_SWITCH;
			case "SWITCH_BOW" -> SeraphState.WEAPON_SWITCH_BOW;
			case "NIMBUS_RING" -> { pendingRing = true; yield far ? SeraphState.LEAP_DIVE : SeraphState.DIVE; }
			case "HOLY_PILLARS" -> SeraphState.HOLY_PILLARS;
			case "BEAM_FAN" -> SeraphState.BEAM_FAN;
			case "MERCY_CHAIN" -> SeraphState.MERCY_CHAIN;
			case "DIVE_SWEEP" -> { pendingSweep = true; yield SeraphState.DIVE; }
			default -> throw new IllegalArgumentException(name);
		};
	}

	/** Hit frames: everything that happens at a given tick of a state lives here (damage, shake, sound, projectiles, dashes). */
	private void tickAttackState(ServerLevel level, LivingEntity target, int t) {
		int state = getAttackState();
		if (target != null && (state == SeraphState.ARROW || state == SeraphState.VOLLEY || state == SeraphState.FAN || state == SeraphState.CHARGE)) {
			entityData.set(AIM_TARGET, target.getId());
		}
		switch (state) {
			case SeraphState.ARROW -> {
				if (t == 0) bowClip(64);
				if (t == ARROW_RELEASE) shootArrow(target, 0, 22.0F, 1.8, 50);
			}
			case SeraphState.VOLLEY -> {
				if (t == 0) { startRetreat(target); bowClip(80); } // long dash away, then three shots
				for (int r : VOLLEY_RELEASE) if (t == r) shootArrow(target, 0, 22.0F, 1.8, 50);
			}
			case SeraphState.FAN -> {
				if (t == 0) bowClip(80);
				for (int i = 0; i < 5; i++) if (t == FAN_FIRST + i * FAN_STEP) shootArrow(target, (i - 2) * 12.0, 12.0F, 1.6, 45);
			}
			case SeraphState.CHARGE -> {
				if (t == 0) { bowClip(84); chargeTicks = 64; } // the release is in tickBow
			}
			case SeraphState.HALO -> {
				if (t == 0) SeraphCinematics.telegraph(this, target.position(), 2.0F, 18); // the mark closes as the halo leaves the hand
				if (t == 18) throwHalo(level, target);
			}
			case SeraphState.HALO_LASER -> { if (t == 0) haloLaser(target); }
			case SeraphState.SWEEP -> {
				if (t == 0) SeraphCinematics.melee(this, SeraphCinematics.SWEEP_SEAL, position(), 6.5F, 17); // 6.5 = the sweep radius of SeraphShockwaveEntity
				if (t == 17) { wingSweep(level); openPunish(level, GROUND_WINDOW); }
			}
			case SeraphState.RAIN -> {
				if (t == 0) { rainTicks = 60; playSound(ModSounds.SERAPH_FEATHER_RAIN, 2.0F, 1.0F); }
			}
			case SeraphState.DASH_SWEEP -> { // charge straight at the target, sweep on arrival (tickDash switches to SWEEP)
				if (t == 0) {
					dashDir = target.position().add(0, 1.0, 0).subtract(position()).normalize();
					dashTicks = 8;
					recover = 6;
					pendingSweep = true;
					sfx(Sfx.DASH);
				}
			}
			case SeraphState.DIVE -> { if (t == 0) startDive(); }
			case SeraphState.COLLAPSE -> { if (t == 0) startCollapse(level); }
			case SeraphState.FEATHER_WAVE -> { if (t == 9) featherWave(target); }
			case SeraphState.CHAIN -> { if (t == 0) lightChain(target, false); }
			case SeraphState.JCHAIN -> { if (t == 0) { evadeTicks = 0; retreatTicks = 0; evading = false; jchainCooldown = 150; lightChain(target, true); } }
			case SeraphState.REFLECT -> {
				if (t == 0) { reflectCooldown = 240; rangedHits.clear(); playSound(ModSounds.SERAPH_COLLAPSE_CHARGE, 2.0F, 1.6F); }
				if (t == 10) { reflectTicks = 40; net.kraftattacke.bully.entity.attack.SeraphFeatherShieldEntity.spawn(this, 40); }
			}
			case SeraphState.HOLY_PILLARS -> { if (t == 0) holyPillars(target); }
			case SeraphState.BEAM_FAN -> { if (t == 0) beamFan(target); }
			case SeraphState.MERCY_CHAIN -> {
				if (t == 0) {
					attackCooldown = Math.max(attackCooldown, 90);
					playSound(SoundEvents.CHAIN_PLACE, 3.0F, 0.6F);
					SeraphCinematics.telegraph(this, target.position(), 2.0F, MERCY_AIM);
				}
				if (t == MERCY_AIM) {
					net.kraftattacke.bully.entity.attack.SeraphChainEntity.spawnMercy(this, target);
				}
			}
			case SeraphState.BLADE_CIRCLE -> { if (t == 0) bladeCircle(); }
			case SeraphState.CAGE -> { if (t == 0) wingClipCage(target); }
			case SeraphState.LIGHT_BLADES -> { if (t == 0) startLightBlades(target); }
			case SeraphState.LEAP_COMBO, SeraphState.LEAP_DIVE -> { // short mark, then a flight towards the target (no damage)
				if (t == 0) {
					dashCooldown = Math.max(dashCooldown, 44);
					SeraphCinematics.telegraph(this, position(), 3.0F, LEAP_WIND);
				} else if (t == LEAP_WIND) {
					double dist = Math.hypot(target.getX() - getX(), target.getZ() - getZ());
					dashDir = target.position().add(0, 1.0, 0).subtract(position()).normalize();
					dashTicks = Math.max(1, Math.min(16, (int) Math.ceil((dist - 4.0) / 1.5)));
					retreating = true; // moves like a dash but never melee-hits
						SeraphCinematics.melee(this, SeraphCinematics.LEAP_SEAL, new Vec3(getX() + dashDir.x * 1.5 * dashTicks, target.getY(), getZ() + dashDir.z * 1.5 * dashTicks), 3.0F, dashTicks);
					sfx(Sfx.DASH);
				}
			}
			case SeraphState.COMBO_A, SeraphState.COMBO_B, SeraphState.COMBO_C, SeraphState.COMBO_D -> {
				boolean b = state == SeraphState.COMBO_B || state == SeraphState.COMBO_D;
				if (t == 0) {
					attackCooldown = Math.max(attackCooldown, 210);
					dashCooldown = Math.max(dashCooldown, 180);
					SeraphCinematics.telegraph(this, target.position(), 2.0F, comboHit(state));
					sfx(Sfx.DASH);
					if (state == SeraphState.COMBO_A) {
						comboRef = target.position();
						Vec3 dir = comboRef.subtract(position()).multiply(1, 0, 1);
						comboFwd = dir.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : dir.normalize();
						comboBranch = 0;
					}
				} else if (t == comboWind(state)) { // the lock-on ends here: the lunge goes where the target was
					if (state == SeraphState.COMBO_B && phase() >= 2) { // branch on how the target dodged combo A
						Vec3 fwd = comboFwd;
						Vec3 moved = target.position().subtract(comboRef).multiply(1, 0, 1);
						double side = moved.x * -fwd.z + moved.z * fwd.x, back = moved.dot(fwd);
						comboBranch = Math.abs(side) > 2.0 && Math.abs(side) > back ? 1 : back > 3.0 ? 2 : 0;
						comboSide = Math.signum(side);
					}
					float y = getYRot();
					dashDir = target.position().add(0, 1.0, 0).subtract(position()).normalize();
					dashTicks = 6;
					recover = 8;
					retreating = true;
				} else if (t == comboHit(state) || (state == SeraphState.COMBO_C && t == COMBO_C_HIT2)) {
					int hitType = state == SeraphState.COMBO_C && t == COMBO_C_HIT2 ? SeraphCinematics.COMBO_FINISH : SeraphCinematics.COMBO_HIT;
						SeraphCinematics.melee(this, hitType, position().add(Vec3.directionFromRotation(0, getYRot()).scale(2.0)).add(0, 1.5, 0), 0.5F, 0); // shake + light
					boolean backhand = state == SeraphState.COMBO_B && comboBranch == 1;
					Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
					Vec3 center = position().add(0, 1.5, 0);
					if (backhand) { // the backhand sweeps to the side the target dodged to
						center = center.add(new Vec3(-fwd.z, 0, fwd.x).scale(2.5 * comboSide));
					}
					for (LivingEntity e : targetsAround(level, center, 3.5)) {
						if (e instanceof Player) melee(level, e, backhand ? 12.0F : 14.0F);
					}
				}
			}
			case SeraphState.COMBO_END -> { if (t == 0) openPunish(level, GROUND_WINDOW); }
			case SeraphState.WEAPON_SWITCH, SeraphState.WEAPON_SWITCH_BOW -> {
				if (t == 0) attackCooldown = Math.max(attackCooldown, 30);
				if (t == SWITCH_AT) entityData.set(SCYTHE, state == SeraphState.WEAPON_SWITCH);
			}
			default -> { }
		}
	}

	// ---------------------------------------------------------------- boss bar

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player); // the bar is handled by syncBar (arena range), not by tracking
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
	}

	/** Players inside the arena (64 blocks, leaves at 80) get the boss bar, everybody else loses it. */
	private void syncBar(ServerLevel level) {
		Vec3 c = spawnGround.equals(Vec3.ZERO) ? position() : spawnGround;
		for (ServerPlayer p : level.players()) {
			double d = p.position().distanceTo(c);
			if (d <= 64.0 && !p.isSpectator()) {
				bossEvent.addPlayer(p);
			} else if (d > 80.0) {
				bossEvent.removePlayer(p);
			}
		}
	}

	@Override
	public void setCustomName(Component name) {
		super.setCustomName(name);
		bossEvent.setName(getDisplayName());
	}

	// ---------------------------------------------------------------- summon + spawn animation

	/**
	 * Called by the altar: lets the Fallen Seraph descend onto groundPos (about 3 s, light column + shockwave rings).
	 * Returns false when disabled or one is already alive nearby.
	 */
	public static boolean summon(ServerLevel level, Vec3 groundPos, Player activator) {
		if (!BullyConfig.get().features.vaelith) {
			return false;
		}
		if (!level.getEntitiesOfClass(VaelithEntity.class, AABB.ofSize(groundPos, 200, 400, 200), Entity::isAlive).isEmpty()) {
			return false;
		}
		VaelithEntity boss = TYPE.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
		if (boss == null) {
			return false;
		}
		boss.spawnGround = groundPos;
		boss.spawnTicks = SPAWN_TICKS;
		boss.activatorId = activator == null ? null : activator.getUUID();
		boss.bossEvent.setVisible(false);
		boss.altarPos = BlockPos.containing(groundPos.x, groundPos.y + 0.1, groundPos.z);
		boss.setPos(groundPos.x, groundPos.y + 1.0 + CRYSTAL_HEIGHT, groundPos.z);
		level.addFreshEntity(boss);
		SeraphAdvancements.awardSummon(level, groundPos);
		return true;
	}

	private static final net.minecraft.core.particles.DustParticleOptions CRYSTAL_DUST = new net.minecraft.core.particles.DustParticleOptions(0xFFD23C, 1.1F);

	/** Small dust in the phase colour (gold, dark grey, black) instead of the big white vanilla sprites. */
	private net.minecraft.core.particles.DustParticleOptions dust() {
		return new net.minecraft.core.particles.DustParticleOptions(phase() == 1 ? 0xFFC24A : phase() == 2 ? 0x4A4743 : 0x121110, 0.5F);
	}

	private void tickSpawn(ServerLevel level) {
		int t = SPAWN_TICKS - spawnTicks;
		double top = spawnGround.y + 1.0, crystalY = top + CRYSTAL_HEIGHT;
		setDeltaMovement(Vec3.ZERO);
		if (t == 0) {
			SeraphCinematics.start(this, SeraphCinematics.Kind.INTRO);
			sfx(Sfx.SPAWN);
			setAttackState(SeraphState.SPAWN);
		}
		if (t < CRYSTAL_END) { // crystal hovers, grows, crackles
			setPos(spawnGround.x, crystalY, spawnGround.z);
			level.sendParticles(dust(), spawnGround.x, crystalY + 1.6, spawnGround.z, 1, 0.8, 1.4, 0.8, 0.02);
			if (t % 10 == 0) {
				playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 3.0F, 0.6F + t / 60.0F);
			}
		} else if (t < FALL_END) { // shattered: the boss drops onto the altar
			double f = (t - CRYSTAL_END) / (double) (FALL_END - CRYSTAL_END);
			setPos(spawnGround.x, crystalY - (crystalY - top) * f * f, spawnGround.z);
			level.sendParticles(dust(), getX(), getY() + 1.6, getZ(), 2, 0.5, 1.0, 0.5, 0.05);
		} else {
			setPos(spawnGround.x, top, spawnGround.z);
		}
		if (t == CRYSTAL_END) { // shatter: shards, flash, glass
			Vec3 c = new Vec3(spawnGround.x, crystalY + 1.6, spawnGround.z);
			level.sendParticles(dust(), c.x, c.y, c.z, 10, 0.4, 0.8, 0.4, 0.5);
			level.sendParticles(CRYSTAL_DUST, c.x, c.y, c.z, 25, 0.6, 1.2, 0.6, 0.0);
			level.sendParticles(dust(), c.x, c.y, c.z, 5, 0.3, 0.6, 0.3, 0.4);
			bossEvent.setVisible(true); // the bar appears the moment the crystal shatters
			playSound(SoundEvents.GLASS_BREAK, 4.0F, 0.7F);
			playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 4.0F, 0.5F);
			ShockwaveFx.large(level, c, ShockwaveFx.GOLD);
		}
		if (t == FALL_END) { // impact
			ShockwaveFx.large(level, new Vec3(spawnGround.x, top + 0.2, spawnGround.z), ShockwaveFx.GOLD);
			playSound(ModSounds.SERAPH_DIVE_IMPACT, 3.0F, 0.8F);
			level.sendParticles(dust(), spawnGround.x, top + 0.3, spawnGround.z, 3, 1.0, 0.1, 1.0, 0.0);
		}
		if (t == GRAB_AT) { // takes the bow off the altar
			if (altarPos != null && level.getBlockState(altarPos).getBlock() instanceof net.kraftattacke.bully.block.SeraphAltarBlock) {
				level.setBlock(altarPos, level.getBlockState(altarPos).setValue(net.kraftattacke.bully.block.SeraphAltarBlock.USED, true), net.minecraft.world.level.block.Block.UPDATE_ALL);
			}
			setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(ModItems.SERAPH_BOW));
			playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 3.0F, 1.2F);
			level.sendParticles(dust(), getX(), top + 2.0, getZ(), 12, 0.6, 0.6, 0.6, 0.1);
		}
		if (--spawnTicks == 0) {
			setAttackState(SeraphState.IDLE);
			Player activator = activatorId == null ? null : level.getPlayerByUUID(activatorId);
			if (activator != null) {
				setTarget(activator);
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount); // /kill and the void: no caps, no phase lock
		}
		if (rewinding()) {
			return false; // untouchable while the rewind runs
		}
		if (spawnTicks > 0 || phaseTicks > 0) {
			return false; // invulnerable while spawning and while changing phase
		}
		if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile proj && proj.getOwner() instanceof Player) {
			rangedHits.addLast(tickCount);
			if (reflectTicks > 0) {
				if (proj instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow && (arrow.isCritArrow() || arrow.getClass().getSimpleName().contains("Trident")) && shieldBreakCooldown <= 0) {
					shieldBreakCooldown = 100;
					reflectTicks = 0; // a charged or thrown shot breaks the screen: the boss is stunned and the hit goes through
					playSound(ModSounds.SERAPH_STUN, 2.0F, 1.2F);
					beginStun(30);
				} else {
					if (proj.getOwner() instanceof LivingEntity shooter) {
						shootArrow(shooter, 0, 6.0F, 1.6, 40);
					}
					proj.discard();
					return false;
				}
			}
		}
		if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) || source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)
				|| source.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING) || source.is(net.minecraft.world.damagesource.DamageTypes.LAVA)) {
			return false;
		}
		BullyConfig.SeraphBoss cfg = BullyConfig.get().seraphBoss;
		float raw = amount;
		if (punishTicks <= 0 && stun <= 0) {
			// only vulnerable in punish windows (after big attacks) and while stunned; arrows are held back harder than melee
			amount *= source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow ? 0.25F : cfg.punishDamageFactor;
		}
		if (poiseStun && stun > 0) {
			amount *= 1.5F; // poise break: the boss is wide open
		}
		net.minecraft.world.item.ItemStack weapon = source.getWeaponItem();
		if (weapon != null && weapon.getItem() instanceof net.kraftattacke.bully.item.ScytheItem) {
			amount *= 0.75F; // scythes hit the boss 25 % weaker (before the cap)
		} else if (weapon != null && (weapon.is(net.minecraft.world.item.Items.MACE)
				|| net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(weapon.getItem()).getPath().contains("spear"))) {
			amount *= 0.4F; // mace and spears hit the boss 60 % weaker (before the cap)
		}
		if (weapon != null && phase() >= 2) { // stance: the weapon type matching the stance colour is halved
			boolean blackWeapon = weapon.is(net.minecraft.world.item.Items.MACE) || weapon.getItem() instanceof net.kraftattacke.bully.item.ScytheItem;
			boolean goldWeapon = weapon.is(net.minecraft.tags.ItemTags.SWORDS) || weapon.is(net.minecraft.tags.ItemTags.AXES);
			if (isGoldStance() ? goldWeapon : blackWeapon) {
				amount *= 0.5F;
			}
		}
		amount = Math.min(amount, source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow ? cfg.maxArrowDamage : cfg.maxHitDamage);
		// every phase has its own health bar: a hit never kills before phase 3, the excess is lost and the phase change starts at ~0
		if ((phase() < 3 || clockActive()) && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) { // /kill still works; the clock keeps the boss alive too
			amount = Math.min(amount, getHealth() - 0.5F);
			if (amount <= 0.0F) {
				return false;
			}
		}
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt) {
			sfx(Sfx.HURT);
			if (source.getEntity() instanceof Player attacker) {
				damageBy.merge(attacker.getUUID(), amount, Float::sum);
			}
			if (stun == 0 && source.getDirectEntity() instanceof Player) { // melee only: arrows and spells do not break poise
				poise += punishTicks > 0 ? 25.0F : 15.0F;
				if (poise >= POISE_MAX) {
					poise = 0.0F;
					poiseStun = true;
					hastenTicks = HASTEN_TICKS;
					beginStun(POISE_STUN_TICKS);
					playSound(ModSounds.SERAPH_STAGGER, 2.0F, 0.8F);
					dashTicks = 0;
					diveTicks = 0;
					rainTicks = 0;
					return hurt;
				}
			}
			if (raw >= cfg.staggerDamage && staggerCooldown <= 0 && stun == 0) {
				beginStun(STAGGER_TICKS);
				playSound(ModSounds.SERAPH_STAGGER, 2.0F, 1.0F);
				staggerCooldown = 200;
				dashTicks = 0;
				diveTicks = 0;
				rainTicks = 0;
			}
		}
		return hurt;
	}

	@Override
	public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) {
		return !effect.is(net.minecraft.world.effect.MobEffects.WITHER) && super.canBeAffected(effect);
	}

	/** Debuffs only last a third as long on the boss. */
	@Override
	public boolean addEffect(net.minecraft.world.effect.MobEffectInstance effect, Entity source) {
		if (!effect.getEffect().value().isBeneficial()) {
			effect = new net.minecraft.world.effect.MobEffectInstance(effect.getEffect(), Math.max(1, effect.getDuration() / 3), effect.getAmplifier());
		}
		return super.addEffect(effect, source);
	}

	// ---------------------------------------------------------------- health scaling + phase change

	/** Players who dealt at least fighterDamageShare of the current phase's base health; at least 1. Drives the health scaling and the loot. */
	public int fighters() {
		BullyConfig.SeraphBoss cfg = BullyConfig.get().seraphBoss;
		double need = cfg.phaseHealth[phase() - 1] * cfg.fighterDamageShare;
		return (int) Math.max(1, damageBy.values().stream().filter(d -> d >= need).count());
	}

	/** Raises max health to the current phase pool when a new fighter joins; only ever grows, keeps the health ratio. */
	private void scaleHealth(ServerLevel level) {
		double want = phaseHealth(level, phase());
		net.minecraft.world.entity.ai.attributes.AttributeInstance max = getAttribute(Attributes.MAX_HEALTH);
		if (max != null && want > max.getBaseValue() + 0.5) {
			float ratio = getHealth() / getMaxHealth();
			max.setBaseValue(want);
			setHealth((float) (want * ratio));
		}
	}

	/** Health pool of a phase: 300 / 450 / 600, +50 % for the second fighter, +25 % for each one after that; each phase has its own full bar. */
	private double phaseHealth(ServerLevel level, int phase) {
		BullyConfig.SeraphBoss cfg = BullyConfig.get().seraphBoss;
		int players = fighters();
		double bonus = players < 2 ? 0.0 : cfg.healthPerExtraPlayer + cfg.healthPerFurtherPlayer * (players - 2);
		return cfg.phaseHealth[phase - 1] * (1.0 + bonus);
	}

	private static BossEvent.BossBarColor barColor(int phase) {
		return phase == 1 ? BossEvent.BossBarColor.WHITE : phase == 2 ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.RED;
	}

	/** The phase bar ran empty: cutscene starts (invulnerable, attacks cancelled). */
	private void startPhaseChange() {
		phaseTicks = PHASE_CHANGE_TICKS;
		entityData.set(TRANSITION, 1);
		punishTicks = 0;
		entityData.set(PUNISH, false);
		stun = 0;
		dashTicks = 0;
		diveTicks = 0;
		rainTicks = 0;
		collapseTicks = 0;
		cancelAttacks();
		judgmentTicks = 0;
		novaTicks = 0;
		setAttackState(SeraphState.PHASE_CHANGE);
		sfx(Sfx.PHASE);
	}

	/** Charges up (bar empty), shockwave at TRANSITION_SHOCK throws all players out, then the bar refills with the next phase's health. */
	private void tickPhaseChange(ServerLevel level) {
		phaseTicks--;
		int t = PHASE_CHANGE_TICKS - phaseTicks; // 1..PHASE_CHANGE_TICKS
		entityData.set(TRANSITION, phaseTicks == 0 ? 0 : t);
		setDeltaMovement(getDeltaMovement().scale(0.8).add(0, t >= TRANSITION_SWITCH && t < TRANSITION_SHOCK ? 0.016 : 0, 0));
		int charge = Math.min(t, TRANSITION_SWITCH);
		if (t == TRANSITION_SWITCH) {
			int next = phase() + 1;
			entityData.set(PHASE, next);
			if (next == 3) startStorm(level);
			entityData.set(SCYTHE, true); // swapped inside the flash: phase 2 and the phase 3 opener are scythe
			bossEvent.setColor(barColor(next));
			getAttribute(Attributes.MAX_HEALTH).setBaseValue(phaseHealth(level, next));
			setHealth(0.5F);
			judgmentCd = 0; // phase 3 opens with the ultimate
		}
		if (t == TRANSITION_SHOCK) {
			ShockwaveFx.large(level, position().add(0, 1.5, 0), phase() == 3 ? ShockwaveFx.RED : ShockwaveFx.GOLD);
			net.kraftattacke.bullyanim.ScreenShake.send(level, position(), 48.0F, 3.5F, 24);
			playSound(ModSounds.SERAPH_COLLAPSE_BLAST, 4.0F, 0.8F);
			for (ServerPlayer p : level.players()) {
				if (p.isSpectator() || p.distanceToSqr(this) > 64.0 * 64.0) {
					continue;
				}
				Vec3 away = p.position().subtract(position()).multiply(1, 0, 1);
				away = away.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : away.normalize();
				p.setDeltaMovement(away.x * 2.4, 0.7, away.z * 2.4);
				p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p)); // push without damage
			}
		}
		if (t >= TRANSITION_SWITCH) {
			float fill = Math.min(1.0F, (t - TRANSITION_SWITCH) / (float) (TRANSITION_SHOCK - TRANSITION_SWITCH));
			setHealth(Math.max(0.5F, getMaxHealth() * fill));
		}
		bossEvent.setProgress(t < TRANSITION_SWITCH ? 0.0F : getHealth() / getMaxHealth());
		if (phaseTicks == 0) {
			setAttackState(SeraphState.IDLE);
		}
	}

	/** Phase 3 brings a real thunderstorm (rain, thunder, lightning for everyone); it is cleared again when the boss dies or goes away. */
	private boolean stormStarted;

	private void startStorm(ServerLevel level) {
		stormStarted = true;
		var w = level.getWeatherData();
		w.setClearWeatherTime(0);
		w.setRainTime(24000);
		w.setThunderTime(24000);
		w.setRaining(true);
		w.setThundering(true);
	}

	private void endStorm() {
		if (stormStarted && level() instanceof ServerLevel level) {
			stormStarted = false;
			var w = level.getWeatherData();
			w.setClearWeatherTime(12000);
			w.setRainTime(0);
			w.setThunderTime(0);
			w.setRaining(false);
			w.setThundering(false);
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		endStorm();
		super.remove(reason);
	}

	@Override
	public void die(DamageSource source) {
		endStorm();
		deathSource = source;
		sfx(Sfx.DEATH);
		setAttackState(SeraphState.DEATH);
		bossEvent.setVisible(false);
		setNoGravity(false);
		if (level() instanceof ServerLevel level) {
			fightAdvancements.awardKill(level, position(), tickCount);
		}
		super.die(source);
	}

	/** Loot and XP wait until the light explosion at the end of the death sequence. */
	@Override
	protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
		deathSource = source;
	}

	/** Ending instead of vanishing: kneels, wings fold, glows, light rays burst out (particle rays), light explosion, then loot. */
	/** No vanilla death cloud: the death sequence has its own effects. */
	@Override
	public void makePoofParticles() {
	}

	@Override
	protected void tickDeath() {
		if (!(level() instanceof ServerLevel level)) {
			return; // client: keep deathTime at 0 so the model does not tip over, the death animation does the work
		}
		dyingTicks++;
		setDeltaMovement(getDeltaMovement().multiply(0.0, 1.0, 0.0));
		Vec3 core = position().add(0, 1.8, 0);
		if (dyingTicks < 40) { // kneeling, sparks
			level.sendParticles(dust(), core.x, core.y, core.z, 1, 0.6, 0.8, 0.6, 0.03);
		} else if (dyingTicks < DEATH_TICKS - 10) { // glowing, rays burst out like the dragon's death
			double glow = (dyingTicks - 40) / (double) (DEATH_TICKS - 50);
			level.sendParticles(dust(), core.x, core.y, core.z, 1 + (int) (glow * 2), 0.5, 0.7, 0.5, 0.05);
			if (dyingTicks % 10 == 0) {
				playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 3.0F, 0.5F + (float) glow);
			}
			int rays = 2 + (int) (glow * 2);
			for (int r = 0; r < rays; r++) {
				Vec3 d = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6 + 0.4, random.nextGaussian()).normalize();
				double len = 5.0 + glow * 11.0;
				for (int i = 1; i <= 8; i += 2) {
					Vec3 p = core.add(d.scale(len * i / 8.0));
					level.sendParticles(i % 2 == 0 ? dust() : CRYSTAL_DUST, p.x, p.y, p.z, 1, 0, 0, 0, 0);
				}
			}
		}
		if (dyingTicks >= DEATH_TICKS) {
			ShockwaveFx.large(level, core, ShockwaveFx.GOLD);
			level.sendParticles(dust(), core.x, core.y, core.z, 4, 1.0, 1.5, 1.0, 0.4);
			playSound(ModSounds.SERAPH_COLLAPSE_BLAST, 4.0F, 1.2F);
			super.dropAllDeathLoot(level, deathSource != null ? deathSource : damageSources().generic());
			remove(RemovalReason.KILLED);
		}
	}

	/**
	 * All boss sounds go through here. Vanilla placeholders for now; the "sounds" chat swaps in mod sound events.
	 */
	private enum Sfx { SPAWN, DASH, PHASE, HURT, DEATH }

	private void sfx(Sfx kind) {
		switch (kind) {
			case SPAWN -> playSound(ModSounds.SERAPH_SUMMON, 4.0F, 1.0F);
			case DASH -> playSound(ModSounds.SERAPH_DASH, 2.0F, 1.0F);
			case PHASE -> playSound(ModSounds.SERAPH_PHASE, 3.0F, 1.0F);
			case HURT -> playSound(ModSounds.SERAPH_HURT, 2.0F, 1.0F);
			case DEATH -> playSound(ModSounds.SERAPH_DEATH, 3.0F, 1.0F);
		}
	}

	public int phase() {
		return entityData.get(PHASE);
	}

	// ---------------------------------------------------------------- damage

	/** Only entities take damage. A blocking shield stops the hit and stuns the boss. */
	private void strike(ServerLevel level, LivingEntity target, float amount) {
		hit(level, target, amount, 0, 0);
	}

	/** Melee hits (sweep, dash, dive) give Grievous Wounds for 5 s in phases 2 and 3. */
	private void melee(ServerLevel level, LivingEntity target, float amount) {
		hit(level, target, amount, phase() >= 2 ? 100 : 0, 0);
	}

	private void hit(ServerLevel level, LivingEntity target, float amount, int woundTicks, int woundAmp) {
		hit(level, null, target, amount, woundTicks, woundAmp);
	}

	/** Cover check: false when a solid block sits between the attack's impact point and the player's eyes. */
	private boolean inCover(ServerLevel level, Vec3 from, LivingEntity target) {
		return level.clip(new net.minecraft.world.level.ClipContext(from, target.getEyePosition(), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getType() != net.minecraft.world.phys.HitResult.Type.MISS;
	}

	/** from = where the attack lands (null = no cover check, e.g. melee). */
	private void hit(ServerLevel level, Vec3 from, LivingEntity target, float amount, int woundTicks, int woundAmp) {
		if (from != null && inCover(level, from, target)) {
			return;
		}
		if (target instanceof Player player && player.isBlocking()) {
			beginStun(STUN_TICKS);
			dashTicks = 0;
			diveTicks = 0;
			rainTicks = 0;
			level.playSound(null, getX(), getY(), getZ(), ModSounds.SERAPH_STUN, SoundSource.HOSTILE, 1.5F, 1.0F);
			ShockwaveFx.small(level, position().add(0, 1.5, 0), phase() == 3 ? ShockwaveFx.RED : ShockwaveFx.GOLD);
			return;
		}
		boolean wounded = target.hasEffect(net.kraftattacke.bully.effect.ModEffects.GRIEVOUS_WOUNDS);
		// armour-bypassing (indirect magic, the boss stays the attacker): Prot-4 endgame armour (80 % off) made every hit ~0.5 heart; Protection still applies
		if (target.hurtServer(level, damageSources().indirectMagic(this, this), Math.min(amount * tierScale() * BullyConfig.get().seraphBoss.damageMultiplier, MAX_HIT))) {
			if (wounded && healCooldown <= 0) { // wound hunger: a hit on a wounded target heals the boss 0.5 % max HP
				heal(getMaxHealth() * 0.005F);
				healCooldown = 30;
			}
			if (woundTicks > 0) {
				target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.kraftattacke.bully.effect.ModEffects.GRIEVOUS_WOUNDS, woundTicks, wounded && phase() >= 3 ? Math.max(woundAmp, 1) : woundAmp, false, false, true));
				}
		}
	}

	/** Per-phase damage scale (against full Prot-4 armour a typical 20-damage hit lands about 5 / 7 / 8+ HP in phase 1 / 2 / 3). */
	private float tierScale() {
		return switch (phase()) { case 1 -> 0.75F; case 2 -> 0.95F; default -> 1.15F; };
	}

	/** Damage entry for the attack entities (entity/attack): the same rules as every boss hit (shield stun, wounds, config multiplier). */
	public void attackHit(ServerLevel level, LivingEntity target, float amount, int woundTicks, int woundAmp) {
		hit(level, target, amount, woundTicks, woundAmp);
	}

	/** Same as above, but cover blocks it: from is the attack's impact point. */
	public void attackHit(ServerLevel level, Vec3 from, LivingEntity target, float amount, int woundTicks, int woundAmp) {
		hit(level, from, target, amount, woundTicks, woundAmp);
	}

	/** Phase colour of the attack entities (gold, dark grey, black). */
	public int phaseColor() {
		return phase() == 1 ? 0xFFC24A : phase() == 2 ? 0x4A4743 : 0x121110;
	}

	/** The judgment mark (it follows the target for 15 ticks, then stays). */
	public Vec3 judgmentCenter() {
		return judgPos;
	}

	private List<LivingEntity> targetsAround(ServerLevel level, Vec3 center, double radius) {
		return level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(center, radius * 2, radius * 2, radius * 2),
				e -> e != this && e.isAlive() && e.distanceToSqr(center) <= radius * radius && !(e instanceof Player p && (p.isCreative() || p.isSpectator())));
	}

	// ---------------------------------------------------------------- AI

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (isDeadOrDying()) {
			return;
		}
		if (!BullyConfig.get().features.vaelith) {
			discard();
			return;
		}
		if (tickCount % 10 == 0) {
			syncBar(level);
		}
		if (stateLimit > 0 && attackTicks >= stateLimit) {
			setAttackState(SeraphState.IDLE);
		}
		int frame = attackTicks; // the hit frame of this tick
		if (getAttackState() != SeraphState.IDLE) {
			attackTicks++;
		}
		if (spawnTicks > 0) {
			tickSpawn(level);
			return;
		}
		bossEvent.setProgress(getHealth() / getMaxHealth());
		if (clock != null && clock.isRemoved()) { // vanished without a result (everyone left, discarded): no heal, no rewind, just the pause
			clock = null;
			clockCooldown = Math.max(clockCooldown, CLOCK_PAUSE_TICKS);
		}
		if (clockCooldown > 0) {
			clockCooldown--;
		}
		if (phaseTicks == 0 && phase() < 3 && getHealth() <= 1.0F) {
			startPhaseChange();
		}
		if (punishTicks > 0) {
			punishTicks--;
		}
		entityData.set(PUNISH, punishTicks > 0 || stun > 0); // stun (shield block, stagger) is a full-damage window too
		if (staggerCooldown > 0) {
			staggerCooldown--;
		}
		if (hastenTicks > 0) {
			hastenTicks--;
		}
		if (poise > 0.0F) {
			poise = Math.max(0.0F, poise - 0.25F); // 5 per second
		}
		if (tickCount % 20 == 0) {
			scaleHealth(level);
		}
		if (phaseTicks > 0) {
			tickPhaseChange(level);
			return;
		}
		if (rewindTicks > 0) { // the players are being rewound: the boss stands still, a running stun is frozen
			rewindTicks--;
			setDeltaMovement(getDeltaMovement().scale(0.8));
			return;
		}
		timers.removeIf(tm -> tm.test(level));
		if (novaTicks > 0) { // the arena ultimate cannot be interrupted either
			tickNova(level);
			return;
		}
		if (judgmentTicks > 0) { // uninterruptible: not even a stagger cancels the ultimate
			getLookControl().setLookAt(getTarget() != null ? getTarget() : this, 60.0F, 60.0F);
			tickJudgment(level);
			return;
		}

		if (stun > 0) {
			if (--stun == 0) {
				poiseStun = false;
				if (getAttackState() == SeraphState.STUN) {
					setAttackState(SeraphState.IDLE);
				}
			}
			setDeltaMovement(getDeltaMovement().scale(0.8).add(0, onGround() ? 0 : -0.12, 0)); // sinks to the ground so the mace reaches it
			return;
		}
		LivingEntity target = getTarget();
		if (target == null || !target.isAlive()) {
			setDeltaMovement(getDeltaMovement().scale(0.9));
			return;
		}
		getLookControl().setLookAt(target, 60.0F, 60.0F);
		if (getAttackState() == SeraphState.IDLE || frame < trackUntil) {
			faceTarget(target); // after trackUntil the strike is committed and can be dodged
		}
		tickAttackState(level, target, frame);

		if (collapseTicks > 0) {
			tickCollapse(level);
			return;
		}
		if (diveTicks > 0) {
			tickDive(level, target);
			return;
		}
		if (dashTicks > 0) {
			tickDash(level);
			return;
		}
		hover(target);
		tickBow(level, target);
		if (recover > 0) {
			recover--;
		}
		if (rainTicks > 0) {
			tickRain(level, target);
		}
		if (--dashCooldown <= 0 && getAttackState() == SeraphState.IDLE) {
			startDash(target);
		}
		tickEvade(target);
		if (reflectCooldown > 0) {
			reflectCooldown--;
		}
		if (healCooldown > 0) {
			healCooldown--;
		}
		if (shieldBreakCooldown > 0) {
			shieldBreakCooldown--;
		}
		if (phase() >= 2 && tickCount % STANCE_TICKS == 0) {
			entityData.set(STANCE_GOLD, !isGoldStance());
		}
		if (reflectTicks > 0) {
			reflectTicks--;
		}
		if (cageCooldown > 0) {
			cageCooldown--;
		}
		if (target.distanceTo(this) > CAGE_FAR_DIST) {
			if (isFree()) {
				farTicks++;
			}
		} else {
			farTicks = 0;
		}
		if (attackCooldown > 0) {
			attackCooldown -=hastenTicks > 0 && attackCooldown > 1 ? 2 : 1; // after a poise break the pauses between attacks are about half as long
		}
		if (!novaDone[phase() - 1] && !clockActive() && getHealth() < getMaxHealth() * 0.5F && rainTicks == 0 && chargeTicks == 0 && timers.isEmpty() && getAttackState() == SeraphState.IDLE) {
			startNova();
			return;
		}
		if (phase() == 3 && clockCooldown == 0 && clock == null && (clockUnlocked || getHealth() <= getMaxHealth() / 3.0F) && isFree()
				&& getAttackState() == SeraphState.IDLE && timers.isEmpty()) {
			startClock();
		}
		if (phase() == 3 && !clockActive() && --judgmentCd <= 0 && rainTicks == 0 && chargeTicks == 0 && getAttackState() == SeraphState.IDLE) {
			startJudgment(target);
		}
		for (int k = 0; k < atkCooldown.length; k++) {
			if (atkCooldown[k] > 0) atkCooldown[k]--;
		}
	}

	private void faceTarget(LivingEntity target) {
		double dx = target.getX() - getX();
		double dz = target.getZ() - getZ();
		float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
		setYRot(yaw);
		setYHeadRot(yaw);
		this.yBodyRot = yaw;
	}

	/** Hover height above the target's feet: 1 block (phases 1 and 3), 2 in phase 2; the model sits 12 px higher, so it reads as 2-3 blocks over the player. */
	private double hoverHeight() {
		if (punishTicks > 0 || stun > 0) {
			return 0.3; // sinks to the ground: the mace and melee reach it
		}
		return phase() == 2 ? 2.0 : 1.0; // the model sits 12 px above the entity origin, so this reads as 2-3 blocks over the player
	}

	private static final double HOVER_CAP = 3.0;

	/** Y of the first solid block below the target (up to 40 blocks down); its own Y when there is none. */
	private double floorY(LivingEntity target) {
		Vec3 from = target.position().add(0, 0.5, 0);
		var hit = level().clip(new net.minecraft.world.level.ClipContext(from, from.add(0, -40, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this));
		return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? target.getY() : hit.getLocation().y;
	}

	/** Hovers near the target (7 blocks away). Right after a dash it only drifts: that is the hit window. */
	private void hover(LivingEntity target) {
		if (recover > 0) {
			setDeltaMovement(getDeltaMovement().scale(0.6));
			return;
		}
		Vec3 flat = new Vec3(getX() - target.getX(), 0, getZ() - target.getZ());
		flat = flat.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : flat.normalize();
		boolean open = punishTicks > 0 || stun > 0;
		Vec3 want = target.position().add(flat.scale(open ? 2.5 : phase() == 1 ? 7.0 : 4.0)).add(0, hoverHeight(), 0);
		double floor = floorY(target); // follows a jumping or flying target only up to HOVER_CAP above the floor; ground windows sit on it
		want = new Vec3(want.x, open ? floor + 0.3 : Math.min(want.y, floor + HOVER_CAP), want.z);
		Vec3 delta = want.subtract(position());
		setDeltaMovement(getDeltaMovement().scale(0.85).add(delta.x * 0.06, delta.y * (delta.y < -1.5 ? 0.09 : 0.04), delta.z * 0.06)); // sinks back faster when too high
	}

	/** Mostly charges: short telegraph, rush at the player; a missed charge opens a punish window. Far away it always charges (closes the gap). */
	private void startDash(LivingEntity target) {
		boolean charge = distanceTo(target) > 8.0F || random.nextInt(3) < 2;
		// phase 1: every 1.5-3 s, phase 2: 1-2 s, phase 3: 0.5-1.2 s
		dashCooldown = switch (phase()) { case 1 -> 45 + random.nextInt(31); case 2 -> 20 + random.nextInt(21); default -> 10 + random.nextInt(15); };
		recover = 10;
		sfx(Sfx.DASH);
		legacyState(SeraphState.DASH, SeraphState.length(SeraphState.DASH));
		if (!charge) {
			Vec3 toTarget = target.position().add(0, 1.0, 0).subtract(position());
			dashDir = new Vec3(-toTarget.z, 0, toTarget.x).normalize().scale(random.nextBoolean() ? 1 : -1).add(0, 0.2, 0).normalize();
			dashTicks = 8;
			return;
		}
		attackCooldown = Math.max(attackCooldown, 24); // no new attack while winding up
		SeraphCinematics.telegraph(this, target.position(), 2.0F, 12);
		after(12, () -> {
			dashDir = target.position().add(0, 1.0, 0).subtract(position()).normalize();
			dashTicks = 8;
			chargeDash = true;
			dashHit = false;
		});
	}

	/** Long dash straight away from the target (about 20 blocks) for the bow attacks of step 4. */
	void startRetreat(LivingEntity target) {
		Vec3 away = new Vec3(getX() - target.getX(), 0, getZ() - target.getZ());
		dashDir = (away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize()).add(0, 0.1, 0).normalize();
		dashTicks = 14;
		retreating = true;
		recover = 10;
		sfx(Sfx.DASH);
	}

	private void tickDash(ServerLevel level) {
		dashTicks--;
		setDeltaMovement(dashDir.scale(1.5));
		for (LivingEntity e : targetsAround(level, position().add(0, 1.5, 0), 3.5)) {
			if (e instanceof Player && !retreating) {
				dashHit = true;
				melee(level, e, 14.0F);
				dashTicks = 0;
				break;
			}
		}
		if (dashTicks == 0) {
			if (getAttackState() == SeraphState.LEAP_COMBO || getAttackState() == SeraphState.LEAP_DIVE) {
				setDeltaMovement(Vec3.ZERO); // the leap ends where it aims, no gliding past the target
				SeraphCinematics.melee(this, SeraphCinematics.LEAP_LAND, position(), 3.0F, 0);
			}
			retreating = false;
			if (chargeDash && !dashHit) {
				openPunish(level, 30); // the charge missed: open for a moment
			}
			chargeDash = false;
			if (pendingSweep) {
				pendingSweep = false;
				setAttackState(SeraphState.SWEEP); // its hit frame does the sweep
			}
		}
	}

	// ---------------------------------------------------------------- attack selection (per-phase attack sets)

	private enum Atk {
		ARROW(40), VOLLEY(200), HALO(120), SWEEP(90), RAIN(240), DIVE(270), FAN(270), DASH_SWEEP(140), COLLAPSE(380), CHARGE(300), DIVE_SWEEP(300), FEATHER_WAVE(160), CHAIN(260), BLADE_CIRCLE(300), HALO_LASER(300), COMBO(260), LIGHT_BLADES(420), NIMBUS_RING(340), HOLY_PILLARS(300), BEAM_FAN(380), MERCY_CHAIN(340);

		final int cooldown;

		Atk(int cooldown) {
			this.cooldown = cooldown;
		}
	}

	private final int[] atkCooldown = new int[Atk.values().length];
	private Atk lastAttack;
	/** Running attack effects (chain, blade circle, laser): return true when finished. */
	private final List<java.util.function.Predicate<ServerLevel>> timers = new ArrayList<>();
	private boolean pendingSweep, pendingRing;
	private boolean chargeDash, dashHit;

	/** Locks the attack cadence and dashes for the length of a bow clip so the animation is not cut off. */
	private void bowClip(int ticks) {
		attackCooldown = Math.max(attackCooldown, ticks + 10);
		dashCooldown = Math.max(dashCooldown, ticks);
	}

	/** Runs the action after the given number of ticks (cancelled by cancelAttacks), aimed at the target's current spot. */
	private void after(int delay, Runnable action) {
		int[] left = {delay};
		timers.add(lvl -> {
			if (--left[0] > 0) return false;
			if (isAlive()) action.run();
			return true;
		});
	}
	private int chargeTicks;

	/** P1 keeps its distance and shoots (sweep only as self-defence), P2 fights close with dashes and feathers, P3 adds combos, collapse and the charged arrow. */
	private static double weight(Atk a, int phase, boolean near) {
		return switch (phase) {
			// phase 1: bow only (ranged)
			case 1 -> switch (a) { case ARROW -> near ? 1 : 3; case VOLLEY -> near ? 3 : 2; case HALO -> 2; case FAN -> near ? 1 : 2; case FEATHER_WAVE -> 2; case HOLY_PILLARS -> 2.5; case NIMBUS_RING -> near ? 3 : 1.5; default -> 0; };
			// phase 2: scythe only (melee), no feathers, chains or rain from afar
			case 2 -> switch (a) { case COMBO -> 3; case LIGHT_BLADES -> 2.5; case DIVE -> near ? 1.5 : 2; case SWEEP -> near ? 3 : 0.5; case DASH_SWEEP -> near ? 4 : 3; case BEAM_FAN -> 2.5; case MERCY_CHAIN -> near ? 1 : 2.5; default -> 0; };
			// phase 3: both, bow from afar and scythe up close
			default -> switch (a) { case COMBO -> near ? 4 : 1.5; case LIGHT_BLADES -> 3; case COLLAPSE -> 1.5; case DIVE_SWEEP -> 3; case SWEEP -> near ? 3 : 0; case BLADE_CIRCLE -> near ? 3 : 1; case CHARGE -> near ? 1 : 3; case ARROW -> near ? 0.5 : 2; case VOLLEY -> near ? 1 : 2; case HALO_LASER -> near ? 1 : 3; case FEATHER_WAVE -> 1.5; case HOLY_PILLARS -> 3; case NIMBUS_RING -> near ? 2 : 1; case BEAM_FAN -> 1.5; case MERCY_CHAIN -> 1.5; default -> 0; };
		};
	}

	/** Ground window after combos, sweeps, dives and light blades: 3 s on the ground, full damage. */
	private static final int GROUND_WINDOW = 60;

	/** The boss is never shoved by players walking into him (charge-up, ground windows). */
	@Override
	public boolean isPushable() {
		return false;
	}

	/** After a big attack the boss is open for a moment: full damage, no new attack, a small gold light ring as the readable signal. */
	private void openPunish(ServerLevel level, int ticks) {
		punishTicks = ticks;
		dashCooldown = Math.max(dashCooldown, ticks); // no dash out of the window
		entityData.set(PUNISH, true);
		attackCooldown = Math.max(attackCooldown, ticks + 10);
		ShockwaveFx.small(level, position().add(0, 2.0, 0), ShockwaveFx.GOLD);
	}

	private void cancelAttacks() {
		timers.clear();
		reflectTicks = 0;
		if (level() instanceof ServerLevel sl) {
			net.kraftattacke.bully.entity.attack.SeraphAttackEntity.cancelOwned(sl, this);
		}
		chargeTicks = 0;
		pendingSweep = false;
		pendingRing = false;
		int st = getAttackState();
		if (st != SeraphState.SPAWN && st != SeraphState.PHASE_CHANGE && st != SeraphState.DEATH) {
			setAttackState(SeraphState.IDLE);
		}
	}

	/**
	 * Test hook (animation contact sheets): puts the boss into a clean state of the given phase and starts one attack by name
	 * (an Atk name, "NOVA", "DASH", or "IDLE" for none). Its own AI is parked so nothing else interrupts the clip.
	 */
	public String debugState() {
		return "phase=" + phase() + " scythe=" + holdsScythe() + " target=" + getTarget() + " spawn=" + spawnTicks + " timers=" + timers.size() + " nova=" + novaTicks + " dash=" + dashTicks + " punish=" + punishTicks + " stun=" + stun + " poise=" + poise + " hasten=" + hastenTicks + " state=" + getAttackState() + "/" + attackTicks + " atkCd=" + attackCooldown + " pos=" + position() + " hp=" + getHealth();
	}

	public void debugStance(boolean gold) {
		entityData.set(STANCE_GOLD, gold);
	}

	public int debugComboBranch() {
		return comboBranch;
	}

	public void debugAttack(String name, int phase) {
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		timers.clear();
		cancelAttacks();
		stun = 0;
		punishTicks = 0;
		dashTicks = 0;
		diveTicks = 0;
		rainTicks = 0;
		collapseTicks = 0;
		judgmentTicks = 0;
		novaTicks = 0;
		recover = 0;
		entityData.set(PHASE, phase);
		bossEvent.setColor(barColor(phase));
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
		setHealth(1000.0F);
		attackCooldown = 99999;
		dashCooldown = 99999;
		judgmentCd = 99999;
		java.util.Arrays.fill(novaDone, true);
		if (clock != null) {
			clock.discard();
			clock = null;
		}
		clockUnlocked = false;
		clockCooldown = 0;
		rewindTicks = 0;
		boolean bow = name.equals("IDLE") ? phase == 1 : switch (name) { case "ARROW", "VOLLEY", "FAN", "CHARGE", "HALO", "HALO_LASER", "SWITCH" -> true; default -> false; };
		entityData.set(SCYTHE, !bow);
		LivingEntity target = getTarget();
		if (target == null) {
			return;
		}
		switch (name) {
			case "IDLE" -> { }
			case "NOVA" -> { novaDone[phase - 1] = false; startNova(); }
			case "DASH" -> { dashCooldown = 0; startDash(target); }
			case "JUDGMENT" -> startJudgment(target);
			case "CLOCK" -> startClock();
			case "CLOCK_ULTS" -> { // nova and judgment are due; the clock has to hold them back
				novaDone[2] = false;
				judgmentCd = 1;
				startClock();
			}
			default -> setAttackState(stateFor(name, target));
		}
	}

	private void startDive() {
		diveTicks = 26;
		if (getTarget() != null) SeraphCinematics.melee(this, SeraphCinematics.DIVE_SEAL, getTarget().position(), 5.0F, 26);
		playSound(ModSounds.SERAPH_DIVE, 2.0F, 1.0F);
	}

	// ---- new attacks (feather wave, light chain, light-blade circle, halo laser)

	/** Fan of seven wing feathers; in phase 3 a hit gives Grievous Wounds. */
	private boolean waveShot;

	private void featherWave(LivingEntity target) {
		waveShot = true; // marks the feathers so the client draws them as the wave
		for (int i = -3; i <= 3; i++) {
			shootArrow(target, i * 14.0, 10.0F, 1.2, 40, phase() == 3 ? 100 : 0);
		}
		waveShot = false;
	}

	private int recentRangedHits() {
		while (!rangedHits.isEmpty() && tickCount - rangedHits.peekFirst() > 120) {
			rangedHits.removeFirst();
		}
		return rangedHits.size();
	}

	private void tickEvade(LivingEntity target) {
		if (jchainCooldown > 0) {
			jchainCooldown--;
		}
		boolean air = target.isFallFlying() || (!target.onGround() && !target.isInWater() && !target.onClimbable() && !(target instanceof Player p && p.getAbilities().flying));
		evadeTicks = air ? evadeTicks + 1 : Math.max(0, evadeTicks - 2);
		double d = target.distanceTo(this);
		if (--distCheck <= 0) {
			distCheck = 20;
			if (d - distRef > 8.0 && d > 6.0) {
				retreatTicks = 40;
			}
			distRef = d;
		}
		if (retreatTicks > 0) {
			retreatTicks--;
		}
		evading = (evadeTicks >= 30 || retreatTicks > 0) && d <= 40.0;
	}

	/** The Judgement Chain was blocked: the boss recoils (called by the chain entity). */
	public void chainBroken() {
		playSound(ModSounds.SERAPH_STUN, 1.5F, 1.0F);
		beginStun(20);
	}

	/** Chain of light: pulls the target to the boss over a second, then bites. */
	private void lightChain(LivingEntity target, boolean judgement) {
		playSound(SoundEvents.CHAIN_PLACE, 3.0F, 0.6F);
		SeraphCinematics.telegraph(this, target.position(), 2.5F, 14); // the chain lashes out after the mark closes
		after(14, () -> net.kraftattacke.bully.entity.attack.SeraphChainEntity.spawn(this, target, judgement)); // the chain entity pulls for 24 ticks, bites at 25
	}

	/**
	 * Wing Clip Cage: a ring of light blades with a two-blade gap forms 11 blocks around the target, shows for 24 ticks (no damage),
	 * then contracts over 36 ticks. Standing in the gap is safe, a blade hit deals 12 once. Phase 3: 10 blades in a ring of 12.
	 */
	private void wingClipCage(LivingEntity target) {
		farTicks = 0;
		cageCooldown = 300;
		if (target == null) {
			return;
		}
		playSound(ModSounds.SERAPH_COLLAPSE_CHARGE, 3.0F, 1.0F);
		Vec3 c = target.position().add(0, 0.3, 0);
		int slots = phase() == 3 ? 12 : 10;
		net.kraftattacke.bully.entity.attack.SeraphCageEntity.spawn(this, c, slots, random.nextInt(slots));
	}

	private static final int MERCY_AIM = 18;

	/**
	 * Holy Pillars: gold seals mark the ground under the target and along the line from the boss to it, fixed where they appear.
	 * 1.2 s later a pillar of light erupts from each, the far ones first. Phase 1 marks 3 spots, phase 3 marks 5 plus two beside the target.
	 */
	private void holyPillars(LivingEntity target) {
		playSound(ModSounds.SERAPH_COLLAPSE_CHARGE, 3.0F, 1.3F);
		Vec3 at = target.position();
		Vec3 line = at.subtract(position()).multiply(1, 0, 1);
		double reach = line.length();
		line = reach < 0.5 ? new Vec3(0, 0, 1) : line.scale(1.0 / reach);
		int count = phase() == 3 ? 5 : 3;
		for (int i = 0; i < count; i++) {
			if (i > 0 && i * 4.0 > reach - 3.0) {
				break; // never closer than 3 blocks to the boss, and no two seals on the same spot
			}
			net.kraftattacke.bully.entity.attack.SeraphPillarEntity.spawn(this, at.subtract(line.scale(i * 4.0)), i);
		}
		if (phase() == 3) {
			Vec3 side = new Vec3(-line.z, 0, line.x).scale(3.5);
			net.kraftattacke.bully.entity.attack.SeraphPillarEntity.spawn(this, at.add(side), 1);
			net.kraftattacke.bully.entity.attack.SeraphPillarEntity.spawn(this, at.subtract(side), 1);
		}
	}

	/** Lightbeam Fan: three seals open in front of the boss, then their beams sweep across the ground with gaps between them. */
	private void beamFan(LivingEntity target) {
		playSound(ModSounds.SERAPH_COLLAPSE_CHARGE, 3.0F, 1.2F);
		Vec3 dir = target.position().subtract(position()).multiply(1, 0, 1);
		float yaw = dir.lengthSqr() < 0.01 ? getYRot() : (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
		for (int i = 0; i < 3; i++) {
			net.kraftattacke.bully.entity.attack.SeraphLaserEntity.spawnFan(this, yaw, i);
		}
		after(66, () -> openPunish((ServerLevel) level(), 40));
	}

	/** Eight blades of light orbit the boss for 3 s. */
	private void bladeCircle() {
		playSound(ModSounds.SERAPH_COLLAPSE_CHARGE, 2.0F, 1.4F);
		net.kraftattacke.bully.entity.attack.SeraphBladeCircleEntity.spawn(this);
	}

	/** Halo laser: aims for 1 s, locks, fires a beam for a moment. */
	private void haloLaser(LivingEntity target) {
		playSound(ModSounds.SERAPH_COLLAPSE_CHARGE, 3.0F, 1.2F);
		SeraphCinematics.telegraph(this, target.position(), 2.0F, 30);
		net.kraftattacke.bully.entity.attack.SeraphLaserEntity.spawn(this); // aims until 25, warning line until 30, beam 30-38
		after(38, () -> openPunish((ServerLevel) level(), 40));
	}

	/** One boss arrow (travels like a halo, hurts only entities). yawOffset in degrees fans the shot out. */
	private void shootArrow(LivingEntity target, double yawOffset, float dmg, double speed, int life) {
		shootArrow(target, yawOffset, dmg, speed, life, 0);
	}

	private void shootArrow(LivingEntity target, double yawOffset, float dmg, double speed, int life, int wounds) {
		Vec3 from = position().add(0, 2.4, 0);
		Vec3 dir = target.position().add(0, 1.0, 0).subtract(from).normalize().yRot((float) Math.toRadians(yawOffset));
		net.kraftattacke.bully.entity.attack.SeraphFeatherEntity.spawn(this, from, dir.scale(speed), dmg, wounds, life, waveShot ? 1 : 0);
		playSound(SoundEvents.ARROW_SHOOT, 2.0F, 0.7F);
	}

	/** Bow follow-ups: the volley after the retreat dash, the charged arrow after its wind-up. */
	private void tickBow(ServerLevel level, LivingEntity target) {
		if (chargeTicks > 0) {
			chargeTicks--;
			if (chargeTicks == 0) {
				shootArrow(target, 0, 40.0F, 2.4, 60);
				openPunish(level, 50);
			}
		}
	}

	// ---------------------------------------------------------------- Celestial Judgment (ultimate)

	private static final int JUDG_TOTAL = 160, JUDG_WARN = 35, JUDG_FALL = 45, JUDG_FADE = 105;
	private static final double JUDG_RADIUS = 11.0;
	private int judgmentTicks;
	private int judgmentCd;
	private Vec3 judgPos = Vec3.ZERO;

	// ---- Golden Clock (SeraphClockEntity): below a third of the HP the boss hangs a clock over itself; the players have 12 s to break it with 6 hits
	public static final int CLOCK_PAUSE_TICKS = 500;
	private SeraphClockEntity clock;
	private int clockCooldown;
	private int rewindTicks;
	private boolean clockUnlocked;
	private float clockStartRatio = 1.0F;

	/** True while the clock hangs and can still be broken. */
	public boolean clockActive() {
		return clock != null && !clock.isRemoved() && clock.running();
	}

	/** True during the 40 ticks in which the players are rewound. */
	public boolean rewinding() {
		return rewindTicks > 0;
	}

	public SeraphClockEntity clock() {
		return clock;
	}

	public int clockCooldown() {
		return clockCooldown;
	}

	public int stunTicks() {
		return stun;
	}

	/** For tests: stuns the boss like a poise break would. */
	public void debugStun(int ticks) {
		beginStun(ticks);
	}

	private void startClock() {
		SeraphClockEntity c = SeraphClockEntity.spawn(this);
		if (c == null) {
			return; // nobody to fight
		}
		clock = c;
		clockUnlocked = true;
		clockStartRatio = getHealth() / getMaxHealth();
		entityData.set(SCYTHE, true);
		legacyState(SeraphState.CLOCK, 32);
	}

	/** The players broke the clock: no heal, the boss is stunned for 3 s. */
	public void clockSmashed(ServerLevel level) {
		dashTicks = 0;
		diveTicks = 0;
		rainTicks = 0;
		collapseTicks = 0;
		beginStun(60);
		clock = null;
		clockCooldown = CLOCK_PAUSE_TICKS;
	}

	/** The clock ran out: the boss heals back to the HP it had at the start and stands still while the players are rewound. */
	public void clockExpired(ServerLevel level) {
		setHealth(clockStartRatio * getMaxHealth());
		cancelAttacks();
		dashTicks = 0;
		diveTicks = 0;
		rainTicks = 0;
		collapseTicks = 0;
		punishTicks = 0;
		if (stun == 0) {
			setAttackState(SeraphState.IDLE);
		}
		rewindTicks = SeraphClockEntity.REWIND_TICKS;
		clockCooldown = CLOCK_PAUSE_TICKS + SeraphClockEntity.REWIND_TICKS;
		clock = null;
	}

	private void startJudgment(LivingEntity target) {
		entityData.set(SCYTHE, true);
		judgmentTicks = JUDG_TOTAL;
		judgmentCd = 520 + random.nextInt(80);
		judgPos = target.position();
		cancelAttacks();
		net.kraftattacke.bully.entity.attack.SeraphJudgmentEntity.spawn(this, judgPos);
		scalesBroken = 0;
		if (phase() >= 3) { // halo scales: break both before the sword falls to cancel the judgment
			net.kraftattacke.bully.entity.attack.SeraphHaloScaleEntity.spawn(this, judgPos, 0);
			net.kraftattacke.bully.entity.attack.SeraphHaloScaleEntity.spawn(this, judgPos, 1);
		}
		playSound(ModSounds.SERAPH_COLLAPSE_CHARGE, 3.0F, 0.8F);
		legacyState(SeraphState.JUDGMENT, JUDG_TOTAL);
	}

	private int scalesBroken;

	/** Judgment sword damage factor: one broken halo scale halves it. */
	public float scaleDamageFactor() {
		return scalesBroken == 1 ? 0.5F : 1.0F;
	}

	/** A halo scale was destroyed; the second one cancels the judgment and leaves the boss stunned. */
	public void scaleBroken(ServerLevel level) {
		playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 4.0F, 1.2F);
		if (++scalesBroken >= 2 && judgmentTicks > 0) {
			judgmentTicks = 0;
			level.getEntitiesOfClass(net.kraftattacke.bully.entity.attack.SeraphJudgmentEntity.class, getBoundingBox().inflate(160.0)).forEach(net.minecraft.world.entity.Entity::discard);
			beginStun(60);
		}
	}

	private void tickJudgment(ServerLevel level) {
		int t = JUDG_TOTAL - judgmentTicks;
		judgmentTicks--;
		setDeltaMovement(getDeltaMovement().scale(0.8).add(0, t < JUDG_WARN ? 0.015 : 0, 0));
		LivingEntity target = getTarget();
		if (t < 15 && target != null && target.isAlive()) { // the mark follows its target, then locks: fair warning
			judgPos = judgPos.lerp(target.position(), 0.15);
		}
		// the pillar, ring, sword and cracks are the SeraphJudgmentEntity; the boss keeps the sounds and the big flash payloads
		if (t < JUDG_WARN && t % 8 == 0) {
			playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 4.0F, 0.5F + t / 70.0F);
		}
		if (t == JUDG_FALL) { // impact (damage is done by the entity at its age 45)
			playSound(ModSounds.SERAPH_COLLAPSE_BLAST, 4.0F, 0.8F);
			playSound(ModSounds.SERAPH_DIVE_IMPACT, 4.0F, 0.6F);
			net.kraftattacke.bullyanim.ScreenShake.send(level, judgPos, 40.0F, 3.0F, 20);
		}
		if (t == JUDG_FADE) { // the sword dissolves into light
			playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 4.0F, 0.6F);
		}
	}

	// ---------------------------------------------------------------- Combo (3-4 strikes, then a punish window)

	// ---------------------------------------------------------------- Arena Nova (ultimate, once per phase)

	private static final int NOVA_TOTAL = 200, NOVA_RISE = 40, NOVA_RELEASE = 130; // arena_nova clip: 10.0 s, slam at 6.5 s
	private static final double NOVA_SPEED = 1.5, NOVA_RANGE = 70.0;
	private int novaTicks;
	private double novaY, novaBaseY;
	private static final double NOVA_LIFT = 5.0;
	private final boolean[] novaDone = new boolean[3];

	/** Rises, charges visibly, then a ground wave crosses the whole arena. Dodge it by jumping over the wave or standing behind cover. */
	private void startNova() {
		novaDone[phase() - 1] = true;
		entityData.set(SCYTHE, phase() >= 2);
		novaTicks = NOVA_TOTAL;
		novaY = getY() - hoverHeight();
		novaBaseY = getY();
		cancelAttacks();
		dashTicks = 0;
		diveTicks = 0;
		playSound(ModSounds.SERAPH_COLLAPSE_CHARGE, 4.0F, 0.7F);
		legacyState(SeraphState.NOVA, NOVA_TOTAL);
		after(40, () -> { // spin starts 2.0 s into the clip and lasts until 6.4 s
			float y = getYRot();
			SeraphCinematics.slash(this, position().add(0, 2, 0), 3.5F, y, y + 1080, 0F, 88);
		});
		after(NOVA_RELEASE, () -> { // slam at 6.5 s: the flash only, tickNova sends the one camera shake
			if (level() instanceof ServerLevel l) {
				SeraphLights.flash(l, position(), 6);
			}
		});
	}

	private void tickNova(ServerLevel level) {
		int t = NOVA_TOTAL - novaTicks;
		novaTicks--;
		double cy = Math.min(0.3, (novaBaseY + NOVA_LIFT - getY()) * 0.15); // rises to NOVA_LIFT blocks and holds (the old 0.25/tick with drag flew to the ceiling)
		Vec3 nv = getDeltaMovement().scale(0.8).multiply(0.5, 0, 0.5);
		setDeltaMovement(nv.x, cy, nv.z);
		if (t >= NOVA_RISE && t < NOVA_RELEASE) { // long visible charge: light gathers, the ground ring shrinks in
			double k = (t - NOVA_RISE) / (double) (NOVA_RELEASE - NOVA_RISE);
			if (t % 20 == 0) {
				SeraphCinematics.telegraph(this, position(), 12.0F + (float) (k * 20), 20);
				playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 4.0F, 0.5F + (float) k);
			}
		}
		if (t == NOVA_RELEASE) {
			net.kraftattacke.bully.entity.attack.SeraphNovaEntity.spawn(this, new Vec3(getX(), novaY, getZ()));
			playSound(ModSounds.SERAPH_COLLAPSE_BLAST, 5.0F, 0.6F);
			net.kraftattacke.bullyanim.ScreenShake.send(level, position(), 48.0F, 3.5F, 26);
		}
		if (t > NOVA_RELEASE) {
			double r = (t - NOVA_RELEASE) * NOVA_SPEED; // the wave itself (hit band, ring) is the SeraphNovaEntity
			if (r > NOVA_RANGE) {
				novaTicks = 0;
			}
		}
		if (novaTicks <= 0) {
			openPunish(level, 80); // exhausted after the ultimate
		}
	}

	// ---------------------------------------------------------------- Light blades (giant blades sweep in from the sides)

	/** blade_storm clip (7.0 s): the four swings release their blades at these ticks. */
	private static final int[] BLADE_LAUNCH = {51, 63, 75, 87};
	private static final int BLADE_WARN = 20, BLADE_FLY = 12;
	private static final double BLADE_TRAVEL = 64.0, BLADE_SIZE = 2.0, BLADE_LANE = 6.0;

	/**
	 * Giant blades sweep in from the sides: SeraphCinematics.blade shows the ground lane for BLADE_WARN ticks, then the blade flies across in BLADE_FLY ticks.
	 * Lanes are BLADE_LANE apart and the blades 2 * BLADE_SIZE wide, so there is a gap to stand in. The hit test sweeps the whole path of the tick
	 * (the blade moves about 5 blocks per tick). The recovery afterwards is a punish window.
	 */
	private void startLightBlades(LivingEntity target) {
		int n = BLADE_LAUNCH.length;
		Vec3 toTarget = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
		Vec3 fwd = toTarget.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : toTarget.normalize();
		Vec3 side = new Vec3(-fwd.z, 0, fwd.x);
		Vec3 center = target.position();
		Vec3[] from = new Vec3[n], dir = new Vec3[n];
		for (int i = 0; i < n; i++) {
			double lane = (i - (n - 1) / 2.0) * BLADE_LANE;
			double sgn = i % 2 == 0 ? 1 : -1;
			from[i] = center.add(fwd.scale(lane)).add(side.scale(-sgn * BLADE_TRAVEL / 2));
			dir[i] = side.scale(sgn);
		}
		attackCooldown = 140 + 60;
		dashCooldown = 140;
		playSound(ModSounds.SERAPH_COLLAPSE_CHARGE, 3.0F, 1.1F);
		for (int i = 0; i < n; i++) {
			final Vec3 start = from[i];
			final boolean b = i % 2 == 1;
			after(BLADE_LAUNCH[i] - 7, () -> { // swing 7 ticks before the release
				float y = getYRot();
				SeraphCinematics.slash(this, position().add(0, 2, 0), 3.5F, y + (b ? -70 : 70), y + (b ? 70 : -70), b ? -50.0F : 50.0F, 9);
			});
			final Vec3 d = dir[i];
			after(BLADE_LAUNCH[i] - BLADE_WARN, () -> { // the entity shows the lane for BLADE_WARN ticks, then flies and hits
				net.kraftattacke.bully.entity.attack.SeraphLightBladeEntity.spawn(this, start, d);
			});
		}
		after(92, () -> openPunish((ServerLevel) level(), GROUND_WINDOW)); // clip recovery 4.6-7.0 s
	}

	// ---- Phase 1

	private void throwHalo(ServerLevel level, LivingEntity target) {
		Vec3 from = position().add(0, 2.4, 0);
		Vec3 dir = target.position().add(0, 1.0, 0).subtract(from).normalize();
		net.kraftattacke.bully.entity.attack.SeraphHaloEntity.spawn(this, from, dir.scale(1.3));
		playSound(ModSounds.SERAPH_HALO_THROW, 2.0F, 1.0F);
	}

	private void wingSweep(ServerLevel level) {
		playSound(ModSounds.SERAPH_WING_SWEEP, 2.0F, 1.0F);
		SeraphCinematics.melee(this, SeraphCinematics.SWEEP_HIT, position(), 6.5F, 0);
		net.kraftattacke.bully.entity.attack.SeraphShockwaveEntity.spawn(this, position().add(0, 1.0, 0), net.kraftattacke.bully.entity.attack.SeraphShockwaveEntity.SWEEP);
	}

	// ---- Phase 2

	private void tickRain(ServerLevel level, LivingEntity target) {
		rainTicks--;
		if (rainTicks % 4 == 0) {
			Vec3 spot = target.position().add((random.nextDouble() - 0.5) * 14, 0, (random.nextDouble() - 0.5) * 14);
			if (rainTicks % 8 == 0) {
				spot = target.position().add(target.getDeltaMovement().scale(8)); // some feathers lead the target
			}
			net.kraftattacke.bully.entity.attack.SeraphRainFeatherEntity.spawn(this, spot);
		}
	}

	private void tickDive(ServerLevel level, LivingEntity target) {
		diveTicks--;
		Vec3 delta = target.position().add(0, 0.5, 0).subtract(position());
		if (diveTicks > 10) { // wind-up: rise (at most ~7 blocks above the target)
			setDeltaMovement(getDeltaMovement().scale(0.8).add(0, getY() - target.getY() < 7.0 ? 0.25 : 0.0, 0));
			return;
		}
		setDeltaMovement(delta.normalize().scale(2.2));
		if (delta.length() < 3.0 || diveTicks == 0 || verticalCollision || horizontalCollision) {
			Vec3 c = position().add(0, 0.5, 0);
			SeraphCinematics.melee(this, SeraphCinematics.DIVE_LAND, c, 5.0F, 0);
			playSound(ModSounds.SERAPH_DIVE_IMPACT, 3.0F, 1.0F);
			net.kraftattacke.bullyanim.ScreenShake.send(level, c, 24.0F, 3.0F, 14);
			diveTicks = 0;
			setDeltaMovement(0, 0.0, 0); // lands and stays down (the old 0.6 bounce threw him up)
			openPunish(level, GROUND_WINDOW);
			if (pendingSweep) {
				pendingSweep = false;
				wingSweep(level); // the sweep is the hit (6.5 covers the dive's 5), so no second one
			} else if (pendingRing) {
				pendingRing = false;
				net.kraftattacke.bully.entity.attack.SeraphShockwaveEntity.spawn(this, position(), net.kraftattacke.bully.entity.attack.SeraphShockwaveEntity.RING);
			} else {
				net.kraftattacke.bully.entity.attack.SeraphShockwaveEntity.spawn(this, position().add(0, 1.0, 0), net.kraftattacke.bully.entity.attack.SeraphShockwaveEntity.DIVE);
			}
		}
	}

	// ---- Phase 3: Collapse

	private void startCollapse(ServerLevel level) {
		collapseTicks = 120;
		collapseCooldown = 360;
		playSound(ModSounds.SERAPH_COLLAPSE_CHARGE, 2.0F, 1.0F);
		net.kraftattacke.bully.entity.attack.SeraphCollapseEntity.spawn(this);
	}

	private void tickCollapse(ServerLevel level) {
		collapseTicks--;
		setDeltaMovement(getDeltaMovement().scale(0.8));
		Vec3 center = position().add(0, 1.5, 0);
		// the pull is the SeraphCollapseEntity, the blast a SeraphShockwaveEntity
		if (collapseTicks == 0) {
			openPunish(level, 80);
			playSound(ModSounds.SERAPH_COLLAPSE_BLAST, 3.0F, 1.0F);
			net.kraftattacke.bullyanim.ScreenShake.send(level, center, 36.0F, 3.5F, 22);
			net.kraftattacke.bully.entity.attack.SeraphShockwaveEntity.spawn(this, center, net.kraftattacke.bully.entity.attack.SeraphShockwaveEntity.COLLAPSE);
		}
	}

	// ---------------------------------------------------------------- loot

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		// Bow and disc once; Dark Star, Halo Shard and Ascension template get one extra roll per fighter beyond the first.
		int extraRolls = fighters() - 1;
		double chance = BullyConfig.get().seraphBoss.lootChancePerExtraPlayer;
		for (net.minecraft.world.item.Item item : new net.minecraft.world.item.Item[] {ModItems.DARK_STAR, ModItems.HALO_SHARD, ModItems.ASCENSION_UPGRADE_SMITHING_TEMPLATE}) {
			int count = 1;
			for (int i = 0; i < extraRolls; i++) if (random.nextDouble() < chance) count++;
			spawnAtLocation(level, new ItemStack(item, count));
		}
		spawnAtLocation(level, new ItemStack(ModItems.MUSIC_DISC_VAELITH, 1));
		spawnAtLocation(level, new ItemStack(ModItems.SERAPH_BOW, 1)); // shortcut: every kill, not only the first per player; per-player tracking needs persistent data
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	// ---------------------------------------------------------------- GeckoLib

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		// idle first: a later controller overrides the bones of an earlier one, so the attack clips must come after it
		controllers.add(new AnimationController<VaelithEntity>("main", 0, state -> state.setAndContinue(RawAnimation.begin().thenLoop(holdsScythe() ? "idle_scythe" : "idle"))));
		// the clip comes strictly from the attack state; a state change restarts it
		AnimationController<VaelithEntity> action = new AnimationController<VaelithEntity>("action", 0, state -> {
			int st = getAttackState();
			if (st != lastAnimState) {
				lastAnimState = st;
				state.controller().reset();
			}
			String clip = SeraphState.clip(st);
			if (clip == null) {
				return com.geckolib.animation.object.PlayState.STOP;
			}
			return state.setAndContinue(st == SeraphState.DEATH ? RawAnimation.begin().thenPlayAndHold(clip) : RawAnimation.begin().thenPlay(clip));
		});
		// every clip of the Animationen chat can be triggered by name (SeraphClipVideoTest)
		for (String c : new String[] {"combo_a", "combo_a_end", "combo_b", "combo_b_end", "combo_c", "combo_recover", "wing_sweep",
				"dash_start", "dash_loop", "dash_end", "dive_start", "dive_fall", "dive_land", "halo_throw", "halo_laser", "feather_wave",
				"feather_rain_start", "feather_rain_loop", "feather_rain_end", "light_chain", "blade_circle_start", "blade_circle_loop",
				"blade_circle_end", "blade_storm", "ultimate_sword", "collapse", "hit_stagger", "spawn", "phase_transition", "death"}) {
			action.triggerableAnim(c, RawAnimation.begin().thenPlay(c));
		}
		controllers.add(action);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}
}
