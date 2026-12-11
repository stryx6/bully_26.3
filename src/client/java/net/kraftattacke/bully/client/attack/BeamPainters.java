package net.kraftattacke.bully.client.attack;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import static net.kraftattacke.bully.client.attack.SeraphFx.*;

/** Beams and lines: halo laser, light chain. */
final class BeamPainters {
	private BeamPainters() {
	}

	/** Chain of light links from the boss to its target; shoots out over 3 ticks, tightens and flashes at the bite (last 2 ticks). */
	static void chain(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		Vector3f to = s.target != null ? s.target : s.dir().mul(s.length);
		float len = to.length();
		if (len < 0.3F) {
			return;
		}
		float k = envelope(s.age, s.lifetime, 1.0F, 1.5F);
		float reach = smooth(s.age / 3.0F);
		float bite = smooth((s.age - (s.lifetime - 2.0F)) / 1.0F);
		boolean judgment = s.b == 1; // Judgement Chain: thicker links in crystal gold
		float sz = judgment ? 1.5F : 1.0F, step = 0.6F * sz;
		int col = judgment ? 0xFFD23C : s.color, tint = glowTint(col);
		Vector3f dir = new Vector3f(to).div(len);
		Vector3f side = dir.cross(0, 1, 0, new Vector3f());
		if (side.lengthSquared() < 1e-4F) {
			side.set(1, 0, 0);
		}
		side.normalize();
		Vector3f up = new Vector3f(side).cross(dir).normalize();
		int links = Math.max(1, (int) (len * reach / step));
		float sag = 0.6F * (1.0F - bite) * Mth.clamp(len / 12.0F, 0, 1);
		drawBody(c, pose, LINK, col, pale(col, 0.2F), (p, v, rgb) -> {
			for (int i = 0; i < links; i++) {
				float t = (i + 0.5F) * step / len;
				Vector3f m = new Vector3f(to).mul(t).add(new Vector3f(up).mul(-sag * 4 * t * (1 - t) + 0.05F * Mth.sin(s.age * 1.7F + i)));
				Vector3f along = new Vector3f(dir).mul(0.36F * sz), across = new Vector3f(i % 2 == 0 ? up : side).mul(0.2F * sz);
				quad(v, p, new Vector3f(m).sub(along).sub(across), new Vector3f(m).add(along).sub(across), new Vector3f(m).add(along).add(across),
						new Vector3f(m).sub(along).add(across), 0, 1, 1, 0, argb(k, rgb));
			}
		});
		Vector3f end = new Vector3f(to).mul(reach);
		draw(c, pose, glow(BEAM), (p, v) -> {
			beam(v, p, new Vector3f(), end, (0.22F + 0.2F * bite) * sz, cam, -s.age * 0.5F, len / 2 - s.age * 0.5F, argb(0.45F * k, tint), argb((0.45F + 0.5F * bite) * k, tint));
			if (bite > 0.01F) {
				sprite(v, p, to, 0.9F + 0.6F * bite, cam, s.age, argb(0.9F * bite * k, 0xFFFFFF));
			}
		});
	}

	/** Laser timing (SeraphLaserEntity): warning line until 30, beam 30-38. */
	private static final float BEAM_FROM = 30.0F;

	static void laser(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		Vector3f from = new Vector3f();
		Vector3f to = s.dir().mul(s.length);
		float scroll = s.age * 0.35F, rep = s.length / 3.0F;
		int tint = glowTint(s.color);
		// warning: thin pulsing sight line, gone just after the beam is up
		float warn = envelope(s.age, BEAM_FROM + 1.5F, 5.0F, 2.5F) * (0.7F + 0.3F * Mth.sin(s.age * 0.9F));
		if (warn > 0.01F) {
			draw(c, pose, body(BEAM), (p, v) -> beam(v, p, from, to, 0.08F, cam, -scroll, rep - scroll, argb(0.55F * warn, s.color), argb(0.2F * warn, s.color)));
			draw(c, pose, glow(BEAM), (p, v) -> {
				beam(v, p, from, to, 0.035F, cam, 0, rep, argb(0.9F * warn, 0xFFFFFF), argb(0.3F * warn, tint));
				sprite(v, p, from, 0.45F, cam, s.age * 0.2F, argb(0.8F * warn, tint));
			});
		}
		// beam: grows in over 2 ticks, fades out over the last 2.5
		float t = s.age - BEAM_FROM;
		if (t <= 0) {
			return;
		}
		float k = smooth(t / 2.0F) * s.tailFade(8.0F); // fade only in the tail (8 ticks after the hit window): a lifetime fade blinked out before the tail flag arrived
		if (k <= 0.01F) {
			return;
		}
		float w = s.radius * (0.4F + 0.6F * smooth(t / 2.0F)) * (1.0F + 0.06F * Mth.sin(s.age * 2.3F));
		// body in the phase colour, then a light core as its own translucent layer: additive white vanishes against a daylight sky
		boolean dark = dark(s.color);
		drawBody(c, pose, BEAM, s.color, s.color, (p, v, rgb) -> beam(v, p, from, to, w, cam, -scroll * 2, rep - scroll * 2, argb(0.95F * k, rgb), argb(0.8F * k, rgb)));
		if (!dark) { // black phase: the core stays black, the gold rim carries the light
			draw(c, pose, body(BEAM), (p, v) -> beam(v, p, from, to, w * 0.4F, cam, -scroll * 3, rep - scroll * 3, argb(k, pale(s.color, 0.85F)), argb(0.9F * k, pale(s.color, 0.85F))));
		}
		draw(c, pose, glow(BEAM), (p, v) -> {
			if (!dark) { // black phase: no haze over the beam, it washed the black core to brown; the rim is the light
				beam(v, p, from, to, w * 1.45F, cam, -scroll, rep - scroll, argb(0.18F * k, tint), argb(0.1F * k, tint));
				beam(v, p, from, to, w * 0.22F, cam, -scroll * 3, rep - scroll * 3, argb(0.8F * k, 0xFFFFFF), argb(0.6F * k, 0xFFFFFF));
			}
		});
		draw(c, pose, glow(GLOW), (p, v) -> {
			sprite(v, p, from, w * 1.7F, cam, s.age * 0.3F, argb(0.9F * k, tint));
			sprite(v, p, to, w * 1.4F, cam, -s.age * 0.4F, argb(0.7F * k, tint));
		});
	}
}
