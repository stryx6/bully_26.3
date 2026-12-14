package net.kraftattacke.bullyanim;

/** Easing curves for fades: input and output are 0..1. */
public enum Ease {
	LINEAR, SINE_IN, SINE_OUT, SINE_IN_OUT, CUBIC_IN, CUBIC_OUT, CUBIC_IN_OUT;

	public float apply(float t) {
		t = Math.max(0.0F, Math.min(1.0F, t));
		return switch (this) {
			case LINEAR -> t;
			case SINE_IN -> 1.0F - (float) Math.cos(t * Math.PI / 2);
			case SINE_OUT -> (float) Math.sin(t * Math.PI / 2);
			case SINE_IN_OUT -> 0.5F - 0.5F * (float) Math.cos(t * Math.PI);
			case CUBIC_IN -> t * t * t;
			case CUBIC_OUT -> 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
			case CUBIC_IN_OUT -> t < 0.5F ? 4 * t * t * t : 1.0F - (float) Math.pow(-2 * t + 2, 3) / 2;
		};
	}
}
