package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Celestial Judgment: light pillar and ground ring (radius 11) until age 35, a 16 block sword falls from 30 above until age 45 and strikes
 * (45 damage + Grievous Wounds + knockback inside the ring), stays stuck in the ground until 105 while ground cracks spread (A = crack seed,
 * the client builds the same pattern from it), then dissolves. The centre follows the boss's judgment mark (it tracks the target for 15 ticks, then locks).
 */
public class SeraphJudgmentEntity extends SeraphAttackEntity {
	public static final EntityType<SeraphJudgmentEntity> TYPE = register("seraph_judgment", SeraphJudgmentEntity::new, 1.0F, 1.0F, 32);
	public static final int WARN = 35, FALL = 45, FADE = 105;
	public static final double RADIUS_BLOCKS = 11.0;

	public SeraphJudgmentEntity(EntityType<? extends SeraphJudgmentEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss, Vec3 mark) {
		add(spawn(TYPE, boss, mark, FADE + 20, (float) RADIUS_BLOCKS, 16.0F, boss.getRandom().nextInt(), 0));
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		Vec3 c = boss.judgmentCenter();
		setPos(c);
		if (tickCount != FALL) {
			return;
		}
		for (Player p : playersAround(level, c, RADIUS_BLOCKS + 1)) {
			Vec3 flat = p.position().subtract(c).multiply(1, 0, 1);
			if (flat.length() <= RADIUS_BLOCKS && Math.abs(p.getY() - c.y) < 6) {
				boss.attackHit(level, c.add(0, 1.0, 0), p, 45.0F * boss.scaleDamageFactor(), 160, 1);
				Vec3 away = flat.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : flat.normalize();
				p.setDeltaMovement(away.scale(1.2).add(0, 0.7, 0));
				p.needsSync = true;
			}
		}
		sparks(level, c.add(0, 0.2, 0), 6, 0.6);
	}
}
