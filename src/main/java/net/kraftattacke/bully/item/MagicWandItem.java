package net.kraftattacke.bully.item;

import net.kraftattacke.bully.ModSounds;
import java.util.List;
import java.util.UUID;
import java.util.Locale;
import java.util.function.Consumer;

import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.ModParticles;
import net.kraftattacke.bully.config.BullyConfig;
import net.kraftattacke.bully.effect.ModEffects;
import net.kraftattacke.bully.network.MagicWandBeamPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class MagicWandItem extends Item {
	private static final String MODE_TAG = "BullyMagicWandMode";
	private static final int TICKS_PER_SECOND = 20;
	private static final int USE_DURATION_TICKS = 72000;
	private static final int CHARGE_SOUND_INTERVAL_TICKS = 16;
	private static final ResourceKey<DamageType> EMBER_LANCE_DAMAGE = damageType("magic_wand_ember_lance");
	private static final ResourceKey<DamageType> FROST_BURST_DAMAGE = damageType("magic_wand_frost_burst");
	private static final ResourceKey<DamageType> LIFE_BLOOM_DAMAGE = damageType("magic_wand_life_bloom");
	private static final ResourceKey<DamageType> STORM_DAMAGE = damageType("magic_wand_storm");
	private static final ResourceKey<DamageType> BLACK_HOLE_DAMAGE = damageType("magic_wand_black_hole");

	// Spell tuning loaded from config/bully.json in applyConfig(); defaults match the original values.
	private static int MIN_CHARGE_TICKS = 10;
	private static int FULL_CHARGE_TICKS = 200;
	private static int CHARGE_STEP_TICKS = 20;
	private static double EMBER_LANCE_BASE_RANGE = 40.0;
	private static double EMBER_LANCE_CHARGED_RANGE_BONUS = 20.0;
	private static float EMBER_LANCE_BASE_DAMAGE = 10.0F;
	private static float EMBER_LANCE_CHARGED_DAMAGE_BONUS = 50.0F;
	private static float EMBER_LANCE_BASE_FIRE_SECONDS = 5.0F;
	private static float EMBER_LANCE_CHARGED_FIRE_SECONDS_BONUS = 5.0F;
	private static int EMBER_LANCE_COOLDOWN_TICKS = 10;
	private static int EMBER_LANCE_SHIELD_BURN_BASE_DAMAGE = 10;
	private static int EMBER_LANCE_SHIELD_BURN_CHARGED_DAMAGE_BONUS = 14;
	private static int EMBER_LANCE_SHIELD_STUN_BASE_TICKS = 50;
	private static int EMBER_LANCE_SHIELD_STUN_CHARGED_TICKS_BONUS = 50;

	private static double FROST_BURST_BASE_RANGE = 30.0;
	private static double FROST_BURST_CHARGED_RANGE_BONUS = 15.0;
	private static double FROST_BURST_BASE_RADIUS = 3.0;
	private static double FROST_BURST_CHARGED_RADIUS_BONUS = 3.0;
	private static float FROST_BURST_BASE_DAMAGE = 6.0F;
	private static float FROST_BURST_CHARGED_DAMAGE_BONUS = 6.0F;
	private static int FROST_BURST_COOLDOWN_TICKS = 30;

	private static double LIFE_BLOOM_BASE_RANGE = 20.0;
	private static double LIFE_BLOOM_CHARGED_RANGE_BONUS = 10.0;
	private static double LIFE_BLOOM_BASE_RADIUS = 4.0;
	private static double LIFE_BLOOM_CHARGED_RADIUS_BONUS = 4.0;
	private static float LIFE_BLOOM_SELF_HEAL = 3.0F;
	private static float LIFE_BLOOM_CHARGED_SELF_HEAL_BONUS = 5.0F;
	private static float LIFE_BLOOM_ALLY_HEAL = 3.0F;
	private static float LIFE_BLOOM_CHARGED_ALLY_HEAL_BONUS = 3.0F;
	private static float LIFE_BLOOM_HOSTILE_DAMAGE = 3.0F;
	private static float LIFE_BLOOM_CHARGED_HOSTILE_DAMAGE_BONUS = 3.0F;
	private static int LIFE_BLOOM_COOLDOWN_TICKS = 50;

	// Effect duration tuning in seconds. Bonuses scale with charge; negative effects use 20-tick steps.
	private static float FROST_BURST_SLOWNESS_SECONDS = 5.0F;
	private static float FROST_BURST_CHARGED_SLOWNESS_SECONDS_BONUS = 25.0F;
	private static float LIFE_BLOOM_SATURATION_SECONDS = 5F;
	private static float LIFE_BLOOM_CHARGED_SATURATION_SECONDS_BONUS = 5F;
	private static float LIFE_BLOOM_REGEN_SECONDS = 5F;
	private static float LIFE_BLOOM_CHARGED_REGEN_SECONDS_BONUS = 5F;
	private static float LIFE_BLOOM_ABSORPTION_SECONDS = 6.0F;
	private static float LIFE_BLOOM_CHARGED_ABSORPTION_SECONDS_BONUS = 4.0F;
	private static float LIFE_BLOOM_POISON_SECONDS = 5.0F;
	private static float LIFE_BLOOM_CHARGED_POISON_SECONDS_BONUS = 25.0F;
	private static float LIFE_BLOOM_WITHER_SECONDS = 5.0F;
	private static float LIFE_BLOOM_CHARGED_WITHER_SECONDS_BONUS = 25.0F;
	private static float LIFE_BLOOM_DARKNESS_SECONDS = 5.0F;
	private static float LIFE_BLOOM_CHARGED_DARKNESS_SECONDS_BONUS = 25.0F;
	private static float LIFE_BLOOM_GRIEVOUS_WOUNDS_SECONDS = 5.0F;
	private static float LIFE_BLOOM_CHARGED_GRIEVOUS_WOUNDS_SECONDS_BONUS = 10.0F;
	private static float LIFE_BLOOM_WEAKNESS_SECONDS = 5.0F;
	private static float LIFE_BLOOM_CHARGED_WEAKNESS_SECONDS_BONUS = 25.0F;

	/** Copies config/bully.json into the fields above. Call before the wand item is registered. */
	public static void applyConfig() {
		var c = net.kraftattacke.bully.config.BullyConfig.get().magicWand;
		MIN_CHARGE_TICKS = c.minChargeTicks;
		FULL_CHARGE_TICKS = c.fullChargeTicks;
		CHARGE_STEP_TICKS = c.chargeStepTicks;
		EMBER_LANCE_BASE_RANGE = c.emberLance.baseRange;
		EMBER_LANCE_CHARGED_RANGE_BONUS = c.emberLance.chargedRangeBonus;
		EMBER_LANCE_BASE_DAMAGE = c.emberLance.baseDamage;
		EMBER_LANCE_CHARGED_DAMAGE_BONUS = c.emberLance.chargedDamageBonus;
		EMBER_LANCE_BASE_FIRE_SECONDS = c.emberLance.baseFireSeconds;
		EMBER_LANCE_CHARGED_FIRE_SECONDS_BONUS = c.emberLance.chargedFireSecondsBonus;
		EMBER_LANCE_COOLDOWN_TICKS = c.emberLance.cooldownTicks;
		EMBER_LANCE_SHIELD_BURN_BASE_DAMAGE = c.emberLance.shieldBurnBaseDamage;
		EMBER_LANCE_SHIELD_BURN_CHARGED_DAMAGE_BONUS = c.emberLance.shieldBurnChargedDamageBonus;
		EMBER_LANCE_SHIELD_STUN_BASE_TICKS = c.emberLance.shieldStunBaseTicks;
		EMBER_LANCE_SHIELD_STUN_CHARGED_TICKS_BONUS = c.emberLance.shieldStunChargedTicksBonus;
		FROST_BURST_BASE_RANGE = c.frostBurst.baseRange;
		FROST_BURST_CHARGED_RANGE_BONUS = c.frostBurst.chargedRangeBonus;
		FROST_BURST_BASE_RADIUS = c.frostBurst.baseRadius;
		FROST_BURST_CHARGED_RADIUS_BONUS = c.frostBurst.chargedRadiusBonus;
		FROST_BURST_BASE_DAMAGE = c.frostBurst.baseDamage;
		FROST_BURST_CHARGED_DAMAGE_BONUS = c.frostBurst.chargedDamageBonus;
		FROST_BURST_COOLDOWN_TICKS = c.frostBurst.cooldownTicks;
		FROST_BURST_SLOWNESS_SECONDS = c.frostBurst.slownessSeconds;
		FROST_BURST_CHARGED_SLOWNESS_SECONDS_BONUS = c.frostBurst.chargedSlownessSecondsBonus;
		LIFE_BLOOM_BASE_RANGE = c.lifeBloom.baseRange;
		LIFE_BLOOM_CHARGED_RANGE_BONUS = c.lifeBloom.chargedRangeBonus;
		LIFE_BLOOM_BASE_RADIUS = c.lifeBloom.baseRadius;
		LIFE_BLOOM_CHARGED_RADIUS_BONUS = c.lifeBloom.chargedRadiusBonus;
		LIFE_BLOOM_SELF_HEAL = c.lifeBloom.selfHeal;
		LIFE_BLOOM_CHARGED_SELF_HEAL_BONUS = c.lifeBloom.chargedSelfHealBonus;
		LIFE_BLOOM_ALLY_HEAL = c.lifeBloom.allyHeal;
		LIFE_BLOOM_CHARGED_ALLY_HEAL_BONUS = c.lifeBloom.chargedAllyHealBonus;
		LIFE_BLOOM_HOSTILE_DAMAGE = c.lifeBloom.hostileDamage;
		LIFE_BLOOM_CHARGED_HOSTILE_DAMAGE_BONUS = c.lifeBloom.chargedHostileDamageBonus;
		LIFE_BLOOM_COOLDOWN_TICKS = c.lifeBloom.cooldownTicks;
		LIFE_BLOOM_SATURATION_SECONDS = c.lifeBloom.saturationSeconds;
		LIFE_BLOOM_CHARGED_SATURATION_SECONDS_BONUS = c.lifeBloom.chargedSaturationSecondsBonus;
		LIFE_BLOOM_REGEN_SECONDS = c.lifeBloom.regenSeconds;
		LIFE_BLOOM_CHARGED_REGEN_SECONDS_BONUS = c.lifeBloom.chargedRegenSecondsBonus;
		LIFE_BLOOM_ABSORPTION_SECONDS = c.lifeBloom.absorptionSeconds;
		LIFE_BLOOM_CHARGED_ABSORPTION_SECONDS_BONUS = c.lifeBloom.chargedAbsorptionSecondsBonus;
		LIFE_BLOOM_POISON_SECONDS = c.lifeBloom.poisonSeconds;
		LIFE_BLOOM_CHARGED_POISON_SECONDS_BONUS = c.lifeBloom.chargedPoisonSecondsBonus;
		LIFE_BLOOM_WITHER_SECONDS = c.lifeBloom.witherSeconds;
		LIFE_BLOOM_CHARGED_WITHER_SECONDS_BONUS = c.lifeBloom.chargedWitherSecondsBonus;
		LIFE_BLOOM_DARKNESS_SECONDS = c.lifeBloom.darknessSeconds;
		LIFE_BLOOM_CHARGED_DARKNESS_SECONDS_BONUS = c.lifeBloom.chargedDarknessSecondsBonus;
		LIFE_BLOOM_GRIEVOUS_WOUNDS_SECONDS = c.lifeBloom.grievousWoundsSeconds;
		LIFE_BLOOM_CHARGED_GRIEVOUS_WOUNDS_SECONDS_BONUS = c.lifeBloom.chargedGrievousWoundsSecondsBonus;
		LIFE_BLOOM_WEAKNESS_SECONDS = c.lifeBloom.weaknessSeconds;
		LIFE_BLOOM_CHARGED_WEAKNESS_SECONDS_BONUS = c.lifeBloom.chargedWeaknessSecondsBonus;
	}

	public MagicWandItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);

		if (player.isSecondaryUseActive()) {
			SpellMode nextMode = getMode(stack).next(stack);
			setMode(stack, nextMode);
			player.getCooldowns().addCooldown(stack, 6);

			if (!level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable(nextMode.translationKey()).withStyle(nextMode.formatting));
				playModeSwitchSound(level, player, nextMode);
			}

			return InteractionResult.SUCCESS;
		}

		player.startUsingItem(hand);
		if (!level.isClientSide()) {
			playChargeStartSound(level, player, getMode(stack));
		}
		return InteractionResult.CONSUME;
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity livingEntity, int timeLeft) {
		if (!(livingEntity instanceof Player player)) {
			return false;
		}

		int chargeTicks = getUseDuration(stack, livingEntity) - timeLeft;
		if (chargeTicks < MIN_CHARGE_TICKS) {
			if (!level.isClientSide()) {
				playFizzleSound(level, player);
			}
			return false;
		}

		if (!(level instanceof ServerLevel serverLevel)) {
			return true;
		}

		SpellMode mode = getMode(stack);
		InteractionHand hand = livingEntity.getUsedItemHand();
		float charge = Math.min(1.0F, chargeTicks / (float) FULL_CHARGE_TICKS);
		// Integer division keeps the selected values constant between 20-tick boundaries.
		float steppedCharge = Math.max(0, Math.min(chargeTicks, FULL_CHARGE_TICKS) / CHARGE_STEP_TICKS)
				/ (float) (FULL_CHARGE_TICKS / CHARGE_STEP_TICKS);
		BullyConfig.Ascension asc = BullyConfig.get().magicWand.ascension;
		boolean ascendedWand = ascended(stack);
		castScale = ascendedWand ? asc.damageMultiplier : 1.0F;
		WandRunes.startCast(stack);
		boolean cast;
		try {
			cast = enhancedSpells() ? EnhancedSpells.cast(mode, serverLevel, player, hand, charge, steppedCharge) : switch (mode) {
			case RED -> castEmberLance(serverLevel, player, hand, charge, steppedCharge, true);
			case BLUE -> castFrostBurst(serverLevel, player, hand, charge, steppedCharge, true);
			case GREEN -> castLifeBloom(serverLevel, player, hand, charge, steppedCharge, true);
			default -> false;
		};
		} finally {
			castScale = 1.0F;
			WandRunes.endCast();
		}

		if (cast) {
			// an ascended wand lasts longer (chance not to lose durability) and recharges faster
			if (!ascendedWand || level.getRandom().nextFloat() < 1.0F / Math.max(1.0F, asc.durabilityMultiplier)) {
				stack.hurtAndBreak(1, player, livingEntity.getUsedItemHand());
			}
			int cooldown = cooldownTicks(mode);
			cooldown = ascendedWand ? Math.max(1, Math.round(cooldown * asc.cooldownMultiplier)) : cooldown;
			if (WandRunes.riftWindowOpened) {
				// Rift rune: the cooldown waits until the return window is over, so the recast is possible
				WandRunes.riftWindowOpened = false;
				WandRunes.cooldownAfterWindow(player, stack.copy(), cooldown);
			} else {
				player.getCooldowns().addCooldown(stack, cooldown);
			}
		}

		return cast;
	}

	@Override
	public void onUseTick(Level level, LivingEntity livingEntity, ItemStack stack, int remainingUseTicks) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}

		int chargeTicks = getUseDuration(stack, livingEntity) - remainingUseTicks;
		if (chargeTicks > 0 && chargeTicks % CHARGE_SOUND_INTERVAL_TICKS == 0) {
			float charge = Math.min(1.0F, chargeTicks / (float) FULL_CHARGE_TICKS);
			playChargePulseSound(serverLevel, livingEntity, getMode(stack), charge);
		}
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity livingEntity) {
		return USE_DURATION_TICKS;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		// BOW gives the two-handed pose in third person; the client mixin FirstPersonHandsMixin removes the first-person stretch
		return ItemUseAnimation.BOW;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay tooltipDisplay, Consumer<Component> tooltip, TooltipFlag flag) {
		SpellMode mode = getMode(stack);
		tooltip.accept(Component.translatable("tooltip.bully.magic_wand.mode", Component.translatable(mode.translationKey()).withStyle(mode.formatting)).withStyle(ChatFormatting.GRAY));
		if (ascended(stack)) {
			tooltip.accept(Component.translatable("tooltip.bully.magic_wand.ascended").withStyle(ChatFormatting.GOLD));
		}
		for (String rune : WandRunes.runes(stack)) {
			tooltip.accept(Component.translatable("tooltip.bully.wand_rune." + rune).withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		tooltip.accept(Component.translatable("tooltip.bully.magic_wand.use").withStyle(ChatFormatting.DARK_GRAY));
	}

	public static int fullChargeTicks() {
		return FULL_CHARGE_TICKS;
	}

	public static String getModeId(ItemStack stack) {
		return getMode(stack).id;
	}

	public static double getTargetRange(ItemStack stack, float charge) {
		return getMode(stack).targetRange(clampCharge(charge));
	}

	public static int getModeOutlineColor(ItemStack stack) {
		return 0xFF000000 | getMode(stack).particleColor;
	}

	/** Ticks the Ember Lance takes from the wand to its target, 8 to 10 by distance. The client draws the spear flying for exactly this long. */
	public static int emberFlightTicks(Vec3 from, Vec3 to) {
		return (int) Math.round(8.0 + Math.min(2.0, from.distanceTo(to) / 20.0));
	}

	static boolean castEmberLance(ServerLevel level, Player player, InteractionHand hand, float charge, float steppedCharge, boolean particles) {
		return castEmberLance(level, player, hand, charge, steppedCharge, particles, null);
	}

	/**
	 * The lance flies for emberFlightTicks, then damage, burn, sparks and onLand (the spell's own impact sound and knockback) all happen in the
	 * same tick the picture arrives. What the cast depends on (damage scale, crown rune) is taken now, because it is reset when the cast ends.
	 */
	static boolean castEmberLance(ServerLevel level, Player player, InteractionHand hand, float charge, float steppedCharge, boolean particles, Runnable onLand) {
		double range = EMBER_LANCE_BASE_RANGE + charge * EMBER_LANCE_CHARGED_RANGE_BONUS;
		SpellTarget target = findTarget(level, player, range);
		Vec3 origin = getWandParticleOrigin(player, hand);
		if (particles) {
		// the lance, the circles and the impact are drawn by the client effect layer (vfx package); only the beam payload is sent
		spawnBeam(level, origin, target.location(), SpellMode.RED);
		}
		playCastSound(level, origin, target.location(), SpellMode.RED, charge);

		Vec3 aim = target.location();
		LivingEntity aimed = target.entity();
		float scale = castScale;
		boolean crown = WandRunes.casting(WandRunes.CROWN);
		float damage = (EMBER_LANCE_BASE_DAMAGE + steppedCharge * EMBER_LANCE_CHARGED_DAMAGE_BONUS) * scale;
		UUID caster = player.getUUID();
		int[] ticksLeft = {emberFlightTicks(origin, aim)};
		SpellZones.add(() -> {
			if (--ticksLeft[0] > 0) {
				return true;
			}
			// the zone list is cleared when the server stops; a caster who has left or died, or a chunk that is no longer loaded, ends the hit quietly
			Player owner = level.getPlayerByUUID(caster);
			if (owner != null && owner.isAlive() && level.isLoaded(BlockPos.containing(aim))) {
				landEmberLance(level, owner, aimed, aim, charge, damage, crown);
				if (onLand != null) {
					onLand.run();
				}
			}
			return false;
		});
		return true;
	}

	/** The hit at the moment the spear arrives: the aimed target if it is still alive, otherwise whatever stands at the last aim point. */
	private static void landEmberLance(ServerLevel level, Player player, LivingEntity aimed, Vec3 aim, float charge, float damage, boolean crown) {
		LivingEntity struck = aimed != null && aimed.isAlive() && aimed.level() == level ? aimed : null;
		if (struck == null) {
			double best = 2.25;
			for (LivingEntity near : getLivingEntitiesAround(level, player, aim, 1.5)) {
				double distance = near.position().add(0.0, near.getBbHeight() * 0.5, 0.0).distanceToSqr(aim);
				if (distance < best) {
					best = distance;
					struck = near;
				}
			}
		}
		if (struck == null) {
			return;
		}
		burnBlockingShield(level, struck, charge);
		DamageSource source = createDamageSource(level, SpellMode.RED, player);
		struck.hurtServer(level, source, damage);
		struck.igniteForSeconds(EMBER_LANCE_BASE_FIRE_SECONDS + charge * EMBER_LANCE_CHARGED_FIRE_SECONDS_BONUS);
		ElementalReactions.hit(level, player, struck, SpellMode.RED);

		// Sparks jump to nearby enemies: a quarter of the damage and a short burn. Entities only, no blocks.
		for (LivingEntity nearby : getLivingEntitiesAround(level, player, aim, 2.0 + charge * 2.0)) {
			if (nearby != struck) {
				nearby.hurtServer(level, source, damage * 0.25F);
				nearby.igniteForSeconds(3.0F);
			}
		}
		if (crown) {
			WandRunes.pierce(level, player, struck, source, damage);
		}
	}

	static boolean castFrostBurst(ServerLevel level, Player player, InteractionHand hand, float charge, float steppedCharge, boolean particles) {
		return castFrostBurst(level, player, hand, charge, steppedCharge, particles, null);
	}

	/**
	 * The frost shard flies for emberFlightTicks, then damage, freeze, slow and onLand (the spell's own sound, camera kick and frost field) all
	 * happen in the tick the shard arrives. The picture is drawn by the client effect layer from the beam payload.
	 */
	static boolean castFrostBurst(ServerLevel level, Player player, InteractionHand hand, float charge, float steppedCharge, boolean particles, Runnable onLand) {
		SpellTarget target = findTarget(level, player, FROST_BURST_BASE_RANGE + charge * FROST_BURST_CHARGED_RANGE_BONUS);
		Vec3 center = target.ground();
		double radius = FROST_BURST_BASE_RADIUS + charge * FROST_BURST_CHARGED_RADIUS_BONUS;

		Vec3 origin = getWandParticleOrigin(player, hand);
		spawnBeam(level, origin, center, SpellMode.BLUE);
		playCastSound(level, origin, center, SpellMode.BLUE, charge);

		// what the cast depends on is taken now, because it is reset when the cast ends
		float damage = (FROST_BURST_BASE_DAMAGE + charge * FROST_BURST_CHARGED_DAMAGE_BONUS) * castScale;
		boolean fang = WandRunes.casting(WandRunes.FANG);
		UUID caster = player.getUUID();
		int[] ticksLeft = {emberFlightTicks(origin, center)};
		SpellZones.add(() -> {
			if (--ticksLeft[0] > 0) {
				return true;
			}
			// a caster who has left or died, or a chunk that is no longer loaded, ends the hit quietly
			Player owner = level.getPlayerByUUID(caster);
			if (owner != null && owner.isAlive() && level.isLoaded(BlockPos.containing(center))) {
				landFrostBurst(level, owner, center, radius, charge, steppedCharge, damage, fang);
				if (onLand != null) {
					onLand.run();
				}
			}
			return false;
		});
		return true;
	}

	private static void landFrostBurst(ServerLevel level, Player player, Vec3 center, double radius, float charge, float steppedCharge, float damage, boolean fang) {
		DamageSource source = createDamageSource(level, SpellMode.BLUE, player);
		for (LivingEntity livingTarget : getLivingEntitiesAround(level, player, center, radius)) {
			livingTarget.hurtServer(level, source, damage);
			ElementalReactions.hit(level, player, livingTarget, SpellMode.BLUE);
			livingTarget.setTicksFrozen(livingTarget.getTicksRequiredToFreeze() + 60 + (int) (charge * 100));
			livingTarget.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, effectDurationTicks(FROST_BURST_SLOWNESS_SECONDS, FROST_BURST_CHARGED_SLOWNESS_SECONDS_BONUS, steppedCharge), 4, false, true, true));
			Vec3 push = livingTarget.position().subtract(center);
			if (push.lengthSqr() < 0.01) {
				push = player.getLookAngle();
			}
			livingTarget.setDeltaMovement(livingTarget.getDeltaMovement().add(push.normalize().scale(0.35 + charge * 0.45)).add(0.0, 0.12 + charge * 0.08, 0.0));
			if (fang) {
				WandRunes.freeze(level, livingTarget, push);
			}
		}
	}

	static boolean castLifeBloom(ServerLevel level, Player player, InteractionHand hand, float charge, float steppedCharge, boolean particles) {
		return castLifeBloom(level, player, hand, charge, steppedCharge, particles, 0, null);
	}

	/**
	 * The seed flies for emberFlightTicks, then the bloom opens: heal, damage and effects land in that same tick, and so does onLand (the
	 * bloom zone of the Enhanced set). zoneTicks only tells the client how long the zone lasts, so it can draw it. What the landing depends on
	 * (damage scale, thorn rune) is taken now, because it is reset when the cast ends.
	 */
	static boolean castLifeBloom(ServerLevel level, Player player, InteractionHand hand, float charge, float steppedCharge, boolean particles, int zoneTicks, Runnable onLand) {
		SpellTarget target = findTarget(level, player, LIFE_BLOOM_BASE_RANGE + charge * LIFE_BLOOM_CHARGED_RANGE_BONUS);
		Vec3 center = target.ground();
		double radius = LIFE_BLOOM_BASE_RADIUS + charge * LIFE_BLOOM_CHARGED_RADIUS_BONUS;
		Vec3 origin = getWandParticleOrigin(player, hand);
		if (particles) {
			// the seed, the circles and the bloom are drawn by the client effect layer (vfx package)
			spawnBeam(level, origin, center, SpellMode.GREEN);
			net.kraftattacke.bully.network.SpellFxPayload.send(level, "bloom", center, origin, radius, zoneTicks);
		}
		playCastSound(level, origin, center, SpellMode.GREEN, charge);

		float scale = castScale;
		boolean thorn = WandRunes.casting(WandRunes.THORN);
		UUID caster = player.getUUID();
		int[] ticksLeft = {emberFlightTicks(origin, center)};
		SpellZones.add(() -> {
			if (--ticksLeft[0] > 0) {
				return true;
			}
			// a caster who has left or died, or a chunk that is no longer loaded, ends the bloom quietly
			Player owner = level.getPlayerByUUID(caster);
			if (owner != null && owner.isAlive() && level.isLoaded(BlockPos.containing(center))) {
				landLifeBloom(level, owner, center, radius, charge, steppedCharge, scale, thorn);
				if (onLand != null) {
					onLand.run();
				}
			}
			return false;
		});
		return true;
	}

	/** The bloom opens: whoever stands in it now is healed or hurt. */
	private static void landLifeBloom(ServerLevel level, Player player, Vec3 center, double radius, float charge, float steppedCharge, float scale, boolean thorn) {
		// the elemental reaction reads the scale of the cast that is running, and none is
		float before = castScale;
		castScale = scale;
		try {
			List<LivingEntity> targets = getLifeBloomEntitiesAround(level, player, center, radius);
			boolean hitLivingTarget = !targets.isEmpty();
			applyLifeBloomHealing(level, player, LIFE_BLOOM_SELF_HEAL + charge * LIFE_BLOOM_CHARGED_SELF_HEAL_BONUS, charge, hitLivingTarget, thorn);
			playSound(level, center, ModSounds.BLOOM_CHIME, 0.8F, 1.2F);

			DamageSource source = createDamageSource(level, SpellMode.GREEN, player);
			for (LivingEntity livingTarget : targets) {
				if (isLifeBloomFriendly(player, livingTarget)) {
					applyLifeBloomHealing(level, livingTarget, LIFE_BLOOM_ALLY_HEAL + charge * LIFE_BLOOM_CHARGED_ALLY_HEAL_BONUS, charge, true, thorn);
					continue;
				}

				livingTarget.hurtServer(level, source, (LIFE_BLOOM_HOSTILE_DAMAGE + charge * LIFE_BLOOM_CHARGED_HOSTILE_DAMAGE_BONUS) * scale);
				ElementalReactions.hit(level, player, livingTarget, SpellMode.GREEN);
				livingTarget.addEffect(new MobEffectInstance(MobEffects.DARKNESS, effectDurationTicks(LIFE_BLOOM_DARKNESS_SECONDS, LIFE_BLOOM_CHARGED_DARKNESS_SECONDS_BONUS, steppedCharge), charge > 0.75F ? 1 : 0, false, true, true));
				livingTarget.addEffect(new MobEffectInstance(ModEffects.GRIEVOUS_WOUNDS, effectDurationTicks(LIFE_BLOOM_GRIEVOUS_WOUNDS_SECONDS, LIFE_BLOOM_CHARGED_GRIEVOUS_WOUNDS_SECONDS_BONUS, steppedCharge), charge > 0.75F ? 1 : 0, false, true, true));
				livingTarget.addEffect(new MobEffectInstance(MobEffects.WITHER, effectDurationTicks(LIFE_BLOOM_WITHER_SECONDS, LIFE_BLOOM_CHARGED_WITHER_SECONDS_BONUS, steppedCharge), charge > 0.75F ? 1 : 0, false, true, true));
				livingTarget.addEffect(new MobEffectInstance(MobEffects.POISON, effectDurationTicks(LIFE_BLOOM_POISON_SECONDS, LIFE_BLOOM_CHARGED_POISON_SECONDS_BONUS, steppedCharge), charge > 0.75F ? 1 : 0, false, true, true));
				livingTarget.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, effectDurationTicks(LIFE_BLOOM_WEAKNESS_SECONDS, LIFE_BLOOM_CHARGED_WEAKNESS_SECONDS_BONUS, steppedCharge), 0, false, true, true));
				spawnLifeBloomTargetParticles(level, livingTarget, false, charge);
			}
		} finally {
			castScale = before;
		}
	}

	public static double frostRadius(float charge) {
		return FROST_BURST_BASE_RADIUS + charge * FROST_BURST_CHARGED_RADIUS_BONUS;
	}

	static double bloomRadius(float charge) {
		return LIFE_BLOOM_BASE_RADIUS + charge * LIFE_BLOOM_CHARGED_RADIUS_BONUS;
	}

	private static ResourceKey<DamageType> damageType(String name) {
		return ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, name));
	}

	static DamageSource createDamageSource(ServerLevel level, SpellMode mode, Player player) {
		return level.damageSources().source(mode.damageType, player);
	}

	static void playModeSwitchSound(Level level, LivingEntity caster, SpellMode mode) {
		Vec3 origin = soundOrigin(caster);
		playSound(level, origin, SoundEvents.AMETHYST_BLOCK_CHIME, 0.65F, mode.pitch + 0.2F);
		playSound(level, origin, SoundEvents.ENCHANTMENT_TABLE_USE, 0.25F, 0.85F + mode.ordinal() * 0.12F);
	}

	static void playChargeStartSound(Level level, LivingEntity caster, SpellMode mode) {
		Vec3 origin = soundOrigin(caster);
		playSound(level, origin, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.32F, 0.75F + mode.pitch * 0.25F);
		playSound(level, origin, SoundEvents.BREEZE_INHALE, 0.20F, 1.25F);
	}

	static void playChargePulseSound(Level level, LivingEntity caster, SpellMode mode, float charge) {
		Vec3 origin = soundOrigin(caster);
		playSound(level, origin, SoundEvents.AMETHYST_BLOCK_CHIME, 0.14F + charge * 0.20F, mode.pitch + charge * 0.45F);
		if (charge >= 1.0F) {
			playSound(level, origin, SoundEvents.BEACON_POWER_SELECT, 0.24F, 1.45F);
		} else if (charge > 0.55F) {
			playSound(level, origin, SoundEvents.BREEZE_WHIRL, 0.10F + charge * 0.08F, 1.25F + charge * 0.2F);
		}
	}

	static void playFizzleSound(Level level, LivingEntity caster) {
		Vec3 origin = soundOrigin(caster);
		playSound(level, origin, SoundEvents.AMETHYST_BLOCK_HIT, 0.45F, 0.55F);
		playSound(level, origin, SoundEvents.FIRE_EXTINGUISH, 0.24F, 1.35F);
	}

	static void playCastSound(ServerLevel level, Vec3 origin, Vec3 impact, SpellMode mode, float charge) {
		switch (mode) {
			case RED -> playSound(level, origin, ModSounds.EMBER_CAST, 0.7F + charge * 0.2F, 0.95F + charge * 0.2F);
			case BLUE -> playSound(level, origin, ModSounds.FROST_CAST, 0.7F + charge * 0.2F, 0.95F + charge * 0.2F);
			case GREEN -> playSound(level, origin, ModSounds.BLOOM_CAST, 0.7F + charge * 0.2F, 0.95F + charge * 0.15F);
		}
	}

	static void playSound(Level level, Vec3 location, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, location.x, location.y, location.z, sound, SoundSource.PLAYERS, volume, pitch);
	}

	static Vec3 soundOrigin(LivingEntity entity) {
		return entity.getEyePosition().add(0.0, -0.2, 0.0);
	}

	static SpellTarget findTarget(ServerLevel level, Player player, double range) {
		Vec3 start = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		Vec3 end = start.add(look.scale(range));
		BlockHitResult blockHit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		Vec3 hitLocation = blockHit.getType() == HitResult.Type.MISS ? end : blockHit.getLocation();
		double entityRange = start.distanceTo(hitLocation);
		AABB searchBox = player.getBoundingBox().expandTowards(look.scale(entityRange)).inflate(1.0);

		EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
				level,
				player,
				start,
				hitLocation,
				searchBox,
				entity -> isValidTarget(player, entity),
				0.35F
		);

		if (entityHit != null && entityHit.getEntity() instanceof LivingEntity livingTarget) {
			return new SpellTarget(entityHit.getLocation(), livingTarget);
		}

		return new SpellTarget(hitLocation, null);
	}

	static List<LivingEntity> getLivingEntitiesAround(ServerLevel level, Player player, Vec3 center, double radius) {
		AABB area = AABB.ofSize(center, radius * 2.0, radius * 2.0, radius * 2.0);
		return level.getEntities(
				EntityTypeTest.forClass(LivingEntity.class),
				area,
				entity -> isValidTarget(player, entity) && entity.distanceToSqr(center) <= radius * radius
		);
	}

	static List<LivingEntity> getLifeBloomEntitiesAround(ServerLevel level, Player player, Vec3 center, double radius) {
		AABB area = AABB.ofSize(center, radius * 2.0, radius * 2.0, radius * 2.0);
		return level.getEntities(
				EntityTypeTest.forClass(LivingEntity.class),
				area,
				entity -> entity != player && entity.isAlive() && !entity.isSpectator() && entity.distanceToSqr(center) <= radius * radius
		);
	}

	static boolean isValidTarget(Player player, Entity entity) {
		return entity != player && entity instanceof LivingEntity && entity.isAlive() && !entity.isSpectator() && entity.canBeHitByProjectile();
	}

	static boolean isLifeBloomFriendly(Player player, LivingEntity entity) {
		return !(entity instanceof Player) && entity.isAlliedTo(player);
	}

	static int cooldownTicks(SpellMode mode) {
		return switch (mode) {
			case RED -> EMBER_LANCE_COOLDOWN_TICKS;
			case BLUE -> FROST_BURST_COOLDOWN_TICKS;
			case GREEN -> LIFE_BLOOM_COOLDOWN_TICKS;
			case YELLOW -> BullyConfig.get().magicWand.enhanced.stormCooldownTicks;
			case PURPLE -> BullyConfig.get().magicWand.enhanced.holeCooldownTicks;
			case BLACK -> BullyConfig.get().magicWand.enhanced.shadowCooldownTicks;
		};
	}

	static int effectDurationTicks(float baseSeconds, float chargedBonusSeconds, float charge) {
		return Math.max(1, Math.round((baseSeconds + chargedBonusSeconds * charge) * TICKS_PER_SECOND));
	}

	static float clampCharge(float charge) {
		return Math.max(0.0F, Math.min(1.0F, charge));
	}

	static void applyLifeBloomHealing(ServerLevel level, LivingEntity target, float healAmount, float charge, boolean grantStatusEffects) {
		applyLifeBloomHealing(level, target, healAmount, charge, grantStatusEffects, WandRunes.casting(WandRunes.THORN));
	}

	static void applyLifeBloomHealing(ServerLevel level, LivingEntity target, float healAmount, float charge, boolean grantStatusEffects, boolean thorn) {
		if (grantStatusEffects) {
			cleanseLifeBloomTarget(target);
		}
		target.heal(healAmount);
		if (thorn) {
			WandRunes.thorn(level, target);
		}
		// no swirls round the body: the petals of the effect layer show the heal
		if (grantStatusEffects) {
			target.addEffect(new MobEffectInstance(MobEffects.REGENERATION, effectDurationTicks(LIFE_BLOOM_REGEN_SECONDS, LIFE_BLOOM_CHARGED_REGEN_SECONDS_BONUS, charge), charge > 0.8F ? 1 : 0, false, false, true));
			target.addEffect(new MobEffectInstance(MobEffects.SATURATION, effectDurationTicks(LIFE_BLOOM_SATURATION_SECONDS, LIFE_BLOOM_CHARGED_SATURATION_SECONDS_BONUS, charge), charge > 0.8F ? 1 : 0, false, false, true));
			if (charge > 0.55F) {
				target.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, effectDurationTicks(LIFE_BLOOM_ABSORPTION_SECONDS, LIFE_BLOOM_CHARGED_ABSORPTION_SECONDS_BONUS, charge), 0, false, false, true));
			}
		}
		spawnLifeBloomTargetParticles(level, target, true, charge);
	}

	static void burnBlockingShield(ServerLevel level, LivingEntity target, float charge) {
		ItemStack blockingItem = target.getItemBlockingWith();
		if (blockingItem == null || blockingItem.isEmpty()) {
			return;
		}

		int burnDamage = EMBER_LANCE_SHIELD_BURN_BASE_DAMAGE + Math.round(EMBER_LANCE_SHIELD_BURN_CHARGED_DAMAGE_BONUS * charge);
		int stunTicks = EMBER_LANCE_SHIELD_STUN_BASE_TICKS + Math.round(EMBER_LANCE_SHIELD_STUN_CHARGED_TICKS_BONUS * charge);
		if (target instanceof Player shieldUser) {
			shieldUser.getCooldowns().addCooldown(blockingItem, stunTicks);
		}
		blockingItem.hurtAndBreak(burnDamage, target, target.getUsedItemHand());
		target.stopUsingItem();

		target.igniteForSeconds(2.0F + charge * 3.0F);
		spawnShieldBurnParticles(level, target, charge);
		playSound(level, target.getEyePosition(), SoundEvents.FIRECHARGE_USE, 0.7F + charge * 0.25F, 0.7F + charge * 0.25F);
	}

	static void spawnShieldBurnParticles(ServerLevel level, LivingEntity target, float charge) {
		Vec3 center = target.getEyePosition().add(0.0, -0.2, 0.0);
		level.sendParticles(ModParticles.BURNING_SHIELD, center.x, center.y, center.z, 24 + (int) (charge * 20), 0.34, 0.42, 0.34, 0.05);
		level.sendParticles(SpellMode.RED.secondaryDust(0.95F), center.x, center.y, center.z, 8 + (int) (charge * 8), 0.28, 0.34, 0.28, 0.025);
	}

	static void cleanseLifeBloomTarget(LivingEntity target) {
		target.removeEffect(MobEffects.POISON);
		target.removeEffect(MobEffects.WITHER);
		target.removeEffect(MobEffects.WEAKNESS);
		target.removeEffect(MobEffects.SLOWNESS);
	}

	public static Vec3 getWandParticleOrigin(LivingEntity caster, InteractionHand hand) {
		Vec3 forward = caster.getLookAngle().normalize();
		Vec3 right = perpendicularTo(forward);
		Vec3 up = right.cross(forward).normalize();
		// per style: {forward, right, up} of the orb in view space (the 3D staffs hold the orb further ahead and lower than the classic wand)
		double[] o = switch (wandStyle(caster.getItemInHand(hand))) {
			case "halo" -> new double[] {1.0, 0.55, 0.08};
			case "twisted" -> new double[] {1.0, 0.55, 0.18};
			case "rune" -> new double[] {0.95, 0.55, 0.05};
			default -> new double[] {0.9, 0.48, 0.37};
		};
		return caster.getEyePosition()
				.add(forward.scale(o[0]))
				.add(right.scale(hand == InteractionHand.OFF_HAND ? -o[1] : o[1]))
				.add(up.scale(o[2]));
	}

	static void spawnBeam(ServerLevel level, Vec3 start, Vec3 end, SpellMode mode) {
		double distance = start.distanceTo(end);
		if (distance < 0.01) {
			return;
		}

		MagicWandBeamPayload.sendToTracking(level, start, end, mode.id);
	}

	static void spawnBurst(ServerLevel level, Vec3 center, SpellMode mode, int count, double speed) {
		level.sendParticles(mode.dust(1.35F), center.x, center.y, center.z, count, 0.32, 0.32, 0.32, speed);
		level.sendParticles(mode.secondaryDust(0.95F), center.x, center.y, center.z, Math.max(10, count / 3), 0.46, 0.34, 0.46, speed * 0.6);
		level.sendParticles(mode.burstParticle, center.x, center.y, center.z, Math.max(8, count / 5), 0.42, 0.34, 0.42, speed * 0.35);
		level.sendParticles(mode.accentParticle, center.x, center.y, center.z, Math.max(4, count / 10), 0.24, 0.24, 0.24, speed * 0.18);
		spawnImpactRing(level, center, mode, 0.6 + speed * 2.4, 22);
	}

	static void spawnImpactRing(ServerLevel level, Vec3 center, SpellMode mode, double radius, int points) {
		for (int i = 0; i < points; i++) {
			double angle = Math.PI * 2.0 * i / points;
			Vec3 point = center.add(Math.cos(angle) * radius, 0.08, Math.sin(angle) * radius);
			level.sendParticles(i % 2 == 0 ? mode.dust(1.0F) : mode.secondaryDust(0.8F), point.x, point.y, point.z, 1, 0.01, 0.01, 0.01, 0.0);
		}
	}

	/** Particles flying outward from a point in all directions (count 0 = the offsets are the velocity). */
	static void radialBurst(ServerLevel level, ParticleOptions particle, Vec3 center, int count, double speed) {
		double golden = Math.PI * (3.0 - Math.sqrt(5.0));
		for (int i = 0; i < count; i++) {
			double y = 1.0 - 2.0 * (i + 0.5) / count;
			double r = Math.sqrt(1.0 - y * y);
			double angle = golden * i;
			level.sendParticles(particle, center.x, center.y, center.z, 0, Math.cos(angle) * r, y, Math.sin(angle) * r, speed);
		}
	}

	/** Particles shooting outward flat along the ground. */
	static void flatBurst(ServerLevel level, ParticleOptions particle, Vec3 center, int count, double speed) {
		for (int i = 0; i < count; i++) {
			double angle = Math.PI * 2.0 * i / count;
			level.sendParticles(particle, center.x, center.y + 0.15, center.z, 0, Math.cos(angle), 0.02, Math.sin(angle), speed);
		}
	}

	/** A different explosion for every spell. Particles only: it never destroys or ignites blocks. */
	static void spawnExplosion(ServerLevel level, Vec3 center, SpellMode mode, float charge) {
		int scale = 1 + (int) (charge * 2);
		switch (mode) {
			case RED -> {
				level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0.0, 0.0, 0.0, 0.0);
				radialBurst(level, ParticleTypes.FLAME, center, 50 * scale, 0.45);
				radialBurst(level, ParticleTypes.LARGE_SMOKE, center, 20 * scale, 0.25);
				flatBurst(level, ParticleTypes.FLAME, center, 36, 0.6);
			}
			case BLUE -> {
				radialBurst(level, ParticleTypes.SNOWFLAKE, center, 70 * scale, 0.35);
				radialBurst(level, ParticleTypes.END_ROD, center, 30 * scale, 0.55);
				flatBurst(level, ParticleTypes.CLOUD, center, 40, 0.5);
			}
			default -> {
				radialBurst(level, ParticleTypes.HAPPY_VILLAGER, center, 40 * scale, 0.3);
				radialBurst(level, ParticleTypes.COMPOSTER, center, 24 * scale, 0.2);
				flatBurst(level, ParticleTypes.HAPPY_VILLAGER, center, 40, 0.45);
			}
		}
	}

	/** Two intertwined spirals of dust along the beam. Particles only, never touches blocks. */
	static void spawnHelix(ServerLevel level, Vec3 start, Vec3 end, SpellMode mode) {
		Vec3 axis = end.subtract(start);
		double length = axis.length();
		if (length < 1.0) {
			return;
		}
		Vec3 forward = axis.normalize();
		Vec3 right = perpendicularTo(forward);
		Vec3 up = forward.cross(right).normalize();
		int steps = (int) Math.min(90, length * 2.5);
		for (int i = 0; i < steps; i++) {
			double along = length * i / steps;
			double angle = along * 1.6;
			double radius = 0.28 + 0.1 * Math.sin(along * 0.7);
			for (int strand = 0; strand < 2; strand++) {
				double a = angle + strand * Math.PI;
				Vec3 point = start.add(forward.scale(along)).add(right.scale(Math.cos(a) * radius)).add(up.scale(Math.sin(a) * radius));
				level.sendParticles(strand == 0 ? mode.dust(0.9F) : mode.secondaryDust(0.8F), point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
	}

	/** A narrowing spinning column rising from the impact point. */
	static void spawnPillar(ServerLevel level, Vec3 center, SpellMode mode, double height, double radius) {
		int layers = (int) (height / 0.35);
		for (int layer = 0; layer < layers; layer++) {
			double progress = layer / (double) layers;
			double ringRadius = radius * (1.0 - 0.7 * progress);
			for (int p = 0; p < 4; p++) {
				double angle = progress * 9.0 + p * Math.PI / 2.0;
				level.sendParticles(p % 2 == 0 ? mode.dust(1.1F) : mode.secondaryDust(0.9F),
						center.x + Math.cos(angle) * ringRadius, center.y + progress * height, center.z + Math.sin(angle) * ringRadius, 1, 0.0, 0.0, 0.0, 0.0);
			}
			if (layer % 3 == 0) {
				level.sendParticles(mode.accentParticle, center.x, center.y + progress * height, center.z, 1, ringRadius * 0.4, 0.05, ringRadius * 0.4, 0.01);
			}
		}
	}

	/** Several flat rings stacked above each other. */
	static void spawnRisingRings(ServerLevel level, Vec3 center, SpellMode mode, double radius, int rings) {
		for (int ring = 0; ring < rings; ring++) {
			double r = radius * (1.0 - 0.15 * ring);
			int points = 28;
			for (int i = 0; i < points; i++) {
				double angle = Math.PI * 2.0 * i / points + ring * 0.4;
				level.sendParticles(i % 2 == 0 ? mode.dust(1.0F) : mode.secondaryDust(0.8F),
						center.x + Math.cos(angle) * r, center.y + 0.1 + ring * 0.45, center.z + Math.sin(angle) * r, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
	}

	/** The petals (healing) or the vines (hostile) round a body are drawn by the effect layer. */
	static void spawnLifeBloomTargetParticles(ServerLevel level, LivingEntity target, boolean healing, float charge) {
		net.kraftattacke.bully.network.SpellFxPayload.send(level, healing ? "petals" : "vines", target.position(), target.position(), target.getBbHeight(), healing ? 26 : 16);
	}

	static Vec3 perpendicularTo(Vec3 forward) {
		Vec3 right = forward.cross(new Vec3(0.0, 1.0, 0.0));
		if (right.lengthSqr() < 0.001) {
			return new Vec3(1.0, 0.0, 0.0);
		}
		return right.normalize();
	}

	/** True in the Enhanced spell set (config magicWand.spellSet); "classic" keeps the original three spells untouched. */
	/** Landing spot of Shadow Step if released now (same calculation as the real teleport), or null if it would fizzle. */
	public static net.minecraft.world.phys.Vec3 shadowStepTarget(Level level, Player player, float charge) {
		return EnhancedSpells.shadowTarget(level, player, charge);
	}

	public static boolean enhancedSpells() {
		return !"classic".equalsIgnoreCase(BullyConfig.get().magicWand.spellSet);
	}

	private static float castScale = 1.0F;

	/** Damage multiplier of the spell being cast right now (ascended wands hit harder). */
	public static float castScale() {
		return castScale;
	}

	public static final String ASCENDED_TAG = "ascended";

	public static boolean ascended(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data != null && data.copyTag().getBooleanOr(ASCENDED_TAG, false);
	}

	/** Spells this particular wand can use, in wheel order. */
	public static List<String> availableModeIds(ItemStack stack) {
		return java.util.Arrays.stream(SpellMode.values()).filter(mode -> mode.available(stack)).map(mode -> mode.id).toList();
	}

	/** Ids ("red", "blue", ...) of the spells the current spell set offers, in wheel order. */
	public static List<String> availableModeIds() {
		return java.util.Arrays.stream(SpellMode.values()).filter(SpellMode::available).map(mode -> mode.id).toList();
	}

	public static int modeColor(String id) {
		return SpellMode.byId(id).particleColor;
	}

	public static String modeTranslationKey(String id) {
		return SpellMode.byId(id).translationKey;
	}

	/** Server side: sets the spell on the given wand (used by the wheel menu). Returns false for unknown or unavailable spells. */
	public static boolean selectMode(Player player, ItemStack stack, String id) {
		SpellMode mode = SpellMode.byId(id);
		if (!mode.id.equals(id.toLowerCase(Locale.ROOT)) || !mode.available(stack) || getMode(stack) == mode) {
			return false;
		}
		setMode(stack, mode);
		player.sendOverlayMessage(Component.translatable(mode.translationKey()).withStyle(mode.formatting));
		playModeSwitchSound(player.level(), player, mode);
		return true;
	}

	static SpellMode getMode(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null || data.isEmpty()) {
			return SpellMode.RED;
		}

		CompoundTag tag = data.copyTag();
		SpellMode saved = SpellMode.byId(tag.getStringOr(MODE_TAG, SpellMode.RED.id));
		return saved.available(stack) ? saved : SpellMode.RED;
	}

	static void setMode(ItemStack stack, SpellMode mode) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(MODE_TAG, mode.id));
		stack.set(DataComponents.CUSTOM_MODEL_DATA, mode.customModelData(wandStyle(stack)));
	}

	/** Test switch: look of the wand ("" = classic, "twisted" / "halo" / "rune" = alternative 3D models), kept in the stack and shown through custom_model_data string 0. */
	public static String wandStyle(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? "" : data.copyTag().getStringOr("wand_style", "");
	}

	public static void setWandStyle(ItemStack stack, String style) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("wand_style", style));
		setMode(stack, getMode(stack));
	}

	record SpellTarget(Vec3 location, LivingEntity entity) {
		/** Where ground spells (circles, zones) go: the target's feet, not where the ray hit its body. */
		Vec3 ground() {
			return entity != null ? entity.position() : location;
		}
	}

	enum SpellMode {
		RED("red", 0.0F, 0xFF2A1D, 0xFFD36A, ParticleTypes.FLAME, ParticleTypes.END_ROD, ChatFormatting.RED, "tooltip.bully.magic_wand.mode.red", 0.8F, EMBER_LANCE_DAMAGE),
		BLUE("blue", 1.0F, 0x49A7FF, 0xD7F7FF, ParticleTypes.SNOWFLAKE, ParticleTypes.ELECTRIC_SPARK, ChatFormatting.AQUA, "tooltip.bully.magic_wand.mode.blue", 1.15F, FROST_BURST_DAMAGE),
		GREEN("green", 2.0F, 0x45E06F, 0xD8FF7A, ParticleTypes.HAPPY_VILLAGER, ParticleTypes.GLOW, ChatFormatting.GREEN, "tooltip.bully.magic_wand.mode.green", 1.35F, LIFE_BLOOM_DAMAGE),
		YELLOW("yellow", 3.0F, 0xFFD60A, 0xFFF59A, ParticleTypes.ELECTRIC_SPARK, ParticleTypes.END_ROD, ChatFormatting.YELLOW, "tooltip.bully.magic_wand.mode.yellow", 1.55F, STORM_DAMAGE),
		PURPLE("purple", 4.0F, 0x9B30FF, 0xE0A8FF, ParticleTypes.PORTAL, ParticleTypes.REVERSE_PORTAL, ChatFormatting.LIGHT_PURPLE, "tooltip.bully.magic_wand.mode.purple", 0.6F, BLACK_HOLE_DAMAGE),
		BLACK("black", 5.0F, 0x0A0710, 0x2B1F3D, ParticleTypes.LARGE_SMOKE, ParticleTypes.SQUID_INK, ChatFormatting.DARK_GRAY, "tooltip.bully.magic_wand.mode.black", 0.5F, BLACK_HOLE_DAMAGE);

		final String id;
		final float customModelData;
		final int particleColor;
		final int secondaryParticleColor;
		final ParticleOptions burstParticle;
		final ParticleOptions accentParticle;
		final ChatFormatting formatting;
		final String translationKey;
		final float pitch;
		final ResourceKey<DamageType> damageType;

		SpellMode(String id, float customModelData, int particleColor, int secondaryParticleColor, ParticleOptions burstParticle, ParticleOptions accentParticle, ChatFormatting formatting, String translationKey, float pitch, ResourceKey<DamageType> damageType) {
			this.id = id;
			this.customModelData = customModelData;
			this.particleColor = particleColor;
			this.secondaryParticleColor = secondaryParticleColor;
			this.burstParticle = burstParticle;
			this.accentParticle = accentParticle;
			this.formatting = formatting;
			this.translationKey = translationKey;
			this.pitch = pitch;
			this.damageType = damageType;
		}

		static SpellMode byId(String id) {
			for (SpellMode mode : values()) {
				if (mode.id.equals(id.toLowerCase(Locale.ROOT))) {
					return mode;
				}
			}
			return RED;
		}

		SpellMode next(ItemStack stack) {
			SpellMode[] modes = values();
			for (int i = 1; i <= modes.length; i++) {
				SpellMode candidate = modes[(ordinal() + i) % modes.length];
				if (candidate.available(stack)) {
					return candidate;
				}
			}
			return this;
		}

		/** The original three spells are always there; the others only in the Enhanced spell set. */
		boolean available() {
			return ordinal() < 3 || enhancedSpells();
		}

		/** Storm, Black Hole and Shadow Step also need an ascended wand (smithed with the Ascension template and a Halo Shard). */
		boolean available(ItemStack stack) {
			return available() && (ordinal() < 3 || ascended(stack));
		}

		String translationKey() {
			return translationKey;
		}

		double targetRange(float charge) {
			return switch (this) {
				case RED -> EMBER_LANCE_BASE_RANGE + charge * EMBER_LANCE_CHARGED_RANGE_BONUS;
				case BLUE -> FROST_BURST_BASE_RANGE + charge * FROST_BURST_CHARGED_RANGE_BONUS;
				case GREEN -> LIFE_BLOOM_BASE_RANGE + charge * LIFE_BLOOM_CHARGED_RANGE_BONUS;
				case YELLOW -> BullyConfig.get().magicWand.enhanced.stormRange;
				case PURPLE -> BullyConfig.get().magicWand.enhanced.holeRange;
				case BLACK -> 0.0;
			};
		}

		CustomModelData customModelData(String style) {
			return new CustomModelData(List.of(customModelData), List.of(), List.of(style), List.of());
		}

		DustParticleOptions dust(float scale) {
			return new DustParticleOptions(particleColor, scale);
		}

		DustParticleOptions secondaryDust(float scale) {
			return new DustParticleOptions(secondaryParticleColor, scale);
		}
	}
}
