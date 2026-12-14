package net.kraftattacke.bullyanim;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.world.entity.AnimationState;

/**
 * Cross-fades the clips of one entity. The entity keeps only the current clip running; every time the clip name changes the old one stays
 * as a layer under the new one and keeps playing on its own copy of the AnimationState (same start tick, so timing stays with the server)
 * until the new clip has faded in. Time is the render age (tick + partial tick), so fades are smooth at any frame rate.
 * The fade of a switch is the faster of the new clip's fade-in and the old clip's fade-out, unless the old clip asks for a slow release.
 */
public final class AnimBlender {
	private static final int MAX_LAYERS = 4;

	private static final class Layer {
		final String clip;
		final Fade fade;
		final float begin;
		final AnimationState state = new AnimationState();

		Layer(String clip, Fade fade, float begin) {
			this.clip = clip;
			this.fade = fade;
			this.begin = begin;
		}
	}

	private final List<Layer> layers = new ArrayList<>();
	private float lastAge;

	/** Call once per frame with the clip that runs now and its state. Starting a different clip than last frame starts a fade. */
	public void play(String clip, AnimationState source, Fade fade, float ageInTicks) {
		if (ageInTicks < lastAge - 1) { // new age counter (entity came back): no old pose to fade from
			layers.clear();
		}
		lastAge = ageInTicks;
		if (layers.isEmpty() || !layers.get(layers.size() - 1).clip.equals(clip)) {
			layers.add(new Layer(clip, fade, ageInTicks));
			if (layers.size() > MAX_LAYERS) {
				layers.remove(0);
			}
		}
		layers.get(layers.size() - 1).state.copyFrom(source);
		for (int i = layers.size() - 1; i > 0; i--) { // everything under a finished fade is hidden
			if (blend(i, ageInTicks) >= 1.0F) {
				layers.subList(0, i).clear();
				break;
			}
		}
	}

	/** How far layer i has faded in over the one below it. */
	private float blend(int i, float age) {
		Layer l = layers.get(i), below = layers.get(i - 1);
		float elapsed = age - l.begin;
		float release = below.fade.progress(below.fade.out(), elapsed);
		return below.fade.slowRelease() ? release : Math.max(l.fade.progress(l.fade.in(), elapsed), release);
	}

	/** Pose of all layers, oldest first, each lerped over the pose below it. */
	public void apply(PoseBlend pose, Function<String, KeyframeAnimation> clips, float ageInTicks) {
		for (int i = 0; i < layers.size(); i++) {
			Layer l = layers.get(i);
			KeyframeAnimation clip = clips.apply(l.clip);
			if (clip != null) {
				pose.apply(clip, l.state, ageInTicks, i == 0 ? 1.0F : blend(i, ageInTicks));
			}
		}
	}

	/** Share of the final pose that comes from clips whose name matches, 0..1 (for scaling procedural motion with the same fades). */
	public float weight(Predicate<String> clipName, float ageInTicks) {
		float sum = 0, above = 1;
		for (int i = layers.size() - 1; i >= 0; i--) {
			float w = i == 0 ? 1.0F : blend(i, ageInTicks);
			if (clipName.test(layers.get(i).clip)) {
				sum += above * w;
			}
			above *= 1.0F - w;
		}
		return sum;
	}
}
