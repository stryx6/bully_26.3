package net.kraftattacke.bully.worldgen.sky;

/** All sizes of the Himmelruine in one place (blocks). Runtime options (island count, waterfalls, vegetation) come from BullyConfig via {@link Cfg}. */
public final class SkyParams {
	private SkyParams() {
	}

	/** Half-size of the structure box: total extent is about 2 * HALF = 236 blocks, the outer ring sits inside it. */
	public static final int HALF = 126;
	public static final int HEIGHT = 130;
	/** Main island surface above the piece's base Y. */
	public static final int MAIN_TOP = 70;
	public static final int MAIN_R = 70;
	public static final int MAIN_DEPTH = 62;
	public static final int ARENA_R = 44;
	public static final int RING_R0 = 45;
	public static final int RING_R1 = 61;
	public static final int COL_R = 51;
	public static final int COL_R2 = 57; // outer arcade ring (Colosseum: two arch rows one behind the other)
	public static final int ALTAR_LIFT = 3;  // altar stands on two raised tiers
	/** Core above-ground content comes from data/bully/structure/celestial_ruins/center.nbt instead of SkyCore.above (flip to false to re-export from code). */
	public static final boolean USE_TEMPLATE = true;
	/** Outer island buildings come from data/bully/structure/celestial_ruins/islands/&lt;module&gt;_v&lt;0-2&gt;.nbt (IslandTemplatePiece); rock and ground stay code. */
	public static final boolean ISLAND_TEMPLATES = true;

	public static final int INNER_RING_R = 95, INNER_JITTER = 4;
	public static final int OUTER_RING_R = 112, OUTER_JITTER = 3;
	/** Four big islands in the corners of the square box, where the round rings leave room for radius up to ~18. */
	public static final int CORNER_R = 138, CORNERS = 4;
	public static final int INNER_DY = 12, OUTER_DY = 20; // island height variation around the main top
	public static final int MIN_ISLANDS = 12, MAX_ISLANDS = 36;

	/** Options frozen into the piece when it is created. */
	public record Cfg(int islands, boolean waterfalls, float vegetation) {
	}
}
