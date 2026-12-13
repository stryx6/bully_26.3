package net.kraftattacke.bully.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.SpellFxEntity;
import net.kraftattacke.bully.network.SpellFxPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Spell effects: every spell is a GeckoLib model (SpellFxEntity); this class spawns them from the server payload and draws the Shadow Step charge look. */
public final class SpellFx {
	private static final int FULL_BRIGHT = 0xF000F0;
	private static final Vec3 UP = new Vec3(0, 1, 0);
	/** Color multiplier read when a quad or ribbon is submitted (set with colored()). */
	private static int tint = 0xFFFFFF;
	/** Client-only effect entities have no server id; ids this high never collide with real entities. */
	private static int nextFxId = 0x40000000;
	/** Storm bolt shapes; one is picked at random per strike. */
	private static final String[] BOLTS = {"bolt2", "bolt3", "bolt4", "bolt5"};

	private SpellFx() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(SpellFxPayload.TYPE, (payload, context) -> {
			spawnModel(payload);
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(SpellFx::renderShockwaves);
	}

	private record Shock(Vec3 pos, float radius, int rgb, double startNanos, int ticks) {
	}

	private static final java.util.ArrayList<Shock> SHOCKS = new java.util.ArrayList<>();

	/** A thin expanding shock ring. */
	public static void ring(Vec3 pos, float radius, int rgb, int ticks) {
		SHOCKS.add(new Shock(pos, radius, rgb, PixelFx.now(), ticks));
		if (SHOCKS.size() > 24) {
			SHOCKS.removeFirst();
		}
	}

	private static void addShockwave(Minecraft client, SpellFxPayload p) {
		SHOCKS.add(new Shock(p.pos(), p.radius(), (int) p.x2(), PixelFx.now(), Math.max(4, p.duration())));
		if (SHOCKS.size() > 24) {
			SHOCKS.removeFirst();
		}
		// a few dust puffs flung outwards along the ring, sparse
		int n = p.radius() > 2.5F ? 14 : 5;
		double speed = p.radius() / Math.max(4, p.duration()) * 0.45;
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			client.level.addParticle(net.minecraft.core.particles.ParticleTypes.CLOUD, p.x(), p.y() + 0.1, p.z(), Math.cos(a) * speed, 0.02, Math.sin(a) * speed);
		}
	}

	private static void renderShockwaves(LevelRenderContext context) {
		if (SHOCKS.isEmpty()) {
			return;
		}
		Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
		double now = PixelFx.now();
		SHOCKS.removeIf(s -> (now - s.startNanos()) > s.ticks());
		for (Shock s : SHOCKS) {
			double t = (now - s.startNanos()) / s.ticks();
			// main ring + a slower, fainter inner echo
			colored(s.rgb(), () -> {
				flat(context, tex("ringthin"), s.pos().add(0, 0.06, 0), s.radius() * ease(t), 0.0, (int) (255 * Math.pow(1.0 - t, 1.5)), cam);
			});
		}
	}

	/** Every spell effect is a GeckoLib model on a short-lived client entity. */
	private static void spawnModel(SpellFxPayload payload) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			return;
		}
		if (payload.kind().equals("ix_ember")) {
			// Ember Lance impact is drawn by the effect layer from the beam payload
			return;
		}
		if (payload.kind().equals("frost")) {
			// Frost Burst's field is drawn by the effect layer; the payload only carries its radius and length
			net.kraftattacke.bully.client.vfx.FrostBurst.field(payload.pos(), payload.radius(), payload.duration());
			return;
		}
		// the Storm cloud and its bolts are drawn by the effect layer
		if (net.kraftattacke.bully.client.vfx.StormSpell.handle(payload.kind(), payload.pos(), payload.radius(), payload.duration())) {
			return;
		}
		if (payload.kind().equals("ix_shadow")) {
			// Shadow Step is drawn by the effect layer from the "shadow" payload
			return;
		}
		if (payload.kind().equals("shadow")) {
			net.kraftattacke.bully.client.vfx.ShadowStep.cast(payload.pos(), payload.pos2());
			return;
		}
		if (payload.kind().equals("hole")) {
			// the hole is drawn by the effect layer, for exactly as long as the server pulls
			net.kraftattacke.bully.client.vfx.BlackHole.open(payload.pos(), payload.radius(), payload.duration());
			return;
		}
		if (payload.kind().equals("ix_hole")) {
			return;
		}
		if (net.kraftattacke.bully.client.vfx.LifeBloom.handle(payload.kind(), payload.pos(), payload.pos2(), payload.radius(), payload.duration())) {
			return;
		}
		if (PixelFx.handle(payload.kind(), payload.pos(), payload.pos2(), payload.radius(), payload.duration())) {
			return;
		}
		int ticks = Math.max(1, payload.duration());
		switch (payload.kind()) {
			case "ember" -> {
				SpellFxEntity spear = addModel(client, "ember_spear", payload.pos(), 1.0F, 10);
				spear.flyTo = payload.pos2();
				spear.aimAt(payload.pos2());
				addModel(client, "ember", payload.pos2(), payload.radius(), 24);
			}
			case "shockwave" -> addShockwave(client, payload);
			case "lightring" -> ring(payload.pos(), payload.radius(), (int) payload.x2(), Math.max(4, payload.duration()));
			case "kick" -> SeraphCinematicsClient.kick(payload.radius());
			case "frost" -> addModel(client, "frost", payload.pos(), payload.radius(), ticks + 12);
			case "bloom" -> addModel(client, "bloom", payload.pos(), payload.radius(), ticks + 12);
			case "hole" -> addModel(client, "hole", payload.pos(), payload.radius(), ticks + 18);
			case "storm_ring" -> addModel(client, "storm_ring", payload.pos(), payload.radius(), ticks + 14);
			case "bolt" -> addModel(client, BOLTS[(int) (Math.random() * BOLTS.length)], payload.pos(), payload.radius(), 20);
			case "vines" -> addModel(client, "vines", payload.pos(), payload.radius(), ticks + 10);
			case "shadow" -> {
				addModel(client, "shadow_start", payload.pos(), 1.0F, 22);
				addModel(client, "shadow_end", payload.pos2(), 1.0F, 28);
			}
			default -> {
			}
		}
	}

	private static SpellFxEntity addModel(Minecraft client, String kind, Vec3 pos, float radius, int life) {
		SpellFxEntity fx = new SpellFxEntity(SpellFxEntity.TYPE, client.level);
		fx.kind = kind;
		fx.radius = radius;
		fx.life = life;
		fx.setPos(pos.x, pos.y, pos.z);
		fx.yawDeg = kind.startsWith("bolt") ?(float) (Math.random() * 360.0) : 0.0F;
		fx.setId(nextFxId++);
		client.level.addEntity(fx);
		return fx;
	}

	static Identifier tex(String name) {
		return Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/effect/fx_" + name + ".png");
	}


	/** Shadow Step gathers darkness: a shadow pool grows under the caster and smoke tendrils curl up around the body. */
	public static void charging(LevelRenderContext context, String mode, Vec3 feet, float charge, boolean full, Vec3 cam) {
		if (!mode.equals("black")) {
			return;
		}
		double t = PixelFx.now() / 50_000_000.0;
		double c = charge;
		int a = (int) (90 + 150 * c);
		flat(context, tex("pool"), feet.add(0, 0.04, 0), (0.5 + 1.7 * c), t * 0.7, a, cam);
		flat(context, tex("pool"), feet.add(0, 0.05, 0), (0.35 + 1.1 * c), -t * 1.3, (int) (a * 0.8), cam);
	}

	/** Landing-point preview for Shadow Step: a dark circle on the floor where a release right now would land. */
	public static void preview(LevelRenderContext context, Vec3 floor, Vec3 cam) {
		double t = PixelFx.now() / 50_000_000.0;
		flat(context, tex("pool"), floor.add(0, 0.05, 0), 0.9, t * 0.8, 235, cam);
		colored(0x7A3FC0, () -> flat(context, tex("shockwave"), floor.add(0, 0.07, 0), 0.95, 0.0, 200, cam));
	}

	/** Upright strip standing on the ground, facing the camera, base at p. */
	static void standing(LevelRenderContext context, Identifier texture, Vec3 p, double halfWidth, double height, double alphaFactor, Vec3 cam) {
		Vec3 toCam = cam.subtract(p);
		Vec3 right = UP.cross(new Vec3(toCam.x, 0, toCam.z));
		right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize().scale(halfWidth);
		ribbon(context, texture, p, p.add(0, height, 0), right, (int) (255 * alphaFactor), cam);
	}

	static void colored(int rgb, Runnable draw) {
		tint = rgb;
		draw.run();
		tint = 0xFFFFFF;
	}

	private static double ease(double x) {
		x = Mth.clamp(x, 0.0, 1.0);
		return 1.0 - (1.0 - x) * (1.0 - x);
	}

	// ---------------------------------------------------------------- effects

	// ---------------------------------------------------------------- drawing helpers

	/** Horizontal textured square on the ground, rotated by degrees. */
	static void flat(LevelRenderContext context, Identifier texture, Vec3 center, double halfSize, double degrees, int alpha, Vec3 cam) {
		if (alpha <= 0 || halfSize <= 0.01) {
			return;
		}
		double rad = Math.toRadians(degrees);
		Vec3 right = new Vec3(Math.cos(rad), 0, Math.sin(rad)).scale(halfSize);
		Vec3 up = new Vec3(-Math.sin(rad), 0, Math.cos(rad)).scale(halfSize);
		quad(context, texture, center.subtract(right).subtract(up), center.add(right).subtract(up), center.add(right).add(up), center.subtract(right).add(up), 0F, 1F, alpha, cam);
	}

	/** Square that always faces the camera. */
	static void billboard(LevelRenderContext context, Identifier texture, Vec3 center, double halfSize, int alpha, Vec3 cam) {
		if (alpha <= 0 || halfSize <= 0.01) {
			return;
		}
		Vec3 toCam = cam.subtract(center);
		Vec3 right = UP.cross(toCam);
		right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 up = toCam.cross(right).normalize();
		Vec3 r = right.scale(halfSize);
		Vec3 u = up.scale(halfSize);
		quad(context, texture, center.subtract(r).subtract(u), center.add(r).subtract(u), center.add(r).add(u), center.subtract(r).add(u), 0F, 1F, alpha, cam);
	}

	/** Strip from tail to head (u runs along it), width given by the side vector. */
	private static void ribbon(LevelRenderContext context, Identifier texture, Vec3 tail, Vec3 head, Vec3 side, int alpha, Vec3 cam) {
		final int rgb = tint;
		Vec3 a = tail.subtract(side);
		Vec3 b = tail.add(side);
		Vec3 c = head.add(side);
		Vec3 d = head.subtract(side);
		Vec3 pa = a.subtract(cam);
		Vec3 pb = b.subtract(cam);
		Vec3 pc = c.subtract(cam);
		Vec3 pd = d.subtract(cam);
		context.submitNodeCollector().submitCustomGeometry(new PoseStack(), RenderTypes.entityTranslucent(texture), (pose, v) -> {
			vertex(v, pose, pa, 0F, 1F, alpha, rgb);
			vertex(v, pose, pb, 0F, 0F, alpha, rgb);
			vertex(v, pose, pc, 1F, 0F, alpha, rgb);
			vertex(v, pose, pd, 1F, 1F, alpha, rgb);
			vertex(v, pose, pd, 1F, 1F, alpha, rgb);
			vertex(v, pose, pc, 1F, 0F, alpha, rgb);
			vertex(v, pose, pb, 0F, 0F, alpha, rgb);
			vertex(v, pose, pa, 0F, 1F, alpha, rgb);
		});
	}

	/** Quad given by four corners (lower-left, lower-right, upper-right, upper-left); both faces are drawn. uLeft/uRight allow mirroring. */
	static void quad(LevelRenderContext context, Identifier texture, Vec3 ll, Vec3 lr, Vec3 ur, Vec3 ul, float uLeft, float uRight, int alpha, Vec3 cam) {
		if (alpha <= 0) {
			return;
		}
		Vec3 a = ll.subtract(cam);
		Vec3 b = lr.subtract(cam);
		Vec3 c = ur.subtract(cam);
		Vec3 d = ul.subtract(cam);
		int al = Mth.clamp(alpha, 0, 255);
		final int rgb = tint;
		context.submitNodeCollector().submitCustomGeometry(new PoseStack(), RenderTypes.entityTranslucent(texture), (pose, v) -> {
			vertex(v, pose, a, uLeft, 1F, al, rgb);
			vertex(v, pose, b, uRight, 1F, al, rgb);
			vertex(v, pose, c, uRight, 0F, al, rgb);
			vertex(v, pose, d, uLeft, 0F, al, rgb);
			vertex(v, pose, d, uLeft, 0F, al, rgb);
			vertex(v, pose, c, uRight, 0F, al, rgb);
			vertex(v, pose, b, uRight, 1F, al, rgb);
			vertex(v, pose, a, uLeft, 1F, al, rgb);
		});
	}

	private static void vertex(VertexConsumer v, PoseStack.Pose pose, Vec3 p, float u, float vv, int alpha, int rgb) {
		v.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
				.setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, Mth.clamp(alpha, 0, 255))
				.setUv(u, vv)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(FULL_BRIGHT)
				.setNormal(pose, 0.0F, 1.0F, 0.0F);
	}
}
