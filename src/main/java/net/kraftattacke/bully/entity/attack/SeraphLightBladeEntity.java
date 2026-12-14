package net.kraftattacke.bully.entity.attack;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Giant blade of light that sweeps across the arena (blade_storm launches four per cast). A = warn ticks (20, only the lane shows), B = fly ticks (12),
 * LENGTH = travel (64), RADIUS = half width (2). The flight direction is the entity's yaw. Players within 2 of the swept path (height -2..+4.5) take 30 + wounds, once per blade.
 */
public class SeraphLightBladeEntity extends SeraphAttackEntity {
	public static final EntityType<SeraphLightBladeEntity> TYPE = register("seraph_light_blade", SeraphLightBladeEntity::new, 4.0F, 3.0F, 16);
	public static final int WARN = 20, FLY = 12;
	public static final double TRAVEL = 64.0, HALF_WIDTH = 2.0;
	private final Set<UUID> hit = new HashSet<>();
	private Vec3 start;

	public SeraphLightBladeEntity(EntityType<? extends SeraphLightBladeEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss, Vec3 from, Vec3 dir) {
		SeraphLightBladeEntity e = spawn(TYPE, boss, from, WARN + FLY + 1, (float) HALF_WIDTH, (float) TRAVEL, WARN, FLY);
		if (e != null) {
			e.aim(dir);
			add(e);
		}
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
		if (start == null) {
			start = position();
		}
		int k = tickCount - WARN;
		if (k <= 0 || k > FLY) {
			return;
		}
		Vec3 dir = getLookAngle();
		Vec3 prev = start.add(dir.scale(TRAVEL * (k - 1) / FLY)), cur = start.add(dir.scale(TRAVEL * k / FLY));
		setPos(cur);
		Vec3 seg = cur.subtract(prev);
		for (Player p : players(level, new net.minecraft.world.phys.AABB(prev, cur).inflate(HALF_WIDTH + 1.0, 6.0, HALF_WIDTH + 1.0))) {
			double dy = p.getY() - start.y;
			if (hit.contains(p.getUUID()) || dy < -2.0 || dy > 4.5) {
				continue;
			}
			Vec3 rel = new Vec3(p.getX() - prev.x, 0, p.getZ() - prev.z);
			double u = Math.max(0.0, Math.min(1.0, rel.dot(seg) / seg.lengthSqr()));
			if (rel.subtract(seg.scale(u)).length() <= HALF_WIDTH) {
				hit.add(p.getUUID());
				boss.attackHit(level, p, 30.0F, 60, 0);
			}
		}
	}
}
