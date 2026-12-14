package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.diamond;
import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.SealPaint.leafOutline;
import static net.kraftattacke.bully.client.vfx.SealPaint.line;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The circles of Vaelith's ultimates, thin line art like the wand seals: double rings, a rune band, beads and a motif in the middle that
 * is different for every attack. Blades = four swords, Nova = a sun of rays, Judgment = the falling sword in an eight pointed star,
 * Clock = twelve hour marks, Collapse = arrows that point inwards, Phase = broken halo and feathers.
 * The phase circle comes twice, in gold and in crimson, and the fight fades one into the other.
 */
public final class UltimateSeal implements SealDesign {
	private enum Motif { BLADES, NOVA, JUDGMENT, CLOCK, COLLAPSE, PHASE }

	public static final UltimateSeal BLADES = new UltimateSeal("ult_blades", Motif.BLADES, false, 5, 7, 48);
	public static final UltimateSeal NOVA = new UltimateSeal("ult_nova", Motif.NOVA, false, 11, 5, 60);
	public static final UltimateSeal JUDGMENT = new UltimateSeal("ult_judgment", Motif.JUDGMENT, false, 3, 11, 36);
	public static final UltimateSeal CLOCK = new UltimateSeal("ult_clock", Motif.CLOCK, false, 0, 1, 60);
	public static final UltimateSeal COLLAPSE = new UltimateSeal("ult_collapse", Motif.COLLAPSE, true, 17, 13, 48);
	public static final UltimateSeal PHASE_GOLD = new UltimateSeal("ult_phase_gold", Motif.PHASE, false, 9, 7, 54);
	public static final UltimateSeal PHASE_CRIMSON = new UltimateSeal("ult_phase_crimson", Motif.PHASE, true, 9, 7, 54);

	private static final int RUNES = 24;
	private static final Colors GOLD = new Colors(FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE, FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE, FxPalette.LANCE_ORANGE);
	private static final Colors CRIMSON = new Colors(FxPalette.LANCE_ORANGE, FxPalette.LANCE_DARK_ORANGE, FxPalette.LANCE_RED, FxPalette.LANCE_ORANGE, FxPalette.LANCE_DARK_ORANGE, FxPalette.LANCE_RED, FxPalette.LANCE_RED);

	private final String id;
	private final Motif motif;
	private final boolean crimson;
	/** Which runes the band shows: sign k is (k * runeStep + runeShift) mod 24, so no two circles read the same. */
	private final int runeShift, runeStep, beads;

	private UltimateSeal(String id, Motif motif, boolean crimson, int runeShift, int runeStep, int beads) {
		this.id = id;
		this.motif = motif;
		this.crimson = crimson;
		this.runeShift = runeShift;
		this.runeStep = runeStep;
		this.beads = beads;
	}

	@Override
	public String id() {
		return id;
	}

	@Override
	public Colors colors() {
		return crimson ? CRIMSON : GOLD;
	}

	@Override
	public boolean lineArt() {
		return true;
	}

	@Override
	public int[] lineColours() {
		if (crimson) {
			return new int[] {0xFFE3CC, FxPalette.EMBER_DEEP, FxPalette.LANCE_RED, FxPalette.LANCE_DEEP_RED};
		}
		return new int[] {FxPalette.LANCE_WHITE_HOT, FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE};
	}

	/** A clock face does not turn. */
	@Override
	public double outerSpin() {
		return motif == Motif.CLOCK ? 0.0 : -0.25;
	}

	@Override
	public double innerSpin() {
		return motif == Motif.CLOCK ? 0.12 : 0.4;
	}

	@Override
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.958F, 0.007F), ring(r, 0.94F, 0.0032F)), Math.max(ring(r, 0.905F, 0.005F), ring(r, 0.80F, 0.005F)));
		v = Math.max(v, Math.max(ring(r, 0.785F, 0.0032F), Math.max(ring(r, 0.745F, 0.0045F), ring(r, 0.73F, 0.0032F))));
		if (motif == Motif.CLOCK) {
			return Math.max(v, clockBand(x, y, r, angle));
		}
		if (r > 0.80F && r < 0.905F) {
			float step = (float) (Math.PI * 2.0 / RUNES);
			int k = Math.round(angle / step);
			float centre = k * step;
			int slot = ((k % RUNES) + RUNES) % RUNES;
			float cx = (float) Math.cos(centre) * 0.852F, cy = (float) Math.sin(centre) * 0.852F;
			if (slot % 8 == 7) { // a gap every eight runes
				v = Math.max(v, disc((float) Math.hypot(x - cx, y - cy), 0.014F));
			} else {
				int sign = (slot * runeStep + runeShift) % RUNES;
				v = Math.max(v, glyph(x, y, cx, cy, centre, 0.036F, EmberSeal.SIGNS[sign], 0.0042F));
			}
		}
		if (r > 0.745F && r < 0.80F) {
			float step = (float) (Math.PI * 2.0 / beads);
			float rel = angle - Math.round(angle / step) * step;
			v = Math.max(v, disc((float) Math.hypot(r - 0.7725F, r * rel), 0.0095F));
		}
		return v;
	}

	/** Twelve rune hour marks, and between each two of them four minute ticks. */
	private static float clockBand(float x, float y, float r, float angle) {
		float v = 0.0F;
		if (r < 0.80F || r > 0.905F) {
			return v;
		}
		float hour = (float) (Math.PI * 2.0 / 12.0);
		int h = Math.round(angle / hour);
		float centre = h * hour;
		int sign = (((h % 12) + 12) % 12) * 2;
		v = glyph(x, y, (float) Math.cos(centre) * 0.852F, (float) Math.sin(centre) * 0.852F, centre, 0.046F, EmberSeal.SIGNS[sign], 0.0046F);
		float minute = (float) (Math.PI * 2.0 / 60.0);
		float m = Math.round(angle / minute) * minute;
		if (Math.abs(angle - centre) > minute * 0.6F) { // the tick is not where the hour mark is
			v = Math.max(v, line(x, y, (float) Math.cos(m) * 0.82F, (float) Math.sin(m) * 0.82F, (float) Math.cos(m) * 0.885F, (float) Math.sin(m) * 0.885F, 0.0032F));
		}
		return v;
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(ring(r, 0.69F, 0.0055F), ring(r, 0.675F, 0.0032F));
		return switch (motif) {
			case BLADES -> Math.max(v, blades(x, y, r, angle));
			case NOVA -> Math.max(v, nova(x, y, r, angle));
			case JUDGMENT -> Math.max(v, judgment(x, y, r, angle));
			case CLOCK -> Math.max(v, clock(x, y, r, angle));
			case COLLAPSE -> Math.max(v, collapse(x, y, r, angle));
			case PHASE -> Math.max(v, phase(x, y, r, angle));
		};
	}

	/** Sector centre of n equal sectors, the angle the nearest of n spokes points at. */
	private static float spoke(float angle, int n) {
		float step = (float) (Math.PI * 2.0 / n);
		return Math.round(angle / step) * step;
	}

	/** Four long swords on the cross and four short ones on the diagonals, points outward. */
	private static float blades(float x, float y, float r, float angle) {
		float v = Math.max(ring(r, 0.30F, 0.0045F), ring(r, 0.285F, 0.0032F));
		float quarter = (float) (Math.PI / 2.0), eighth = (float) (Math.PI / 4.0);
		v = Math.max(v, leafOutline(x, y, spoke(angle, 4), 0.30F, 0.36F, 0.075F, 0.0065F));
		float diagonal = Math.round((angle - eighth) / quarter) * quarter + eighth;
		v = Math.max(v, leafOutline(x, y, diagonal, 0.34F, 0.22F, 0.05F, 0.005F));
		if (r < 0.26F) {
			v = Math.max(v, Math.max(ring(r, 0.2F, 0.004F), disc(r, 0.035F)));
			v = Math.max(v, Math.max(line(x, y, -0.14F, 0.0F, 0.14F, 0.0F, 0.0035F), line(x, y, 0.0F, -0.14F, 0.0F, 0.14F, 0.0035F)));
		}
		return v;
	}

	/** A sun: long and short rays alternate round a ring, eight petals in the middle. */
	private static float nova(float x, float y, float r, float angle) {
		float v = Math.max(ring(r, 0.56F, 0.0045F), ring(r, 0.44F, 0.005F));
		if (r > 0.44F && r < 0.69F) {
			float step = (float) (Math.PI * 2.0 / 24.0);
			int k = Math.round(angle / step);
			boolean tall = k % 2 == 0;
			v = Math.max(v, leafOutline(x, y, k * step, 0.45F, tall ? 0.22F : 0.12F, tall ? 0.04F : 0.028F, 0.0045F));
		}
		if (r < 0.40F) {
			v = Math.max(v, leafOutline(x, y, spoke(angle, 8), 0.13F, 0.2F, 0.06F, 0.006F));
			v = Math.max(v, Math.max(ring(r, 0.36F, 0.0038F), Math.max(ring(r, 0.115F, 0.0045F), disc(r, 0.04F))));
		}
		return v;
	}

	/** An eight pointed star and a sword that points down through it, a crossguard and a pommel. */
	private static float judgment(float x, float y, float r, float angle) {
		float v = Math.max(ring(r, 0.56F, 0.0045F), ring(r, 0.545F, 0.0032F));
		if (r > 0.52F) {
			v = Math.max(v, leafOutline(x, y, spoke(angle, 8), 0.52F, 0.16F, 0.05F, 0.005F));
			float mid = (Math.round(angle / (float) (Math.PI / 4.0) - 0.5F) + 0.5F) * (float) (Math.PI / 4.0);
			v = Math.max(v, diamond(x, y, (float) Math.cos(mid) * 0.6F, (float) Math.sin(mid) * 0.6F, mid, 0.05F, 0.02F, 0.0035F));
		} else {
			float half = (float) (Math.PI / 2.0);
			v = Math.max(v, diamond(x, y, 0.0F, 0.12F, half, 0.34F, 0.06F, 0.0045F));
			v = Math.max(v, line(x, y, -0.22F, -0.19F, 0.22F, -0.19F, 0.005F));
			v = Math.max(v, Math.max(disc((float) Math.hypot(x, y + 0.28F), 0.03F), line(x, y, 0.0F, -0.19F, 0.0F, 0.4F, 0.003F)));
		}
		return v;
	}

	/** Hour diamonds, four compass points, a hub. */
	private static float clock(float x, float y, float r, float angle) {
		float v = Math.max(Math.max(ring(r, 0.55F, 0.0045F), ring(r, 0.54F, 0.0032F)), Math.max(ring(r, 0.30F, 0.0045F), ring(r, 0.285F, 0.0032F)));
		if (r > 0.55F) {
			float c = spoke(angle, 12);
			v = Math.max(v, diamond(x, y, (float) Math.cos(c) * 0.615F, (float) Math.sin(c) * 0.615F, c, 0.05F, 0.02F, 0.0035F));
		} else if (r > 0.30F) {
			v = Math.max(v, leafOutline(x, y, spoke(angle, 4), 0.31F, 0.22F, 0.045F, 0.005F));
		} else {
			v = Math.max(v, Math.max(disc(r, 0.04F), ring(r, 0.09F, 0.004F)));
		}
		return v;
	}

	/** Arrows that point at the middle, because that is where this one pulls. */
	private static float collapse(float x, float y, float r, float angle) {
		float v = Math.max(Math.max(ring(r, 0.44F, 0.005F), ring(r, 0.425F, 0.0032F)), Math.max(ring(r, 0.2F, 0.0045F), ring(r, 0.19F, 0.0032F)));
		if (r > 0.44F && r < 0.69F) {
			float c = spoke(angle, 12);
			v = Math.max(v, leafOutline(x, y, c + (float) Math.PI, -0.66F, 0.2F, 0.07F, 0.006F));
			float mid = (Math.round(angle / (float) (Math.PI / 6.0) - 0.5F) + 0.5F) * (float) (Math.PI / 6.0);
			v = Math.max(v, disc((float) Math.hypot(x - Math.cos(mid) * 0.57F, y - Math.sin(mid) * 0.57F), 0.011F));
		}
		if (r < 0.19F) {
			v = Math.max(v, Math.max(disc(r, 0.03F), leafOutline(x, y, spoke(angle, 6), 0.05F, 0.1F, 0.025F, 0.004F)));
		}
		return v;
	}

	/** A halo with gaps in it, twelve feathers alternating outward and inward. */
	private static float phase(float x, float y, float r, float angle) {
		float v = 0.0F;
		if (r > 0.40F && r < 0.69F) {
			float step = (float) (Math.PI * 2.0 / 12.0);
			float c = Math.round(angle / step) * step;
			v = Math.max(v, leafOutline(x, y, c, 0.47F, 0.2F, 0.045F, 0.005F));
			float mid = (Math.round(angle / step - 0.5F) + 0.5F) * step;
			v = Math.max(v, leafOutline(x, y, mid + (float) Math.PI, -0.62F, 0.17F, 0.035F, 0.0045F));
		}
		if (r < 0.40F) {
			if (Math.sin(angle * 4.0F) > -0.6F) { // the halo is broken in four places
				v = Math.max(v, ring(r, 0.32F, 0.006F));
			}
			v = Math.max(v, Math.max(ring(r, 0.2F, 0.0035F), Math.max(disc(r, 0.04F), ring(r, 0.11F, 0.004F))));
			v = Math.max(v, diamond(x, y, 0.0F, 0.0F, spoke(angle, 6), 0.19F, 0.03F, 0.0035F));
		}
		return v;
	}
}
