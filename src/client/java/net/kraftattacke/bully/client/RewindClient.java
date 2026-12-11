package net.kraftattacke.bully.client;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.kraftattacke.bully.rewind.Rewind;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Client half of the rewind: walks the local player back along the path the server sent, at constant speed, ignoring gravity.
 * Stops when the server corrects the position, when the real-time window runs out, or when the player dies or mounts something.
 */
public final class RewindClient {
	/**
	 * corrections: server corrections during this replay; endDistance: gap to the path start; blocked: a block stopped the walk; start: the path
	 * start; startYaw/startPitch: the view at the path start, where an unblocked replay leaves the camera.
	 */
	public record Result(int corrections, double endDistance, boolean blocked, Vec3 start, float startYaw, float startPitch) {}

	private static final double STEP = 0.5;
	private static final double SHRINK = 1.0E-4;
	private static final long MS_PER_TICK = 50;

	private static List<Vec3> path;
	private static LocalPlayer player;
	private static int replayTicks;
	private static int tick;
	private static double pathLength;
	private static double[] cumulative; // distance from the path start to each point
	private static float[] yaws, pitches; // the view at each point
	private static double prevDistance; // distance from the path start where the player was last placed
	private static long startMillis;
	private static long pausedMillis;
	private static int corrections;
	private static boolean blocked;
	private static Vec3 lastFree;
	private static Vec3 start;
	private static Result result;
	private static int allCorrections;

	private RewindClient() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(Rewind.PathPayload.TYPE, (payload, context) -> begin(context.player(), payload));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (path != null && client.isPaused()) {
				pausedMillis += MS_PER_TICK; // a paused singleplayer game must not use up the real-time window
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			path = null;
			result = null;
		});
	}

	public static boolean active() {
		return path != null;
	}

	public static Result result() {
		return result;
	}

	public static int allCorrections() {
		return allCorrections;
	}

	/** Called at the start of every LocalPlayer.sendPosition, before the position packet is built. */
	public static void beforeSendPosition(LocalPlayer self) {
		if (path == null) {
			return;
		}
		if (self != player || !self.isAlive() || self.isPassenger()
				|| Util.getMillis() - startMillis - pausedMillis > (replayTicks + Rewind.BUFFER_TICKS) * MS_PER_TICK) {
			abort();
			return;
		}
		tick++;
		if (tick <= replayTicks) {
			step(self);
		} else {
			// The last position packet was sent on the previous tick; now tell the server it can close the window.
			finish(self);
			ClientPlayNetworking.send(new Rewind.DonePayload());
		}
	}

	/** Called after the client applied a server position correction. */
	public static void onServerCorrection() {
		allCorrections++;
		if (path != null) {
			corrections++;
			abort();
		}
	}

	private static void begin(LocalPlayer self, Rewind.PathPayload payload) {
		List<Vec3> points = new ArrayList<>(payload.samples());
		points.add(self.position());
		path = points;
		player = self;
		replayTicks = Math.max(payload.replayTicks(), 1);
		tick = 0;
		cumulative = new double[points.size()];
		for (int i = 1; i < points.size(); i++) {
			cumulative[i] = cumulative[i - 1] + points.get(i - 1).distanceTo(points.get(i));
		}
		pathLength = cumulative[points.size() - 1];
		yaws = new float[points.size()];
		pitches = new float[points.size()];
		for (int i = 0; i < points.size() - 1; i++) {
			yaws[i] = i < payload.yaws().size() ? payload.yaws().get(i) : self.getYRot();
			pitches[i] = i < payload.pitches().size() ? payload.pitches().get(i) : self.getXRot();
		}
		yaws[points.size() - 1] = self.getYRot();
		pitches[points.size() - 1] = self.getXRot();
		prevDistance = pathLength;
		startMillis = Util.getMillis();
		pausedMillis = 0;
		corrections = 0;
		blocked = false;
		start = points.getFirst();
		lastFree = self.position();
		result = null;
	}

	private static void step(LocalPlayer self) {
		if (!blocked) {
			double to = pathLength * (1.0 - (double) tick / replayTicks);
			// Follow the recorded corners: a straight shortcut could cut through a block the player jumped over.
			for (Vec3 point : pointsBetween(prevDistance, to)) {
				Vec3 reached = walk(self, lastFree, point);
				lastFree = reached;
				if (reached != point) {
					blocked = true;
					break;
				}
			}
			prevDistance = to;
		}
		self.setPos(lastFree);
		look(self, prevDistance); // the view turns back along the path too, so the player never ends up facing the other way
		self.setDeltaMovement(Vec3.ZERO);
		self.setOnGround(true);
		self.resetFallDistance();
	}

	/** Moves from a to b in small steps; returns b, or the last free point if a block is in the way. */
	private static Vec3 walk(LocalPlayer self, Vec3 a, Vec3 b) {
		double distance = a.distanceTo(b);
		int steps = Math.max(1, (int) Math.ceil(distance / STEP));
		double top = Math.max(a.y, b.y);
		Vec3 free = a;
		for (int i = 1; i <= steps; i++) {
			Vec3 point = i == steps ? b : a.lerp(b, (double) i / steps);
			if (collides(self, point) && collides(self, new Vec3(point.x, top, point.z))) {
				return free;
			}
			free = point;
		}
		return b;
	}

	private static boolean collides(LocalPlayer self, Vec3 point) {
		AABB box = self.getDimensions(Pose.SWIMMING).makeBoundingBox(point).deflate(SHRINK);
		return !self.level().noBlockCollision(self, box);
	}

	private static void finish(LocalPlayer self) {
		if (!blocked) {
			look(self, 0.0); // exactly the view the recording began with
		}
		result = new Result(corrections, self.position().distanceTo(path.getFirst()), blocked, start, yaws[0], pitches[0]);
		path = null;
	}

	private static void abort() {
		result = new Result(corrections, player.position().distanceTo(path.getFirst()), blocked, start, yaws[0], pitches[0]);
		path = null;
	}

	/** Sets the view recorded at this distance from the path start (shortest turn between two samples). */
	private static void look(LocalPlayer self, double distance) {
		float yaw = yaws[yaws.length - 1], pitch = pitches[pitches.length - 1];
		for (int i = 1; i < path.size(); i++) {
			if (distance <= cumulative[i]) {
				double length = cumulative[i] - cumulative[i - 1];
				float t = length == 0 ? 0.0F : (float) ((distance - cumulative[i - 1]) / length);
				yaw = Mth.rotLerp(t, yaws[i - 1], yaws[i]);
				pitch = Mth.lerp(t, pitches[i - 1], pitches[i]);
				break;
			}
		}
		self.setYRot(yaw);
		self.setXRot(pitch);
		self.setYHeadRot(yaw);
	}

	/** Recorded corners strictly between the two distances (from > to), nearest to from first, then the point at to. */
	private static List<Vec3> pointsBetween(double from, double to) {
		List<Vec3> points = new ArrayList<>();
		for (int i = path.size() - 1; i >= 0; i--) {
			if (cumulative[i] < from && cumulative[i] > to) {
				points.add(path.get(i));
			}
		}
		points.add(pointAt(to));
		return points;
	}

	private static Vec3 pointAt(double distance) {
		double remaining = Math.max(distance, 0);
		for (int i = 1; i < path.size(); i++) {
			Vec3 a = path.get(i - 1), b = path.get(i);
			double length = a.distanceTo(b);
			if (remaining <= length) {
				return length == 0 ? a : a.lerp(b, remaining / length);
			}
			remaining -= length;
		}
		return path.getLast();
	}
}
