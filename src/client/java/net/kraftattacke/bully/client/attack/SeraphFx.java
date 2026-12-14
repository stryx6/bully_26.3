package net.kraftattacke.bully.client.attack;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.kraftattacke.bully.Bully;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * Render types, textures and geometry of the Fallen Seraph attack entities.
 * Every effect has two layers: BODY (translucent, full bright, tinted with the phase colour, reads in daylight and for the black phase 3)
 * and GLOW (additive, pale core: the light). All faces are emitted both ways, so no render type culling matters.
 */
public final class SeraphFx {
	public static final Identifier BEAM = tex("beam"), GLOW = tex("glow"), FEATHER = tex("feather"), BLADE = tex("blade"), SWORD = tex("sword"), RING = tex("ring"),
			LINK = tex("link");
	static final int FULL_BRIGHT = 0xF000F0;

	private SeraphFx() {
	}

	private static Identifier tex(String name) {
		return Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/entity/seraph_fx/" + name + ".png");
	}

	public static RenderType body(Identifier texture) {
		// translucent without depth write: stacked coplanar layers (double-sided faces, core over body) z-fought into a stipple with entityTranslucent
		return RenderTypes.beaconBeam(texture, true);
	}

	/** Additive and full bright (vanilla "eyes" pipeline). */
	public static RenderType glow(Identifier texture) {
		return RenderTypes.eyes(texture);
	}

	public static void draw(SubmitNodeCollector collector, PoseStack pose, RenderType type, SubmitNodeCollector.CustomGeometryRenderer geometry) {
		collector.submitCustomGeometry(pose, type, geometry);
	}

	/** Body geometry in one colour (alpha is the painter's). */
	@FunctionalInterface
	public interface Tinted {
		void paint(PoseStack.Pose p, VertexConsumer v, int rgb);
	}

	/**
	 * The body layer of `texture` (one of beam, blade, feather, link, ring). Gold / grey phases: one translucent layer in bodyRgb.
	 * Black phase: a black core (texture without its edge pixels) plus an additive crystal gold rim (only the edge pixels): readable on any floor or sky.
	 */
	public static void drawBody(SubmitNodeCollector c, PoseStack pose, Identifier texture, int phaseColor, int bodyRgb, Tinted g) {
		if (!dark(phaseColor)) {
			draw(c, pose, body(texture), (p, v) -> g.paint(p, v, bodyRgb));
			return;
		}
		draw(c, pose, body(variant(texture, "_core")), (p, v) -> g.paint(p, v, phaseColor));
		draw(c, pose, glow(variant(texture, "_rim")), (p, v) -> g.paint(p, v, RIM));
	}

	private static Identifier variant(Identifier texture, String suffix) {
		return Identifier.fromNamespaceAndPath(texture.getNamespace(), texture.getPath().replace(".png", suffix + ".png"));
	}

	// ------------------------------------------------------------------ colours and timing

	/** 0 -> 1 over `in` ticks from age 0, 1 -> 0 over the last `out` ticks before `end` (reaches 0 at end). Smooth step both ways. */
	public static float envelope(float age, float end, float in, float out) {
		float a = in <= 0 ? 1 : Mth.clamp(age / in, 0, 1);
		float b = out <= 0 ? 1 : Mth.clamp((end - age) / out, 0, 1);
		return smooth(a) * smooth(b);
	}

	public static float smooth(float t) {
		t = Mth.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	public static int argb(float alpha, int rgb) {
		return (Mth.clamp(Math.round(alpha * 255), 0, 255) << 24) | (rgb & 0xFFFFFF);
	}

	/** rgb mixed toward white by t (0 = rgb, 1 = white). Pale cores of the glow layer: additive black would be invisible. */
	public static int pale(int rgb, float t) {
		int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
		return (Math.round(r + (255 - r) * t) << 16) | (Math.round(g + (255 - g) * t) << 8) | Math.round(b + (255 - b) * t);
	}

	/** Crystal gold: the light of the black phase 3 (rims, glows). */
	public static final int RIM = 0xFFD23C;

	/** Black phase colour: drawn as black core with a gold rim (drawBody), its glows in crystal gold. */
	public static boolean dark(int rgb) {
		int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
		return Math.max(r, Math.max(g, b)) < 0x80;
	}

	/** Glow tint for a phase colour: gold stays warm, black gets crystal gold (a cold white vanished against grey floors and the sky). */
	public static int glowTint(int rgb) {
		return dark(rgb) ? RIM : pale(rgb, 0.45F);
	}

	// ------------------------------------------------------------------ geometry

	public static void vertex(VertexConsumer v, PoseStack.Pose p, float x, float y, float z, float u, float w, int argb) {
		v.addVertex(p, x, y, z)
				.setColor((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, (argb >>> 24) & 255)
				.setUv(u, w)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(FULL_BRIGHT)
				.setNormal(p, 0, 1, 0);
	}

	public static void vertex(VertexConsumer v, PoseStack.Pose p, Vector3f a, float u, float w, int argb) {
		vertex(v, p, a.x, a.y, a.z, u, w, argb);
	}

	/** Double-sided quad a b c d, UVs (u0, v0) at a/b side... given per corner. */
	public static void quad(VertexConsumer v, PoseStack.Pose p, Vector3f a, Vector3f b, Vector3f c, Vector3f d,
			float u0, float v0, float u1, float v1, int ca, int cb, int cc, int cd) {
		vertex(v, p, a, u0, v0, ca);
		vertex(v, p, b, u1, v0, cb);
		vertex(v, p, c, u1, v1, cc);
		vertex(v, p, d, u0, v1, cd);
		vertex(v, p, d, u0, v1, cd);
		vertex(v, p, c, u1, v1, cc);
		vertex(v, p, b, u1, v0, cb);
		vertex(v, p, a, u0, v0, ca);
	}

	public static void quad(VertexConsumer v, PoseStack.Pose p, Vector3f a, Vector3f b, Vector3f c, Vector3f d, float u0, float v0, float u1, float v1, int argb) {
		quad(v, p, a, b, c, d, u0, v0, u1, v1, argb, argb, argb, argb);
	}

	/**
	 * Strip from a to b that always faces the camera (billboarded around its axis), half width w. U runs along (u0 at a, u1 at b),
	 * V across (0 one edge, 1 the other): the beam texture's soft edges.
	 */
	public static void beam(VertexConsumer v, PoseStack.Pose p, Vector3f a, Vector3f b, float w, Vector3f cam, float u0, float u1, int colA, int colB) {
		Vector3f axis = new Vector3f(b).sub(a);
		Vector3f mid = new Vector3f(a).add(b).mul(0.5F);
		Vector3f side = axis.cross(new Vector3f(cam).sub(mid), new Vector3f());
		if (side.lengthSquared() < 1e-8F) {
			side.set(1, 0, 0);
		}
		side.normalize(w);
		quad(v, p, new Vector3f(a).sub(side), new Vector3f(b).sub(side), new Vector3f(b).add(side), new Vector3f(a).add(side), u0, 0, u1, 1, colA, colB, colB, colA);
	}

	/** Square sprite at c facing the camera, half size s, rotated by spin (radians) in the view plane. */
	public static void sprite(VertexConsumer v, PoseStack.Pose p, Vector3f c, float s, Vector3f cam, float spin, int argb) {
		Vector3f n = new Vector3f(cam).sub(c);
		if (n.lengthSquared() < 1e-8F) {
			n.set(0, 0, 1);
		}
		n.normalize();
		Vector3f r = new Vector3f(0, 1, 0).cross(n);
		if (r.lengthSquared() < 1e-6F) {
			r.set(1, 0, 0);
		}
		r.normalize();
		Vector3f u = new Vector3f(n).cross(r).normalize();
		float cs = Mth.cos(spin) * s, sn = Mth.sin(spin) * s;
		Vector3f x = new Vector3f(r).mul(cs).add(new Vector3f(u).mul(sn));
		Vector3f y = new Vector3f(u).mul(cs).sub(new Vector3f(r).mul(sn));
		quad(v, p, new Vector3f(c).sub(x).sub(y), new Vector3f(c).add(x).sub(y), new Vector3f(c).add(x).add(y), new Vector3f(c).sub(x).add(y), 0, 1, 1, 0, argb);
	}

	/**
	 * Flat annulus in the XZ plane at height y, from radius r0 (colour c0) to r1 (c1), `seg` segments.
	 * U runs around (uRepeat times, shifted by uOffset), V from inner (0) to outer (1).
	 */
	public static void ring(VertexConsumer v, PoseStack.Pose p, float y, float r0, float r1, int seg, float uRepeat, float uOffset, int c0, int c1) {
		for (int i = 0; i < seg; i++) {
			float t0 = (float) i / seg, t1 = (float) (i + 1) / seg;
			float a0 = t0 * Mth.TWO_PI, a1 = t1 * Mth.TWO_PI;
			float x0 = Mth.cos(a0), z0 = Mth.sin(a0), x1 = Mth.cos(a1), z1 = Mth.sin(a1);
			float u0 = t0 * uRepeat + uOffset, u1 = t1 * uRepeat + uOffset;
			quad(v, p, new Vector3f(x0 * r0, y, z0 * r0), new Vector3f(x1 * r0, y, z1 * r0), new Vector3f(x1 * r1, y, z1 * r1), new Vector3f(x0 * r1, y, z0 * r1),
					u0, 0, u1, 1, c0, c0, c1, c1);
		}
	}

	/** Upright cylinder wall around the Y axis from y0 (colour c0) to y1 (c1), radius r. U around, V from y0 (1) to y1 (0). */
	public static void wall(VertexConsumer v, PoseStack.Pose p, float r, float y0, float y1, int seg, float uRepeat, float uOffset, int c0, int c1) {
		for (int i = 0; i < seg; i++) {
			float t0 = (float) i / seg, t1 = (float) (i + 1) / seg;
			float a0 = t0 * Mth.TWO_PI, a1 = t1 * Mth.TWO_PI;
			float x0 = Mth.cos(a0) * r, z0 = Mth.sin(a0) * r, x1 = Mth.cos(a1) * r, z1 = Mth.sin(a1) * r;
			quad(v, p, new Vector3f(x0, y0, z0), new Vector3f(x1, y0, z1), new Vector3f(x1, y1, z1), new Vector3f(x0, y1, z0),
					t0 * uRepeat + uOffset, 1, t1 * uRepeat + uOffset, 0, c0, c0, c1, c1);
		}
	}
}
