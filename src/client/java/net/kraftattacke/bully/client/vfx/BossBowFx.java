package net.kraftattacke.bully.client.vfx;

import java.util.Map;
import java.util.Random;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.phys.Vec3;

/**
 * Vaelith's bow attacks on the shared effect layer: arrows of solid light with a short ember trail, light gathering at the string while
 * he draws, the thin aim line of the charged shot, the faint spread lines of the fan, and a small light splash where an arrow lands.
 * Everything is drawn from the playing clip and the arrow entity, nothing is stored, so a dead or despawned boss just stops drawing.
 */
public final class BossBowFx {
	private static final String ARROW = "bow_draw_shoot", VOLLEY = "bow_volley3", FAN = "bow_fan", CHARGE = "bow_charge";
	/** Clip tick of each release, the same ticks the server shoots on (VaelithEntity). */
	private static final double[] ARROW_RELEASE = {39}, VOLLEY_RELEASE = {29, 41, 53}, FAN_RELEASE = {27, 37, 47, 57, 67}, CHARGE_RELEASE = {64};
	private static final double FAN_STEP_DEGREES = 12.0, FAN_LENGTH = 26.0, AIM_LENGTH = 40.0;
	private static final double HIT_LIFE = 6.0;
	private static final int EMBERS = 4, HEAVY_EMBERS = 6, MOTES = 6, HEAVY_MOTES = 9;

	private BossBowFx() {
	}

	// ------------------------------------------------------------------ the arrow

	/** One arrow in flight: pos is its middle, dir the flight direction. Heavy is the charged bolt. fade 0..1 fades the whole arrow in or out. */
	public static void arrow(Vec3 pos, Vec3 dir, double length, float age, double fade, boolean dark, boolean heavy, int seed) {
		if (fade <= 0.01) {
			return;
		}
		FxScene.addThisFrame(d -> {
			Vec3 tip = pos.add(dir.scale(length * 0.5)), tail = pos.subtract(dir.scale(length * 0.5));
			double w = heavy ? 0.22 : 0.12;
			int hot = dark ? FxPalette.EMBER_DEEP : FxPalette.EMBER, cool = dark ? FxPalette.LANCE_DEEP_RED : FxPalette.LANCE_RED;

			// ember trail: one fading ribbon and a few sparks that drift back along it
			double trail = heavy ? 3.8 : 2.0;
			Vec3 end = tail.subtract(dir.scale(trail));
			d.ribbon(Layer.GLOW, Cell.CORE, tail, end, w * 1.2, w * 0.15, trail, 0.0, hot, 1.6 * fade, cool, 0.0);
			int embers = heavy ? HEAVY_EMBERS : EMBERS;
			for (int k = 0; k < embers; k++) {
				double f = frac(k / (double) embers + age * 0.2 + (seed & 15) * 0.0625);
				Vec3 side = d.sideOf(dir, tail, 1.0);
				double wobble = Math.sin(age * 0.7 + k * 2.1 + seed) * w * 1.8;
				Vec3 p = tail.subtract(dir.scale(trail * f)).add(side.scale(wobble));
				d.star(p, w * (1.2 - 0.7 * f), age + k, f < 0.4 ? FxPalette.LANCE_YELLOW : hot, (1.0 - f) * fade);
			}

			// the shaft: solid gold on the body layer so it still reads in daylight, light on top, white-hot core
			d.ribbon(Layer.BODY, Cell.BODY_A, tail, tip, w * 0.9, w * 0.45, length, 0.0, FxPalette.LANCE_GOLD, 0.95 * fade, FxPalette.LANCE_YELLOW, 0.95 * fade);
			d.streak(tail, tip, w * 1.7, FxPalette.LANCE_YELLOW, 1.4 * fade);
			d.streak(tail.add(dir.scale(length * 0.2)), tip, w * 0.6, FxPalette.LANCE_WHITE_HOT, 2.6 * fade);
			d.glow(tip, heavy ? 1.1 : 0.5, FxPalette.LANCE_PALE, fade);
			if (heavy) {
				d.star(tip, 0.9, age * 0.2, FxPalette.LANCE_WHITE_HOT, 0.8 * fade);
			}
			return true;
		});
	}

	/** Where an arrow ended: a small flash, a ring and a few sparks thrown back. t is the ticks since it landed. */
	public static void splash(Vec3 point, Vec3 dir, double t, boolean dark, boolean heavy, int seed) {
		if (t < 0.0 || t > HIT_LIFE) {
			return;
		}
		FxScene.addThisFrame(d -> {
			double f = 1.0 - t / HIT_LIFE, size = heavy ? 1.9 : 1.0;
			int tint = dark ? FxPalette.LANCE_ORANGE : FxPalette.LANCE_YELLOW;
			d.glow(point, 1.4 * size * (0.6 + 0.4 * f), tint, 1.8 * f);
			d.star(point, 1.1 * size * (0.4 + 0.6 * f), 0.3, FxPalette.LANCE_WHITE_HOT, f);
			d.sprite(Layer.GLOW, Cell.RING, point, size * (0.3 + 1.1 * (t / HIT_LIFE)), 0.0, FxPalette.LANCE_PALE, 1.6 * f);

			Random random = new Random(seed * 7919L);
			int sparks = heavy ? 10 : 6;
			for (int k = 0; k < sparks; k++) {
				Vec3 away = dir.scale(-0.6).add(random.nextGaussian() * 0.5, random.nextGaussian() * 0.5, random.nextGaussian() * 0.5);
				double speed = (0.18 + random.nextDouble() * 0.22) * size;
				Vec3 now = point.add(away.scale(speed * t)), before = point.add(away.scale(speed * Math.max(0.0, t - 1.2)));
				d.streak(before, now, 0.045 * size, k % 2 == 0 ? FxPalette.LANCE_YELLOW : FxPalette.EMBER, 1.6 * f);
			}
			if (heavy) {
				float[] at = d.screen(point);
				if (at != null) {
					FxPost.light((float) f * 1.1F, (float) f * 0.6F, at[0], at[1]);
				}
			}
			return true;
		});
	}

	// ------------------------------------------------------------------ the boss

	/** The bow clip that is playing as {name, tick}, or null. */
	public static Object[] currentClip(Map<String, AnimationState> animations, float ageInTicks) {
		for (String name : new String[] {ARROW, VOLLEY, FAN, CHARGE}) {
			AnimationState state = animations.get(name);
			if (state != null && state.isStarted()) {
				float t = state.getTimeInMillis(ageInTicks) / 50.0F;
				if (t >= 0) {
					return new Object[] {name, t};
				}
			}
		}
		return null;
	}

	/** Telegraph and release flash of the playing bow clip. string is the bow string in the world, aim the way he is looking. */
	public static void boss(String clip, double t, Vec3 string, Vec3 aim, boolean dark) {
		double[] releases = switch (clip) {
			case ARROW -> ARROW_RELEASE;
			case VOLLEY -> VOLLEY_RELEASE;
			case FAN -> FAN_RELEASE;
			default -> CHARGE_RELEASE;
		};
		boolean charge = clip.equals(CHARGE);
		FxScene.addThisFrame(d -> {
			Vec3 e1 = aim.cross(new Vec3(0, 1, 0));
			e1 = e1.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : e1.normalize();
			Vec3 e2 = aim.cross(e1);

			// light builds from the last release (or the start of the clip) up to the next one
			double previous = 3.0, next = -1.0;
			for (double r : releases) {
				if (t <= r) {
					next = r;
					break;
				}
				previous = r;
			}
			if (next > 0.0) {
				double f = FxDraw.smooth((t - previous) / (next - previous));
				if (previous > 3.0) {
					f = 0.25 + 0.75 * f;
				}
				gather(d, string, e1, e2, f, t, charge, dark);
				if (charge) {
					chargeRings(d, string, aim, e1, e2, f, t);
					aimLine(d, string, aim, t, next);
				}
			}
			if (clip.equals(FAN)) {
				fanLines(d, string, aim, t);
			}
			for (double r : releases) {
				double since = t - r;
				if (since >= 0.0 && since < 6.0) {
					double f = 1.0 - since / 6.0, size = charge ? 2.4 : 1.0;
					d.glow(string, 1.0 * size * (0.7 + 0.3 * f), dark ? FxPalette.LANCE_ORANGE : FxPalette.LANCE_YELLOW, 2.2 * f);
					d.star(string, 0.9 * size * f, 0.4, FxPalette.LANCE_WHITE_HOT, f);
					if (charge) {
						float[] at = d.screen(string);
						if (at != null) {
							FxPost.light((float) f * 1.2F, (float) f * 0.8F, at[0], at[1]);
						}
					}
				}
			}
			return true;
		});
	}

	/** Light collecting at the string: a growing glow and motes that fall in towards it. */
	private static void gather(FxDraw d, Vec3 at, Vec3 e1, Vec3 e2, double f, double t, boolean charge, boolean dark) {
		double size = charge ? 1.9 : 1.0;
		int tint = dark ? FxPalette.LANCE_ORANGE : FxPalette.LANCE_YELLOW;
		d.glow(at, (0.2 + 0.55 * f) * size, tint, 0.5 + 1.3 * f);
		d.sprite(Layer.BODY, Cell.SOFT_A, at, (0.2 + 0.25 * f) * size, 0.0, FxPalette.LANCE_GOLD, 0.45 * f);
		int motes = charge ? HEAVY_MOTES : MOTES;
		double reach = (charge ? 1.8 : 1.1) * (0.6 + 0.4 * f);
		for (int k = 0; k < motes; k++) {
			double phase = frac(t * (charge ? 0.12 : 0.09) + k / (double) motes);
			double angle = k * 2.399963 + t * 0.25;
			double r = reach * (1.0 - phase) * (1.0 - phase);
			Vec3 p = at.add(e1.scale(Math.cos(angle) * r)).add(e2.scale(Math.sin(angle) * r));
			Vec3 behind = at.add(e1.scale(Math.cos(angle) * r * 1.35)).add(e2.scale(Math.sin(angle) * r * 1.35));
			double alpha = f * Math.sin(phase * Math.PI);
			d.streak(behind, p, 0.025, FxPalette.LANCE_PALE, alpha * 1.5);
			d.star(p, 0.07 + 0.05 * phase, angle, FxPalette.LANCE_WHITE_HOT, alpha * 1.3);
		}
	}

	/** Two thin rings turning against each other in front of the bow, the growing glow of the charged shot. */
	private static void chargeRings(FxDraw d, Vec3 string, Vec3 aim, Vec3 e1, Vec3 e2, double f, double t) {
		Vec3 centre = string.add(aim.scale(0.5));
		for (int ring = 0; ring < 2; ring++) {
			double spin = t * (ring == 0 ? 0.12 : -0.17), r = (ring == 0 ? 0.95 : 0.65) * (0.45 + 0.55 * f);
			Vec3 a = e1.scale(Math.cos(spin)).add(e2.scale(Math.sin(spin))), b = e2.scale(Math.cos(spin)).subtract(e1.scale(Math.sin(spin)));
			Vec3 x = a.scale(r), y = b.scale(r);
			d.quad(Layer.GLOW, Cell.RING, centre.subtract(x).subtract(y), centre.add(x).subtract(y), centre.add(x).add(y), centre.subtract(x).add(y),
					0, 1, 0, 1, ring == 0 ? FxPalette.LANCE_YELLOW : FxPalette.LANCE_PALE, 1.4 * f);
		}
	}

	/** A thin line from the bow towards where the bolt will go; it comes in over the wind-up and tightens just before the release. */
	private static void aimLine(FxDraw d, Vec3 string, Vec3 aim, double t, double release) {
		double fade = FxDraw.smooth((t - 12.0) / 14.0);
		if (fade <= 0.0) {
			return;
		}
		double lock = FxDraw.smooth((t - (release - 10.0)) / 10.0);
		double flicker = 0.85 + 0.15 * Math.sin(t * 1.3);
		Vec3 from = string.add(aim.scale(0.8)), to = string.add(aim.scale(AIM_LENGTH));
		d.ribbon(Layer.GLOW, Cell.CORE, from, to, 0.05 * (1.0 - 0.5 * lock), 0.02, AIM_LENGTH, 0.0, FxPalette.LANCE_PALE, (0.5 + 1.1 * lock) * fade * flicker,
				FxPalette.LANCE_YELLOW, 0.0);
		d.ribbon(Layer.GLOW, Cell.CORE, from, to, 0.012, 0.006, AIM_LENGTH, 0.0, FxPalette.LANCE_WHITE_HOT, (0.9 + 1.5 * lock) * fade, FxPalette.LANCE_PALE, 0.0);
	}

	/** The five lanes of the fan as faint lines. Each one goes out when its arrow has left. */
	private static void fanLines(FxDraw d, Vec3 string, Vec3 aim, double t) {
		double fadeIn = FxDraw.smooth((t - 6.0) / 10.0);
		for (int i = 0; i < FAN_RELEASE.length; i++) {
			double release = FAN_RELEASE[i];
			double alive = fadeIn * (1.0 - FxDraw.smooth((t - release) / 4.0));
			if (alive <= 0.0) {
				continue;
			}
			double armed = FxDraw.smooth((t - (release - 6.0)) / 6.0); // brightens just before its shot
			Vec3 dir = aim.yRot((float) Math.toRadians((i - 2) * FAN_STEP_DEGREES));
			d.ribbon(Layer.GLOW, Cell.CORE, string.add(dir.scale(0.8)), string.add(dir.scale(FAN_LENGTH)), 0.05, 0.02, FAN_LENGTH, 0.0,
					FxPalette.LANCE_PALE, (0.9 + 1.3 * armed) * alive, FxPalette.LANCE_YELLOW, 0.0);
		}
	}

	private static double frac(double v) {
		return v - Math.floor(v);
	}
}
