package net.kraftattacke.bully.client;

import java.util.ArrayList;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.kraftattacke.bully.Bully;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Real 3D spell geometry (orbs, ice/leaf spikes, accretion ring, lightning strips) drawn full-bright with small
 * pixel-art textures. Everything is tick-timed so it stays in step with the particles.
 */
public final class GeoFx {
	private static final int FULL_BRIGHT = 0xF000F0;
	private static final RandomSource RND = RandomSource.create();

	private interface Draw {
		void draw(LevelRenderContext ctx, Vec3 cam, double age, double life);
	}

	private record Item(double start, int ticks, Draw draw) {
	}

	private static final ArrayList<Item> ITEMS = new ArrayList<>();

	private GeoFx() {
	}

	public static void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(GeoFx::render);
	}

	private static Identifier tex(String name) {
		return Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/effect/geo_" + name + ".png");
	}

	private static void render(LevelRenderContext ctx) {
		if (ITEMS.isEmpty()) {
			return;
		}
		double now = PixelFx.now();
		ITEMS.removeIf(i -> now - i.start > i.ticks);
		Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
		for (Item i : new ArrayList<>(ITEMS)) {
			double age = now - i.start;
			if (age >= 0) {
				i.draw.draw(ctx, cam, age, i.ticks);
			}
		}
	}

	private static void add(int ticks, Draw d) {
		ITEMS.add(new Item(PixelFx.now(), ticks, d));
		if (ITEMS.size() > 60) {
			ITEMS.remove(0);
		}
	}

	// ------------------------------------------------------------ public effects

	/** Fire orb flying from a to b, with a short flame trail. */
	public static void orbFlight(Vec3 from, Vec3 to, int ticks, double radius) {
		add(ticks, (ctx, cam, age, life) -> {
			double t = Mth.clamp(age / life, 0, 1);
			Vec3 p = from.lerp(to, t);
			sphere(ctx, tex("orb_fire"), p, radius, age * 0.6, 255, cam);
			sphere(ctx, tex("orb_fire"), p, radius * 1.25, -age * 0.4, 90, cam);
		});
		PixelFx.trail(from, to, ticks);
	}

	/** Orb that grows or shrinks from r0 to r1 while it fades out (shrinking ones fade in). */
	public static void pulse(String texName, Vec3 c, double r0, double r1, int ticks) {
		add(ticks, (ctx, cam, age, life) -> {
			double t = Mth.clamp(age / life, 0, 1);
			double e = 1 - (1 - t) * (1 - t);
			int a = (int) (255 * (r1 < r0 ? Math.min(1.0, t * 3) : 1.0 - t * t));
			sphere(ctx, tex(texName), c, Mth.lerp(e, r0, r1), age * 0.5, a, cam);
		});
	}

	/** count spikes (ice/leaf/dark) shooting up from the ground around c. */
	public static void spikes(String texName, Vec3 c, double spread, double h, int count, int ticks) {
		double[][] sp = new double[count][5];
		for (int i = 0; i < count; i++) {
			double a = Math.PI * 2 * i / count + RND.nextDouble() * 0.6;
			double d = i == 0 ? 0.0 : spread * (0.55 + RND.nextDouble() * 0.45);
			sp[i] = new double[] {Math.cos(a) * d, Math.sin(a) * d, h * (i == 0 ? 1.25 : 0.7 + RND.nextDouble() * 0.45), RND.nextDouble() * 90, rndSigned(0.25)};
		}
		add(ticks, (ctx, cam, age, life) -> {
			double t = age / life;
			double g = Math.min(1.0, age / 3.0);
			g = 1 - (1 - g) * (1 - g);
			double sink = t > 0.7 ? 1.0 - (t - 0.7) / 0.3 : 1.0;
			for (double[] s : sp) {
				double hh = s[2] * g * sink;
				spike(ctx, tex(texName), c.add(s[0], 0, s[1]), hh * 0.17 + 0.05, hh, s[3], s[4] * hh, cam);
			}
		});
	}

	/** Black hole: near-black sphere, spinning bright accretion rings. */
	public static void hole(Vec3 c, double r, int ticks) {
		add(ticks + 6, (ctx, cam, age, life) -> {
			double grow = Mth.clamp(age / 4.0, 0, 1);
			double shrink = Mth.clamp((life - age) / 6.0, 0, 1);
			double k = grow * shrink;
			// layers share one centre, so translucent sorting tied and swapped them every frame (flicker):
			// push each layer a fixed step toward the camera so the draw order is stable
			Vec3 toCam = cam.subtract(c);
			Vec3 step = toCam.lengthSqr() < 1e-6 ? Vec3.ZERO : toCam.normalize().scale(0.04 * r);
			sphere(ctx, tex("orb_dark"), c, 0.3 * r * k, age * 0.15, 255, cam);
			ring(ctx, tex("ring"), c.add(step), 0.62 * r * k, -age * 0.35, -35, 200, cam);
			ring(ctx, tex("ring"), c.add(step.scale(2)), 0.85 * r * k, age * 0.22, 25, 255, cam);
		});
	}

	/** Solid jagged lightning strip with white core and cyan rim: 2 ticks of flash, then fades. */
	public static void bolt(Vec3 base, double height, double width) {
		ArrayList<Vec3> pts = new ArrayList<>();
		double x = 0, z = 0;
		int segs = Math.max(6, (int) (height * 1.6));
		for (int i = 0; i <= segs; i++) {
			double y = height * (1.0 - (double) i / segs);
			if (i > 0 && i < segs) {
				x = Mth.clamp(x + rndSigned(0.55), -1.0, 1.0);
				z = Mth.clamp(z + rndSigned(0.55), -1.0, 1.0);
			} else if (i == segs) {
				x *= 0.3;
				z *= 0.3;
			}
			pts.add(base.add(x, y, z));
		}
		ArrayList<Vec3> branch = new ArrayList<>();
		Vec3 b = pts.get(segs / 2);
		for (int i = 0; i < 4; i++) {
			branch.add(b);
			b = b.add(rndSigned(0.7), -height / segs * 1.1, rndSigned(0.7));
		}
		add(10, (ctx, cam, age, life) -> {
			double w = width * (age < 2 ? 1.5 : 1.0);
			int a = age < 2 ? 255 : (int) (255 * Math.max(0.0, 1.0 - (age - 2) / (life - 2)));
			strip(ctx, tex("bolt"), pts, w, a, cam);
			strip(ctx, tex("bolt"), branch, w * 0.7, a, cam);
		});
	}

	private static double rndSigned(double a) {
		return (RND.nextDouble() * 2 - 1) * a;
	}

	// ------------------------------------------------------------ geometry

	private static void vert(VertexConsumer v, PoseStack.Pose pose, Vec3 p, float u, float w, int alpha) {
		v.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
				.setColor(255, 255, 255, Mth.clamp(alpha, 0, 255))
				.setUv(u, w)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(FULL_BRIGHT)
				.setNormal(pose, 0.0F, 1.0F, 0.0F);
	}

	/** Double-sided quad from four corners given relative to the camera. */
	private static void quad(VertexConsumer v, PoseStack.Pose pose, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float[] uv, int alpha) {
		vert(v, pose, a, uv[0], uv[1], alpha);
		vert(v, pose, b, uv[2], uv[3], alpha);
		vert(v, pose, c, uv[4], uv[5], alpha);
		vert(v, pose, d, uv[6], uv[7], alpha);
		vert(v, pose, d, uv[6], uv[7], alpha);
		vert(v, pose, c, uv[4], uv[5], alpha);
		vert(v, pose, b, uv[2], uv[3], alpha);
		vert(v, pose, a, uv[0], uv[1], alpha);
	}

	private static final float[] FULL_UV = {0, 1, 1, 1, 1, 0, 0, 0};

	private static void sphere(LevelRenderContext ctx, Identifier tex, Vec3 c, double r, double spin, int alpha, Vec3 cam) {
		if (alpha <= 0 || r < 0.02) {
			return;
		}
		final int lat = 6, lon = 10;
		Vec3 o = c.subtract(cam);
		ctx.submitNodeCollector().submitCustomGeometry(new PoseStack(), RenderTypes.entityTranslucent(tex), (pose, v) -> {
			for (int i = 0; i < lat; i++) {
				for (int j = 0; j < lon; j++) {
					float u0 = (float) j / lon, u1 = (float) (j + 1) / lon, v0 = (float) i / lat, v1 = (float) (i + 1) / lat;
					quad(v, pose, sp(o, r, i, j, lat, lon, spin), sp(o, r, i, j + 1, lat, lon, spin), sp(o, r, i + 1, j + 1, lat, lon, spin), sp(o, r, i + 1, j, lat, lon, spin),
							new float[] {u0, v0, u1, v0, u1, v1, u0, v1}, alpha);
				}
			}
		});
	}

	private static Vec3 sp(Vec3 o, double r, int i, int j, int lat, int lon, double spin) {
		double th = Math.PI * i / lat, ph = Math.PI * 2 * j / lon + spin;
		return o.add(r * Math.sin(th) * Math.cos(ph), r * Math.cos(th), r * Math.sin(th) * Math.sin(ph));
	}

	/** Square annulus texture spinning about its own axis and tilted about X. */
	private static void ring(LevelRenderContext ctx, Identifier tex, Vec3 c, double half, double spin, double tiltDeg, int alpha, Vec3 cam) {
		if (alpha <= 0 || half < 0.05) {
			return;
		}
		double tl = Math.toRadians(tiltDeg), ct = Math.cos(tl), st = Math.sin(tl);
		Vec3 ex = tilt(new Vec3(Math.cos(spin), 0, Math.sin(spin)), ct, st).scale(half);
		Vec3 ez = tilt(new Vec3(-Math.sin(spin), 0, Math.cos(spin)), ct, st).scale(half);
		Vec3 o = c.subtract(cam);
		// no depth write: the big quad is mostly transparent and would otherwise hide whatever is drawn after it
		ctx.submitNodeCollector().submitCustomGeometry(new PoseStack(), RenderTypes.entityTranslucentEmissive(tex), (pose, v) ->
				quad(v, pose, o.subtract(ex).subtract(ez), o.add(ex).subtract(ez), o.add(ex).add(ez), o.subtract(ex).add(ez), FULL_UV, alpha));
	}

	private static Vec3 tilt(Vec3 p, double ct, double st) {
		return new Vec3(p.x, p.y * ct - p.z * st, p.y * st + p.z * ct);
	}

	private static void spike(LevelRenderContext ctx, Identifier tex, Vec3 base, double w, double h, double yawDeg, double lean, Vec3 cam) {
		if (h < 0.05) {
			return;
		}
		double yr = Math.toRadians(yawDeg), cy = Math.cos(yr), sy = Math.sin(yr);
		Vec3 o = base.subtract(cam);
		Vec3[] cs = new Vec3[4];
		double[][] k = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
		for (int i = 0; i < 4; i++) {
			cs[i] = o.add(w * (k[i][0] * cy - k[i][1] * sy), 0, w * (k[i][0] * sy + k[i][1] * cy));
		}
		Vec3 apex = o.add(lean, h, lean * 0.5);
		ctx.submitNodeCollector().submitCustomGeometry(new PoseStack(), RenderTypes.entityTranslucent(tex), (pose, v) -> {
			for (int i = 0; i < 4; i++) {
				quad(v, pose, cs[i], cs[(i + 1) % 4], apex, apex, new float[] {0, 1, 1, 1, 0.75F, 0, 0.25F, 0}, 255);
			}
		});
	}

	private static void strip(LevelRenderContext ctx, Identifier tex, ArrayList<Vec3> pts, double w, int alpha, Vec3 cam) {
		if (alpha <= 0 || pts.size() < 2) {
			return;
		}
		ctx.submitNodeCollector().submitCustomGeometry(new PoseStack(), RenderTypes.entityTranslucent(tex), (pose, v) -> {
			for (int i = 0; i + 1 < pts.size(); i++) {
				Vec3 a = pts.get(i).subtract(cam), b = pts.get(i + 1).subtract(cam);
				Vec3 d = b.subtract(a);
				Vec3 s1 = d.cross(new Vec3(0, 1, 0));
				s1 = s1.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : s1.normalize();
				Vec3 s2 = d.cross(s1).normalize();
				for (Vec3 s : new Vec3[] {s1.scale(w), s2.scale(w)}) {
					quad(v, pose, a.subtract(s), a.add(s), b.add(s), b.subtract(s), FULL_UV, alpha);
				}
			}
		});
	}
}
