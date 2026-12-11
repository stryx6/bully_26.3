package net.kraftattacke.bully.item;

import net.kraftattacke.bully.ModSounds;
import java.util.ArrayList;
import java.util.List;

import net.kraftattacke.bully.config.BullyConfig;
import net.kraftattacke.bully.item.MagicWandItem.SpellMode;
import net.kraftattacke.bully.network.SpellFxPayload;
import net.kraftattacke.bully.item.MagicWandItem.SpellTarget;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Enhanced spell set. HARD RULE: nothing in here changes or destroys blocks. Everything visual is particles and sound,
 * everything physical is entity damage, knockback and potion effects.
 */
final class EnhancedSpells {
	private static final int TPS = 20;
	/** Storm: ticks the cloud needs to grow before the first bolt falls. */
	private static final int STORM_LEAD = 12;

	private EnhancedSpells() {
	}

	static boolean cast(SpellMode mode, ServerLevel level, Player player, InteractionHand hand, float charge, float stepped) {
		return switch (mode) {
			case RED -> ember(level, player, hand, charge, stepped);
			case BLUE -> frost(level, player, hand, charge, stepped);
			case GREEN -> bloom(level, player, hand, charge, stepped);
			case YELLOW -> storm(level, player, hand, charge, stepped);
			case PURPLE -> blackHole(level, player, hand, charge, stepped);
			case BLACK -> shadowStep(level, player, hand, charge);
		};
	}

	/** Shock ring + flash + accent at the impact; Ascension draws it larger. Rendering only. */
	private static void impact(ServerLevel level, net.minecraft.world.entity.player.Player player, String kind, Vec3 pos, double radius, int delay, float kick) {
		float vis = 1.0F + (MagicWandItem.castScale() - 1.0F) * 0.8F;
		SpellFxPayload.send(level, kind, pos, pos, radius * vis, delay);
		if (player instanceof net.minecraft.server.level.ServerPlayer sp && kick > 0) {
			SpellFxPayload.kick(sp, kick * vis);
		}
	}

	private static BullyConfig.Enhanced cfg() {
		return BullyConfig.get().magicWand.enhanced;
	}

	/** Pushes an entity and makes sure players get the new velocity. */
	private static void push(LivingEntity entity, Vec3 velocityAdd) {
		entity.setDeltaMovement(entity.getDeltaMovement().add(velocityAdd));
		entity.needsSync = true;
	}

	// ---------------------------------------------------------------- Ember Lance: flame spear

	private static boolean ember(ServerLevel level, Player player, InteractionHand hand, float charge, float stepped) {
		SpellTarget target = MagicWandItem.findTarget(level, player, SpellMode.RED.targetRange(charge));
		// the lance leaves the centre of the big rear magic circle (same spot the client draws it: 2.2 up, 2.9 behind the eye, in the player's own aim frame)
		Vec3 aim = player.getLookAngle().normalize();
		Vec3 aimRight = MagicWandItem.perpendicularTo(aim);
		Vec3 aimUp = aimRight.cross(aim).normalize();
		Vec3 origin = player.getEyePosition().add(aimUp.scale(2.2)).subtract(aim.scale(2.9));
		Vec3 impact = target.location();
		MagicWandItem.castEmberLance(level, player, hand, charge, stepped, true);
		double blastRadius = cfg().emberBlastRadius + cfg().emberChargedBlastRadiusBonus * charge;
		int flight = net.kraftattacke.bully.entity.EmberBoltEntity.fire(level, origin, impact);
		impact(level, player, "ix_ember", impact, Math.min(3.5, blastRadius * 0.8), flight, 0.5F);

		// impact: mini explosion as particles and sound only, plus knockback
		double radius = cfg().emberBlastRadius + cfg().emberChargedBlastRadiusBonus * charge;
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, impact.x, impact.y, impact.z, 1, 0, 0, 0, 0);
		MagicWandItem.radialBurst(level, ParticleTypes.FLAME, impact, 70, 0.6);
		MagicWandItem.radialBurst(level, ParticleTypes.LAVA, impact, 24, 0.4);
		MagicWandItem.radialBurst(level, ParticleTypes.SMOKE, impact, 30, 0.3);
		MagicWandItem.flatBurst(level, ParticleTypes.FLAME, impact, 48, 0.8);
		MagicWandItem.spawnImpactRing(level, impact, SpellMode.RED, radius, 48);
		MagicWandItem.playSound(level, impact, ModSounds.EMBER_IMPACT, 1.0F, 1.0F);

		for (LivingEntity near : MagicWandItem.getLivingEntitiesAround(level, player, impact, radius)) {
			Vec3 away = near.position().subtract(impact);
			if (away.lengthSqr() < 0.01) {
				away = player.getLookAngle();
			}
			double falloff = 1.0 - Math.min(1.0, away.length() / radius) * 0.6;
			push(near, new Vec3(away.x, 0, away.z).normalize().scale(cfg().emberKnockback * falloff).add(0, 0.35, 0));
		}
		return true;
	}

	// ---------------------------------------------------------------- Frost Burst: ice nova with frost field

	private static boolean frost(ServerLevel level, Player player, InteractionHand hand, float charge, float stepped) {
		final float dmgScale = MagicWandItem.castScale();
		SpellTarget target = MagicWandItem.findTarget(level, player, SpellMode.BLUE.targetRange(charge));
		Vec3 center = target.ground();
		double radius = MagicWandItem.frostRadius(charge);
		MagicWandItem.castFrostBurst(level, player, hand, charge, stepped, true);

		int duration = Math.round((cfg().frostFieldSeconds + cfg().frostChargedFieldSecondsBonus * charge) * TPS);
		SpellFxPayload.send(level, "frost", center, center, radius, duration);
		impact(level, player, "ix_frost", center, Math.min(3.5, radius * 0.8), 0, 0.4F);
		DamageSource source = MagicWandItem.createDamageSource(level, SpellMode.BLUE, player);
		SpellZones.add(new SpellZones.Zone() {
			int age;

			@Override
			public boolean tick() {
				age++;
				// frost field on the ground: swirling snow, mist and glittering ice (particles only)
				if (age % 2 == 0) {
					for (int i = 0; i < 6; i++) {
						double a = level.getRandom().nextDouble() * Math.PI * 2;
						double r = Math.sqrt(level.getRandom().nextDouble()) * radius;
						level.sendParticles(ParticleTypes.SNOWFLAKE, center.x + Math.cos(a) * r, center.y + 0.1, center.z + Math.sin(a) * r, 1, 0.1, 0.05, 0.1, 0.01);
					}
					level.sendParticles(ParticleTypes.CLOUD, center.x, center.y + 0.1, center.z, 1, radius * 0.4, 0.02, radius * 0.4, 0.002);
				}
				if (age % 10 == 0) {
					MagicWandItem.spawnImpactRing(level, center, SpellMode.BLUE, radius, 40);
					level.sendParticles(ParticleTypes.END_ROD, center.x, center.y + 0.3, center.z, 4, radius * 0.4, 0.3, radius * 0.4, 0.01);
				}
				if (age % 5 == 0) {
					for (LivingEntity e : MagicWandItem.getLivingEntitiesAround(level, player, center, radius)) {
						e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, cfg().frostFieldSlownessLevel, false, true, true));
						e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze() + 20, e.getTicksFrozen() + 10));
					}
				}
				if (age < duration) {
					return true;
				}
				// the field shatters: ice particles fly outwards and enemies inside take a hit
				BlockParticleOption ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState());
				MagicWandItem.radialBurst(level, ice, center.add(0, 0.4, 0), 70, 0.5);
				MagicWandItem.flatBurst(level, ice, center, 60, 0.7);
				MagicWandItem.radialBurst(level, ParticleTypes.SNOWFLAKE, center.add(0, 0.4, 0), 50, 0.5);
				MagicWandItem.radialBurst(level, ParticleTypes.END_ROD, center.add(0, 0.4, 0), 24, 0.7);
				MagicWandItem.playSound(level, center, ModSounds.FROST_SHATTER, 1.0F, 1.0F);
				for (LivingEntity e : MagicWandItem.getLivingEntitiesAround(level, player, center, radius)) {
					e.hurtServer(level, source, cfg().frostShatterDamage * dmgScale);
					ElementalReactions.hit(level, player, e, SpellMode.BLUE);
				}
				return false;
			}
		});
		return true;
	}

	// ---------------------------------------------------------------- Life Bloom: bloom zone

	private static boolean bloom(ServerLevel level, Player player, InteractionHand hand, float charge, float stepped) {
		final float dmgScale = MagicWandItem.castScale();
		SpellTarget target = MagicWandItem.findTarget(level, player, SpellMode.GREEN.targetRange(charge));
		Vec3 center = target.ground();
		double radius = MagicWandItem.bloomRadius(charge);
		MagicWandItem.castLifeBloom(level, player, hand, charge, stepped, true);

		int duration = Math.round((cfg().bloomZoneSeconds + cfg().bloomChargedZoneSecondsBonus * charge) * TPS);
		SpellFxPayload.send(level, "bloom", center, center, radius, duration);
		impact(level, player, "ix_bloom", center, Math.min(3.5, radius * 0.8), 0, 0.3F);
		float heal = cfg().bloomHealPerSecond + cfg().bloomChargedHealPerSecondBonus * charge;
		boolean thornRune = WandRunes.casting(WandRunes.THORN);
		DamageSource source = MagicWandItem.createDamageSource(level, SpellMode.GREEN, player);
		SpellZones.add(new SpellZones.Zone() {
			int age;

			@Override
			public boolean tick() {
				age++;
				// flowers sprout as particles and glowing petals rise
				if (age % 3 == 0) {
					for (int i = 0; i < 5; i++) {
						double a = level.getRandom().nextDouble() * Math.PI * 2;
						double r = Math.sqrt(level.getRandom().nextDouble()) * radius;
						level.sendParticles(ParticleTypes.HAPPY_VILLAGER, center.x + Math.cos(a) * r, center.y + 0.2, center.z + Math.sin(a) * r, 1, 0.05, 0.3, 0.05, 0.01);
					}
				}
				if (age % 10 == 0) {
					MagicWandItem.spawnImpactRing(level, center, SpellMode.GREEN, radius, 40);
					MagicWandItem.spawnImpactRing(level, center, SpellMode.GREEN, radius * 0.5, 24);
				}
				if (age % TPS == 0) {
					for (LivingEntity e : MagicWandItem.getLifeBloomEntitiesAround(level, player, center, radius)) {
						if (e == player || e instanceof Player || MagicWandItem.isLifeBloomFriendly(player, e)) {
							e.heal(heal);
								if (thornRune) {
									WandRunes.thorn(level, e);
								}
							MagicWandItem.spawnLifeBloomTargetParticles(level, e, true, charge);
						} else {
							e.hurtServer(level, source, cfg().bloomHostileDamagePerSecond * dmgScale);
							ElementalReactions.hit(level, player, e, SpellMode.GREEN);
							SpellFxPayload.send(level, "vines", e.position(), e.position(), e.getBbHeight(), 16); // vines climb up the enemy
							MagicWandItem.spawnLifeBloomTargetParticles(level, e, false, charge);
						}
					}
					MagicWandItem.playSound(level, center, ModSounds.BLOOM_CHIME, 0.5F, 1.0F);
				}
				return age < duration;
			}
		});
		return true;
	}

	// ---------------------------------------------------------------- Storm (yellow): lightning in a circle, no fire, no blocks

	private static boolean storm(ServerLevel level, Player player, InteractionHand hand, float charge, float stepped) {
		SpellTarget target = MagicWandItem.findTarget(level, player, cfg().stormRange);
		Vec3 center = target.ground();
		Vec3 origin = MagicWandItem.getWandParticleOrigin(player, hand);
		double radius = cfg().stormBaseRadius + cfg().stormChargedRadiusBonus * charge;
		int strikes = cfg().stormBaseStrikes + Math.round(cfg().stormChargedStrikesBonus * charge);
		float damage = (cfg().stormStrikeDamage + cfg().stormChargedStrikeDamageBonus * stepped) * MagicWandItem.castScale();
		double hitRadius = cfg().stormHitRadius;
		DamageSource source = MagicWandItem.createDamageSource(level, SpellMode.YELLOW, player);

		MagicWandItem.playSound(level, origin, ModSounds.STORM_CAST, 0.8F, 1.0F);
		// the cloud grows for STORM_LEAD ticks, then bolts fall every 3 ticks, then the cloud stays 8 more ticks before it fades out
		SpellFxPayload.send(level, "storm_ring", center, center, radius, STORM_LEAD + strikes * 3 + 8);
		for (int i = 0; i < 0; i++) {
			double a = Math.PI * 2 * i / 40;
			level.sendParticles(SpellMode.YELLOW.dust(1.2F), center.x + Math.cos(a) * radius, center.y + 0.1, center.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
		}

		SpellZones.add(new SpellZones.Zone() {
			int age;
			int fired;
			final java.util.Map<Integer, Integer> bossHits = new java.util.HashMap<>();

			@Override
			public boolean tick() {
				age++;
				// one bolt every 3 ticks; most of them lock onto an enemy inside the circle so the storm actually hits
				if (age < STORM_LEAD || (age - STORM_LEAD) % 3 != 0 || fired >= strikes) {
					return fired < strikes;
				}
				fired++;
				// bolts are shared out evenly: strike number n goes to enemy n modulo the enemy count (1 enemy = every bolt)
				List<LivingEntity> inside = MagicWandItem.getLivingEntitiesAround(level, player, center, radius);
				Vec3 hit;
				if (!inside.isEmpty()) {
					inside.sort(java.util.Comparator.comparingInt(Entity::getId));
					hit = inside.get((fired - 1) % inside.size()).position();
				} else if (fired > 3) {
					return false; // nobody in the area: only a few bolts on the ground
				} else {
					double a = level.getRandom().nextDouble() * Math.PI * 2;
					double r = Math.sqrt(level.getRandom().nextDouble()) * radius;
					hit = new Vec3(center.x + Math.cos(a) * r, center.y, center.z + Math.sin(a) * r);
				}
				SpellFxPayload.send(level, "bolt", hit, hit, hitRadius, 10);
				impact(level, null, "ix_storm", hit, Math.max(1.0, hitRadius * 0.9), 0, 0);
				MagicWandItem.playSound(level, hit, ModSounds.STORM_STRIKE, 0.7F, 0.9F + level.getRandom().nextFloat() * 0.3F);
				for (LivingEntity e : MagicWandItem.getLivingEntitiesAround(level, player, hit.add(0, 1.0, 0), hitRadius + 0.5)) {
					if (e.getType().builtInRegistryHolder().is(BOSSES)) {
						if (bossHits.merge(e.getId(), 1, Integer::sum) <= 6) { // bosses take at most 6 bolts per cast and are not stunned
							e.hurtServer(level, source, damage);
						}
						continue;
					}
					e.hurtServer(level, source, damage);
					ElementalReactions.hit(level, player, e, SpellMode.YELLOW);
					e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, cfg().stormStunTicks, 6, false, true, true));
				}
				return true;
			}
		});
		return true;
	}

	// ---------------------------------------------------------------- Black Hole (purple): pulls in, then flings away

	private static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> BOSSES = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, net.minecraft.resources.Identifier.fromNamespaceAndPath("bully", "bosses"));

	private static boolean blackHole(ServerLevel level, Player player, InteractionHand hand, float charge, float stepped) {
		SpellTarget target = MagicWandItem.findTarget(level, player, cfg().holeRange);
		Vec3 center = target.location().add(0, 1.2, 0);
		Vec3 origin = MagicWandItem.getWandParticleOrigin(player, hand);
		double radius = cfg().holeBaseRadius + cfg().holeChargedRadiusBonus * charge;
		int duration = Math.round(cfg().holeSeconds * TPS);
		float damage = (cfg().holeBaseDamage + cfg().holeChargedDamageBonus * stepped) * MagicWandItem.castScale();
		DamageSource source = MagicWandItem.createDamageSource(level, SpellMode.PURPLE, player);
		boolean echoRune = WandRunes.casting(WandRunes.ECHO);
		float flingDamage = echoRune ? damage * WandRunes.ECHO_FLING_DAMAGE_MULTIPLIER : damage;

		MagicWandItem.spawnBeam(level, origin, center, SpellMode.PURPLE);
		SpellFxPayload.send(level, "hole", center, center, radius, duration);
		impact(level, player, "ix_hole", center, Math.min(4.0, radius * 0.9), duration, 0.6F);
		MagicWandItem.playSound(level, center, ModSounds.HOLE_OPEN, 0.9F, 1.0F);

		SpellZones.add(new SpellZones.Zone() {
			int age;

			@Override
			public boolean tick() {
				age++;
				List<LivingEntity> inside = MagicWandItem.getLivingEntitiesAround(level, player, center, radius);
				if (age < duration) {
					for (LivingEntity e : inside) {
						if (e.getType().builtInRegistryHolder().is(BOSSES)) {
							continue; // bosses are immune to the pull
						}
						Vec3 toCenter = center.subtract(e.position().add(0, e.getBbHeight() / 2, 0));
						double dist = Math.max(0.5, toCenter.length());
						e.setDeltaMovement(e.getDeltaMovement().scale(0.6).add(toCenter.normalize().scale(Math.min(cfg().holePullStrength * 1.5, cfg().holePullStrength * (1.0 + 2.0 / dist)))));
						e.fallDistance = 0;
						e.needsSync = true;
					}
					if (echoRune && age % 10 == 1) {
						for (LivingEntity e : inside) {
							e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, WandRunes.ECHO_DARKNESS_TICKS, 0, false, true, true));
						}
					}
					return true;
				}
				// collapse: fling everything away
				MagicWandItem.playSound(level, center, ModSounds.HOLE_COLLAPSE, 1.0F, 1.0F);
				for (LivingEntity e : inside) {
					Vec3 away = e.position().add(0, e.getBbHeight() / 2, 0).subtract(center);
					if (away.lengthSqr() < 0.01) {
						away = new Vec3(level.getRandom().nextDouble() - 0.5, 0.2, level.getRandom().nextDouble() - 0.5);
					}
					e.hurtServer(level, source, flingDamage);
					ElementalReactions.hit(level, player, e, SpellMode.PURPLE);
					if (e.getType().builtInRegistryHolder().is(BOSSES)) {
						continue; // ...and are not flung
					}
					e.setDeltaMovement(away.normalize().scale(cfg().holeFlingSpeed).add(0, 0.5, 0));
					e.needsSync = true;
				}
				return false;
			}
		});
		return true;
	}

	// ---------------------------------------------------------------- Shadow Step (black): short teleport, no damage

	private static boolean shadowStep(ServerLevel level, Player player, InteractionHand hand, float charge) {
		Vec3 start = player.position();
		Vec3 back = WandRunes.casting(WandRunes.RIFT) ? WandRunes.takeRiftReturn(level, player) : null;
		if (back != null) {
			SpellFxPayload.send(level, "shadow", start, back, 1.0, 24);
			MagicWandItem.playSound(level, start, ModSounds.SHADOW_OUT, 0.9F, 1.0F);
			teleport(level, player, back);
			MagicWandItem.playSound(level, back, ModSounds.SHADOW_IN, 0.9F, 1.0F);
			return true;
		}
		Vec3 best = shadowTarget(level, player, charge);
		if (best == null) {
			MagicWandItem.playFizzleSound(level, player);
			return false;
		}

		SpellFxPayload.send(level, "shadow", start, best, 1.0, 24);
		impact(level, player, "ix_shadow", best, 1.3, 0, 0.4F);
		MagicWandItem.playSound(level, start, ModSounds.SHADOW_OUT, 0.9F, 1.0F);

		teleport(level, player, best);
		if (WandRunes.casting(WandRunes.RIFT)) {
			WandRunes.openRiftReturn(level, player, start);
		}

		MagicWandItem.playSound(level, best, ModSounds.SHADOW_IN, 0.9F, 1.0F);
		return true;
		}

		private static void teleport(ServerLevel level, Player player, Vec3 to) {
		if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
			serverPlayer.teleportTo(level, to.x, to.y, to.z, java.util.Set.of(), serverPlayer.getYRot(), serverPlayer.getXRot(), true);
		} else {
			player.teleportTo(to.x, to.y, to.z);
		}
		player.fallDistance = 0;
		player.setDeltaMovement(Vec3.ZERO);
		}

	/** Where a release right now would land (also used by the client for the landing preview): view direction first, then the flat direction; null = the spell would fizzle. */
	static Vec3 shadowTarget(Level level, Player player, float charge) {
		double maxDistance = cfg().shadowMinDistance + (cfg().shadowMaxDistance - cfg().shadowMinDistance) * charge;
		Vec3 look = player.getLookAngle();
		Vec3 eye = player.getEyePosition();
		Vec3 start = player.position();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, player.getYRot()) : flat.normalize();
		for (Vec3 dir : new Vec3[] {look, flat}) {
			Vec3 spot = blinkSpot(level, player, eye, start, dir, maxDistance);
			if (spot != null) {
				return spot;
			}
		}
		return null;
	}

	/** Walks back from the full distance along dir until the whole body fits, a bit of headroom is allowed, and solid ground is within 3 blocks below. */
	private static Vec3 blinkSpot(Level level, Player player, Vec3 eye, Vec3 start, Vec3 dir, double maxDistance) {
		BlockHitResult wall = level.clip(new ClipContext(eye, eye.add(dir.scale(maxDistance)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		double reach = wall.getType() == HitResult.Type.MISS ? maxDistance : Math.max(0.0, eye.distanceTo(wall.getLocation()) - 0.6);
		for (double d = reach; d >= 1.0; d -= 0.5) {
			for (double lift : new double[] {0.0, 0.5, 1.0}) {
				Vec3 candidate = eye.add(dir.scale(d)).subtract(0, player.getEyeHeight() - lift, 0);
				if (candidate.y < level.getMinY() + 1) {
					continue;
				}
				AABB box = player.getBoundingBox().move(candidate.subtract(start));
				if (level.noCollision(player, box) && hasGroundBelow(level, player, box, 3.0)) {
					return candidate;
				}
			}
		}
		return null;
	}

	/** True when something solid (or the player already stands on it) lies within the given depth below the box. */
	private static boolean hasGroundBelow(Level level, Player player, AABB box, double depth) {
		return !level.noCollision(player, box.expandTowards(0, -depth, 0));
	}
}
