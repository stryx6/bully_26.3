package net.kraftattacke.bully.client.attack;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.kraftattacke.bully.client.vfx.BossUltimateFx;
import net.kraftattacke.bully.client.vfx.LightBladeModel;
import java.util.Random;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import static net.kraftattacke.bully.client.attack.SeraphFx.*;

/** Ground zones and big set pieces: judgment, nova, shockwave, collapse. */
final class ZonePainters {
	private ZonePainters() {
	}

	// SeraphJudgmentEntity timing
	private static final float J_WARN = 35, J_FALL = 45, J_FADE = 105;

	/** Pillar + rotating ground ring, the giant sword falls (35-45), sticks with spreading cracks, dissolves from 105. */
	static void judgment(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		int tint = glowTint(s.color);
		float r = s.radius;
		float end = smooth((s.lifetime - s.age) / 20.0F); // everything fades over the last 20 ticks
		// seal, sword and strike are drawn by the effect layer
		BossUltimateFx.judgment(s.x, s.y, s.z, s.age, r, s.lifetime, LightBladeModel.isFallen(s.color));
		// cracks: same pattern from the seed (A), grow to 14 blocks over 20 ticks after the impact
		if (s.age >= J_FALL) {
			float grow = smooth((s.age - J_FALL) / 20.0F);
			float k = (1.0F - smooth((s.age - J_FADE) / 15.0F)) * end;
			if (k > 0.01F) {
				// both layers replay the same seed so the glow sits exactly on the dark crack
				draw(c, pose, body(BEAM), (p, v) -> cracks(v, p, new Random(s.a), 14.0F * grow, 0.22F, argb(0.9F * k, 0x16130F)));
				draw(c, pose, glow(BEAM), (p, v) -> cracks(v, p, new Random(s.a), 14.0F * grow, 0.08F, argb(0.8F * k, tint)));
			}
		}
	}

	/** Jagged ground cracks: 9 main lines with a few branches, deterministic from the random. */
	static void cracks(VertexConsumer v, PoseStack.Pose p, Random rnd, float reach, float w, int argb) {
		if (reach < 0.2F) {
			return;
		}
		for (int i = 0; i < 9; i++) {
			float a = i * Mth.TWO_PI / 9 + (rnd.nextFloat() - 0.5F) * 0.5F;
			float len = reach * (0.6F + 0.4F * rnd.nextFloat());
			crackLine(v, p, rnd, Mth.cos(a) * 0.5F, Mth.sin(a) * 0.5F, a, len, w, argb, 2);
		}
	}

	private static void crackLine(VertexConsumer v, PoseStack.Pose p, Random rnd, float x, float z, float a, float len, float w, int argb, int depth) {
		int steps = Math.max(2, (int) (len / 1.2F));
		for (int j = 0; j < steps; j++) {
			a += (rnd.nextFloat() - 0.5F) * 0.7F;
			float nx = x + Mth.cos(a) * len / steps, nz = z + Mth.sin(a) * len / steps;
			float ww = w * (1.0F - 0.6F * j / steps);
			Vector3f sd = new Vector3f(-(nz - z), 0, nx - x).normalize(ww);
			quad(v, p, new Vector3f(x, 0.04F, z).sub(sd), new Vector3f(nx, 0.04F, nz).sub(sd), new Vector3f(nx, 0.04F, nz).add(sd), new Vector3f(x, 0.04F, z).add(sd), 0, 0, 1, 1, argb);
			if (depth > 0 && rnd.nextFloat() < 0.3F) {
				crackLine(v, p, rnd, nx, nz, a + (rnd.nextBoolean() ? 0.8F : -0.8F), len * 0.35F, w * 0.7F, argb, depth - 1);
			}
			x = nx;
			z = nz;
		}
	}

	/** Ground wave: band 3 wide and 0.4 high at radius age * 1.5 (the synced value, smooth on the client), fades near its 70 block end. */
	static void nova(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		BossUltimateFx.nova(s.x, s.y, s.z, s.age);
		float r = Math.min(70.0F, s.age * 1.5F);
		float k = smooth(s.age / 2.0F) * smooth((70.0F - r) / 10.0F);
		if (k <= 0.01F || r < 0.5F) {
			return;
		}
		int tint = glowTint(s.color), seg = Mth.clamp((int) (r * 2.5F), 24, 160);
		float h = s.length > 0 ? s.length : 0.4F;
		float r0 = Math.max(0, r - 1.5F), r1 = r + 1.5F;
		draw(c, pose, body(BEAM), (p, v) -> {
			ring(v, p, 0.05F, r0, r1, seg, r / 2, 0, argb(0, s.color), argb(0.75F * k, s.color));
			wall(v, p, r1, 0.0F, h, seg, r / 2, -s.age * 0.2F, argb(0.85F * k, s.color), argb(0.0F, s.color));
		});
		draw(c, pose, glow(BEAM), (p, v) -> {
			wall(v, p, r1 - 0.05F, 0.0F, h * 2.2F, seg, r / 2, s.age * 0.3F, argb(0.8F * k, tint), argb(0, tint));
			ring(v, p, 0.06F, r1 - 0.3F, r1 + 0.05F, seg, r / 2, 0, argb(0.0F, tint), argb(0.9F * k, 0xFFFFFF));
		});
	}

	/** Expanding shockwave ring (sweep / dive / collapse, A = kind) over its lifetime: flash disc + bright front + dust band behind it. */
	static void shockwave(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		if (s.a == net.kraftattacke.bully.entity.attack.SeraphShockwaveEntity.RING) {
			RingFx.paint(s);
			return;
		}
		float t = Mth.clamp(s.age / Math.max(1, s.lifetime), 0, 1);
		float k = 1.0F - smooth(t);
		if (k <= 0.01F) {
			return;
		}
		if (s.a != 2) {
			return; // the wing sweep and the dive are drawn by BossLandingFx
		}
		boolean big = s.a == 2;
		if (big) {
			BossUltimateFx.collapseBlast(s.x, s.y, s.z, s.age, s.radius, s.lifetime);
		}
		int tint = glowTint(s.color);
		float r = s.radius * (0.25F + 0.75F * (1.0F - (1.0F - t) * (1.0F - t)));
		float band = big ? 2.5F : 1.2F;
		int seg = big ? 96 : 48;
		draw(c, pose, body(BEAM), (p, v) -> {
			ring(v, p, 0.06F, Math.max(0, r - band), r, seg, r, 0, argb(0, s.color), argb(0.7F * k, s.color));
			wall(v, p, r, 0, (big ? 1.6F : 0.8F) * k, seg, r, 0, argb(0.6F * k, s.color), argb(0, s.color));
		});
		draw(c, pose, glow(BEAM), (p, v) -> ring(v, p, 0.07F, r - 0.35F, r + 0.1F, seg, r, 0, argb(0, tint), argb(0.9F * k, tint)));
		float flash = 1.0F - smooth(t * 3.0F);
		if (flash > 0.01F) {
			draw(c, pose, glow(GLOW), (p, v) -> ring(v, p, 0.08F, 0, r * 0.8F, 32, 1, 0, argb(0.7F * flash, 0xFFFFFF), argb(0, tint)));
		}
	}

	/** Collapse: black hole (radius 1.6 -> 3 over the lifetime) with a pale event-horizon rim and a spinning accretion ring of radius 10. */
	/** Collapse centre above the entity (boss +1.5): about over the boss head. */
	private static final float LIFT = 3.5F;

	static void collapse(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		float k = envelope(s.age, s.lifetime, 8.0F, 3.0F);
		if (k <= 0.01F) {
			return;
		}
		BossUltimateFx.collapse(s.x, s.y, s.z, s.age, s.lifetime, s.radius);
		float grow = s.age / Math.max(1, s.lifetime);
		float hole = 1.6F + 1.4F * smooth(grow);
		int rim = glowTint(s.color);
		// above the boss: at its chest (entity +1.5) the boss covered the black core
		pose.pushPose();
		pose.translate(0.0F, LIFT, 0.0F);
		Vector3f view = new Vector3f(cam).sub(0, LIFT, 0);
		// facing the camera: a solid black disc and a glow band only outside it (a glow blob over the core washed the black out to gold)
		pose.pushPose();
		pose.rotate(new org.joml.Quaternionf().rotationTo(0, 1, 0, view.x, view.y, view.z));
		draw(c, pose, body(RING), (p, v) -> ring(v, p, 0, 0, hole * 1.1F, 32, 1, 0, argb(k, 0x050405), argb(k, 0x050405)));
		draw(c, pose, glow(BEAM), (p, v) -> ring(v, p, 0, hole * 1.08F, hole * 2.1F, 32, 4, s.age * 0.05F, argb(0.85F * k, rim), argb(0, rim)));
		pose.popPose();
		pose.pushPose();
		pose.rotateDegrees(Axis.XP, 12.0F);
		pose.rotateDegrees(Axis.YP, s.age * 6.0F);
		float ar = 10.0F * (1.0F - 0.35F * grow);
		draw(c, pose, body(BEAM), (p, v) -> ring(v, p, 0, hole * 1.3F, ar, 64, 10, 0, argb(0.75F * k, s.color), argb(0, s.color)));
		draw(c, pose, glow(BEAM), (p, v) -> {
			ring(v, p, 0.01F, hole * 1.15F, hole * 1.9F, 48, 6, s.age * 0.1F, argb(0.9F * k, rim), argb(0, rim));
			// inward streaks
			for (int i = 0; i < 12; i++) {
				float a = i * Mth.TWO_PI / 12 + s.age * 0.02F;
				float phase = ((s.age * 0.04F + i * 0.37F) % 1.0F);
				float far = ar * (1.0F - phase), near = Math.max(hole * 1.3F, far - 2.5F);
				Vector3f d = new Vector3f(Mth.cos(a), 0, Mth.sin(a));
				Vector3f sd = new Vector3f(-d.z, 0, d.x).mul(0.08F);
				quad(v, p, new Vector3f(d).mul(far).sub(sd), new Vector3f(d).mul(near).sub(sd), new Vector3f(d).mul(near).add(sd), new Vector3f(d).mul(far).add(sd), 0, 0, 1, 1,
						argb(0, rim), argb(0.7F * k * phase, rim), argb(0.7F * k * phase, rim), argb(0, rim));
			}
		});
		pose.popPose();
		pose.popPose();
	}
}
