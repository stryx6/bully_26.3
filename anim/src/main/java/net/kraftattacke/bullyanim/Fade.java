package net.kraftattacke.bullyanim;

/** Fade times of one clip in ticks. 0 = hard cut. slowRelease: when the next clip starts, only this clip's fade-out counts (a kneel must not snap up in the next clip's short fade-in). */
public record Fade(int in, int out, Ease ease, boolean slowRelease) {
	public static final Fade HARD = new Fade(0, 0, Ease.LINEAR);

	public Fade(int in, int out, Ease ease) {
		this(in, out, ease, false);
	}

	/** Progress 0..1 of a fade of the given length, after the given number of ticks (partial ticks welcome). */
	float progress(int length, float elapsed) {
		return length <= 0 ? 1.0F : ease.apply(elapsed / length);
	}
}
