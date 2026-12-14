package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Feather rain: a feather falls onto a marked spot and strikes at age 16 (radius 2, 18 damage), then splashes for 10 ticks. */
public class SeraphRainFeatherEntity extends SeraphAttackEntity {
	public static final EntityType<SeraphRainFeatherEntity> TYPE = register("seraph_rain_feather", SeraphRainFeatherEntity::new, 1.0F, 1.0F, 16);
	private static final int STRIKE_AT = 16;

	public SeraphRainFeatherEntity(EntityType<? extends SeraphRainFeatherEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss, Vec3 spot) {
		add(spawn(TYPE, boss, spot, 26, 2.0F, 11.0F, STRIKE_AT, 0));
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		if (tickCount == STRIKE_AT) {
			for (Player p : playersAround(level, position().add(0, 0.5, 0), 2.0)) {
				boss.attackHit(level, position().add(0, 1.5, 0), p, 18.0F, 0, 0);
			}
			sparks(level, position().add(0, 0.3, 0), 3, 0.4);
		}
	}
}
