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
	/** Lightbeam Fan (B = 1..3): the same beam from a seal in front of the boss, fixed in place; it fires at BEAM_FROM like the halo laser and sweeps FAN_SWEEP degrees until FAN_END. */
	private static final int FAN_END = 66;
	private static final float FAN_SPACING = 40.0F, FAN_SWEEP = 24.0F, FAN_PITCH = 12.0F, FAN_DAMAGE = 14.0F;
	private float fanYaw;

	public SeraphLaserEntity(EntityType<? extends SeraphLaserEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss) {
		add(spawn(TYPE, boss, boss.position().add(0, 2.4, 0), BEAM_TO, (float) THICKNESS, (float) LENGTH_BLOCKS, 0, 0));
	}

	/** One of the three fan beams (i = 0..2) around the base yaw; its seal sits 2.5 blocks in front of the boss, 1.4 blocks apart. */
	public static void spawnFan(VaelithEntity boss, float yaw, int i) {
		double rad = Math.toRadians(yaw);
		Vec3 forward = new Vec3(-Math.sin(rad), 0, Math.cos(rad)), side = new Vec3(-forward.z, 0, forward.x);
		Vec3 at = boss.position().add(forward.scale(2.5)).add(side.scale((1 - i) * 1.4)).add(0, 1.8, 0);
		SeraphLaserEntity e = spawn(TYPE, boss, at, FAN_END, (float) THICKNESS, (float) LENGTH_BLOCKS, 0, i + 1);
		if (e != null) {
			e.fanYaw = yaw;
			e.aimFan();
		}
		add(e);
	}

	private void aimFan() {
		float sweep = Math.max(0.0F, Math.min(1.0F, (tickCount - BEAM_FROM) / (float) (FAN_END - BEAM_FROM)));
		setYRot(fanYaw + (b() - 2) * FAN_SPACING - FAN_SWEEP / 2 + FAN_SWEEP * sweep);
		setXRot(FAN_PITCH);
		yRotO = getYRot();
		xRotO = getXRot();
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
		boolean fan = b() > 0;
		Vec3 from = fan ? position() : boss.position().add(0, 2.4, 0);
		if (fan) {
			aimFan();
		} else {
			setPos(from);
			LivingEntity target = boss.getTarget();
			if (tickCount < LOCK_AT && target != null && target.isAlive()) {
				aim(target.position().add(0, 1.0, 0).subtract(from));
			}
		}
		boolean beam = tickCount >= BEAM_FROM && tickCount < (fan ? FAN_END : BEAM_TO);
		if (beam && a() == 0) {
			entityData.set(A, 1);
		}
		if (!beam || tickCount % (fan ? 4 : 3) != 0) {
			return;
		}
		Vec3 end = from.add(getLookAngle().scale(LENGTH_BLOCKS));
		if (fan) { // the beam stops on the ground, so it only reaches what it shines on
			end = level.clip(new net.minecraft.world.level.ClipContext(from, end, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, boss)).getLocation();
		}
		for (Player p : players(level, new net.minecraft.world.phys.AABB(from, end).inflate(THICKNESS + 1.0))) {
			Vec3 q = p.position().add(0, p.getBbHeight() / 2, 0);
			Vec3 seg = end.subtract(from);
			double u = Math.max(0.0, Math.min(1.0, q.subtract(from).dot(seg) / seg.lengthSqr()));
			if (q.distanceTo(from.add(seg.scale(u))) <= THICKNESS) {
				if (fan) {
					boss.attackHit(level, from, p, FAN_DAMAGE, boss.phase() >= 2 ? 100 : 0, 0);
				} else {
					boss.attackHit(level, p, 18.0F, 0, 0);
				}
			}
		}
	}
}
