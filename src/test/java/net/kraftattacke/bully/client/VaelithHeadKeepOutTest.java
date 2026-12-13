package net.kraftattacke.bully.client;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.kraftattacke.bully.client.anim.VaelithAnimations;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.AnimationState;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * Plays every scythe clip through the real model parts and fails if the shaft or the blade of the scythe gets into the boss's head.
 * The procedural layer (VaelithModel.motion) is not played, so the head box is padded.
 * The numbers of all clips are written to build/keepout.txt; every registered clip must have none. (Bow clips stow the scythe far from the body, it is hidden then.)
 */
class VaelithHeadKeepOutTest {

	private static final String[] HEAD_PATH = {"vaelith", "root", "body", "waist", "spine_lower", "spine_mid", "chest", "neck", "neck_upper", "head"};
	/** Head box in head-part pixels (the head cube is 10 wide, the brim 11), padded by 1.5. */
	private static final float PAD = Float.parseFloat(System.getProperty("keepout.pad", "1.5")), X = 5.5F + PAD, Z = 5.5F + PAD, Y_TOP = -10.5F - PAD, Y_BOTTOM = 0.5F + PAD;
	private static final float STEP_TICKS = 0.25F;

	/** Spine edge of the blade (from tools/vaelith_tex/scythe_geo.py) and the shaft, in scythe pixels, every pixel on the shaft. */
	private static final float[][] BLADE = {{1F, -27.3F}, {-1.4F, -28.4F}, {-4F, -29F}, {-6.7F, -29.4F}, {-9.4F, -29.3F}, {-12.1F, -28.9F}, {-14.8F, -28.2F}, {-17.4F, -27.1F}, {-19.8F, -25.7F}, {-22F, -24F}, {-24.1F, -22F}, {-25.9F, -19.8F}, {-27.5F, -17.5F}, {-28.8F, -14.9F}};

	@Test
	void scytheStaysOutOfTheHead() throws IOException {
		VaelithAnimations.register();
		ModelPart root = VaelithModelData.create(1).bakeRoot();
		Map<String, int[]> report = new TreeMap<>();
		for (var entry : VaelithModel.ANIMATIONS.entrySet()) {
			report.put(entry.getKey(), count(entry.getKey(), root, entry.getValue()));
		}
		StringBuilder text = new StringBuilder("clip, frames with the scythe in the head, frames sampled\n");
		report.forEach((name, n) -> text.append(name).append(", ").append(n[0]).append(", ").append(n[1]).append('\n'));
		Path out = Path.of("build", "keepout.txt");
		Files.createDirectories(out.getParent());
		Files.writeString(out, text.toString());

		List<String> failed = new ArrayList<>();
		report.forEach((name, n) -> {
			if (n[0] > 0) {
				failed.add(name + " " + n[0] + "/" + n[1]);
			}
		});
		assertTrue(failed.isEmpty(), "scythe inside the head: " + failed);
	}

	/** {frames with a hit, frames sampled}; the ticks of the first hits go to the log */
	private static int[] count(String name, ModelPart root, AnimationDefinition definition) {
		KeyframeAnimation clip = definition.bake(root);
		AnimationState state = new AnimationState();
		state.start(0);
		int hits = 0, frames = 0;
		for (float t = 0; t <= definition.lengthInSeconds() * 20 + 1e-4; t += STEP_TICKS) {
			for (ModelPart part : root.getAllParts()) {
				part.resetPose();
			}
			clip.apply(state, t);
			frames++;
			if (scytheInHead(root)) {
				hits++;
				if (hits <= 3) {
					System.out.println("keepout hit " + name + " at tick " + t);
				}
			}
		}
		return new int[] {hits, frames};
	}

	private static boolean scytheInHead(ModelPart root) {
		var parts = root.createPartLookup();
		Matrix4f toHead = new Matrix4f(matrix(parts, HEAD_PATH)).invert();
		Matrix4f scythe = matrix(parts, VaelithModelData.PATH_SCYTHE);
		Matrix4f scytheToHead = toHead.mul(scythe, new Matrix4f());
		Vector3f p = new Vector3f();
		for (float[] b : BLADE) {
			if (inHead(scytheToHead, b[0], b[1], p)) {
				return true;
			}
		}
		for (float y = -28; y <= 21; y += 1) {
			if (inHead(scytheToHead, 0, y, p)) {
				return true;
			}
		}
		return false;
	}

	private static boolean inHead(Matrix4f scytheToHead, float x, float y, Vector3f p) {
		scytheToHead.transformPosition(x / 16, y / 16, 0, p);
		float px = p.x * 16, py = p.y * 16, pz = p.z * 16;
		return Math.abs(px) <= X && py >= Y_TOP && py <= Y_BOTTOM && Math.abs(pz) <= Z;
	}

	/** Same walk as VaelithRenderer.feedSlashFx: translate and rotate down the part path. */
	private static Matrix4f matrix(java.util.function.Function<String, ModelPart> parts, String[] path) {
		PoseStack pose = new PoseStack();
		for (String name : path) {
			parts.apply(name).translateAndRotate(pose);
		}
		return new Matrix4f(pose.last().pose());
	}
}
