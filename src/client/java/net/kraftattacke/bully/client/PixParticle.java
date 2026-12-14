package net.kraftattacke.bully.client;

import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.kraftattacke.bully.ModParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** Chunky 16 px pixel-art sprite: fixed size, no alpha fade, shrinks away at the end. Parameters come from PixelFx. */
public class PixParticle extends SingleQuadParticle {
	private final float startSize;

	private PixParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
		super(level, x, y, z, 0, 0, 0, sprites.get(PixelFx.spriteIndex, PixelFx.SPRITE_COUNT - 1));
		this.xd = PixelFx.vx;
		this.yd = PixelFx.vy;
		this.zd = PixelFx.vz;
		this.quadSize = PixelFx.size * 0.5F;
		this.startSize = this.quadSize;
		this.lifetime = PixelFx.life;
		this.gravity = PixelFx.gravity;
		this.friction = PixelFx.friction;
		this.hasPhysics = false;
	}

	public static void registerFactory() {
		ParticleProviderRegistry.getInstance().register(ModParticles.PIX, Provider::new);
	}

	@Override
	public float getQuadSize(float tickProgress) {
		float t = Mth.clamp((age + tickProgress) / (float) lifetime, 0.0F, 1.0F);
		if (lifetime <= 4) {
			// impact flash: bursts open fast and fades out
			return startSize * (0.5F + 1.0F * (1.0F - (1.0F - t) * (1.0F - t))) * (1.0F - t * t);
		}
		return startSize * (t < 0.6F ? 1.0F : Math.max(0.0F, 1.0F - (t - 0.6F) / 0.4F));
	}

	@Override
	protected int getLightCoords(float tickProgress) {
		return 0xF000F0;
	}

	@Override
	protected Layer getLayer() {
		return Layer.TRANSLUCENT;
	}

	private record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, RandomSource random) {
			return new PixParticle(level, x, y, z, sprites);
		}
	}
}
