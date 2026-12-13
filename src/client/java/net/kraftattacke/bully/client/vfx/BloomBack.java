package net.kraftattacke.bully.client.vfx;

import net.minecraft.world.phys.Vec3;

/**
 * What stands behind the caster while Life Bloom charges: an upright blossom seal a little above the head, with a halo of leaves round it.
 * A leaf joins for every tenth of the charge. On the cast the leaves open outward like a blossom and fade with the seal.
 */
public final class BloomBack implements BackElement {
	private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
	private static final double SEAL_RADIUS = 1.3;
	private static final int LEAVES = 10;
	private static final double HALO_RADIUS = 1.75;

	private final RuneRing seal = new RuneRing(BloomBackSeal.INSTANCE, 3.0);

	@Override
	public void draw(FxDraw d, BodyPose body, double charge, double ticks, double unwrite, double since, double strength) {
		Vec3 centre = body.at(0.95, 2.15, 0.0);
		seal.draw(d, centre, body.right(), UP, SEAL_RADIUS * (0.8 + 0.2 * charge), ticks, unwrite, strength, false);
		// the leaves ride a circle in the plane of the seal, turning slowly; after the cast they open out and fade
		double opened = since < 0.0 ? 0.0 : BloomDraw.easeOut(since / 8.0);
		double fade = 1.0 - unwrite;
		for (int i = 0; i < LEAVES; i++) {
			double grow = BloomDraw.easeOut((charge - i * 0.1) / 0.06);
			if (grow <= 0.0) {
				continue;
			}
			double a = ticks * 0.025 + i * Math.PI * 2.0 / LEAVES;
			double reach = HALO_RADIUS * (1.0 + 0.5 * opened);
			Vec3 at = centre.add(body.right().scale(Math.cos(a) * reach)).add(UP.scale(Math.sin(a) * reach));
			Vec3 outward = body.right().scale(Math.cos(a)).add(UP.scale(Math.sin(a)));
			// a leaf lies along the circle: its tip points the way the circle turns
			Vec3 along = body.right().scale(-Math.sin(a)).add(UP.scale(Math.cos(a)));
			Vec3 tip = at.add(along.scale(0.42 * grow)).add(outward.scale(0.12 * opened));
			BloomDraw.blade(d, at.subtract(along.scale(0.1)), tip, 0.13 * grow, i % 3 == 0 ? FxPalette.BLOOM_SPRING : FxPalette.BLOOM_LEAF, 2.2 * strength * fade);
			if (i % 2 == 0) {
				d.glow(tip, 0.3, FxPalette.BLOOM_HALO, 0.5 * strength * fade * grow);
			}
		}
	}
}
