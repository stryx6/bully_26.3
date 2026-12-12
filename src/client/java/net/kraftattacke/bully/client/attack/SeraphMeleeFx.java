package net.kraftattacke.bully.client.attack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static net.kraftattacke.bully.client.attack.SeraphFx.*;

/**
 * Scythe melee fx of the Fallen Seraph, client only, timed by the playing clip (strike ticks from .claude/reference/boss_timing_table.md):
 * a ribbon behind the scythe blade during each swing, a crescent and a flash on every strike, and on the combo finisher (combo_c, 2nd strike)
 * a ground shockwave ring with cracks. Gold in phases 1-2, black core with a crystal gold rim in phase 3. Drawn by VaelithRenderer.
 */
public final class SeraphMeleeFx {
	/** Clip -> strike ticks. The last strike of combo_c is the finisher. */
	private static final Map<String, int[]> STRIKES = Map.of("combo_a", new int[] {19}, "combo_b", new int[] {22}, "combo_c", new int[] {16, 20},
			"wing_sweep", new int[] {17});
	private static final String FINISHER_CLIP = "combo_c";
	private static final int FINISHER_TICK = 20;
	/** Trail recorded from 6 ticks before a strike to 2 after; every point fades over TRAIL ticks. */
	private static final float WIND = 6.0F, FOLLOW = 2.0F, TRAIL = 7.0F, CRESCENT = 6.0F, FLASH = 2.0F, RING = 12.0F, CRACKS = 50.0F;
	private static final int GOLD = 0xFFC24A, BLACK = 0x121110;

	private record Point(Vec3 tip, Vec3 heel, float time) {
	}

	/** Strike crescent: arc around `center` in the plane (radial, swing), radius r at the tip. */
	private record Strike(Vec3 center, Vec3 radial, Vec3 swing, float radius, Vec3 tip, float time) {
	}

	private record Finisher(Vec3 ground, float time, long seed) {
	}

	private static final class Boss {
		final List<Point> trail = new ArrayList<>();
		final List<Strike> strikes = new ArrayList<>();
		final List<Finisher> finishers = new ArrayList<>();
		String clip;
		float lastT = -1, seen;
		Vec3 lastTip;
	}

	private static final Map<Integer, Boss> BOSSES = new HashMap<>();

	private SeraphMeleeFx() {
	}

	/** True when a strike tick of the clip lies in (from, to]. */
	public static boolean struck(String clip, float from, float to) {
		for (int s : STRIKES.get(clip)) {
			if (from < s && to >= s) {
				return true;
			}
		}
		return false;
	}

	/** The melee clip that started last among the playing ones, as {name, tick}; null if none plays. */
	public static Object[] currentClip(Map<String, net.minecraft.world.entity.AnimationState> animations, float ageInTicks) {
		String best = null;
		float bestT = Float.MAX_VALUE;
		for (String name : STRIKES.keySet()) {
			net.minecraft.world.entity.AnimationState st = animations.get(name);
			if (st != null && st.isStarted()) {
				float t = st.getTimeInMillis(ageInTicks) / 50.0F;
				if (t >= 0 && t < bestT) {
					best = name;
					bestT = t;
				}
			}
		}
		return best == null ? null : new Object[] {best, bestT};
	}

	/** Called every frame with the world positions of the scythe tip and the scythe bone (grip), `now` = the boss's age in ticks. */
	public static void track(int id, float now, String clip, float clipT, Vec3 tip, Vec3 grip, Vec3 chest) {
		Boss b = BOSSES.computeIfAbsent(id, k -> new Boss());
		BOSSES.values().removeIf(o -> o != b && Math.abs(now - o.seen) > 200); // bosses no longer rendered
		b.seen = now;
		if (clip == null) {
			b.clip = null;
			b.lastT = -1;
			b.lastTip = tip;
			return;
		}
		if (!clip.equals(b.clip) || clipT < b.lastT) { // new clip (or restarted): no strikes from before this frame
			b.clip = clip;
			b.lastT = clipT;
		}
		Vec3 along = grip.subtract(tip);
		double len = along.length();
		Vec3 heel = len < 1e-3 ? tip : tip.add(along.scale(Math.min(1.5, len * 0.55) / len)); // the blade part of the scythe
		for (int s : STRIKES.get(clip)) {
			if (clipT >= s - WIND && clipT <= s + FOLLOW) {
				if (b.trail.isEmpty() || b.trail.get(b.trail.size() - 1).tip().distanceToSqr(tip) > 0.0025) {
					b.trail.add(new Point(tip, heel, now));
				}
			}
			if (b.lastT < s && clipT >= s && clipT - s < 2.0F) { // the strike frame was crossed this frame
				Vec3 radial = tip.subtract(chest);
				double r = radial.length();
				Vec3 swing = b.lastTip != null ? tip.subtract(b.lastTip) : Vec3.ZERO;
				if (r > 0.3) {
					radial = radial.scale(1 / r);
					swing = swing.subtract(radial.scale(swing.dot(radial)));
					if (swing.lengthSqr() < 1e-5) {
						swing = radial.cross(new Vec3(0, 1, 0));
					}
					b.strikes.add(new Strike(chest, radial, swing.normalize(), (float) r, tip, now));
				}
				if (clip.equals(FINISHER_CLIP) && s == FINISHER_TICK) {
					b.finishers.add(new Finisher(ground(chest), now, (long) (now * 1000) ^ id));
				}
			}
		}
		b.lastT = clipT;
		b.lastTip = tip;
	}

	private static Vec3 ground(Vec3 above) {
		var level = Minecraft.getInstance().level;
		int y = level == null ? Mth.floor(above.y - 2) : level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(above.x), Mth.floor(above.z));
		return new Vec3(above.x, Math.min(y, above.y), above.z); // the boss hovers: the ring lies on the floor below it
	}

	/** Draws everything of boss `id`; the pose is at `origin` (the entity position), cam relative to it. */
	public static void submit(int id, float now, int phase, PoseStack pose, SubmitNodeCollector c, Vec3 origin, Vector3f cam) {
		Boss b = BOSSES.get(id);
		if (b == null) {
			return;
		}
		b.trail.removeIf(p -> now - p.time() > TRAIL);
		b.strikes.removeIf(s -> now - s.time() > CRESCENT);
		b.finishers.removeIf(f -> now - f.time() > CRACKS);
		int color = phase >= 3 ? BLACK : GOLD, light = pale(GOLD, 0.35F), tint = glowTint(color);
		trail(b.trail, now, origin, color, light, pose, c);
		for (Strike s : b.strikes) {
			strike(s, now, origin, color, light, tint, pose, c, cam);
		}
		for (Finisher f : b.finishers) {
			finisher(f, now, origin, color, tint, pose, c);
		}
	}

	private static Vector3f rel(Vec3 p, Vec3 origin) {
		return new Vector3f((float) (p.x - origin.x), (float) (p.y - origin.y), (float) (p.z - origin.z));
	}

	private static float fade(float age, float life) {
		float f = Mth.clamp(1.0F - age / life, 0, 1);
		return f * f;
	}

	/** Ribbon from the blade tip (V 0) to the heel (V 1), U along the swing; each point fades on its own. */
	private static void trail(List<Point> pts, float now, Vec3 origin, int color, int light, PoseStack pose, SubmitNodeCollector c) {
		int n = pts.size();
		if (n < 2) {
			return;
		}
		for (int pass = color == BLACK ? 2 : 1; pass > 0; pass--) // black: a second layer, one translucent pass read as grey against the sky
		drawBody(c, pose, BEAM, color, light, (p, v, rgb) -> {
			for (int i = 1; i < n; i++) {
				Point a = pts.get(i - 1), z = pts.get(i);
				int ca = argb(0.9F * fade(now - a.time(), TRAIL), rgb), cz = argb(0.9F * fade(now - z.time(), TRAIL), rgb);
				float u0 = (float) (i - 1) / (n - 1), u1 = (float) i / (n - 1);
				quad(v, p, rel(a.tip(), origin), rel(z.tip(), origin), rel(z.heel(), origin), rel(a.heel(), origin), u0, 0, u1, 1, ca, cz, cz, ca);
			}
		});
		int edge = color == BLACK ? RIM : 0xFFFFFF; // white-hot cutting edge along the tip line; crystal gold on the black blade
		double reach = color == BLACK ? 0.15 : 0.3;
		{
			draw(c, pose, glow(BEAM), (p, v) -> {
				for (int i = 1; i < n; i++) {
					Point a = pts.get(i - 1), z = pts.get(i);
					float fa = fade(now - a.time(), TRAIL), fz = fade(now - z.time(), TRAIL);
					Vector3f ta = rel(a.tip(), origin), tz = rel(z.tip(), origin);
					Vector3f ha = rel(a.tip().lerp(a.heel(), reach), origin), hz = rel(z.tip().lerp(z.heel(), reach), origin);
					quad(v, p, ta, tz, hz, ha, 0, 0, 1, 0.5F, argb(fa, edge), argb(fz, edge), argb(0.6F * fz, GOLD), argb(0.6F * fa, GOLD));
				}
			});
		}
	}

	/** Strike: a crescent along the swing through the tip (bites forward, trails back), widening as it fades; a short flash at the tip. */
	private static void strike(Strike s, float now, Vec3 origin, int color, int light, int tint, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		float t = (now - s.time()) / CRESCENT, k = 1.0F - smooth(t);
		if (k <= 0.01F) {
			return;
		}
		float r = s.radius() * (1.0F + 0.35F * smooth(t)) + 0.3F, width = 0.9F * (1.0F + 0.5F * t);
		int seg = 16;
		float from = -1.4F, to = 0.6F; // radians around the tip: long behind it, short ahead
		Vector3f[] outer = new Vector3f[seg + 1], inner = new Vector3f[seg + 1];
		for (int i = 0; i <= seg; i++) {
			float f = (float) i / seg, a = from + (to - from) * f;
			float w = width * Mth.sin(Mth.PI * f); // sharp tips at both ends
			Vec3 dir = s.radial().scale(Mth.cos(a)).add(s.swing().scale(Mth.sin(a)));
			outer[i] = rel(s.center().add(dir.scale(r)), origin);
			inner[i] = rel(s.center().add(dir.scale(r - w)), origin);
		}
		for (int pass = color == BLACK ? 2 : 1; pass > 0; pass--) // black: a second layer, see trail
		drawBody(c, pose, BEAM, color, light, (p, v, rgb) -> {
			for (int i = 1; i <= seg; i++) {
				quad(v, p, outer[i - 1], outer[i], inner[i], inner[i - 1], 0, 0, 1, 1, argb(0.95F * k, rgb));
			}
		});
		float flash = 1.0F - (now - s.time()) / FLASH;
		draw(c, pose, glow(GLOW), (p, v) -> {
			boolean black = color == BLACK;
			int edge = black ? RIM : 0xFFFFFF;
			float reach = black ? 0.18F : 0.3F;
			for (int i = 1; i <= seg; i++) { // light cutting edge on the outside; crystal gold on the black crescent
				Vector3f oa = outer[i - 1], oz = outer[i], ia = new Vector3f(oa).lerp(inner[i - 1], reach), iz = new Vector3f(oz).lerp(inner[i], reach);
				quad(v, p, oa, oz, iz, ia, 0.5F, 0.5F, 0.5F, 0.5F, argb(k, edge), argb(k, edge), argb((black ? 0 : 0.5F) * k, tint), argb((black ? 0 : 0.5F) * k, tint));
			}
			if (flash > 0) {
				Vector3f tip = rel(s.tip(), origin);
				sprite(v, p, tip, 1.2F + 1.2F * (1 - flash), new Vector3f(cam), 0, argb(0.95F * flash, tint));
				sprite(v, p, tip, 0.6F, new Vector3f(cam), 0.8F, argb(flash, 0xFFFFFF));
			}
		});
	}

	/** Finisher: a shockwave ring racing out over RING ticks, and cracks that grow for 6 ticks and stay until CRACKS. */
	private static void finisher(Finisher f, float now, Vec3 origin, int color, int tint, PoseStack pose, SubmitNodeCollector c) {
		float age = now - f.time();
		pose.pushPose();
		Vector3f at = rel(f.ground(), origin);
		pose.translate(at.x, at.y, at.z);
		float t = age / RING;
		if (t < 1) {
			float r = 0.8F + 8.0F * smooth(t), k = 1.0F - t;
			drawBody(c, pose, BEAM, color, pale(GOLD, 0.2F), (p, v, rgb) -> ring(v, p, 0.06F, r - 0.7F, r, 48, 12, 0, argb(0.9F * k, rgb), argb(0.9F * k, rgb)));
			draw(c, pose, glow(BEAM), (p, v) -> {
				ring(v, p, 0.07F, r - 0.15F, r + 0.5F, 48, 12, 0, argb(0.8F * k, tint), argb(0, tint));
				ring(v, p, 0.05F, 0, r - 0.6F, 48, 1, 0, argb(0, tint), argb(0.25F * k, tint));
			});
		}
		float grow = smooth(age / 6.0F), k = 1.0F - smooth((age - (CRACKS - 12.0F)) / 12.0F);
		if (k > 0.01F) {
			draw(c, pose, body(BEAM), (p, v) -> ZonePainters.cracks(v, p, new Random(f.seed()), 7.0F * grow, 0.18F, argb(0.9F * k, 0x16130F)));
			draw(c, pose, glow(BEAM), (p, v) -> ZonePainters.cracks(v, p, new Random(f.seed()), 7.0F * grow, 0.06F, argb(0.8F * k * (0.6F + 0.4F * (1 - grow + 0.5F)), tint)));
		}
		pose.popPose();
	}
}
