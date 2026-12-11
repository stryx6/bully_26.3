package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Feather Reflection screen: a gold wall of feathers (RADIUS 3) in front of the boss for 40 ticks. The boss decides what it reflects; this entity only shows it and ends with it. */
public class SeraphFeatherShieldEntity extends SeraphAttackEntity {
	public static final EntityType<SeraphFeatherShieldEntity> TYPE = register("seraph_feather_shield", SeraphFeatherShieldEntity::new, 6.0F, 4.0F, 16);

	public SeraphFeatherShieldEntity(EntityType<? extends SeraphFeatherShieldEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss, int ticks) {
		add(spawn(TYPE, boss, boss.position().add(0, 1.2, 0), ticks + 8, 3.0F, 1.0F, 0, 0));
	}

	private int shatter;

	/** When the screen ends (time out or broken) A becomes 1 and it lives 4 more ticks so the client can play the shatter. */
	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		if (a() == 0 && !boss.isReflecting()) {
			entityData.set(A, 1);
		}
		if (a() == 1 && ++shatter > 4) {
			discard();
			return;
		}
		setPos(boss.position().add(0, 1.2, 0));
		setYRot(boss.getYRot());
	}
}
