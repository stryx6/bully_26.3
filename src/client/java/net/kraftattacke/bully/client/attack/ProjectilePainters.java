package net.kraftattacke.bully.client.attack;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import static net.kraftattacke.bully.client.attack.SeraphFx.*;

/** Flying things: halo disc, feather / arrow, rain feather. */
final class ProjectilePainters {
	private ProjectilePainters() {
	}

	/** Spinning flat halo ring (outer radius RADIUS, 0.15 thick) with a soft glow rim. */
	static void halo(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		float k = smooth(s.age / 2.0F) * s.tailFade(6.0F); // the tail (6 ticks, where it stopped) is the only fade
		if (k <= 0.01F) {
			return;
		}
		float r1 = s.radius, r0 = s.radius * 0.72F, h = 0.075F;
		int tint = glowTint(s.color);
		pose.pushPose();
		pose.rotateDegrees(Axis.XP, 25.0F); // tilted: edge-on at eye level a flat ring reads as a bar
		pose.rotateDegrees(Axis.YP, s.age * 24.0F);
		drawBody(c, pose, RING, s.color, s.color, (p, v, rgb) -> {
			ring(v, p, h, r0, r1, 24, 4, 0, argb(k, rgb), argb(k, rgb));
			ring(v, p, -h, r0, r1, 24, 4, 0, argb(k, rgb), argb(k, rgb));
			wall(v, p, r1, -h, h, 24, 4, 0, argb(k, rgb), argb(k, rgb));
			wall(v, p, r0, -h, h, 24, 4, 0, argb(k, rgb), argb(k, rgb));
		});
		draw(c, pose, glow(BEAM), (p, v) -> {
			ring(v, p, 0.01F, r1 - 0.1F, r1 + 0.4F, 24, 6, s.age * 0.1F, argb(0.6F * k, tint), argb(0, tint));
			ring(v, p, 0.01F, r0 - 0.35F, r0 + 0.1F, 24, 6, s.age * 0.1F, argb(0, tint), argb(0.45F * k, tint));
		});
		pose.popPose();
	}

	/** Light feather / arrow along its flight direction, tip forward, with a short glowing trail. Charged (length >= 3): thicker and brighter. */
	static void feather(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		float k = smooth(s.age / 1.5F) * s.tailFade(6.0F); // the tail (6 ticks, where it hit) is the only fade
		if (k <= 0.01F) {
			return;
		}
		boolean charged = s.length >= 3.0F;
		float len = s.length, w = len * (charged ? 0.2F : 0.16F);
		int tint = glowTint(s.color);
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, -s.yaw);
		pose.rotateDegrees(Axis.XP, s.pitch);
		pose.rotateDegrees(Axis.ZP, s.age * 8.0F); // slow roll: the vane never stays edge-on
		// local +Z is the flight direction: tip at +len/2
		Vector3f tip = new Vector3f(0, 0, len * 0.5F), tail = new Vector3f(0, 0, -len * 0.5F);
		drawBody(c, pose, FEATHER, s.color, pale(s.color, 0.25F), (p, v, rgb) -> {
			featherPlane(v, p, tip, tail, new Vector3f(w, 0, 0), argb(k, rgb));
			featherPlane(v, p, tip, tail, new Vector3f(0, w, 0), argb(k, rgb));
		});
		Vector3f localCam = new Vector3f(cam);
		// the pose is only translated to the entity before our rotations, so undoing its rotation part puts the camera into local space
		pose.last().pose().invert(new org.joml.Matrix4f()).transformDirection(localCam);
		Vector3f trailEnd = new Vector3f(0, 0, -len * (charged ? 3.0F : 2.0F));
		draw(c, pose, glow(BEAM), (p, v) -> {
			beam(v, p, tip, trailEnd, w * (charged ? 0.9F : 0.6F), localCam, 0, 1, argb((charged ? 0.8F : 0.5F) * k, tint), argb(0, tint));
			if (!dark(s.color)) {
				beam(v, p, new Vector3f(0, 0, len * 0.3F), tail, w * 0.25F, localCam, 0, 1, argb(0.9F * k, 0xFFFFFF), argb(0.2F * k, tint));
			}
		});
		pose.popPose();
	}

	/**
	 * Feather Reflection: a curved wall of upright feathers on an arc of RADIUS in front of the boss (local +Z after the yaw), about 2 * RADIUS wide
	 * and 4 high. Unfolds from the middle outward over 5 ticks. On end / break (A = 1, 4 ticks left) every feather snaps in two and the halves fly out.
	 */
	static void featherShield(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		float sh = s.end < 0 ? 0 : Mth.clamp(s.end / 4.0F, 0, 1);
		float k = envelope(s.age, s.lifetime, 2.0F, 4.0F) * (1.0F - smooth(sh));
		if (k <= 0.01F) {
			return;
		}
		int col = dark(s.color) ? 0xFFC24A : s.color, n = 13, tint = glowTint(col); // spec: always a gold wall
		float r = s.radius, h = 4.0F, base = -0.8F, spread = 1.05F; // +-60 degrees
		if (s.end >= 0 && s.end < 3.0F) { // break flash in front of the wall
			float f = s.end / 3.0F;
			Vector3f at = s.dir().mul(r).add(0, base + 2.0F, 0);
			draw(c, pose, glow(GLOW), (p, v) -> sprite(v, p, at, 2.5F * (0.6F + f), cam, 0, argb(0.8F * (1.0F - f), tint)));
		}
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, -s.yaw);
		draw(c, pose, body(FEATHER), (p, v) -> shieldFeathers(v, p, s, n, r, h, base, spread, sh, argb(k, pale(col, 0.25F)), 1.0F));
		draw(c, pose, glow(FEATHER), (p, v) -> shieldFeathers(v, p, s, n, r + 0.05F, h, base, spread, sh, argb(0.55F * k * (0.75F + 0.25F * Mth.sin(s.age * 0.6F)), tint), 0.6F));
		pose.popPose();
	}

	private static void shieldFeathers(VertexConsumer v, PoseStack.Pose p, SeraphAttackRenderer.State s, int n, float r, float h, float base, float spread, float sh, int argb, float widthScale) {
		for (int i = 0; i < n; i++) {
			float t = (i - (n - 1) * 0.5F) / ((n - 1) * 0.5F); // -1 .. 1 across the wall
			float open = smooth((s.age - 1.0F - Math.abs(t) * 3.0F) / 2.0F); // middle feathers first
			if (open <= 0.01F) {
				continue;
			}
			float a = t * spread;
			Vector3f out = new Vector3f(Mth.sin(a), 0, Mth.cos(a));
			Vector3f along = new Vector3f(out.z, 0, -out.x).mul(0.42F * widthScale);
			float fh = h * (0.8F + 0.2F * (1.0F - Math.abs(t))) * open;
			Vector3f foot = new Vector3f(out).mul(r).add(0, base, 0);
			// tip leans outward from the centre line, like a fanned wing
			Vector3f tip = new Vector3f(foot).add(new Vector3f(along).normalize(t * fh * 0.25F)).add(0, fh, 0);
			if (sh <= 0) {
				featherPlane(v, p, tip, foot, along, argb);
				continue;
			}
			// shatter: snapped in the middle, both halves fly outward, twist apart and drop
			float j = Mth.sin(i * 12.9898F + 4.1F);
			Vector3f mid = new Vector3f(tip).add(foot).mul(0.5F);
			Vector3f fly = new Vector3f(out).mul(sh * (1.8F + 0.6F * j)).add(0, sh * 0.5F - sh * sh * 2.0F, 0);
			Vector3f lift = new Vector3f(fly).add(0, sh * 0.6F, 0), twist = new Vector3f(along).normalize(j * sh * 0.9F);
			Vector3f half = new Vector3f(along).mul(1.0F - 0.5F * sh);
			featherPlane(v, p, new Vector3f(tip).add(lift).add(twist), new Vector3f(mid).add(lift), half, argb);
			featherPlane(v, p, new Vector3f(mid).add(fly), new Vector3f(foot).add(fly).sub(twist), half, argb);
		}
	}

	/**
	 * Halo Scale: hovering gold orb (radius RADIUS) with a tilted spinning halo ring. Glowing cracks grow in 4 stages as B (HP) drops from LENGTH (max HP).
	 */
	static void haloScale(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		float sh = s.end < 0 ? 0 : Mth.clamp(s.end / 5.0F, 0, 1); // B = 0: 5 ticks of shatter
		float k = envelope(s.age, s.lifetime, 4.0F, 2.0F) * (1.0F - smooth(sh * 1.6F));
		if (sh > 0) {
			shatter(s, pose, c, cam, sh);
		}
		if (k <= 0.01F) {
			return;
		}
		float r = s.radius, bob = 0.15F * Mth.sin(s.age * 0.12F + s.a * 3.0F);
		float damage = s.length > 0 ? 1.0F - Mth.clamp(s.b / s.length, 0, 1) : 0;
		int stage = Math.min(4, (int) Math.ceil(damage * 4)), gold = 0xFFC24A, tint = glowTint(gold); // gold even in black phase 3 (spec)
		float pulse = 0.85F + 0.15F * Mth.sin(s.age * 0.5F);
		Vector3f mid = new Vector3f(0, bob, 0), view = new Vector3f(cam).sub(mid);
		pose.pushPose();
		draw(c, pose, body(GLOW), (p, v) -> sprite(v, p, mid, r, view, 0, argb(k, gold)));
		draw(c, pose, glow(GLOW), (p, v) -> {
			sprite(v, p, mid, r * 1.7F * pulse, view, s.age * 0.05F, argb(0.6F * k, tint));
			sprite(v, p, mid, r * 0.55F, view, 0, argb(0.9F * k, 0xFFFFFF));
		});
		if (stage > 0) {
			// cracks in the view plane, fixed per side so they only ever grow
			Vector3f n = new Vector3f(view).normalize(), right = new Vector3f(0, 1, 0).cross(n);
			if (right.lengthSquared() < 1e-6F) {
				right.set(1, 0, 0);
			}
			right.normalize();
			Vector3f up = new Vector3f(n).cross(right).normalize(), front = new Vector3f(mid).add(new Vector3f(n).mul(r * 0.05F));
			draw(c, pose, glow(BEAM), (p, v) -> {
				java.util.Random rnd = new java.util.Random(s.a * 7919L + 17);
				for (int i = 0; i < 2 * stage; i++) {
					float ang = rnd.nextFloat() * Mth.TWO_PI;
					Vector3f at = new Vector3f(front);
					int segs = 2 + stage / 2;
					for (int j = 0; j < segs; j++) {
						ang += (rnd.nextFloat() - 0.5F) * 1.2F;
						float len = r * 0.85F / segs;
						Vector3f next = new Vector3f(at).add(new Vector3f(right).mul(Mth.cos(ang) * len)).add(new Vector3f(up).mul(Mth.sin(ang) * len));
						beam(v, p, at, next, 0.05F * (1.0F - 0.5F * j / segs), cam, 0, 1, argb(k, 0xFFFFFF), argb(0.8F * k, 0xFFFFFF));
						at = next;
					}
				}
			});
		}
		pose.translate(0.0F, bob, 0.0F);
		pose.rotateDegrees(Axis.ZP, s.a == 0 ? 20.0F : -20.0F);
		pose.rotateDegrees(Axis.YP, s.age * (s.a == 0 ? 6.0F : -6.0F));
		draw(c, pose, body(RING), (p, v) -> ring(v, p, 0, r * 1.35F * (1 + sh), r * 1.6F * (1 + sh), 24, 4, 0, argb(k, gold), argb(k, gold)));
		draw(c, pose, glow(BEAM), (p, v) -> ring(v, p, 0.01F, r * 1.25F * (1 + sh), r * 1.75F * (1 + sh), 24, 6, s.age * 0.1F, argb(0.5F * k, tint), argb(0, tint)));
		pose.popPose();
	}

	/** Halo Scale shatter (sh 0 -> 1): bright burst and 12 gold shards that tumble outward and drop. */
	private static void shatter(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam, float sh) {
		float r = s.radius, fade = 1.0F - smooth(sh);
		int gold = 0xFFC24A, tint = glowTint(gold);
		draw(c, pose, glow(GLOW), (p, v) -> sprite(v, p, new Vector3f(), r * (1.5F + 3.0F * sh), cam, 0, argb(0.9F * (1.0F - sh), tint)));
		draw(c, pose, body(BEAM), (p, v) -> {
			java.util.Random rnd = new java.util.Random(s.a * 104729L + 3);
			for (int i = 0; i < 12; i++) {
				Vector3f dir = new Vector3f(rnd.nextFloat() - 0.5F, rnd.nextFloat() - 0.3F, rnd.nextFloat() - 0.5F).normalize();
				Vector3f at = new Vector3f(dir).mul(r * 0.5F + sh * (2.5F + rnd.nextFloat() * 2.0F)).add(0, -sh * sh * 1.5F, 0);
				float size = r * (0.3F + 0.25F * rnd.nextFloat()) * (1.0F - 0.4F * sh), spin = sh * (3.0F + 4.0F * rnd.nextFloat());
				Vector3f a = new Vector3f(dir).cross(0, 1, 0).normalize().rotateAxis(spin, dir.x, dir.y, dir.z).mul(size);
				Vector3f b = new Vector3f(dir).cross(a).normalize(size * 0.8F);
				// triangle shard (quad with a doubled corner), UVs on the beam texture's solid core
				quad(v, p, new Vector3f(at).add(a), new Vector3f(at).add(b), new Vector3f(at).sub(a).sub(b), new Vector3f(at).sub(a).sub(b),
						0, 0.4F, 1, 0.6F, argb(fade, i % 3 == 0 ? pale(gold, 0.5F) : gold));
			}
		});
	}

	/** One feather plane: texture V runs tip (0) to quill (1), U across. */
	private static void featherPlane(VertexConsumer v, PoseStack.Pose p, Vector3f tip, Vector3f tail, Vector3f half, int argb) {
		quad(v, p, new Vector3f(tip).sub(half), new Vector3f(tip).add(half), new Vector3f(tail).add(half), new Vector3f(tail).sub(half), 0, 0, 1, 1, argb);
	}

	/** Rain feather: falls from LENGTH above the mark onto it until A (strike tick), ground ring grows meanwhile, then a short flash. */
	static void rainFeather(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		float strike = s.a > 0 ? s.a : 16.0F;
		float f = Mth.clamp(s.age / strike, 0, 1);
		float height = s.length * (1.0F - f * f);
		int tint = glowTint(s.color);
		// ground mark: thin ring that closes in on the radius, brighter toward the strike
		float mark = envelope(s.age, strike + 1.0F, 3.0F, 1.0F);
		if (mark > 0.01F) {
			float r = s.radius * (1.3F - 0.3F * f);
			draw(c, pose, body(BEAM), (p, v) -> ring(v, p, 0.03F, r - 0.12F, r + 0.12F, 32, 8, 0, argb(0.5F * mark, s.color), argb(0.5F * mark, s.color)));
			draw(c, pose, glow(BEAM), (p, v) -> ring(v, p, 0.04F, r - 0.06F, r + 0.06F, 32, 8, 0, argb((0.35F + 0.5F * f) * mark, tint), argb((0.35F + 0.5F * f) * mark, tint))); // always lit: a black ring vanishes on dark floors
		}
		if (s.age < strike) {
			float len = 1.8F, w = 0.32F;
			float k = smooth(s.age / 2.0F);
			pose.pushPose();
			pose.translate(0.0F, height + len * 0.5F, 0.0F);
			pose.rotateDegrees(Axis.YP, s.age * 20.0F);
			Vector3f tip = new Vector3f(0, -len * 0.5F, 0), tail = new Vector3f(0, len * 0.5F, 0);
			drawBody(c, pose, FEATHER, s.color, pale(s.color, 0.25F), (p, v, rgb) -> {
				featherPlane(v, p, tip, tail, new Vector3f(w, 0, 0), argb(k, rgb));
				featherPlane(v, p, tip, tail, new Vector3f(0, 0, w), argb(k, rgb));
			});
			draw(c, pose, glow(BEAM), (p, v) -> beam(v, p, tip, new Vector3f(0, 3.0F, 0), 0.16F, new Vector3f(cam).sub(0, height, 0), 0, 1, argb(0.6F * k, tint), argb(0, tint)));
			pose.popPose();
			return;
		}
		// strike flash: expanding glow disc and a short upward burst
		float t = (s.age - strike) / Math.max(1.0F, s.lifetime - strike);
		float k = 1.0F - smooth(t);
		if (k <= 0.01F) {
			return;
		}
		float r = s.radius * (0.6F + 0.6F * smooth(t));
		draw(c, pose, glow(GLOW), (p, v) -> {
			ring(v, p, 0.05F, 0.0F, r, 24, 1, 0, argb(0.8F * k, tint), argb(0, tint));
			sprite(v, p, new Vector3f(0, 0.6F, 0), r * 0.8F, cam, 0, argb(0.7F * k, 0xFFFFFF));
		});
		draw(c, pose, body(BEAM), (p, v) -> ring(v, p, 0.04F, r * 0.85F, r, 32, 8, 0, argb(0.6F * k, s.color), argb(0, s.color)));
	}
}
