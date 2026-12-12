package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Straight flying boss projectile (halo, feather): moves its velocity every tick, hits the first player within 1.4 blocks, A = Grievous Wounds ticks. */
public abstract class SeraphProjectileEntity extends SeraphAttackEntity {
	private static final double HIT_RADIUS = 1.4;
	protected Vec3 vel = Vec3.ZERO;
	protected float damage;

	protected SeraphProjectileEntity(EntityType<?> type, Level level) {
		super(type, level);
	}

	protected static <T extends SeraphProjectileEntity> T launch(EntityType<T> type, VaelithEntity boss, Vec3 from, Vec3 vel, float damage, int wounds, int life, float radius, float length) {
		T e = spawn(type, boss, from, life, radius, length, wounds, 0);
		if (e == null) {
			return null;
		}
		e.vel = vel;
		e.damage = damage;
		e.setDeltaMovement(vel);
		e.aim(vel);
		return add(e);
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		Vec3 last = position(); // cover is checked from here: one step can jump over a thin wall
		setPos(position().add(vel));
		for (Player p : playersAround(level, position(), HIT_RADIUS)) {
			boss.attackHit(level, last, p, damage, a(), 0);
			sparks(level, position(), 4, 0.4);
			beginTail(expireTail()); // stays where it hit while it fades
			return;
		}
	}

	@Override
	protected int expireTail() {
		return 6;
	}
}
