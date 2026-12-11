package net.kraftattacke.bully.item;

import java.util.HashMap;
import java.util.Map;

import net.kraftattacke.bully.ModSounds;
import net.kraftattacke.bully.config.BullyConfig;
import net.kraftattacke.bully.item.MagicWandItem.SpellMode;
import net.kraftattacke.bully.network.SpellFxPayload;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Elements of the wand spells: Ember = fire, Frost = ice, Storm = lightning, Life Bloom = nature.
 * An enemy hit by one element is marked for a few seconds; a different element on the marked enemy triggers a reaction.
 * Entities and particles only, never blocks.
 */
public final class ElementalReactions {
	private static final Map<Integer, long[]> MARKS = new HashMap<>(); // entity id -> {element ordinal, expiry game time}

	private ElementalReactions() {
	}

	public static void register() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> server.getAllLevels().forEach(ElementalReactions::showMarks));
	}

	/** A marked enemy shows its element: two small particles above the head every half second. */
	private static void showMarks(ServerLevel level) {
		long now = level.getGameTime();
		if (MARKS.isEmpty() || now % 10 != 0) {
			return;
		}
		for (Map.Entry<Integer, long[]> entry : MARKS.entrySet()) {
			long[] mark = entry.getValue();
			if (mark[1] < now || !(level.getEntity(entry.getKey()) instanceof LivingEntity e) || !e.isAlive()) {
				continue;
			}
			var particle = switch (SpellMode.values()[(int) mark[0]]) {
				case RED -> ParticleTypes.FLAME;
				case BLUE -> ParticleTypes.SNOWFLAKE;
				case YELLOW -> ParticleTypes.ELECTRIC_SPARK;
				case PURPLE -> ParticleTypes.PORTAL;
				default -> ParticleTypes.HAPPY_VILLAGER;
			};
			level.sendParticles(particle, e.getX(), e.getY() + e.getBbHeight() + 0.4, e.getZ(), 2, 0.2, 0.1, 0.2, 0.01);
		}
	}

	/** Call after an enemy was damaged by a spell of the given element (RED, BLUE, YELLOW or GREEN). */
	static void hit(ServerLevel level, Player player, LivingEntity target, SpellMode element) {
		BullyConfig.Enhanced cfg = BullyConfig.get().magicWand.enhanced;
		if (!cfg.reactionsEnabled || element == SpellMode.BLACK || target == player) {
			return;
		}
		long now = level.getGameTime();
		if (MARKS.size() > 256) {
			MARKS.values().removeIf(mark -> mark[1] < now);
		}
		long[] mark = MARKS.get(target.getId());
		SpellMode first = mark != null && mark[1] >= now ? SpellMode.values()[(int) mark[0]] : null;
		String reaction = first == null || first == element ? null : reactionName(first, element);
		if (reaction == null) {
			MARKS.put(target.getId(), new long[] {element.ordinal(), now + cfg.reactionWindowTicks});
			return;
		}
		MARKS.remove(target.getId());
		trigger(level, player, target, reaction, cfg.reactionDamage * MagicWandItem.castScale());
	}

	private static String reactionName(SpellMode a, SpellMode b) {
		if (a == SpellMode.PURPLE || b == SpellMode.PURPLE) {
			SpellMode other = a == SpellMode.PURPLE ? b : a;
			return switch (other) {
				case RED -> "void_fire";
				case BLUE -> "void_frost";
				case GREEN -> "void_bloom";
				case YELLOW -> "void_storm";
				default -> null;
			};
		}
		if (pair(a, b, SpellMode.RED, SpellMode.BLUE)) {
			return "steam";
		}
		if (pair(a, b, SpellMode.BLUE, SpellMode.YELLOW)) {
			return "superconduct";
		}
		if (pair(a, b, SpellMode.RED, SpellMode.GREEN)) {
			return "wildfire";
		}
		if (pair(a, b, SpellMode.RED, SpellMode.YELLOW)) {
			return "overload";
		}
		return null;
	}

	private static boolean pair(SpellMode a, SpellMode b, SpellMode x, SpellMode y) {
		return (a == x && b == y) || (a == y && b == x);
	}

	private static void trigger(ServerLevel level, Player player, LivingEntity target, String reaction, float damage) {
		Vec3 pos = target.position().add(0, target.getBbHeight() * 0.5, 0);
		switch (reaction) {
			case "steam" -> {
				SpellFxPayload.send(level, "rx_steam", target.position(), target.position(), 0.9 * MagicWandItem.castScale(), 0);
				level.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y, pos.z, 20, 0.9, 0.7, 0.9, 0.08);
				level.sendParticles(ParticleTypes.WHITE_SMOKE, pos.x, pos.y, pos.z, 8, 0.7, 0.5, 0.7, 0.05);
				for (LivingEntity e : MagicWandItem.getLivingEntitiesAround(level, player, pos, 2.5)) {
					e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, false, true, true));
				}
				MagicWandItem.playSound(level, pos, ModSounds.FROST_SHATTER, 0.8F, 0.7F);
			}
			case "superconduct" -> {
				SpellFxPayload.send(level, "rx_frost", target.position(), target.position(), 0.8 * MagicWandItem.castScale(), 0);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 16, 0.6, 0.8, 0.6, 0.3);
				level.sendParticles(ParticleTypes.SNOWFLAKE, pos.x, pos.y, pos.z, 12, 0.6, 0.8, 0.6, 0.1);
				target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1, false, true, true));
				SpellFxPayload.send(level, "bolt", target.position(), target.position(), 1.5, 10);
				MagicWandItem.playSound(level, pos, ModSounds.STORM_STRIKE, 0.6F, 1.3F);
			}
			case "wildfire" -> {
				SpellFxPayload.send(level, "rx_fire", target.position(), target.position(), 0.8 * MagicWandItem.castScale(), 0);
				level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 22, 0.8, 0.8, 0.8, 0.12);
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.x, pos.y, pos.z, 6, 0.8, 0.8, 0.8, 0.02);
				target.igniteForSeconds(5.0F);
				damage *= 1.25F;
				MagicWandItem.playSound(level, pos, ModSounds.EMBER_IMPACT, 0.8F, 1.2F);
			}
			case "void_fire", "void_frost", "void_bloom", "void_storm" -> {
				String elem = switch (reaction) {
					case "void_fire" -> "rx_fire";
					case "void_frost" -> "rx_frost";
					case "void_bloom" -> "rx_bloom";
					default -> "rx_shock";
				};
				SpellFxPayload.send(level, "rx_void", target.position(), target.position(), 1.0 * MagicWandItem.castScale(), 0);
				SpellFxPayload.send(level, "rx_vstar", target.position(), target.position(), 1.0 * MagicWandItem.castScale(), 10);
				SpellFxPayload.send(level, elem, target.position(), target.position(), 0.75 * MagicWandItem.castScale(), 10);
				level.sendParticles(ParticleTypes.PORTAL, pos.x, pos.y, pos.z, 14, 0.6, 0.7, 0.6, 0.4);
				switch (reaction) {
					case "void_fire" -> target.igniteForSeconds(4.0F);
					case "void_frost" -> target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2, false, true, true));
					case "void_bloom" -> target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1, false, true, true));
					default -> target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1, false, true, true));
				}
				MagicWandItem.playSound(level, pos, ModSounds.HOLE_COLLAPSE, 0.7F, 1.4F);
			}
			default -> { // overload
				SpellFxPayload.send(level, "rx_shock", target.position(), target.position(), 0.9 * MagicWandItem.castScale(), 0);
				level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 12, 0.5, 0.6, 0.5, 0.4);
				SpellFxPayload.send(level, "bolt", target.position(), target.position(), 1.5, 10);
				Vec3 away = target.position().subtract(player.position());
				if (away.lengthSqr() > 0.01) {
					Vec3 push = away.normalize();
					target.setDeltaMovement(target.getDeltaMovement().add(push.x, 0.35, push.z));
					target.needsSync = true;
				}
				MagicWandItem.playSound(level, pos, ModSounds.STORM_STRIKE, 0.8F, 0.8F);
			}
		}
		DamageSource source = MagicWandItem.createDamageSource(level, SpellMode.PURPLE, player);
		target.hurtServer(level, source, damage);
		player.sendOverlayMessage(Component.translatable("spell.bully.reaction." + reaction));
	}
}
