package net.kraftattacke.bully.client.vfx;

import java.util.function.Supplier;

import net.minecraft.world.phys.Vec3;

/**
 * The seed Life Bloom throws: a glowing bud on a high arc from the wand to the spot where the bloom opens, three leaves turning round it
 * and a trail of petals. It lands after exactly the ticks the server waits before it heals.
 */
final class BloomSeed implements FxScene.Effect {
	private static final int TRAIL = 14;

	private final Supplier<Vec3> tip;
	private final Vec3 end;
	private final double start;
	private final double flight;
	private Vec3 from;

	BloomSeed(Supplier<Vec3> tip, Vec3 end, double start, double flight) {
		this.tip = tip;
		this.end = end;
		this.start = start;
		this.flight = flight;
	}

	private Vec3 at(double s) {
		double lift = Math.min(2.5, 0.12 * from.distanceTo(end) + 0.6);
		return from.add(end.subtract(from).scale(s)).add(0.0, lift * 4.0 * s * (1.0 - s), 0.0);
	}

	@Override
	public boolean draw(FxDraw d) {
		double t = d.time - start;
		if (t >= flight) {
			return false;
		}
		if (from == null) {
			from = tip.get();
		}
		double s = Math.max(0.0, t / flight);
		Vec3 head = at(s);
		Vec3 ahead = at(Math.min(1.0, s + 0.03));
		Vec3 dir = ahead.subtract(head);
		dir = dir.lengthSqr() < 1.0E-8 ? new Vec3(0.0, -1.0, 0.0) : dir.normalize();
		if (t < 3.0) {
			d.glow(from, 0.8, FxPalette.BLOOM_HALO, 1.4 * (1.0 - t / 3.0));
		}
		// the trail: fading light and petals that drift off the path
		for (int i = 1; i <= TRAIL; i++) {
			double back = s - i * 0.035;
			if (back < 0.0) {
				break;
			}
			double fade = 1.0 - (double) i / TRAIL;
			Vec3 p = at(back);
			d.glow(p, 0.32 * (0.5 + fade), FxPalette.BLOOM_HALO, 0.55 * fade);
			if (i % 2 == 0) {
				Vec3 drift = new Vec3(BloomDraw.rnd(i, 1) - 0.5, -0.25 * i / TRAIL - 0.05, BloomDraw.rnd(i, 2) - 0.5).scale(0.3 * i / TRAIL);
				BloomDraw.flutter(d, p.add(drift), 0.07, d.time * 0.4 + i, i % 4 == 0 ? FxPalette.BLOOM_GOLD : FxPalette.BLOOM_WHITE, 1.6 * fade);
			}
		}
		// three leaves turn round the bud, the bud itself is a warm white core in green light
		Vec3 side = dir.cross(new Vec3(0.0, 1.0, 0.0));
		side = side.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : side.normalize();
		Vec3 other = dir.cross(side);
		for (int i = 0; i < 3; i++) {
			double a = d.time * 0.45 + i * Math.PI * 2.0 / 3.0;
			Vec3 out = side.scale(Math.cos(a)).add(other.scale(Math.sin(a)));
			Vec3 base = head.add(out.scale(0.08)).subtract(dir.scale(0.12));
			BloomDraw.blade(d, base, base.add(out.scale(0.3)).subtract(dir.scale(0.12)), 0.075, FxPalette.BLOOM_LEAF, 2.4);
		}
		d.glow(head, 0.9, FxPalette.BLOOM_HALO, 1.5);
		d.star(head, 0.32, d.time * 0.2, FxPalette.BLOOM_WHITE, 1.2);
		return true;
	}
}
