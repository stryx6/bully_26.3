package net.kraftattacke.bully.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.kraftattacke.bully.entity.SeraphState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;
import org.joml.Vector3f;

/**
 * The gold diamond (white edges) the Fallen Seraph is sealed in: translucent faces plus glowing edges. Static: no bob, no spin, world-aligned whatever the
 * boss does. Drawn by SeraphAltarRenderer before the summon and by VaelithRenderer for the first ticks of the spawn (the server pins the boss
 * to the same spot then), so the handover does not jump.
 */
final class SealedCrystal {
	/** Boss feet above the altar block's bottom: altar top (1) + VaelithEntity CRYSTAL_HEIGHT (10). */
	static final double FEET_ABOVE_ALTAR = 11.0;
	/** Crystal centre above the boss feet (the curled-up boss sits in the middle). */
	static final float CENTER_ABOVE_FEET = 1.1F;
	/** Spawn ticks the crystal stays whole (VaelithEntity CRYSTAL_END). */
	static final int SPAWN_CRYSTAL_TICKS = 50;
	/** The "sealed" clip: started at tick 0, so it plays on ageInTicks and loops. */
	static final AnimationState LOOP = new AnimationState();

	private static final float EDGE = 0.045F;
	private static final int SIDES = 4;
	private static final Identifier WHITE = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/entity/seraph_crystal.png");
	private static final int FULL_BRIGHT = 0xF000F0;
	/**
	 * The cluster around the curled-up boss (origin = crystal centre): {angle around Y (deg), tilt from up (deg), base height, base offset from the axis,
	 * radius, body length, tip length}. First one is the core column the boss sits in, the rest grow out of its foot; tilt > 90 hangs down.
	 */
	private static final float[][] SHARDS = {
		{90, 0, 0, 0.2F, 3.7F, 0, 5.0F}}; // one diamond just big enough for the curled-up boss, halo and wing tips, 0.6 forward (+z) over the crossed wing tips: square waist at the centre (corners on the diagonals), no body, points 5 up and 5 down (10 tall)
	/** Per shard: base ring, top ring (SIDES each), then the upper and the lower point. */
	private static final Vector3f[][] PRISMS = new Vector3f[SHARDS.length][];

	static {
		for (int s = 0; s < SHARDS.length; s++) {
			float[] d = SHARDS[s];
			float yaw = (float) Math.toRadians(d[0]), tilt = (float) Math.toRadians(d[1]);
			Vector3f out = new Vector3f((float) Math.cos(yaw), 0, (float) Math.sin(yaw));
			Vector3f axis = new Vector3f(out).mul((float) Math.sin(tilt)).add(0, (float) Math.cos(tilt), 0).normalize();
			Vector3f base = new Vector3f(out).mul(d[3]).add(0, d[2], 0);
			Vector3f u = Math.abs(axis.y) > 0.99F ? new Vector3f(1, 0, 0) : new Vector3f(axis).cross(0, 1, 0).normalize();
			Vector3f w = new Vector3f(axis).cross(u).normalize();
			Vector3f[] v = new Vector3f[SIDES * 2 + 2];
			for (int i = 0; i < SIDES; i++) {
				float a = (float) ((i + 0.5) * 2 * Math.PI / SIDES) + s; // each shard turned a little: no two faces line up
				Vector3f r = new Vector3f(u).mul((float) Math.cos(a) * d[4]).add(new Vector3f(w).mul((float) Math.sin(a) * d[4]));
				v[i] = new Vector3f(base).add(r);
				v[SIDES + i] = new Vector3f(base).add(r).add(new Vector3f(axis).mul(d[5]));
			}
			v[SIDES * 2] = new Vector3f(base).add(new Vector3f(axis).mul(d[5] + d[6]));
			v[SIDES * 2 + 1] = new Vector3f(base).sub(new Vector3f(axis).mul(d[6])); // lower point as long as the upper one: a true diamond
			PRISMS[s] = v;
		}
	}

	static {
		LOOP.start(0);
	}

	private SealedCrystal() {
	}

	/** True while the freshly summoned boss is still inside the crystal (the client counts the spawn from the entity's first tick). */
	static boolean holdsBoss(VaelithEntity entity) {
		return entity.getAttackState() == SeraphState.SPAWN && entity.tickCount < SPAWN_CRYSTAL_TICKS;
	}

	/** Submits the crystal centred on the pose origin. */
	static void submit(PoseStack pose, SubmitNodeCollector collector, float time) {
		pose.pushPose();
		collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(WHITE), (p, v) -> {
			for (Vector3f[] s : PRISMS) {
				Vector3f top = s[SIDES * 2], bottom = s[SIDES * 2 + 1];
				for (int i = 0; i < SIDES; i++) {
					int j = (i + 1) % SIDES;
					if (s[i].distanceSquared(s[SIDES + i]) > 0) { // a body-less diamond has no side faces
						side(v, p, s[i], s[j], s[SIDES + j], s[SIDES + i]);
					}
					// the gold, gloss streaks and glints live in the texture (gen_crystal_tex.js); the vertex colour only shades each facet
					// by how it faces a fixed light, so neighbouring facets differ like a cut gem
					face(v, p, top, s[SIDES + i], s[SIDES + j], shine(0xC8C8C8, top, s[SIDES + i], s[SIDES + j]), 0xFFFFFF, 200, 190);
					face(v, p, bottom, s[j], s[i], shine(0xB4B4B4, bottom, s[j], s[i]), 0xE6E6E6, 210, 200);
				}
			}
		});
		collector.submitCustomGeometry(pose, RenderTypes.lightning(), (p, v) -> {
			for (Vector3f[] s : PRISMS) {
				for (int i = 0; i < SIDES; i++) {
					edge(v, p, s[i], s[SIDES + i]);
					edge(v, p, s[SIDES + i], s[SIDES * 2]);
					edge(v, p, s[i], s[SIDES * 2 + 1]);
					edge(v, p, s[i], s[(i + 1) % SIDES]);
				}
			}
		});
		pose.popPose();
	}

	private static final Vector3f LIGHT = new Vector3f(-0.5F, 0.7F, 0.5F).normalize();

	/** Facet colour blended towards near-white by how squarely the facet faces LIGHT (cubed: a sharp highlight, not a flat tint). */
	private static int shine(int rgb, Vector3f tip, Vector3f a, Vector3f b) {
		Vector3f n = new Vector3f(a).sub(tip).cross(new Vector3f(b).sub(tip)).normalize();
		float k = (float) Math.pow(Math.abs(n.dot(LIGHT)), 2) * 0.9F;
		int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, bl = rgb & 255;
		return ((int) (r + (255 - r) * k) << 16) | ((int) (g + (251 - g) * k) << 8) | (int) (bl + (234 - bl) * k);
	}

	/** Double-sided triangle (as a quad with the tip doubled); the tip is brighter, the base more see-through in the middle. */
	private static void face(VertexConsumer v, PoseStack.Pose p, Vector3f tip, Vector3f a, Vector3f b, int rgb, int tipRgb, int alpha, int tipAlpha) {
		Vector3f n = new Vector3f(0, 1, 0); // unshaded: the facet gloss comes from shine(), not from the entity light
		vert(v, p, tip, tipRgb, tipAlpha, n, 0.5F, 0);
		vert(v, p, a, rgb, alpha, n, 0, 1);
		vert(v, p, b, rgb, alpha, n, 1, 1);
		vert(v, p, tip, tipRgb, tipAlpha, n, 0.5F, 0);
		vert(v, p, tip, tipRgb, tipAlpha, n, 0.5F, 0);
		vert(v, p, b, rgb, alpha, n, 1, 1);
		vert(v, p, a, rgb, alpha, n, 0, 1);
		vert(v, p, tip, tipRgb, tipAlpha, n, 0.5F, 0);
	}

	/** Double-sided prism side a0 a1 (base) b1 b0 (top): deeper blue at the foot, paler towards the point. */
	private static void side(VertexConsumer v, PoseStack.Pose p, Vector3f a0, Vector3f a1, Vector3f b1, Vector3f b0) {
		Vector3f n = new Vector3f(a1).sub(a0).cross(new Vector3f(b0).sub(a0)).normalize();
		vert(v, p, a0, 0xE8C66A, 150, n);
		vert(v, p, a1, 0xE8C66A, 150, n);
		vert(v, p, b1, 0xFFE3A0, 120, n);
		vert(v, p, b0, 0xFFE3A0, 120, n);
		n.negate();
		vert(v, p, b0, 0xFFE3A0, 120, n);
		vert(v, p, b1, 0xFFE3A0, 120, n);
		vert(v, p, a1, 0xE8C66A, 150, n);
		vert(v, p, a0, 0xE8C66A, 150, n);
	}

	/** Glowing edge: two crossed thin quads along a-b (additive). */
	private static void edge(VertexConsumer v, PoseStack.Pose p, Vector3f a, Vector3f b) {
		Vector3f d = new Vector3f(b).sub(a);
		Vector3f s1 = new Vector3f(d).cross(0, 1, 0);
		if (s1.lengthSquared() < 1e-6F) {
			s1.set(1, 0, 0);
		}
		s1.normalize(EDGE);
		Vector3f s2 = new Vector3f(d).cross(s1).normalize(EDGE);
		for (Vector3f s : new Vector3f[] {s1, s2}) {
			Vector3f n = new Vector3f(0, 1, 0);
			vert(v, p, new Vector3f(a).sub(s), 0xFFFFFF, 255, n);
			vert(v, p, new Vector3f(a).add(s), 0xFFFFFF, 255, n);
			vert(v, p, new Vector3f(b).add(s), 0xFFFFFF, 255, n);
			vert(v, p, new Vector3f(b).sub(s), 0xFFFFFF, 255, n);
		}
	}

	private static void vert(VertexConsumer v, PoseStack.Pose p, Vector3f pos, int rgb, int alpha, Vector3f n) {
		vert(v, p, pos, rgb, alpha, n, 0.5F, 0.5F);
	}

	private static void vert(VertexConsumer v, PoseStack.Pose p, Vector3f pos, int rgb, int alpha, Vector3f n, float u, float uvV) {
		v.addVertex(p, pos.x, pos.y, pos.z)
				.setColor((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, alpha)
				.setUv(u, uvV)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(FULL_BRIGHT)
				.setNormal(p, n.x, n.y, n.z);
	}
}
