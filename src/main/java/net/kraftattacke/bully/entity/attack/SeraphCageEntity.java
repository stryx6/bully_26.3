package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Wing Clip Cage: a ring of light blades (A slots, two adjacent slots from B are empty = the gap) around a fixed centre. Radius 11 for the first
 * 24 ticks (telegraph, harmless), then it contracts to 1 over 36 ticks. A blade touching a player (1.3) deals 12 once per cast.
 */
public class SeraphCageEntity extends SeraphAttackEntity {
	public static final EntityType<SeraphCageEntity> TYPE = register("seraph_cage", SeraphCageEntity::new, 1.0F, 1.0F, 16);
	private static final int TELEGRAPH = 24;
	private boolean hurt;

	public SeraphCageEntity(EntityType<? extends SeraphCageEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss, Vec3 center, int slots, int gapStart) {
		add(spawn(TYPE, boss, center, 60, 11.0F, 2.4F, slots, gapStart));
	}

	@Override
	protected boolean cancellable() {
		return true;
	}

	/** True if the slot belongs to the gap (two adjacent empty slots). */
	public static boolean isGap(int slot, int slots, int gapStart) {
		return (slot - gapStart + slots) % slots < 2;
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		double r = tickCount <= TELEGRAPH ? 11.0 : Math.max(1.0, 11.0 - (tickCount - TELEGRAPH) / 36.0 * 10.0);
		setRadius((float) r);
		if (tickCount <= TELEGRAPH || hurt || tickCount % 2 != 0) {
			return;
		}
		int slots = a();
		for (int s = 0; s < slots && !hurt; s++) {
			if (isGap(s, slots, b())) {
				continue;
			}
			double ang = s * 2 * Math.PI / slots;
			Vec3 p = position().add(Math.cos(ang) * r, 0, Math.sin(ang) * r);
			for (Player pl : players(level, new net.minecraft.world.phys.AABB(p.x - 1.3, p.y - 1.0, p.z - 1.3, p.x + 1.3, p.y + 2.5, p.z + 1.3))) {
				boss.attackHit(level, p.add(0, 1.0, 0), pl, 12.0F, 0, 0);
				hurt = true;
			}
		}
	}
}
