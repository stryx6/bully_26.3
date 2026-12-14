package net.kraftattacke.bully.effect;

import net.kraftattacke.bully.network.SpellFxPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Reusable expanding-ring shockwave (visual only, never touches blocks). Server side: call send(...); the client draws the ring (SpellFx). */
public final class ShockwaveFx {
	/** Radius of the LARGE variant (Mace / scythe smash). */
	public static final float LARGE = 4.0F;
	/** Radius of the SMALL variant (arrow impact). */
	public static final float SMALL = 1.5F;

	public static final int GOLD = 0xFFC24A;
	public static final int WHITE = 0xFFFFFF;
	public static final int RED = 0xFF4040;
	public static final int BLUE = 0x55AAFF;
	public static final int PURPLE = 0xB060FF;

	private ShockwaveFx() {
	}

	/** Ring spreads out from pos (horizontal, at pos height) to the given radius in blocks; rgb is the ring color (e.g. GOLD). */
	public static void send(ServerLevel level, Vec3 pos, float radius, int rgb) {
		send(level, pos, radius, rgb, "shockwave");
	}

	private static void send(ServerLevel level, Vec3 pos, float radius, int rgb, String kind) {
		level.playSound(null, pos.x, pos.y, pos.z, net.kraftattacke.bully.ModSounds.SHOCKWAVE, net.minecraft.sounds.SoundSource.PLAYERS, radius > 2.5F ? 1.0F : 0.5F, radius > 2.5F ? 1.0F : 1.3F);
		SpellFxPayload.send(level, kind, pos, new Vec3(rgb & 0xFFFFFF, 0, 0), radius, radius > 2.5F ? 16 : 10);
	}

	/** Boss rings: the 3D light ring only, no dust puffs (the boss uses no particles for its attacks). */
	public static void large(ServerLevel level, Vec3 pos, int rgb) {
		send(level, pos, LARGE, rgb, "lightring");
	}

	public static void small(ServerLevel level, Vec3 pos, int rgb) {
		send(level, pos, SMALL, rgb, "lightring");
	}
}
