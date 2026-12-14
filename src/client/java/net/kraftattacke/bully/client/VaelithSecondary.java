package net.kraftattacke.bully.client;

import net.minecraft.util.Mth;

/**
 * Secondary motion of the Fallen Seraph: damped springs for the cloth and skirt chains, the wings and the halo.
 * One per boss, stepped once per rendered frame by VaelithRenderer (never from setupAnim, which runs more than once per frame),
 * read by VaelithModel after the clips. Angles are degrees.
 */
final class VaelithSecondary {
	static final int SEGMENTS = 4;

	private static final class Spring {
		float x, v;

		void step(float dt, float target, float stiffness, float damping) {
			v += ((target - x) * stiffness - v * damping) * dt;
			x += v * dt;
		}
	}

	/** Cloth and skirt bend per segment: each segment follows the one above it, so the hem lags the most. */
	final float[] clothPitch = new float[SEGMENTS], clothRoll = new float[SEGMENTS];
	/** Wing links trail the root; the mirrored wing gets the negative. */
	float wingMid, wingTip;
	/** Hover and flight: body pitch and roll into the flight (springy: ease in over about 4 ticks, ease out with a 3 degree overshoot), legs trailing, wings swept back. */
	float bodyLean, bodyRoll, legTrail, wingRoot;
	/** Halo tilt and spin (the spin is in degrees and keeps running). */
	float haloPitch, haloRoll, haloSpin;

	private final Spring[] pitch = spring(), roll = spring();
	private final Spring lean = new Spring(), leanSide = new Spring(), legs = new Spring(), root = new Spring();
	private final Spring wing = new Spring(), wingEnd = new Spring(), tiltX = new Spring(), tiltZ = new Spring();
	/** The melee clip playing last frame and its tick, to see a strike frame go by. */
	String clip;
	float clipTick;
	private float lastAge = Float.NaN, lastFwd, lastSide, lastBodyRot;

	private static Spring[] spring() {
		Spring[] s = new Spring[SEGMENTS];
		for (int i = 0; i < s.length; i++) {
			s[i] = new Spring();
		}
		return s;
	}

	/** A strike landed: wings snap and the cloth whips. */
	void kick(float strength) {
		wing.v += 5.0F * strength;
		wingEnd.v += 7.0F * strength;
		pitch[0].v += 4.0F * strength;
		tiltX.v += 1.5F * strength;
	}

	void update(float age, float fwd, float side, float bodyRot, int phase) {
		if (Float.isNaN(lastAge) || age < lastAge - 1 || age - lastAge > 20) { // new boss or a jump in time: start calm
			lastAge = age;
			lastFwd = fwd;
			lastSide = side;
			lastBodyRot = bodyRot;
			return;
		}
		float dt = age - lastAge;
		if (dt <= 0) {
			return;
		}
		float accel = (fwd - lastFwd) / dt, sideAccel = (side - lastSide) / dt, yaw = Mth.clamp(Mth.wrapDegrees(bodyRot - lastBodyRot) / dt, -30, 30);
		lastAge = age;
		lastFwd = fwd;
		lastSide = side;
		lastBodyRot = bodyRot;
		float breath = (float) Math.sin(age * 0.09F);
		for (int i = 0, steps = Math.max(1, (int) Math.ceil(dt * 2)); i < steps; i++) {
			float h = dt / steps;
			// the cloth streams back with the flight, leans into stops, and flares outward while the body turns
			float pitchTarget = fwd * 22 - accel * 90 + breath * 1.5F;
			float rollTarget = side * 14 + sideAccel * 60 + yaw * 0.8F;
			for (int s = 0; s < SEGMENTS; s++) {
				pitch[s].step(h, s == 0 ? pitchTarget : pitch[s - 1].x * 0.8F, 0.5F, 0.55F);
				roll[s].step(h, s == 0 ? rollTarget : roll[s - 1].x * 0.8F, 0.5F, 0.55F);
			}
			lean.step(h, fwd * 13, 0.2F, 0.42F);
			leanSide.step(h, side * 12, 0.2F, 0.42F);
			legs.step(h, fwd * 16, 0.16F, 0.5F); // the legs trail about 6 ticks behind
			root.step(h, -(Math.abs(fwd) + Math.abs(side) * 0.5F) * 18, 0.25F, 0.45F);
			wing.step(h, -fwd * 10 + accel * 40 - Math.abs(yaw) * 0.3F, 0.35F, 0.28F);
			wingEnd.step(h, wing.x * 0.8F, 0.3F, 0.25F);
			tiltX.step(h, fwd * 4 - accel * 25, 0.3F, 0.3F);
			tiltZ.step(h, side * 5 + sideAccel * 20 + yaw * 0.25F, 0.3F, 0.3F);
		}
		for (int s = 0; s < SEGMENTS; s++) {
			clothPitch[s] = pitch[s].x * (s == 0 ? 0.6F : 0.45F);
			clothRoll[s] = roll[s].x * (s == 0 ? 0.6F : 0.45F);
		}
		bodyLean = lean.x;
		bodyRoll = leanSide.x;
		legTrail = legs.x;
		wingRoot = root.x;
		wingMid = wing.x;
		wingTip = wingEnd.x;
		haloPitch = tiltX.x;
		haloRoll = tiltZ.x;
		haloSpin += dt * (phase == 1 ? 0.45F : phase == 2 ? 0.7F : 1.2F); // a full turn in 800, 510 or 300 ticks
	}
}
