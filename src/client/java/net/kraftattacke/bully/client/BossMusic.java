package net.kraftattacke.bully.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.kraftattacke.bully.ModSounds;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;

/**
 * Client-only fight music: while a living Fallen Seraph is within RANGE blocks, vanilla music is suppressed
 * (see MusicManagerMixin) and one looping track per boss phase plays, cross-fading on phase changes.
 * Phase comes from the synced health, so no extra network payload is needed.
 */
public final class BossMusic {
	private static final double RANGE = 96.0;
	private static final float FADE_PER_TICK = 1.0F / 40.0F; // ~2 s
	private static final float VOLUME = 0.8F;

	private static Track current;
	private static boolean active;

	private BossMusic() {
	}

	public static boolean active() {
		return active;
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(BossMusic::tick);
	}

	private static void tick(Minecraft mc) {
		int phase = 0;
		if (mc.level != null && mc.player != null) {
			AABB box = mc.player.getBoundingBox().inflate(RANGE);
			for (VaelithEntity boss : mc.level.getEntitiesOfClass(VaelithEntity.class, box)) {
				if (boss.isAlive() && boss.distanceToSqr(mc.player) <= RANGE * RANGE) {
					phase = Math.max(phase, boss.phase());
				}
			}
		}
		active = phase > 0 || (current != null && !current.isStopped());
		if (phase > 0 && (current == null || current.isStopped() || current.phase != phase)) {
			if (current != null) {
				current.fadeOut();
			}
			if (current == null) {
				mc.getMusicManager().stopPlaying();
			}
			current = new Track(phase);
			mc.getSoundManager().play(current);
		} else if (phase == 0 && current != null) {
			current.fadeOut();
			if (current.isStopped()) {
				current = null;
			}
		}
	}

	private static final class Track extends AbstractTickableSoundInstance {
		final int phase;
		private float gain;
		private boolean fadingOut;

		Track(int phase) {
			super(ModSounds.SERAPH_MUSIC[phase - 1], SoundSource.MUSIC, RandomSource.create());
			this.phase = phase;
			this.looping = true;
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
			this.volume = 0.0F;
		}

		void fadeOut() {
			fadingOut = true;
		}

		/** Fades in from volume 0; the sound engine drops silent sounds unless they may start silent. */
		@Override
		public boolean canStartSilent() {
			return true;
		}

		@Override
		public void tick() {
			gain = fadingOut ? gain - FADE_PER_TICK : Math.min(1.0F, gain + FADE_PER_TICK);
			if (fadingOut && gain <= 0.0F) {
				stop();
			}
			volume = Math.max(gain, 0.0F) * VOLUME;
		}
	}
}
