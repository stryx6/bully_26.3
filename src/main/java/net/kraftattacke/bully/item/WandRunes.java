package net.kraftattacke.bully.item;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.kraftattacke.bully.Bully;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Runes for the Magic Wand: dropped by the five trim mini-elites, applied in the anvil and kept in the wand's custom data.
 * Each rune adds one twist to one spell; the spells in MagicWandItem and EnhancedSpells ask casting(...) for it.
 */
public final class WandRunes {
	public static final String CROWN = "crown";
	public static final String FANG = "fang";
	public static final String THORN = "thorn";
	public static final String ECHO = "echo";
	public static final String RIFT = "rift";
	public static final List<String> ALL = List.of(CROWN, FANG, THORN, ECHO, RIFT);

	public static final int ANVIL_COST = 1;
	private static final String RUNES_TAG = "wand_runes";

	// Crown: Ember Lance pierces on through more enemies standing in line behind the first.
	public static final int CROWN_EXTRA_TARGETS = 2;
	private static final double CROWN_LINE_WIDTH = 1.5;
	private static final double CROWN_EXTRA_RANGE = 8.0;

	// Fang: Frost Burst freezes for 3 seconds, no jumping, harder knockback.
	private static final int FANG_FREEZE_TICKS = 60;
	private static final int FANG_SLOWNESS_LEVEL = 6;
	private static final double FANG_EXTRA_KNOCKBACK = 0.5;
	private static final Identifier FREEZE_JUMP_ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "fang_freeze");

	// Thorn: healed allies reflect melee hits like Thorns for 5 seconds.
	private static final int THORN_TICKS = 100;
	private static final float THORN_DAMAGE = 3.0F;
	private static final Map<UUID, Long> THORNED_UNTIL = new HashMap<>();

	// Echo: Black Hole victims go dark and are flung 25% harder.
	public static final int ECHO_DARKNESS_TICKS = 100;
	public static final float ECHO_FLING_DAMAGE_MULTIPLIER = 1.25F;

	// Rift: after a Shadow Step the same spell takes you back to where you started, for 3 seconds.
	public static final int RIFT_WINDOW_TICKS = 60;
	private record RiftReturn(ResourceKey<Level> dimension, Vec3 position) {
	}
	private static final Map<UUID, RiftReturn> RIFT_RETURNS = new HashMap<>();
	/** Set by Shadow Step when it opened a return window, read by the wand to hold back its cooldown. */
	public static boolean riftWindowOpened;

	/** Runes of the wand being cast right now; the spells are cast from releaseUsing, so a static is enough (same as castScale). */
	private static List<String> casting = List.of();

	private WandRunes() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
			if (!(entity.level() instanceof ServerLevel level) || THORNED_UNTIL.isEmpty()) {
				return;
			}
			Long until = THORNED_UNTIL.get(entity.getUUID());
			if (until == null) {
				return;
			}
			if (level.getGameTime() > until) {
				THORNED_UNTIL.remove(entity.getUUID());
				return;
			}
			if (source.is(DamageTypes.THORNS) || source.getDirectEntity() != source.getEntity()) {
				return;
			}
			if (source.getEntity() instanceof LivingEntity attacker && attacker != entity) {
				attacker.hurtServer(level, level.damageSources().thorns(entity), THORN_DAMAGE);
			}
		});
	}

	// ---------------------------------------------------------------- items and storage

	/** The rune id a rune item stands for, or null for any other item. */
	public static String runeOf(ItemStack stack) {
		for (String id : ALL) {
			if (stack.is(item(id))) {
				return id;
			}
		}
		return null;
	}

	public static Item item(String id) {
		return switch (id) {
			case CROWN -> ModItems.CROWN_RUNE;
			case FANG -> ModItems.FANG_RUNE;
			case THORN -> ModItems.THORN_RUNE;
			case ECHO -> ModItems.ECHO_RUNE;
			default -> ModItems.RIFT_RUNE;
		};
	}

	public static List<String> runes(ItemStack wand) {
		CustomData data = wand.get(DataComponents.CUSTOM_DATA);
		String saved = data == null ? "" : data.copyTag().getStringOr(RUNES_TAG, "");
		List<String> runes = new ArrayList<>();
		for (String id : saved.split(",")) {
			if (ALL.contains(id)) {
				runes.add(id);
			}
		}
		return runes;
	}

	public static boolean has(ItemStack wand, String id) {
		return runes(wand).contains(id);
	}

	/** A copy of the wand with the rune added. */
	public static ItemStack withRune(ItemStack wand, String id) {
		ItemStack result = wand.copy();
		List<String> runes = runes(result);
		runes.add(id);
		CustomData.update(DataComponents.CUSTOM_DATA, result, tag -> tag.putString(RUNES_TAG, String.join(",", runes)));
		return result;
	}

	// ---------------------------------------------------------------- the cast in progress

	public static void startCast(ItemStack wand) {
		casting = runes(wand);
	}

	public static void endCast() {
		casting = List.of();
	}

	public static boolean casting(String id) {
		return casting.contains(id);
	}

	// ---------------------------------------------------------------- Crown

	/** Hits up to CROWN_EXTRA_TARGETS more enemies on the line from the wand through the first target. */
	public static void pierce(ServerLevel level, Player player, LivingEntity first, DamageSource source, float damage) {
		Vec3 start = player.getEyePosition();
		Vec3 dir = first.getBoundingBox().getCenter().subtract(start).normalize();
		double length = start.distanceTo(first.position()) + CROWN_EXTRA_RANGE;
		Vec3 middle = start.add(dir.scale(length / 2));
		List<LivingEntity> inLine = new ArrayList<>();
		for (LivingEntity near : MagicWandItem.getLivingEntitiesAround(level, player, middle, length / 2 + 2)) {
			Vec3 toEntity = near.getBoundingBox().getCenter().subtract(start);
			double along = toEntity.dot(dir);
			if (near != first && along > 0 && along < length && toEntity.subtract(dir.scale(along)).length() < CROWN_LINE_WIDTH) {
				inLine.add(near);
			}
		}
		inLine.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(start)));
		for (LivingEntity target : inLine.subList(0, Math.min(CROWN_EXTRA_TARGETS, inLine.size()))) {
			target.hurtServer(level, source, damage);
			target.igniteForSeconds(3.0F);
			level.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 20, 0.3, 0.4, 0.3, 0.05);
		}
	}

	// ---------------------------------------------------------------- Fang

	public static void freeze(ServerLevel level, LivingEntity target, Vec3 knockbackDirection) {
		target.setTicksFrozen(target.getTicksRequiredToFreeze() + FANG_FREEZE_TICKS * 2); // thaws 2 ticks per tick
		target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, FANG_FREEZE_TICKS, FANG_SLOWNESS_LEVEL, false, true, true));
		target.setDeltaMovement(target.getDeltaMovement().add(knockbackDirection.normalize().scale(FANG_EXTRA_KNOCKBACK)));
		target.needsSync = true;
		AttributeInstance jump = target.getAttribute(Attributes.JUMP_STRENGTH);
		if (jump == null || jump.hasModifier(FREEZE_JUMP_ID)) {
			return;
		}
		jump.addTransientModifier(new AttributeModifier(FREEZE_JUMP_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		SpellZones.add(new SpellZones.Zone() {
			int age;

			@Override
			public boolean tick() {
				age++;
				if (age % 4 == 0) {
					level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 3, 0.3, 0.4, 0.3, 0.01);
				}
				if (age < FANG_FREEZE_TICKS && target.isAlive()) {
					return true;
				}
				jump.removeModifier(FREEZE_JUMP_ID);
				return false;
			}
		});
	}

	public static boolean isFrozenSolid(LivingEntity entity) {
		AttributeInstance jump = entity.getAttribute(Attributes.JUMP_STRENGTH);
		return jump != null && jump.hasModifier(FREEZE_JUMP_ID);
	}

	// ---------------------------------------------------------------- Thorn

	public static void thorn(ServerLevel level, LivingEntity healed) {
		THORNED_UNTIL.put(healed.getUUID(), level.getGameTime() + THORN_TICKS);
	}

	public static boolean isThorned(ServerLevel level, LivingEntity entity) {
		Long until = THORNED_UNTIL.get(entity.getUUID());
		return until != null && level.getGameTime() <= until;
	}

	// ---------------------------------------------------------------- Rift

	/** Called by Shadow Step before it teleports; with the rune and an open window it returns the spot to go back to. */
	public static Vec3 takeRiftReturn(ServerLevel level, Player player) {
		RiftReturn back = RIFT_RETURNS.remove(player.getUUID());
		return back != null && back.dimension() == level.dimension() ? back.position() : null;
	}

	/** Called after a Shadow Step: the start point stays open for 3 seconds and shows a small portal glow. */
	public static void openRiftReturn(ServerLevel level, Player player, Vec3 start) {
		RiftReturn back = new RiftReturn(level.dimension(), start);
		RIFT_RETURNS.put(player.getUUID(), back);
		riftWindowOpened = true;
		SpellZones.add(new SpellZones.Zone() {
			int age;

			@Override
			public boolean tick() {
				age++;
				if (age % 3 == 0) {
					level.sendParticles(ParticleTypes.REVERSE_PORTAL, start.x, start.y + 1.0, start.z, 6, 0.25, 0.5, 0.25, 0.02);
				}
				if (RIFT_RETURNS.get(player.getUUID()) != back) {
					return false; // used or replaced
				}
				if (age < RIFT_WINDOW_TICKS) {
					return true;
				}
				RIFT_RETURNS.remove(player.getUUID());
				return false;
			}
		});
	}

	public static boolean hasRiftReturn(Player player) {
		return RIFT_RETURNS.containsKey(player.getUUID());
	}

	/** The wand's cooldown starts once the return window is gone (used or expired). */
	public static void cooldownAfterWindow(Player player, ItemStack wand, int cooldown) {
		SpellZones.add(() -> {
			if (hasRiftReturn(player)) {
				return true;
			}
			player.getCooldowns().addCooldown(wand, cooldown);
			return false;
		});
	}
}
