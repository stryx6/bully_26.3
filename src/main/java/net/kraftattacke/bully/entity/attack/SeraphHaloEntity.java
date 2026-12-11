package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Phase 1 halo throw: a gold ring flying 1.3 blocks per tick for 45 ticks, 28 damage on the first player it touches. */
public class SeraphHaloEntity extends SeraphProjectileEntity {
	public static final EntityType<SeraphHaloEntity> TYPE = register("seraph_halo", SeraphHaloEntity::new, 1.0F, 0.3F, 16);

	public SeraphHaloEntity(EntityType<? extends SeraphHaloEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss, Vec3 from, Vec3 vel) {
		launch(TYPE, boss, from, vel, 28.0F, 0, 45, 1.0F, 1.0F);
	}
}
