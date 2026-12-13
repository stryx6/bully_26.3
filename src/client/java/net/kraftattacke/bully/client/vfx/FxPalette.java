package net.kraftattacke.bully.client.vfx;

/** The colours of the effect layer: a white core, one cool family, one warm family per element, gold only for the decisive hit. */
public final class FxPalette {
	public static final int WHITE = 0xFFFFFF;
	public static final int HOT = 0xEAFBFF;
	public static final int CYAN = 0x7FE8FF;
	public static final int WHITE_BLUE = 0xD8F4FF;
	public static final int TEAL = 0x9FF0F0;
	public static final int GOLD = 0xFFE9B0;
	public static final int GOLD_KILL = 0xFFE3A6;

	/** Ember Lance: warm family. */
	public static final int EMBER_HOT = 0xFFF1DC;
	public static final int EMBER = 0xFF9C45;
	public static final int EMBER_DEEP = 0xE0501C;
	public static final int EMBER_SOFT = 0xFFC48A;

	/** The palette of the Ember Lance model: every circle of the spell is drawn in flat bands of exactly these. */
	public static final int LANCE_WHITE_HOT = 0xFFFCEB;
	public static final int LANCE_PALE = 0xFFF0AA;
	public static final int LANCE_YELLOW = 0xFFD650;
	public static final int LANCE_GOLD = 0xFAB428;
	public static final int LANCE_ORANGE = 0xF5821E;
	public static final int LANCE_DARK_ORANGE = 0xD75514;
	public static final int LANCE_RED = 0xAA280F;
	public static final int LANCE_DEEP_RED = 0x6E140A;

	/** Frost Burst: ice white cores, pale cyan, ice blue, a deep blue halo. */
	public static final int FROST_WHITE = 0xF6FDFF;
	public static final int FROST_PALE = 0xBDF0FF;
	public static final int FROST_ICE = 0x6EC3FF;
	public static final int FROST_MID = 0x3C8CF0;
	public static final int FROST_DEEP = 0x2450C8;

	/** Life Bloom: warm white, spring green, leaf green, a touch of gold. */
	public static final int BLOOM_WHITE = 0xFCFFEE;
	public static final int BLOOM_PALE = 0xE9FFC6;
	public static final int BLOOM_SPRING = 0xB4F77C;
	public static final int BLOOM_LEAF = 0x5FDA78;
	public static final int BLOOM_DEEP = 0x2F9A52;
	public static final int BLOOM_GOLD = 0xFFE394;
	public static final int BLOOM_HALO = 0x4FDB83;

	private FxPalette() {
	}

	public static int towardsWhite(int rgb, double t) {
		return FxDraw.mix(rgb, WHITE, t);
	}
}
