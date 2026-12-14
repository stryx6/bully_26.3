package net.kraftattacke.bully.client;

import net.kraftattacke.bullyanim.Ease;
import net.kraftattacke.bullyanim.Fade;

/** How long each Fallen Seraph clip fades in and out. Attacks start almost hard so the hit stays on the keyframe; idle, flight and recoveries blend. */
final class VaelithFades {
	private static final Fade SOFT = new Fade(5, 5, Ease.SINE_IN_OUT);
	private static final Fade FLIGHT = new Fade(4, 5, Ease.SINE_IN_OUT);
	private static final Fade ATTACK = new Fade(3, 5, Ease.CUBIC_OUT); // clips not rebuilt yet start from the old guard pose, so they blend in over 3 ticks
	private static final Fade COMBO = new Fade(2, 5, Ease.CUBIC_OUT); // combo clips start from the new guard, and combo B from the end of A
	private static final Fade STUN = new Fade(2, 5, Ease.CUBIC_OUT);
	private static final Fade KNEEL = new Fade(2, 18, Ease.SINE_IN_OUT, true); // judgment: rising from the kneel takes 0.9 s, whatever the next clip's fade-in
	private static final Fade STAGGER = new Fade(1, 5, Ease.CUBIC_OUT);

	private VaelithFades() {
	}

	static Fade of(String clip) {
		if (clip.startsWith("combo_") && !clip.endsWith("_end") && !clip.equals("combo_recover")) {
			return COMBO;
		}
		if (clip.equals("ultimate_sword")) {
			return KNEEL;
		}
		if (clip.startsWith("idle") || clip.equals("sealed")) {
			return SOFT;
		}
		if (clip.startsWith("dash") || clip.startsWith("dive") || clip.startsWith("feather_rain") || clip.startsWith("blade_circle")) {
			return FLIGHT;
		}
		if (clip.startsWith("stun")) {
			return STUN;
		}
		if (clip.endsWith("_end") || clip.equals("combo_recover")) { // recoveries
			return SOFT;
		}
		return clip.equals("hit_stagger") ? STAGGER : ATTACK;
	}
}
