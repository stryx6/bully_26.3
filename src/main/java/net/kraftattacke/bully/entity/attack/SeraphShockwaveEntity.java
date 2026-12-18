package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Instant zone at a hit frame: A = kind (0 wing sweep, 1 dive impact, 2 collapse blast). Damages and throws away every player inside on the first tick; the ring then expands for 10 ticks. */
public class SeraphShockwaveEntity extends SeraphAttackEntity {
	public static final EntityType<SeraphShockwaveEntity> TYPE = register("seraph_shockwave", SeraphShockwaveEntity::new, 1.0F, 1.0F, 16);
	public static final int SWEEP = 0, DIVE = 1, COLLAPSE = 2, RING = 3;
	/** Nimbus Shockring: the front travels 0.5 blocks a tick and is 1.7 blocks wide; a player whose feet are more than 0.55 above the ring is not hit. */
	private static final int RING_TICKS = 26;
	private static final double RING_BAND = 1.7, RING_JUMP = 0.55;
	private static final float RING_DAMAGE = 20.0F;
	private final java.util.Set<java.util.UUID> ringHit = new java.util.HashSet<>();
	/** radius, damage, melee wounds (phase 2+), knockback out, knockback up per kind. */
	private static final double[][] KIND = {{6.5, 22, 1, 1.2, 0.5}, {5.0, 22, 1, 1.2, 0.5}, {16.0, 45, 0, 1.8, 0.6}, {13.0, 0, 1, 0.5, 0.3}};

	public SeraphShockwaveEntity(EntityType<? extends SeraphShockwaveEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss, Vec3 center, int kind) {
		add(spawn(TYPE, boss, center, kind == RING ? RING_TICKS : 10, (float) KIND[kind][0], 0.5F, kind, 0));
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		if (a() == RING) {
			ringTick(level, boss);
			return;
		}
		if (tickCount != 1) {
			return;
		}
		double[] k = KIND[a()];
		for (Player p : playersAround(level, position(), k[0])) {
			boss.attackHit(level, position(), p, (float) k[1], k[2] > 0 && boss.phase() >= 2 ? 100 : 0, 0);
			Vec3 away = p.position().subtract(position()).multiply(1, 0, 1);
			away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
			p.setDeltaMovement(away.scale(k[3]).add(0, k[4], 0));
			p.needsSync = true;
		}
		sparks(level, position(), 6, 0.8);
	}

	private void ringTick(ServerLevel level, VaelithEntity boss) {
		double[] k = KIND[RING];
		double front = k[0] * tickCount / RING_TICKS;
		var dust = new net.minecraft.core.particles.DustParticleOptions(0xFFD23C, 1.2F);
		for (int i = 0; i < 24; i++) {
			double ang = (i + tickCount * 0.37) * Math.PI * 2 / 24;
			level.sendParticles(dust, getX() + Math.cos(ang) * front, getY() + 0.15, getZ() + Math.sin(ang) * front, 1, 0.1, 0.05, 0.1, 0.0);
		}
		for (Player p : playersAround(level, position(), front + RING_BAND)) {
			double dist = p.position().subtract(position()).multiply(1, 0, 1).length();
			if (dist < front - RING_BAND || dist > front + 0.5 || p.getY() - getY() > RING_JUMP || !ringHit.add(p.getUUID())) {
				continue;
			}
			boss.attackHit(level, position().add(0, 0.5, 0), p, RING_DAMAGE, boss.phase() >= 2 ? 100 : 0, 0);
			Vec3 away = p.position().subtract(position()).multiply(1, 0, 1);
			away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
			p.setDeltaMovement(away.scale(k[3]).add(0, k[4], 0));
			p.needsSync = true;
		}
	}
}
