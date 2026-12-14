package net.kraftattacke.bully.entity;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.kraftattacke.bully.network.SeraphCinematicPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Server hook for the Fallen Seraph's film moments. The boss calls start(...) once at the first tick of a sequence;
 * the client (SeraphCinematicsClient) runs the whole timeline (impact frame, light pillar, flashes, shake, title card).
 * Timings the client expects, in ticks from start:
 * INTRO 100 (crystal shatters 50, lands 65), PHASE_2 / PHASE_3 140 (kneel 0-20, rise + bar refill 50-100,
 * shockwave 100, title 110), DEATH 120 (light explosion 120). IMPACT is a one-shot hit flash + shake at a position.
 */
public final class SeraphCinematics {
	public enum Kind { INTRO, PHASE_2, PHASE_3, DEATH, IMPACT, TELEGRAPH, SLASH, BLADE, MELEE }

	private static final double RANGE = 96.0;

	private SeraphCinematics() {
	}

	public static void start(VaelithEntity boss, Kind kind) {
		if (boss.level() instanceof ServerLevel level) {
			send(level, boss.getId(), kind, boss.position(), 1.0F);
			SeraphLights.flash(level, boss.position().add(0, 1, 0), kind == Kind.INTRO ? 100 : 20);
		}
	}

	/** Attack impact: glow burst + camera shake for players near pos; strength ~0.3 (arrow) to 1.0 (dive strike). */
	public static void impact(VaelithEntity boss, Vec3 pos, float strength) {
		if (boss.level() instanceof ServerLevel level) {
			send(level, boss.getId(), Kind.IMPACT, pos, strength);
			SeraphLights.flash(level, pos, 6);
		}
	}

	/**
	 * Ground telegraph: a circle of light at pos (feet level) that tightens and brightens for `ticks`, then flashes.
	 * Call when the wind-up starts, with ticks = time until the hit lands (10-20 reads well), radius = hit area.
	 */
	public static void telegraph(VaelithEntity boss, Vec3 pos, float radius, int ticks) {
		if (boss.level() instanceof ServerLevel level) {
			send(level, boss.getId(), Kind.TELEGRAPH, pos, radius, ticks);
		}
	}

	/**
	 * Weapon slash trail: an arc of light around center (radius in blocks) drawn from yawFrom to yawTo (Minecraft yaw degrees,
	 * e.g. boss.getYRot() - 70 -> + 70) over sweepTicks; tilt 0 = flat sweep, 90 = vertical overhead cut, between = diagonal.
	 * Each part of the arc lingers 0.3 s, then fades. Call at the start of the swing. Visual only.
	 */
	public static void slash(VaelithEntity boss, Vec3 center, float radius, float yawFrom, float yawTo, float tilt, int sweepTicks) {
		if (boss.level() instanceof ServerLevel level) {
			send(level, new SeraphCinematicPayload(boss.getId(), Kind.SLASH.ordinal(), center.x, center.y, center.z, radius, sweepTicks, 0, 0, 0, yawFrom, yawTo, tilt));
		}
	}

	/**
	 * Flying light blade: the ground lane from -> to (feet level) lights up and the blade grows at `from` for warnTicks, then it
	 * flies to `to` in flyTicks. size = blade half-width/height in blocks (3-5 reads well). Damage and hitbox are the caller's.
	 */
	public static void blade(VaelithEntity boss, Vec3 from, Vec3 to, float size, int warnTicks, int flyTicks) {
		if (boss.level() instanceof ServerLevel level) {
			send(level, new SeraphCinematicPayload(boss.getId(), Kind.BLADE.ordinal(), from.x, from.y, from.z, size, warnTicks, to.x, to.y, to.z, flyTicks, 0, 0));
			SeraphLights.flash(level, from.add(0, 1, 0), warnTicks + flyTicks / 2);
		}
	}

	/** What the melee message (Kind.MELEE) is about: a mark on the ground, its landing, or a hit of the combo. */
	public static final int LEAP_SEAL = 0, DIVE_SEAL = 1, SWEEP_SEAL = 2, LEAP_LAND = 3, DIVE_LAND = 4, SWEEP_HIT = 5, COMBO_HIT = 6, COMBO_FINISH = 7;

	/**
	 * Melee visual (client only): type is one of the constants above. The seals are the zone a leap, a dive or the wing sweep will land in,
	 * shown for `ticks` until the matching *_LAND / SWEEP_HIT arrives; a combo hit carries its shake as `strength`.
	 */
	public static void melee(VaelithEntity boss, int type, Vec3 pos, float strength, int ticks) {
		if (boss.level() instanceof ServerLevel level) {
			send(level, new SeraphCinematicPayload(boss.getId(), Kind.MELEE.ordinal(), pos.x, pos.y, pos.z, strength, ticks, 0, 0, 0, type, boss.getYRot(), 0));
			if (type == COMBO_HIT || type == COMBO_FINISH) {
				SeraphLights.flash(level, pos, 6);
			}
		}
	}

	private static void send(ServerLevel level, int id, Kind kind, Vec3 pos, float strength) {
		send(level, id, kind, pos, strength, 0);
	}

	private static void send(ServerLevel level, int id, Kind kind, Vec3 pos, float strength, int ticks) {
		send(level, new SeraphCinematicPayload(id, kind.ordinal(), pos.x, pos.y, pos.z, strength, ticks, 0, 0, 0, 0, 0, 0));
	}

	private static void send(ServerLevel level, SeraphCinematicPayload payload) {
		Vec3 pos = new Vec3(payload.x(), payload.y(), payload.z());
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(pos) <= RANGE * RANGE && ServerPlayNetworking.canSend(player, SeraphCinematicPayload.TYPE)) {
				ServerPlayNetworking.send(player, payload);
			}
		}
	}
}
