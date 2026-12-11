package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Eight light blades orbit the boss for 60 ticks (orbit radius 4.5 growing to 8.5, angle = b * PI / 4 + age * 0.18), every 6 ticks each blade hurts players within 1.3 for 14. */
public class SeraphBladeCircleEntity extends SeraphAttackEntity {
	public static final EntityType<SeraphBladeCircleEntity> TYPE = register("seraph_blade_circle", SeraphBladeCircleEntity::new, 1.0F, 1.0F, 16);
	public static final int BLADES = 8;

	public SeraphBladeCircleEntity(EntityType<? extends SeraphBladeCircleEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss) {
		add(spawn(TYPE, boss, boss.position().add(0, 1.2, 0), 60, 4.5F, 2.4F, BLADES, 0));
	}

	@Override
	protected boolean cancellable() {
		return true;
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		Vec3 c = boss.position().add(0, 1.2, 0);
		setPos(c);
		double r = 4.5 + Math.min(4.0, tickCount * 0.08);
		setRadius((float) r);
		if (tickCount % 6 != 0) {
			return;
		}
		for (int b = 0; b < BLADES; b++) {
			double ang = b * Math.PI / 4 + tickCount * 0.18;
			Vec3 p = c.add(Math.cos(ang) * r, 0.3, Math.sin(ang) * r);
			for (Player pl : playersAround(level, p, 1.3)) {
				boss.attackHit(level, pl, 14.0F, 0, 0);
			}
		}
	}
}
