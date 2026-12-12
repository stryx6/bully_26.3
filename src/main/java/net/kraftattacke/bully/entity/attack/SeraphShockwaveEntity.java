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
	public static final int SWEEP = 0, DIVE = 1, COLLAPSE = 2;
	/** radius, damage, melee wounds (phase 2+), knockback out, knockback up per kind. */
	private static final double[][] KIND = {{6.5, 22, 1, 1.2, 0.5}, {5.0, 40, 1, 1.0, 0.6}, {16.0, 45, 0, 1.8, 0.6}};

	public SeraphShockwaveEntity(EntityType<? extends SeraphShockwaveEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss, Vec3 center, int kind) {
		add(spawn(TYPE, boss, center, 10, (float) KIND[kind][0], 0.5F, kind, 0));
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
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
}
