package net.kraftattacke.bullyanim;

/** Wind-up, strike, recovery: clips that follow each other by time. The last step holds. */
public record AnimChain(Step... steps) {
	public record Step(String clip, int ticks) {
	}

	public static Step step(String clip, int ticks) {
		return new Step(clip, ticks);
	}

	/** Clip to play this many ticks after the chain began. */
	public String clipAt(float elapsed) {
		float end = 0;
		for (Step s : steps) {
			end += s.ticks;
			if (elapsed < end) {
				return s.clip;
			}
		}
		return steps[steps.length - 1].clip;
	}
}
