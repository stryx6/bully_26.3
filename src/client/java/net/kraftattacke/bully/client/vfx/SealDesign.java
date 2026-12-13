package net.kraftattacke.bully.client.vfx;

/**
 * The magic circle of one spell. Every spell draws its own: its own geometry, motifs and runes, and its own colours. Only the
 * rendering (SealTexture, RuneRing, CastCircles) is shared.
 * <p>
 * To add a spell, write one class that implements this, one method per ring, and pass an instance to CastCircles. outer() is the
 * ring that carries the rune band, inner() the seal inside it; the two turn against each other. Both take x and y in -1..1 across
 * a 1024 px square (y runs down the picture) and return the light, 0..1. Stay inside a radius of about 0.95 so no quad edge shows,
 * and use SealPaint for crisp anti-aliased lines.
 */
public interface SealDesign {
	/** Colours of the two rings: glyph = the saturated solid, glow = the light on top, halo = the soft light behind. */
	record Colors(int outerGlyph, int outerGlow, int outerHalo, int innerGlyph, int innerGlow, int innerHalo, int fill) {
	}

	/** Short unique name, used for the texture. */
	String id();

	float outer(float x, float y);

	float inner(float x, float y);

	Colors colors();

	/**
	 * A design that paints in flat colour bands returns the colour here for each ring (0 outer, 1 inner) and radius (0..1); the texture then
	 * carries the colours itself. Return -1 (the default) for a plain white-grey design that takes its colour from Colors.
	 */
	default int shade(int ring, float r) {
		return -1;
	}

	/**
	 * True for a design drawn as thin line art on a transparent background: the texture then colours it itself (white-hot core line,
	 * yellow body, gold edge, an orange halo round it) and the circle is drawn untinted, with nothing filled behind it.
	 */
	default boolean lineArt() {
		return false;
	}

	/** Degrees per tick; the outer ring turns one way, the inner the other, never still. */
	default double outerSpin() {
		return -0.25;
	}

	default double innerSpin() {
		return 0.4;
	}

	/**
	 * The four colours of a line art design, strongest first: the white-hot core of a line, its body, its edge, and the soft halo round it.
	 * The default is the fire palette of the Ember Lance.
	 */
	default int[] lineColours() {
		return new int[] {FxPalette.LANCE_WHITE_HOT, FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE};
	}
}
