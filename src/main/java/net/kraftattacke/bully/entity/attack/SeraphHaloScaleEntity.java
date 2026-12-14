package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Halo Scale (phase 3, Celestial Judgment): a gold orb left and right of the judgment mark. Players break it with 20 damage; it lives LIFETIME (160) ticks,
 * also after the sword fell. A = side (0 left, 1 right), B = remaining HP (synced, for crack stages), LENGTH = max HP.
 * Breaking both cancels the judgment and stuns the boss, breaking one halves the sword damage (see VaelithEntity.scaleBroken).
 */
public class SeraphHaloScaleEntity extends SeraphAttackEntity {
	public static final EntityType<SeraphHaloScaleEntity> TYPE = register("seraph_halo_scale", SeraphHaloScaleEntity::new, 1.4F, 1.4F, 32);
	public static final int HP = 20;
	public static final int LIFETIME = 160; // outlives the sword (falls at SeraphJudgmentEntity.FALL); breaking one afterwards changes nothing

	public SeraphHaloScaleEntity(EntityType<? extends SeraphHaloScaleEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static void spawn(VaelithEntity boss, Vec3 center, int side) {
		Vec3 pos = center.add(side == 0 ? -7.0 : 7.0, 2.5, 0);
		SeraphHaloScaleEntity e = spawn(TYPE, boss, pos, LIFETIME, 1.2F, HP, side, HP);
		add(e);
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		if (dying > 0 && --dying == 0) {
			discard(); // otherwise it stays where it spawned until the sword falls (lifetime)
		}
	}

	private int dying;

	@Override
	public boolean isPickable() {
		return dying == 0;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (isRemoved() || dying > 0 || !(source.getEntity() instanceof net.minecraft.world.entity.player.Player)) {
			return false;
		}
		int hp = b() - Math.max(1, Math.round(amount));
		entityData.set(B, Math.max(hp, 0));
		VaelithEntity boss = owner(level);
		if (hp <= 0) {
			if (boss != null) {
				boss.scaleBroken(level);
			}
			dying = 5; // B = 0 for 5 ticks (hitbox off) so the client can play the shatter
		}
		return true;
	}
}
