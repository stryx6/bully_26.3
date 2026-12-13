package net.kraftattacke.bully.client.vfx;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Holds the running effects and draws them once per frame, right before the hand is drawn. */
public final class FxScene {
	/** One running effect. Returns false once it is over. */
	public interface Effect {
		boolean draw(FxDraw d);
	}

	private static final List<Effect> RUNNING = new ArrayList<>();
	/** Submitted every frame by whoever owns them (a charging ring): dropped after one frame. */
	private static final List<Effect> THIS_FRAME = new ArrayList<>();
	private static final int MAX_RUNNING = 64;
	private static double lastTime;

	private FxScene() {
	}

	/** Game time in ticks with the partial tick, the clock every effect runs on. */
	public static double now() {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			return lastTime;
		}
		return client.level.getGameTime() + client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
	}

	public static void add(Effect effect) {
		if (RUNNING.size() >= MAX_RUNNING) {
			RUNNING.removeFirst();
		}
		RUNNING.add(effect);
	}

	public static void addThisFrame(Effect effect) {
		THIS_FRAME.add(effect);
	}

	/** Called from the game renderer mixin with the finished level frame. */
	public static void render(CameraRenderState camera, float partialTick) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			RUNNING.clear();
			THIS_FRAME.clear();
			return;
		}
		lastTime = client.level.getGameTime() + partialTick;
		if (FxGeometry.ready() && (!RUNNING.isEmpty() || !THIS_FRAME.isEmpty())) {
			FxDraw draw = new FxDraw(camera.pos, camera.orientation, camera.viewRotationMatrix, camera.projectionMatrix, lastTime);
			for (Effect effect : THIS_FRAME) {
				effect.draw(draw);
			}
			for (Iterator<Effect> it = RUNNING.iterator(); it.hasNext();) {
				if (!it.next().draw(draw)) {
					it.remove();
				}
			}
			FxGeometry.flush(camera.viewRotationMatrix, new Matrix4f(camera.projectionMatrix));
		}
		THIS_FRAME.clear();
	}

	/** Debug: every atlas cell hung in a row in front of a point. */
	public static void showAtlas(Vec3 base) {
		double start = now();
		add(d -> {
			if (d.time - start > 400) {
				return false;
			}
			int i = 0;
			for (FxAtlas.Cell cell : FxAtlas.Cell.values()) {
				Vec3 at = base.add((i % 7) * 1.1, 2.6 - (i / 7) * 1.1, 0);
				boolean alpha = cell.name().endsWith("_A");
				FxGeometry.Layer layer = alpha ? FxGeometry.Layer.BODY : FxGeometry.Layer.GLOW;
				d.sprite(FxGeometry.Layer.SHADE, FxAtlas.Cell.HALO, at.add(0, 0, 0.01), 0.55, 0, 0x777777, 0.5);
				if (cell == FxAtlas.Cell.RUNES || cell == FxAtlas.Cell.DASHES) {
					d.quad(layer, cell, at.add(-0.5, -0.12, 0), at.add(0.5, -0.12, 0), at.add(0.5, 0.12, 0), at.add(-0.5, 0.12, 0), 0, 1, 0, 1, 0xFFFFFF, 3.0);
				} else {
					d.sprite(layer, cell, at, 0.5, 0, 0xFFFFFF, alpha ? 1.0 : 3.0);
				}
				i++;
			}
			return true;
		});
	}
}
