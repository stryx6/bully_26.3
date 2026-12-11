package net.kraftattacke.bully;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

public final class ModParticles {
	public static final SimpleParticleType BURNING_SHIELD = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "burning_shield"),
			FabricParticleTypes.simple()
	);

	/** Pixel-art spell sprite; sprite and motion are chosen client side by PixelFx. */
	public static final SimpleParticleType PIX = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "pix"),
			FabricParticleTypes.simple()
	);

	/** Animated pixel-art strip (assets/bully/particles/fire.json). */
	public static final SimpleParticleType FIRE = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "fire"),
			FabricParticleTypes.simple()
	);

	/** Animated pixel-art strip (assets/bully/particles/ember.json). */
	public static final SimpleParticleType EMBER = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "ember"),
			FabricParticleTypes.simple()
	);

	/** Animated pixel-art strip (assets/bully/particles/fiery_smoke.json). */
	public static final SimpleParticleType FIERY_SMOKE = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "fiery_smoke"),
			FabricParticleTypes.simple()
	);

	/** Animated pixel-art strip (assets/bully/particles/snowflake.json). */
	public static final SimpleParticleType SNOWFLAKE = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "snowflake"),
			FabricParticleTypes.simple()
	);

	/** Animated pixel-art strip (assets/bully/particles/electric_spark.json). */
	public static final SimpleParticleType ELECTRIC_SPARK = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "electric_spark"),
			FabricParticleTypes.simple()
	);

	/** Animated pixel-art strip (assets/bully/particles/leaf.json). */
	public static final SimpleParticleType LEAF = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "leaf"),
			FabricParticleTypes.simple()
	);

	/** Animated pixel-art strip (assets/bully/particles/swirl.json). */
	public static final SimpleParticleType SWIRL = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "swirl"),
			FabricParticleTypes.simple()
	);

	/** Pale white-gold flame of the gold torch (assets/bully/particles/gold_flame.json). */
	public static final SimpleParticleType GOLD_FLAME = Registry.register(
			BuiltInRegistries.PARTICLE_TYPE,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "gold_flame"),
			FabricParticleTypes.simple()
	);

	private ModParticles() {
	}

	public static void register() {
		Bully.LOGGER.info("Registering particles for {}", Bully.MOD_ID);
	}
}
