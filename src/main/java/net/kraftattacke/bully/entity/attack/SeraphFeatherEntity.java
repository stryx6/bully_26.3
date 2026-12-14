package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Boss arrow / wing feather (arrow, volley, fan, feather wave, charged arrow): length 1.6 (charged 3.2), A = Grievous Wounds ticks. */
public class SeraphFeatherEntity extends SeraphProjectileEntity {
	public static final EntityType<SeraphFeatherEntity> TYPE = register("seraph_feather", SeraphFeatherEntity::new, 0.5F, 0.5F, 16);

	public SeraphFeatherEntity(EntityType<? extends SeraphFeatherEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss, Vec3 from, Vec3 vel, float damage, int wounds, int life) {
		spawn(boss, from, vel, damage, wounds, life, 0);
	}

	/** kind 1 = a feather of the feather wave (B on the client picks its look). */
	public static void spawn(VaelithEntity boss, Vec3 from, Vec3 vel, float damage, int wounds, int life, int kind) {
		SeraphFeatherEntity e = launch(TYPE, boss, from, vel, damage, wounds, life, 0.5F, damage >= 40.0F ? 3.2F : 1.6F);
		if (e != null && kind != 0) {
			e.entityData.set(B, kind);
		}
	}
}
