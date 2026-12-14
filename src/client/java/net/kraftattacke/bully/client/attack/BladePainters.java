package net.kraftattacke.bully.client.attack;

import net.kraftattacke.bully.client.vfx.BossUltimateFx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import static net.kraftattacke.bully.client.attack.SeraphFx.*;

/** Light blades: blade circle, wing clip cage, blade storm. */
final class BladePainters {
	private BladePainters() {
	}

	/**
	 * One upright light blade at base point b, point up, height h, half width w, its flat facing `face` (unit, horizontal).
	 * Two layers: the tinted body and a pale additive core.
	 */
	private static void blade(VertexConsumer body, PoseStack.Pose p, Vector3f b, Vector3f face, float h, float w, int argb) {
		Vector3f side = new Vector3f(face.z, 0, -face.x).mul(w);
		Vector3f top = new Vector3f(b).add(0, h, 0);
		quad(body, p, new Vector3f(top).sub(side), new Vector3f(top).add(side), new Vector3f(b).add(side), new Vector3f(b).sub(side), 0, 0, 1, 1, argb);
	}

	/** Eight blades orbit at the synced radius, angle b * PI / 4 + age * 0.18 (SeraphBladeCircleEntity), each facing along its orbit. */
	static void bladeCircle(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		float k = envelope(s.age, s.lifetime, 4.0F, 4.0F);
		if (k <= 0.01F) {
			return;
		}
		int n = s.a > 0 ? s.a : 8;
		float r = s.radius, h = s.length > 0 ? s.length : 2.4F;
		int tint = glowTint(s.color);
		float rise = smooth(s.age / 4.0F); // blades grow out of the ground circle
		paintRing(c, pose, s, n, r, h * rise, -h * 0.5F, 0.3F, k, s.age * 0.18F, -1, tint);
	}

	/**
	 * Wing Clip Cage: A slots, two adjacent from B empty (the gap). Telegraph (age < 25) thin and pale, then full blades closing in.
	 * The gap gets a bright ground arrow so it reads as the way out.
	 */
	static void cage(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		float k = envelope(s.age, s.lifetime, 4.0F, 4.0F);
		if (k <= 0.01F) {
			return;
		}
		int n = s.a > 0 ? s.a : 10;
		float h = 2.4F;
		int tint = glowTint(s.color);
		float armed = smooth((s.age - 22.0F) / 4.0F); // telegraph -> real blades
		float width = 0.08F + 0.22F * armed;
		paintRing(c, pose, s, n, s.radius, h * (0.6F + 0.4F * armed), 0.0F, width, k * (0.45F + 0.55F * armed), 0, s.b, tint);
		// ground circle of the cage, the gap left open
		float r = s.radius;
		draw(c, pose, body(BEAM), (p, v) -> {
			for (int i = 0; i < n; i++) {
				if (i == s.b || i == (s.b + 1) % n) {
					continue;
				}
				float a0 = i * Mth.TWO_PI / n - Mth.PI / n, a1 = a0 + Mth.TWO_PI / n;
				arc(v, p, r, a0, a1, 0.05F, 0.25F, argb(0.45F * k, s.color));
			}
		});
		float gap = (s.b + 0.5F) * Mth.TWO_PI / n;
		Vector3f out = new Vector3f(Mth.cos(gap), 0, Mth.sin(gap));
		draw(c, pose, glow(GLOW), (p, v) -> sprite(v, p, new Vector3f(out).mul(r).add(0, 0.4F, 0), 0.9F, cam, 0, argb(0.6F * k * (0.6F + 0.4F * Mth.sin(s.age * 0.5F)), tint)));
	}

	/** n blades around the origin at radius r (slot i at angle i * 2PI / n + spin), skipping the gap pair if gap >= 0. */
	private static void paintRing(SubmitNodeCollector c, PoseStack pose, SeraphAttackRenderer.State s, int n, float r, float h, float y0, float w, float k, float spin, int gap, int tint) {
		if (h <= 0.05F) {
			return;
		}
		drawBody(c, pose, BLADE, s.color, pale(s.color, 0.2F), (p, v, rgb) -> forBlades(n, r, spin, gap, (base, face) -> blade(v, p, base.add(0, y0, 0), face, h, w, argb(0.9F * k, rgb))));
		if (dark(s.color)) {
			return; // black phase: black blades with gold rims, no light core
		}
		draw(c, pose, glow(BLADE), (p, v) -> forBlades(n, r, spin, gap, (base, face) -> blade(v, p, base.add(0, y0, 0), face, h * 1.04F, w * 0.55F, argb(0.85F * k, tint))));
	}

	private interface BladeSlot {
		void at(Vector3f base, Vector3f face);
	}

	private static void forBlades(int n, float r, float spin, int gap, BladeSlot slot) {
		for (int i = 0; i < n; i++) {
			if (gap >= 0 && (i == gap || i == (gap + 1) % n)) {
				continue;
			}
			float a = i * Mth.TWO_PI / n + spin;
			Vector3f radial = new Vector3f(Mth.cos(a), 0, Mth.sin(a));
			slot.at(new Vector3f(radial).mul(r), new Vector3f(-radial.z, 0, radial.x)); // flat along the orbit: the edge points outward
		}
	}

	/** Flat ground arc of radius r from angle a0 to a1, half width hw. */
	private static void arc(VertexConsumer v, PoseStack.Pose p, float r, float a0, float a1, float y, float hw, int argb) {
		int seg = 4;
		for (int j = 0; j < seg; j++) {
			float b0 = Mth.lerp((float) j / seg, a0, a1), b1 = Mth.lerp((float) (j + 1) / seg, a0, a1);
			float c0 = Mth.cos(b0), s0 = Mth.sin(b0), c1 = Mth.cos(b1), s1 = Mth.sin(b1);
			quad(v, p, new Vector3f(c0 * (r - hw), y, s0 * (r - hw)), new Vector3f(c1 * (r - hw), y, s1 * (r - hw)), new Vector3f(c1 * (r + hw), y, s1 * (r + hw)),
					new Vector3f(c0 * (r + hw), y, s0 * (r + hw)), 0, 0, 1, 1, argb);
		}
	}

	/**
	 * Blade storm: during the warning only the ground lane (4 wide, LENGTH long from the start), then a giant upright blade sweeps the lane
	 * (entity position = blade). A = warn ticks, B = fly ticks.
	 */
	static void lightBlade(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		float warn = s.a > 0 ? s.a : 20.0F, fly = s.b > 0 ? s.b : 12.0F;
		Vector3f dir = s.dir();
		dir.y = 0;
		if (dir.lengthSquared() < 1e-6F) {
			dir.set(0, 0, 1);
		}
		dir.normalize();
		float f = Mth.clamp((s.age - warn) / fly, 0, 1);
		Vector3f start = new Vector3f(dir).mul(-s.length * f); // the entity has flown f of the lane
		Vector3f end = new Vector3f(start).add(new Vector3f(dir).mul(s.length));
		Vector3f side = new Vector3f(dir.z, 0, -dir.x);
		BossUltimateFx.lightBlade(s.x, s.y, s.z, s.age, warn, fly, s.length, dir.x, dir.z);
		int tint = glowTint(s.color);
		// lane: fades in over the warning, pulses faster before launch, fades as the blade passes
		float lane = smooth(s.age / 6.0F) * (1.0F - smooth((s.age - warn - fly * 0.5F) / (fly * 0.5F + 1.0F)));
		if (lane > 0.01F) {
			float pulse = 0.65F + 0.35F * Mth.sin(s.age * (0.5F + 0.6F * Mth.clamp(s.age / warn, 0, 1)));
			Vector3f hw = new Vector3f(side).mul(2.0F), y = new Vector3f(0, 0.06F, 0);
			draw(c, pose, body(BEAM), (p, v) -> quad(v, p, new Vector3f(start).sub(hw).add(y), new Vector3f(end).sub(hw).add(y), new Vector3f(end).add(hw).add(y),
					new Vector3f(start).add(hw).add(y), 0, 0, s.length / 4, 1, argb(0.32F * lane, s.color)));
			Vector3f thin = new Vector3f(side).mul(0.12F);
			draw(c, pose, glow(BEAM), (p, v) -> {
				for (float o : new float[] {-1.95F, 1.95F}) {
					Vector3f off = new Vector3f(side).mul(o).add(0, 0.07F, 0);
					quad(v, p, new Vector3f(start).add(off).sub(thin), new Vector3f(end).add(off).sub(thin), new Vector3f(end).add(off).add(thin),
							new Vector3f(start).add(off).add(thin), -s.age * 0.3F, 0, s.length / 4 - s.age * 0.3F, 1, argb(0.7F * lane * pulse, tint));
				}
			});
		}
		// the blade: grows in the last 4 warning ticks at the lane start, sweeps, fades over the last 2 ticks
		float k = smooth((s.age - warn + 4.0F) / 4.0F) * s.tailFade(8.0F); // tail: stops at the lane end, fades 8 ticks
		if (k <= 0.01F) {
			return;
		}
		float h = 6.0F * (0.5F + 0.5F * k), w = 2.0F;
		Vector3f base = new Vector3f(0, -1.0F, 0);
		drawBody(c, pose, BLADE, s.color, pale(s.color, 0.2F), (p, v, rgb) -> {
			blade(v, p, base, side, h, w, argb(0.85F * k, rgb)); // broad side along the flight
			blade(v, p, base, dir, h, w * 0.35F, argb(0.5F * k, rgb)); // thin cross plane: still readable head-on
		});
		Vector3f back = new Vector3f(dir).mul(-Math.min(10.0F, s.length * f));
		if (!dark(s.color)) { // black phase: the core stays black, the gold rim carries the light
			draw(c, pose, glow(BLADE), (p, v) -> blade(v, p, base, side, h * 1.03F, w * 0.6F, argb(0.9F * k, tint)));
		}
		if (f > 0) { // motion smear behind it
			draw(c, pose, glow(BEAM), (p, v) -> {
				Vector3f up = new Vector3f(0, h * 0.5F, 0);
				quad(v, p, new Vector3f(base), new Vector3f(base).add(back), new Vector3f(base).add(back).add(up).add(up), new Vector3f(base).add(up).add(up), 0, 1, 1, 0,
						argb(0.5F * k, tint), argb(0, tint), argb(0, tint), argb(0.5F * k, tint));
			});
		}
	}
}
