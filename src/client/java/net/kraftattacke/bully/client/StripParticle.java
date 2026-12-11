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

/**
 * Element particle with an animated 16 px pixel-art strip (one frame per slice of its lifetime), full-bright.
 * Each element has its own particle type (fire, ember, fiery smoke, snowflake, electric spark, leaf, swirl);
 * the type decides the look, the caller only gives velocity and, through {@link #next}, an optional size/life/tint.
 */
public class StripParticle extends SingleQuadParticle {
	/** One-shot overrides set by PixelFx right before addParticle; server-sent particles use the type defaults. */
	static boolean useNext;
	static float nextSize, nextGravity, nextTint = 1.0F, nextFriction;
	static int nextLife;

	private final SpriteSet sprites;
	private final float startSize;

	private StripParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, Def def) {
		super(level, x, y, z, 0, 0, 0, sprites.first());
		this.sprites = sprites;
		this.xd = xd;
		this.yd = yd;
		this.zd = zd;
		float size = def.size;
		float tint = 1.0F;
		boolean custom = useNext;
		this.gravity = def.gravity;
		this.lifetime = def.life + random.nextInt(4);
		if (useNext) {
			size = nextSize * def.scale;
			this.gravity = nextGravity;
			this.lifetime = nextLife;
			tint = nextTint;
			useNext = false;
		}
		this.quadSize = size * 0.5F;
		this.startSize = this.quadSize;
		this.alpha = 0.0F;
		this.friction = custom ? nextFriction : 0.88F;
		this.hasPhysics = false;
		setColor(tint, tint, tint);
		setSpriteFromAge(sprites);
	}

	@Override
	public void tick() {
		super.tick();
		setSpriteFromAge(sprites);
		float t = (float) age / lifetime;
		this.alpha = Math.min(1.0F, (age + 1) / 2.0F) * (t < 0.65F ? 1.0F : Math.max(0.0F, 1.0F - (t - 0.65F) / 0.35F));
	}

	@Override
	public float getQuadSize(float tickProgress) {
		float t = Mth.clamp((age + tickProgress) / (float) lifetime, 0.0F, 1.0F);
		float grow = Math.min(1.0F, t / 0.12F), in = 1.0F - (1.0F - grow) * (1.0F - grow);
		float out = t < 0.6F ? 1.0F : 1.0F - (t - 0.6F) / 0.4F;
		return startSize * (0.25F + 0.75F * in) * out * out * (3.0F - 2.0F * out);
	}

	@Override
	protected int getLightCoords(float tickProgress) {
		return 0xF000F0;
	}

	@Override
	protected Layer getLayer() {
		return Layer.TRANSLUCENT;
	}

	/** scale shrinks the sizes PixelFx asks for (made for the old big sprites) down to vanilla-particle size. */
	private record Def(float size, int life, float gravity, float scale) {
	}

	private record Provider(SpriteSet sprites, Def def) implements ParticleProvider<SimpleParticleType> {
		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, RandomSource random) {
			return new StripParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, sprites, def);
		}
	}

	public static void register() {
		ParticleProviderRegistry r = ParticleProviderRegistry.getInstance();
		r.register(ModParticles.FIRE, s -> new Provider(s, new Def(0.32F, 14, -0.002F, 0.45F)));
		r.register(ModParticles.EMBER, s -> new Provider(s, new Def(0.12F, 16, 0.02F, 0.5F)));
		r.register(ModParticles.FIERY_SMOKE, s -> new Provider(s, new Def(0.4F, 20, -0.006F, 0.5F)));
		r.register(ModParticles.SNOWFLAKE, s -> new Provider(s, new Def(0.2F, 24, 0.008F, 0.4F)));
		r.register(ModParticles.ELECTRIC_SPARK, s -> new Provider(s, new Def(0.3F, 8, 0.0F, 0.5F)));
		r.register(ModParticles.LEAF, s -> new Provider(s, new Def(0.2F, 28, 0.012F, 0.4F)));
		r.register(ModParticles.SWIRL, s -> new Provider(s, new Def(0.25F, 14, 0.0F, 0.5F)));
	}
}
