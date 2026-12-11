package net.kraftattacke.bully.client;

import net.kraftattacke.bullyanim.Ease;
import net.kraftattacke.bullyanim.Fade;

/** How long each Fallen Seraph clip fades in and out. Attacks start almost hard so the hit stays on the keyframe; idle, flight and recoveries blend. */
final class VaelithFades {
	private static final Fade SOFT = new Fade(5, 5, Ease.SINE_IN_OUT);
	private static final Fade FLIGHT = new Fade(4, 5, Ease.SINE_IN_OUT);
	private static final Fade ATTACK = new Fade(1, 5, Ease.CUBIC_OUT);
	private static final Fade STUN = new Fade(2, 5, Ease.CUBIC_OUT);
	private static final Fade STAGGER = new Fade(1, 5, Ease.CUBIC_OUT);

	private VaelithFades() {
	}

	static Fade of(String clip) {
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
