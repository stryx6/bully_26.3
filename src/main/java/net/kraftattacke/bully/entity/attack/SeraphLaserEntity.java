package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Halo laser: sits at the boss halo, aims at the target until age 25, shows a thin warning line until age 30, then fires the full beam
 * (A = 1) until age 38. The beam hurts players within 1.3 blocks of its 28 block line every 3 ticks (18 damage).
 */
public class SeraphLaserEntity extends SeraphAttackEntity {
	public static final EntityType<SeraphLaserEntity> TYPE = register("seraph_laser", SeraphLaserEntity::new, 1.0F, 1.0F, 16);
	private static final int LOCK_AT = 25, BEAM_FROM = 30, BEAM_TO = 38;
	private static final double LENGTH_BLOCKS = 28.0, THICKNESS = 1.3;

	public SeraphLaserEntity(EntityType<? extends SeraphLaserEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss) {
		add(spawn(TYPE, boss, boss.position().add(0, 2.4, 0), BEAM_TO, (float) THICKNESS, (float) LENGTH_BLOCKS, 0, 0));
	}

	@Override
	protected int expireTail() {
		return 8;
	}

	@Override
	protected boolean cancellable() {
		return true;
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		Vec3 from = boss.position().add(0, 2.4, 0);
		setPos(from);
		LivingEntity target = boss.getTarget();
		if (tickCount < LOCK_AT && target != null && target.isAlive()) {
			aim(target.position().add(0, 1.0, 0).subtract(from));
		}
		boolean beam = tickCount >= BEAM_FROM && tickCount < BEAM_TO;
		if (beam && a() == 0) {
			entityData.set(A, 1);
		}
		if (!beam || tickCount % 3 != 0) {
			return;
		}
		Vec3 end = from.add(getLookAngle().scale(LENGTH_BLOCKS));
		for (Player p : players(level, new net.minecraft.world.phys.AABB(from, end).inflate(THICKNESS + 1.0))) {
			Vec3 q = p.position().add(0, p.getBbHeight() / 2, 0);
			Vec3 seg = end.subtract(from);
			double u = Math.max(0.0, Math.min(1.0, q.subtract(from).dot(seg) / seg.lengthSqr()));
			if (q.distanceTo(from.add(seg.scale(u))) <= THICKNESS) {
				boss.attackHit(level, p, 18.0F, 0, 0);
			}
		}
	}
}
