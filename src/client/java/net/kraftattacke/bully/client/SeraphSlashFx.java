package net.kraftattacke.bully.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.kraftattacke.bully.entity.SeraphCinematics.Kind;
import net.kraftattacke.bully.network.SeraphCinematicPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Fallen Seraph attack geometry, no particles. Slash: a crescent swept by the real weapon (bone positions from
 * VaelithRenderer): thin sharp cutting edge with a near-white additive core, the phase color behind it fading out
 * inward and toward the tail, gone 8 ticks after the edge passed. Light blade: a solid crescent with a sharp silhouette,
 * announced by a thin line on the ground. Colors follow the weapons: white-gold (P1), dark grey + gold (P2), black + gold (P3).
 */
final class SeraphSlashFx {
	private static final int LIFE = 8; // ticks a slash point stays visible
	private static final int FADE = 5; // blade fade after arrival
	private static final int GOLD = SeraphCinematicsClient.GOLD, WHITE = 0xFFFFFF, GREY = 0x3E3C3A, BLACK = 0x0E0D0C;
	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static final long FRESH_NS = 150_000_000L; // bone positions older than this are stale (boss not rendered)

	private record Point(Vec3 edge, Vec3 inner, float time) {
	}

	private record Slash(int boss, Vec3 center, float radius, float yawFrom, float yawTo, float tilt, int sweep, long start, int phase, List<Point> points) {
	}

	private record Blade(Vec3 from, Vec3 to, float size, int warn, int fly, long start, int phase) {
	}

	/** Latest weapon positions per boss, written by VaelithRenderer while a slash is recording. */
	private static final class Bones {
		Vec3 hand, scythe, tip;
		long nanos;
	}

	private static final List<Slash> SLASHES = new ArrayList<>();
	private static final List<Blade> BLADES = new ArrayList<>();
	private static final Map<Integer, Bones> BONES = new HashMap<>();

	private SeraphSlashFx() {
	}

	static void receive(SeraphCinematicPayload p, Kind kind, long clock, int phase) {
		Vec3 pos = new Vec3(p.x(), p.y(), p.z());
		if (kind == Kind.SLASH) {
			SLASHES.add(new Slash(p.entityId(), pos, Math.max(0.5F, p.strength()), p.a(), p.b(), p.c(), Math.max(1, p.ticks()), clock, phase, new ArrayList<>()));
		} else {
			BLADES.add(new Blade(pos, new Vec3(p.x2(), p.y2(), p.z2()), Math.max(0.5F, p.strength()), Math.max(1, p.ticks()), Math.max(1, (int) p.a()), clock, phase));
		}
	}

	// ------------------------------------------------------------------ bone feed (VaelithRenderer)

	static void bone(int boss, String name, Vec3 world) {
		Bones b = BONES.computeIfAbsent(boss, k -> new Bones());
		switch (name) {
			case "right_hand" -> b.hand = world;
			case "scythe" -> b.scythe = world;
			default -> b.tip = world;
		}
		b.nanos = System.nanoTime();
	}

	// ------------------------------------------------------------------ render

	static void render(LevelRenderContext ctx, Vec3 cam, float now) {
		SLASHES.removeIf(s -> now - s.start() > s.sweep() + LIFE + 1);
		BLADES.removeIf(b -> now - b.start() > b.warn() + b.fly() + FADE);
		BONES.values().removeIf(b -> System.nanoTime() - b.nanos > 5 * FRESH_NS); // bosses no longer rendered
		for (Slash s : SLASHES) {
			record(s, now);
			drawSlash(ctx, s, now, cam);
		}
		for (Blade b : BLADES) {
			drawBlade(ctx, b, now - b.start(), cam);
		}
	}

	private static int body(int phase) {
		return phase >= 3 ? BLACK : phase == 2 ? GREY : GOLD;
	}

	/** While the swing runs, add the weapon's edge and inner point; falls back to the server arc if the boss is not rendered. */
	private static void record(Slash s, float now) {
		float t = now - s.start();
		if (t > s.sweep() + 0.5F || (!s.points().isEmpty() && now - s.points().get(s.points().size() - 1).time() < 0.05F)) {
			return;
		}
		Point p = fromBones(s, now);
		if (p == null) {
			p = fromArc(s, Mth.clamp(t / s.sweep(), 0F, 1F), now);
		}
		s.points().add(p);
	}

	private static Point fromBones(Slash s, float now) {
		Bones b = BONES.get(s.boss());
		Minecraft mc = Minecraft.getInstance();
		if (b == null || b.hand == null || System.nanoTime() - b.nanos > FRESH_NS || mc.level == null
				|| !(mc.level.getEntity(s.boss()) instanceof VaelithEntity boss)) {
			return null;
		}
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 chest = boss.getPosition(partial).add(0, boss.getBbHeight() * 0.62, 0);
		Vec3 out = b.hand.subtract(chest);
		out = out.lengthSqr() < 1e-4 ? boss.getForward() : out.normalize();
		if (boss.holdsScythe()) { // the blade sweeps from the hand to its tip
			Vec3 tip = b.tip != null ? b.tip : b.hand.add(out.scale(2.2));
			return new Point(tip, b.hand, now);
		}
		Vec3 edge = b.hand.add(out.scale(0.9)); // bare hand: the light reaches past the fingers
		return new Point(edge, chest.lerp(edge, 0.45), now);
	}

	private static Point fromArc(Slash s, float f, float now) {
		float span = Mth.wrapDegrees(s.yawTo() - s.yawFrom());
		double mid = Math.toRadians(s.yawFrom() + span / 2);
		Vec3 m = new Vec3(-Math.sin(mid), 0, Math.cos(mid)); // Minecraft yaw -> direction
		Vec3 side = new Vec3(-Math.cos(mid), 0, -Math.sin(mid)); // yaw + 90
		double tilt = Math.toRadians(s.tilt());
		Vec3 e2 = side.scale(Math.cos(tilt)).add(UP.scale(Math.sin(tilt)));
		double a = Math.toRadians(-span / 2 + span * f);
		Vec3 r = m.scale(Math.cos(a)).add(e2.scale(Math.sin(a))).scale(s.radius());
		return new Point(s.center().add(r), s.center().add(r.scale(0.4)), now);
	}

	/** Crescent: full blade width at the weapon, tapering to a sharp tail; every point fades LIFE ticks after it was swept. */
	private static void drawSlash(LevelRenderContext ctx, Slash s, float now, Vec3 cam) {
		List<Point> pts = s.points();
		pts.removeIf(p -> now - p.time() > LIFE);
		int n = pts.size();
		if (n < 2) {
			return;
		}
		Mesh body = new Mesh(), core = new Mesh();
		int bodyRgb = body(s.phase());
		for (int i = 1; i < n; i++) {
			Point p0 = pts.get(i - 1), p1 = pts.get(i);
			double u0 = (double) (i - 1) / (n - 1), u1 = (double) i / (n - 1);
			float f0 = fade(now - p0.time()), f1 = fade(now - p1.time());
			Vec3 e0 = p0.edge(), e1 = p1.edge();
			Vec3 d0 = p0.inner().subtract(e0).scale(Math.pow(u0, 0.8)), d1 = p1.inner().subtract(e1).scale(Math.pow(u1, 0.8));
			// translucent layer (reads in daylight, where additive light vanishes): white cutting edge -> phase color -> gone
			Vec3 w0 = e0.add(d0.scale(0.18)), w1 = e1.add(d1.scale(0.18));
			body.quad(e0, e1, w1, w0, argb(f0, WHITE), argb(f1, WHITE), argb(0.85F * f1, bodyRgb), argb(0.85F * f0, bodyRgb));
			body.quad(w0, w1, e1.add(d1), e0.add(d0), argb(0.85F * f0, bodyRgb), argb(0.85F * f1, bodyRgb), argb(0, bodyRgb), argb(0, bodyRgb));
			// additive: white-hot cutting edge, then a gold glow
			Vec3 lift0 = cam.subtract(e0).normalize().scale(0.03), lift1 = cam.subtract(e1).normalize().scale(0.03);
			Vec3 a0 = e0.add(lift0), a1 = e1.add(lift1);
			core.quad(a0, a1, a1.add(d1.scale(0.12)), a0.add(d0.scale(0.12)), argb(f0, WHITE), argb(f1, WHITE), argb(0.8F * f1, GOLD), argb(0.8F * f0, GOLD));
			core.quad(a0.add(d0.scale(0.12)), a1.add(d1.scale(0.12)), a1.add(d1.scale(0.55)), a0.add(d0.scale(0.55)), argb(0.8F * f0, GOLD), argb(0.8F * f1, GOLD), argb(0, GOLD), argb(0, GOLD));
		}
		body.draw(ctx, RenderTypes.entityTranslucent(SpellFx.tex("beam")), cam);
		core.draw(ctx, RenderTypes.lightning(), cam);
	}

	private static float fade(float age) {
		float f = Mth.clamp(1F - age / LIFE, 0F, 1F);
		return f * f;
	}

	/** Warning: a thin line along the path while the blade forms at `from`. Flight: the blade plus two afterimages. Then a short fade. */
	private static void drawBlade(LevelRenderContext ctx, Blade b, float t, Vec3 cam) {
		Vec3 path = b.to().subtract(b.from());
		Vec3 dir = new Vec3(path.x, 0, path.z);
		dir = dir.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : dir.normalize();
		Vec3 lat = UP.cross(dir).normalize();
		double fly = Mth.clamp((t - b.warn()) / b.fly(), 0.0, 1.0);
		float end = Mth.clamp(1F - (t - b.warn() - b.fly()) / FADE, 0F, 1F);
		Mesh body = new Mesh(), core = new Mesh();

		float line = t < b.warn() ? 0.35F + 0.65F * (t / b.warn()) : (float) (1.0 - fly);
		if (line > 0.01F) { // the warning line: thin, sharp, additive
			Vec3 w = lat.scale(0.06), a = b.from().add(0, 0.05, 0), z = b.to().add(0, 0.05, 0);
			core.quad(a.subtract(w), z.subtract(w), z.add(w), a.add(w), argb(line, GOLD), argb(line, GOLD), argb(line, GOLD), argb(line, GOLD));
			Vec3 c = w.scale(0.35);
			core.quad(a.subtract(c), z.subtract(c), z.add(c), a.add(c), argb(line, WHITE), argb(line, WHITE), argb(line, WHITE), argb(line, WHITE));
		}

		float grow = t < b.warn() ? 0.2F + 0.8F * (float) Math.sqrt(t / b.warn()) : 1F;
		float alpha = t < b.warn() ? 0.3F + 0.7F * (t / b.warn()) : 1F;
		Vec3 pos = b.from().add(path.scale(fly));
		int rgb = body(b.phase());
		if (end < 1F) { // arrival: a short white-gold flare that swells and fades
			float k = 1F - end;
			crescent(body, core, pos, dir, lat, b.size() * (1F + 0.35F * k), end, true, lerpRgb(rgb, WHITE, Math.min(1F, k * 2.5F)));
		} else {
			crescent(body, core, pos, dir, lat, b.size() * grow, alpha, true, rgb);
		}
		if (t >= b.warn() && end >= 1F) { // afterimages read the speed
			crescent(body, core, pos.subtract(dir.scale(b.size() * 1.2)), dir, lat, b.size(), 0.35F, false, rgb);
			crescent(body, core, pos.subtract(dir.scale(b.size() * 2.4)), dir, lat, b.size(), 0.15F, false, rgb);
		}
		body.draw(ctx, RenderTypes.entityTranslucent(SpellFx.tex("beam")), cam);
		core.draw(ctx, RenderTypes.lightning(), cam);
	}

	/**
	 * Huge upright crescent across the path, tips on the ground and swept far back, so the silhouette reads from the front
	 * (tall arch), the side and above (curve). Width across the lane matches the hitbox (size), height is 3x that.
	 * Translucent layers (they read in daylight): white cutting edge -> gold -> phase color; additive rim on top.
	 */
	private static void crescent(Mesh body, Mesh core, Vec3 pos, Vec3 dir, Vec3 lat, float size, float alpha, boolean rim, int bodyRgb) {
		if (alpha <= 0.01F) {
			return;
		}
		double w = size * 1.0, h = size * 3.0, back = size * 1.4, thick = size * 0.7;
		int n = 24;
		Vec3[] prev = null;
		for (int i = 0; i <= n; i++) {
			double th = -Math.PI / 2 + Math.PI * i / n;
			double s = Math.sin(th), c = Math.cos(th);
			Vec3 radial = lat.scale(s * w).add(UP.scale(c * h));
			Vec3 outer = pos.add(radial).subtract(dir.scale(back * s * s));
			Vec3 inward = radial.normalize().scale(-thick * Math.pow(c, 1.1)).add(dir.scale(-thick * 0.6 * Math.pow(c, 1.1))); // crescent bites back toward the tail
			Vec3[] ring = {outer, outer.add(inward.scale(0.12)), outer.add(inward.scale(0.4)), outer.add(inward)};
			if (prev != null) {
				float a = 0.95F * alpha;
				body.quad(prev[0], ring[0], ring[1], prev[1], argb(a, WHITE), argb(a, WHITE), argb(a, GOLD), argb(a, GOLD));
				body.quad(prev[1], ring[1], ring[2], prev[2], argb(a, GOLD), argb(a, GOLD), argb(a, bodyRgb), argb(a, bodyRgb));
				body.quad(prev[2], ring[2], ring[3], prev[3], argb(a, bodyRgb), argb(a, bodyRgb), argb(0.6F * a, bodyRgb), argb(0.6F * a, bodyRgb));
				if (rim) {
					Vec3 o0 = prev[0].add(dir.scale(0.03)), o1 = ring[0].add(dir.scale(0.03));
					core.quad(o0, o1, ring[1].add(dir.scale(0.03)), prev[1].add(dir.scale(0.03)), argb(alpha, WHITE), argb(alpha, WHITE), argb(0.5F * alpha, GOLD), argb(0.5F * alpha, GOLD));
				}
			}
			prev = ring;
		}
	}

	private static int lerpRgb(int a, int b, float k) {
		int r = (int) Mth.lerp(k, a >> 16 & 0xFF, b >> 16 & 0xFF), g = (int) Mth.lerp(k, a >> 8 & 0xFF, b >> 8 & 0xFF), bl = (int) Mth.lerp(k, a & 0xFF, b & 0xFF);
		return r << 16 | g << 8 | bl;
	}

	private static int argb(float a, int rgb) {
		return ((int) (Mth.clamp(a, 0F, 1F) * 255) << 24) | (rgb & 0xFFFFFF);
	}

	/** Quads with per-corner color, drawn from both sides in one submit. */
	private static final class Mesh {
		private final List<Vec3> pos = new ArrayList<>();
		private final List<Integer> col = new ArrayList<>();

		void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
			pos.addAll(List.of(a, b, c, d, d, c, b, a));
			col.addAll(List.of(ca, cb, cc, cd, cd, cc, cb, ca));
		}

		void draw(LevelRenderContext ctx, RenderType type, Vec3 cam) {
			if (pos.isEmpty()) {
				return;
			}
			ctx.submitNodeCollector().submitCustomGeometry(new PoseStack(), type, (pose, v) -> {
				for (int i = 0; i < pos.size(); i++) {
					Vec3 p = pos.get(i).subtract(cam);
					int c = col.get(i);
					v.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
							.setColor(c >> 16 & 255, c >> 8 & 255, c & 255, c >>> 24)
							.setUv(0.5F, 0.5F) // centre of fx_beam = plain white; ignored by the color-only lightning type
							.setOverlay(OverlayTexture.NO_OVERLAY)
							.setLight(0xF000F0)
							.setNormal(pose, 0.0F, 1.0F, 0.0F);
				}
			});
		}
	}
}
