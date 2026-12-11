package net.kraftattacke.bullyanim;

/** Fade times of one clip in ticks. 0 = hard cut. */
public record Fade(int in, int out, Ease ease) {
	public static final Fade HARD = new Fade(0, 0, Ease.LINEAR);

	/** Progress 0..1 of a fade of the given length, after the given number of ticks (partial ticks welcome). */
	float progress(int length, float elapsed) {
		return length <= 0 ? 1.0F : ease.apply(elapsed / length);
	}
}
