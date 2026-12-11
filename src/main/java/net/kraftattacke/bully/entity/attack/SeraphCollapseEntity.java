package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Collapse: a black hole at the boss (y +1.5) that pulls every player within 16 blocks towards it for 120 ticks (up to 0.5 per tick). The blast at the end is a SeraphShockwaveEntity. */
public class SeraphCollapseEntity extends SeraphAttackEntity {
	public static final EntityType<SeraphCollapseEntity> TYPE = register("seraph_collapse", SeraphCollapseEntity::new, 1.0F, 1.0F, 16);
	public static final double RANGE = 16.0;

	public SeraphCollapseEntity(EntityType<? extends SeraphCollapseEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss) {
		add(spawn(TYPE, boss, boss.position().add(0, 1.5, 0), 120, (float) RANGE, 3.0F, 0, 0));
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		Vec3 center = boss.position().add(0, 1.5, 0);
		setPos(center);
		for (Player p : playersAround(level, center, RANGE)) {
			Vec3 toCenter = center.subtract(p.position().add(0, p.getBbHeight() / 2, 0));
			double dist = Math.max(0.5, toCenter.length());
			p.setDeltaMovement(p.getDeltaMovement().scale(0.7).add(toCenter.normalize().scale(Math.min(0.5, 0.15 * (1.0 + 2.0 / dist)))));
			p.fallDistance = 0;
			p.needsSync = true;
		}
	}
}
