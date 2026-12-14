package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Chain of light from the boss to its target (A = target entity id, B = 1 for the Judgement Chain). It pulls the target in for 24 ticks.
 * Normal chain: bites for 12 at age 25. Judgement Chain (B = 1): a shield raised during the pull breaks the chain (boss recoils 20 ticks),
 * otherwise a scythe slash of 14 lands 10 ticks after the pull ends if the target is within 5.5 blocks.
 */
public class SeraphChainEntity extends SeraphAttackEntity {
	public static final EntityType<SeraphChainEntity> TYPE = register("seraph_chain", SeraphChainEntity::new, 1.0F, 1.0F, 16);
	private static final int PULL_TICKS = 24, SLASH_DELAY = 10;

	public SeraphChainEntity(EntityType<? extends SeraphChainEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss, LivingEntity target) {
		spawn(boss, target, false);
	}

	public static void spawn(VaelithEntity boss, LivingEntity target, boolean judgement) {
		add(spawn(TYPE, boss, boss.position().add(0, 2.0, 0), PULL_TICKS + 2 + (judgement ? SLASH_DELAY : 0), 0.3F, (float) boss.distanceTo(target), target.getId(), judgement ? 1 : 0));
	}

	@Override
	protected boolean cancellable() {
		return true;
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		Entity e = level.getEntity(a());
		if (!(e instanceof LivingEntity target) || !target.isAlive()) {
			discard();
			return;
		}
		boolean judgement = b() == 1;
		Vec3 from = boss.position().add(0, 2.0, 0), to = target.position().add(0, 1.0, 0);
		setPos(from);
		aim(to.subtract(from));
		entityData.set(LENGTH, (float) from.distanceTo(to));
		if (judgement && tickCount <= PULL_TICKS && target instanceof Player p && p.isBlocking()) {
			sparks(level, to, 6, 0.4);
			boss.chainBroken(); // beginStun cancels this chain too
			discard();
			return;
		}
		if (tickCount > PULL_TICKS) {
			if (!judgement) {
				boss.attackHit(level, from, target, 12.0F, 0, 0);
				sparks(level, to, 4, 0.4);
				discard();
			} else if (tickCount == PULL_TICKS + SLASH_DELAY + 1) {
				if (from.distanceTo(to) <= 5.5) {
					boss.attackHit(level, from, target, 14.0F, 0, 0);
					sparks(level, to, 6, 0.5);
				}
				discard();
			}
			return;
		}
		Vec3 pull = from.subtract(to);
		if (pull.length() > 3.0) {
			target.setDeltaMovement(target.getDeltaMovement().scale(0.6).add(pull.normalize().scale(judgement ? 0.6 : 0.45)));
			target.needsSync = true;
		}
	}
}
