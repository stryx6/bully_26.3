package net.kraftattacke.bullyanim;

import java.util.List;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/**
 * Plays a vanilla KeyframeAnimation at a weight. Vanilla only adds the keyframes to whatever pose the parts have, so the pose is saved,
 * reset, the clip is applied alone and the two are lerped by the weight. One per model (it keeps a scratch buffer).
 */
public final class PoseBlend {
	private static final int FIELDS = 9;
	private final List<ModelPart> parts;
	private final float[] saved;

	public PoseBlend(ModelPart root) {
		this.parts = root.getAllParts();
		this.saved = new float[parts.size() * FIELDS];
	}

	/** The pose after this is lerp(current pose, the clip's own pose, weight). Weight 1 replaces the pose. */
	public void apply(KeyframeAnimation clip, AnimationState state, float ageInTicks, float weight) {
		if (weight <= 0) {
			return;
		}
		if (weight >= 1) {
			resetPose();
			clip.apply(state, ageInTicks);
			return;
		}
		for (int i = 0; i < parts.size(); i++) {
			ModelPart p = parts.get(i);
			int o = i * FIELDS;
			saved[o] = p.x;
			saved[o + 1] = p.y;
			saved[o + 2] = p.z;
			saved[o + 3] = p.xRot;
			saved[o + 4] = p.yRot;
			saved[o + 5] = p.zRot;
			saved[o + 6] = p.xScale;
			saved[o + 7] = p.yScale;
			saved[o + 8] = p.zScale;
		}
		resetPose();
		clip.apply(state, ageInTicks);
		for (int i = 0; i < parts.size(); i++) {
			ModelPart p = parts.get(i);
			int o = i * FIELDS;
			p.x = Mth.lerp(weight, saved[o], p.x);
			p.y = Mth.lerp(weight, saved[o + 1], p.y);
			p.z = Mth.lerp(weight, saved[o + 2], p.z);
			p.xRot = Mth.lerp(weight, saved[o + 3], p.xRot);
			p.yRot = Mth.lerp(weight, saved[o + 4], p.yRot);
			p.zRot = Mth.lerp(weight, saved[o + 5], p.zRot);
			p.xScale = Mth.lerp(weight, saved[o + 6], p.xScale);
			p.yScale = Mth.lerp(weight, saved[o + 7], p.yScale);
			p.zScale = Mth.lerp(weight, saved[o + 8], p.zScale);
		}
	}

	/** ModelPart.resetPose only resets the part itself, not its children. */
	private void resetPose() {
		for (ModelPart part : parts) {
			part.resetPose();
		}
	}
}
