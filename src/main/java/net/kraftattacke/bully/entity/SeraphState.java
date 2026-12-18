package net.kraftattacke.bully.entity;

/**
 * Attack state ids of the Fallen Seraph. 0 is idle / moving, every attack and special state has its own id.
 * The GeckoLib controller plays the clip of the current state (see clip), so the state is the only source of truth for the animation.
 * Lengths are the clip lengths in ticks; the generic goals end a state at its length (or an earlier maxTick).
 */
public final class SeraphState {
	public static final int IDLE = 0, SPAWN = 1, PHASE_CHANGE = 2, STUN = 3, DEATH = 4, WEAPON_SWITCH = 5, WEAPON_SWITCH_BOW = 6,
			ARROW = 7, VOLLEY = 8, FAN = 9, CHARGE = 10, HALO = 11, HALO_LASER = 12, SWEEP = 13, DASH = 14, LEAP = 15,
			COMBO_A = 16, COMBO_B = 17, COMBO_C = 18, COMBO_D = 19, COMBO_END = 20, DIVE = 21, RAIN = 22, FEATHER_WAVE = 23,
			CHAIN = 24, BLADE_CIRCLE = 25, LIGHT_BLADES = 26, NOVA = 27, JUDGMENT = 28, COLLAPSE = 29, LEAP_COMBO = 30, LEAP_DIVE = 31, DASH_SWEEP = 32, CAGE = 33, JCHAIN = 34, REFLECT = 35, CLOCK = 36,
			HOLY_PILLARS = 37, BEAM_FAN = 38, MERCY_CHAIN = 39;

	/** Clip per state id (null = none). Combo states C and D replay the clips of A and B. */
	private static final String[] CLIP = new String[40];
	/** Clip length in ticks per state id. */
	private static final int[] LENGTH = new int[40];

	private static void def(int state, String clip, int length) {
		CLIP[state] = clip;
		LENGTH[state] = length;
	}

	static {
		def(SPAWN, "spawn", 100);
		def(PHASE_CHANGE, "phase_transition", 140);
		def(STUN, "stun_start", 58);
		def(DEATH, "death", 120);
		def(WEAPON_SWITCH, "weapon_switch", 28);
		def(WEAPON_SWITCH_BOW, "weapon_switch_bow", 28);
		def(ARROW, "bow_draw_shoot", 64);
		def(VOLLEY, "bow_volley3", 80);
		def(FAN, "bow_fan", 80);
		def(CHARGE, "bow_charge", 84);
		def(HALO, "halo_throw", 32);
		def(HALO_LASER, "halo_laser", 60);
		def(SWEEP, "wing_sweep", 32);
		def(DASH, "dash_start", 28);
		def(LEAP, "dash_start", 40);
		def(LEAP_COMBO, "dash_start", 40);
		def(LEAP_DIVE, "dash_start", 40);
		def(DASH_SWEEP, "dash_start", 28);
		def(COMBO_A, "combo_a", 27);
		def(COMBO_B, "combo_b", 31);
		def(COMBO_C, "combo_c", 42);
		def(COMBO_D, "combo_a", 27);
		def(COMBO_END, "combo_recover", 60);
		def(DIVE, "dive_start", 52);
		def(RAIN, "feather_rain_start", 60);
		def(FEATHER_WAVE, "feather_wave", 20);
		def(CHAIN, "light_chain", 52);
		def(BLADE_CIRCLE, "blade_circle_start", 60);
		def(CAGE, "blade_circle_start", 60); // Wing Clip Cage: reuses the blade circle chain
		def(JCHAIN, "light_chain", 52); // Judgement Chain: the reactive chain that catches airborne and fleeing players
		def(REFLECT, "feather_wave", 50); // Feather Reflection: 10 ticks of wing flare, then the screen stands for 40
		def(LIGHT_BLADES, "blade_storm", 140);
		def(NOVA, "scythe_ultimate", 200);
		def(JUDGMENT, "ultimate_sword", 160);
		def(CLOCK, "ultimate_sword", 32); // Golden Clock: the sword raise only; Task 3 swaps in its own clip
		def(COLLAPSE, "collapse", 50);
		def(HOLY_PILLARS, "light_chain", 52);
		def(BEAM_FAN, "halo_laser", 60);
		def(MERCY_CHAIN, "light_chain", 52);
	}

	private SeraphState() {
	}

	public static String clip(int state) {
		return state > 0 && state < CLIP.length ? CLIP[state] : null;
	}

	/**
	 * Clip to play t ticks after the state began (timing table chains): dash = start 10, loop, end 14; dive = start 24, fall, land 28;
	 * rain and blade circle = start 20, loop 20, end 20. Single-clip states return their clip.
	 */
	public static String clipAt(int state, int t) {
		String c = clip(state);
		int len = length(state);
		return switch (state) {
			case DASH, LEAP, LEAP_COMBO, LEAP_DIVE, DASH_SWEEP -> t < 10 ? "dash_start" : t < len - 14 ? "dash_loop" : "dash_end";
			case DIVE -> t < 24 ? "dive_start" : t < len - 28 ? "dive_fall" : "dive_land";
			case RAIN -> t < 20 ? "feather_rain_start" : t < len - 20 ? "feather_rain_loop" : "feather_rain_end";
			case STUN -> t < 8 ? "stun_start" : t < 48 ? "stun_loop" : "stun_end";
			case BLADE_CIRCLE, CAGE -> t < 20 ? "blade_circle_start" : t < len - 20 ? "blade_circle_loop" : "blade_circle_end";
			default -> c;
		};
	}

	public static int length(int state) {
		return state > 0 && state < LENGTH.length ? LENGTH[state] : 0;
	}
}
