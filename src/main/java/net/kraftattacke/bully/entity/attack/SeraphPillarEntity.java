package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Holy Pillar: a gold seal on the ground that stays where it appeared (B = order, later ones erupt 3 ticks after the one before).
 * At age 24 + 3 * B a pillar of light erupts and hurts every player standing inside the seal (radius 2, 20 damage), then the ground glows for a while.
 */
public class SeraphPillarEntity extends SeraphAttackEntity {
	public static final EntityType<SeraphPillarEntity> TYPE = register("seraph_pillar", SeraphPillarEntity::new, 1.0F, 1.0F, 16);
	public static final int DELAY = 24, STAGGER = 3, GLOW = 24;
	private static final double RADIUS = 2.0, HEIGHT = 7.0;
	private static final float DAMAGE = 20.0F;

	public SeraphPillarEntity(EntityType<? extends SeraphPillarEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss, Vec3 spot, int order) {
		add(spawn(TYPE, boss, spot, DELAY + STAGGER * order + GLOW, (float) RADIUS, (float) HEIGHT, 0, order));
	}

	@Override
	protected boolean cancellable() {
		return true;
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		if (tickCount != DELAY + STAGGER * b()) {
			return;
		}
		for (Player p : players(level, new AABB(getX() - RADIUS, getY() - 1.0, getZ() - RADIUS, getX() + RADIUS, getY() + HEIGHT, getZ() + RADIUS))) {
			if (p.position().subtract(position()).multiply(1, 0, 1).length() <= RADIUS) {
				boss.attackHit(level, position().add(0, 1.0, 0), p, DAMAGE, boss.phase() >= 2 ? 100 : 0, 0);
			}
		}
		sparks(level, position().add(0, 0.3, 0), 4, 0.8);
	}
}
