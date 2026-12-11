package net.kraftattacke.bully.rewind;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.kraftattacke.bully.Bully;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.phys.Vec3;

/**
 * Rewinds players along the path they walked. The server records positions, then sends the path; the client walks the player back
 * along it at constant speed (RewindClient) while the server accepts only positions near that path (RewindMoveMixin).
 * Players are unhurt during the window and take no fall damage until the first ground (or water) contact afterwards.
 */
public final class Rewind {
	/** Jitter margin on top of the replay, plus the capped ping, before the window closes on its own. */
	public static final int BUFFER_TICKS = 10;
	public static final int MAX_PING_TICKS = 20;
	/** Right after the path is sent the client may still be a few ticks ahead of the last sample. */
	public static final int GRACE_TICKS = 5;
	public static final double MAX_PATH_DISTANCE = 3.0;

	/** Server -> client: walk back along these positions (oldest first) in replayTicks ticks; yaws and pitches belong to the same samples. */
	public record PathPayload(int replayTicks, List<Vec3> samples, List<Float> yaws, List<Float> pitches) implements CustomPacketPayload {
		public static final Type<PathPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "rewind_path"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PathPayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, PathPayload::replayTicks,
				Vec3.STREAM_CODEC.apply(ByteBufCodecs.list()), PathPayload::samples,
				ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list()), PathPayload::yaws,
				ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list()), PathPayload::pitches,
				PathPayload::new);

		@Override
		public Type<PathPayload> type() {
			return TYPE;
		}
	}

	/** Client -> server: the replay reached its end point. */
	public record DonePayload() implements CustomPacketPayload {
		public static final Type<DonePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "rewind_done"));
		public static final StreamCodec<RegistryFriendlyByteBuf, DonePayload> CODEC = StreamCodec.unit(new DonePayload());

		@Override
		public Type<DonePayload> type() {
			return TYPE;
		}
	}

	/** While open, the server accepts this player's positions near the path (RewindMoveMixin). */
	private record Window(ServerPlayer player, ServerLevel level, int graceEnd, int endTick, List<Vec3> path) {
		boolean isOpen() {
			MinecraftServer server = level.getServer();
			return player.isAlive() && player.level() == level && server.getTickCount() < endTick
					&& server.getPlayerList().getPlayer(player.getUUID()) == player; // gone after disconnect or respawn
		}
	}

	/** No fall damage while this lasts; endedTick is MAX_VALUE until the window is closed. */
	private record FallProtection(ServerPlayer player, int endedTick) {}

	private static final Map<UUID, Window> WINDOWS = new HashMap<>();
	private static final Map<UUID, FallProtection> PROTECTION = new HashMap<>();

	private Rewind() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(PathPayload.TYPE, PathPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DonePayload.TYPE, DonePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(DonePayload.TYPE, (payload, context) -> endWindow(context.player()));
		ServerTickEvents.END_SERVER_TICK.register(Rewind::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			WINDOWS.clear();
			PROTECTION.clear();
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player)) {
				return true;
			}
			if (isRewinding(player)) {
				return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
			}
			return !(isFallProtected(player) && source.is(DamageTypeTags.IS_FALL));
		});
	}

	/** Starts recording the given players; the first sample is taken now. Call sample() once per server tick. */
	public static Recording record(ServerLevel level, List<ServerPlayer> players) {
		Recording recording = new Recording(level, players);
		recording.sample();
		return recording;
	}

	public static boolean isRewinding(ServerPlayer player) {
		Window window = WINDOWS.get(player.getUUID());
		return window != null && window.player() == player && window.isOpen();
	}

	public static boolean isFallProtected(ServerPlayer player) {
		FallProtection protection = PROTECTION.get(player.getUUID());
		return protection != null && protection.player() == player;
	}

	/**
	 * Whether this position is on the recorded path (within MAX_PATH_DISTANCE). In the first ticks a position near the path's end
	 * also counts and extends the path, because the client can be a little ahead of the last server sample. Changes state: call once
	 * per received position.
	 */
	public static boolean acceptsPosition(ServerPlayer player, double x, double y, double z) {
		Window window = WINDOWS.get(player.getUUID());
		if (window == null || window.player() != player || !window.isOpen()) {
			return false;
		}
		Vec3 point = new Vec3(x, y, z);
		if (distanceToPath(window.path(), point) <= MAX_PATH_DISTANCE) {
			return true;
		}
		if (window.level().getServer().getTickCount() < window.graceEnd()
				&& window.path().getLast().distanceTo(point) <= MAX_PATH_DISTANCE) {
			window.path().add(point);
			return true;
		}
		return false;
	}

	/** True once the grace time of the open window is over. */
	public static boolean pastGrace(ServerPlayer player) {
		Window window = WINDOWS.get(player.getUUID());
		return window != null && window.player() == player && window.level().getServer().getTickCount() >= window.graceEnd();
	}

	/** Closes the window (client is done, or a server teleport made the path useless). */
	public static void endWindow(ServerPlayer player) {
		Window window = WINDOWS.get(player.getUUID());
		if (window != null && window.player() == player) {
			WINDOWS.remove(player.getUUID());
			closed(window.player(), window.level().getServer().getTickCount());
		}
	}

	/** For tests: windows not yet removed. */
	public static int openWindows() {
		return WINDOWS.size();
	}

	private static void closed(ServerPlayer player, int tick) {
		if (player.isAlive()) {
			player.resetFallDistance();
			PROTECTION.computeIfPresent(player.getUUID(), (id, p) -> p.player() == player ? new FallProtection(player, tick) : p);
		}
	}

	/** Real ground check: the client's onGround flag is not trusted, the replay sets it mid-air. */
	private static boolean supported(ServerPlayer player) {
		return !player.level().noBlockCollision(player, player.getBoundingBox().expandTowards(0, -0.1, 0));
	}

	private static double distanceToPath(List<Vec3> path, Vec3 point) {
		double best = point.distanceTo(path.getFirst());
		for (int i = 1; i < path.size(); i++) {
			Vec3 a = path.get(i - 1), b = path.get(i);
			Vec3 ab = b.subtract(a);
			double lengthSqr = ab.lengthSqr();
			double t = lengthSqr == 0 ? 0 : Math.clamp(point.subtract(a).dot(ab) / lengthSqr, 0.0, 1.0);
			best = Math.min(best, point.distanceTo(a.add(ab.scale(t))));
		}
		return best;
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		WINDOWS.values().removeIf(window -> {
			if (window.isOpen()) {
				return false;
			}
			closed(window.player(), now);
			return true;
		});
		PROTECTION.values().removeIf(protection -> {
			ServerPlayer player = protection.player();
			boolean online = player.isAlive() && server.getPlayerList().getPlayer(player.getUUID()) == player;
			return !online || protection.endedTick() < now && (supported(player) || player.isInWater());
		});
	}

	/** The recorded paths of a fixed set of players. */
	public static final class Recording {
		private static final class Participant {
			private final ServerPlayer player;
			private final List<Vec3> samples = new ArrayList<>();
			private final List<Float> yaws = new ArrayList<>();
			private final List<Float> pitches = new ArrayList<>();
			private boolean dropped;

			private Participant(ServerPlayer player) {
				this.player = player;
			}
		}

		private final ServerLevel level;
		private final List<Participant> participants = new ArrayList<>();

		private Recording(ServerLevel level, List<ServerPlayer> players) {
			this.level = level;
			for (ServerPlayer player : players) {
				participants.add(new Participant(player));
			}
		}

		private boolean online(Participant participant) {
			ServerPlayer player = participant.player;
			return !participant.dropped && player.isAlive() && player.level() == level
					&& level.getServer().getPlayerList().getPlayer(player.getUUID()) == player;
		}

		/** One sample per participant; one who died, left or changed dimension is dropped for good. */
		public void sample() {
			for (Participant participant : participants) {
				if (!online(participant)) {
					participant.dropped = true;
				} else {
					participant.samples.add(participant.player.position());
					participant.yaws.add(participant.player.getYRot());
					participant.pitches.add(participant.player.getXRot());
				}
			}
		}

		/** Sends every remaining participant back along the recorded path in replayTicks ticks. */
		public void rewind(int replayTicks) {
			int now = level.getServer().getTickCount();
			for (Participant participant : participants) {
				ServerPlayer player = participant.player;
				if (!online(participant) || !ServerPlayNetworking.canSend(player, PathPayload.TYPE)) {
					participant.dropped = true;
					continue;
				}
				player.stopRiding();
				if (player.isSleeping()) {
					player.stopSleeping(); // vanilla teleports the player on every call, even when awake
				}
				player.stopFallFlying();
				List<Vec3> path = new ArrayList<>(participant.samples);
				path.add(player.position());
				int pingTicks = Math.clamp((player.connection.latency() + 49) / 50, 0, MAX_PING_TICKS);
				WINDOWS.put(player.getUUID(), new Window(player, level, now + GRACE_TICKS + pingTicks,
						now + replayTicks + BUFFER_TICKS + pingTicks, path));
				PROTECTION.put(player.getUUID(), new FallProtection(player, Integer.MAX_VALUE));
				ServerPlayNetworking.send(player, new PathPayload(replayTicks, List.copyOf(participant.samples), List.copyOf(participant.yaws),
						List.copyOf(participant.pitches)));
			}
		}
	}
}
