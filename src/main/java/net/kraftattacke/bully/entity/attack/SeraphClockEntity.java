package net.kraftattacke.bully.entity.attack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.kraftattacke.bully.rewind.Rewind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Golden Clock of the Fallen Seraph. It floats over the boss for 12 s, sinks within reach from tick 160 and breaks after 6 hits of the
 * players. If it runs out, the boss heals back to the HP it had at the start and the players are rewound (Rewind). A = age (synced every tick),
 * B = hits so far. Not cancellable: a stun does not stop it.
 */
public final class SeraphClockEntity extends SeraphAttackEntity {
	public static final int RUN_TICKS = 240, LOW_AT = 160, DESCEND_TICKS = 10, HITS = 6, HIT_GAP_TICKS = 8, REWIND_TICKS = 40, SMASH_TAIL_TICKS = 10;
	public static final double FIGHT_RADIUS = 64.0;
	public static final EntityType<SeraphClockEntity> TYPE = register("seraph_clock", SeraphClockEntity::new, 2.0F, 2.0F, 32);

	private static final double HOVER_ABOVE_BOSS = 1.5;
	private static final double FLOOR_SEARCH = 40.0;
	private static final double CLEARANCE = 0.5;

	private final Map<UUID, Integer> lastHit = new HashMap<>();
	private Rewind.Recording recording;
	private double startX, startZ, frozenX, frozenZ, startY, targetY;

	public SeraphClockEntity(EntityType<? extends SeraphClockEntity> type, net.minecraft.world.level.Level level) {
		super(type, level);
	}

	/** Spawns the clock over the boss and starts recording the players around it; null when no player is near. */
	public static SeraphClockEntity spawn(VaelithEntity boss) {
		if (!(boss.level() instanceof ServerLevel level)) {
			return null;
		}
		List<ServerPlayer> players = level.getEntitiesOfClass(ServerPlayer.class, boss.getBoundingBox().inflate(FIGHT_RADIUS),
				p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && p.distanceTo(boss) <= FIGHT_RADIUS);
		if (players.isEmpty()) {
			return null;
		}
		SeraphClockEntity clock = spawn(TYPE, boss, new Vec3(boss.getX(), boss.getY() + boss.getBbHeight() + HOVER_ABOVE_BOSS, boss.getZ()), RUN_TICKS, 1.0F, 1.0F, 0, 0);
		if (clock == null) {
			return null;
		}
		clock.recording = Rewind.record(level, players);
		return add(clock);
	}

	public int age() {
		return a();
	}

	public int hits() {
		return b();
	}

	/** True once the clock hangs within reach. */
	public boolean low() {
		return age() >= LOW_AT;
	}

	/** True until it is broken or has run out. */
	public boolean running() {
		return !tail();
	}

	@Override
	public boolean isPickable() {
		return low() && running();
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		if (playersAround(level, boss.position(), FIGHT_RADIUS).isEmpty()) {
			discard(); // everyone left or died: no heal, no rewind
			return;
		}
		entityData.set(A, tickCount);
		recording.sample();
		move(level, boss);
		if (tickCount >= RUN_TICKS) {
			boss.clockExpired(level);
			recording.rewind(REWIND_TICKS);
			beginTail(REWIND_TICKS);
		}
	}

	private void move(ServerLevel level, VaelithEntity boss) {
		if (tickCount < LOW_AT) {
			setPos(boss.getX(), boss.getY() + boss.getBbHeight() + HOVER_ABOVE_BOSS, boss.getZ());
			return;
		}
		if (tickCount == LOW_AT) {
			startX = getX();
			startZ = getZ();
			startY = getY();
			// Out of the boss's hitbox, on the side of the nearest player: inside it, arrows and the crosshair would hit the boss instead.
			Player near = level.getNearestPlayer(boss, FIGHT_RADIUS);
			Vec3 side = near == null ? Vec3.ZERO : new Vec3(near.getX() - boss.getX(), 0.0, near.getZ() - boss.getZ());
			side = side.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : side.normalize();
			double offset = boss.getBbWidth() / 2.0 + getBbWidth() / 2.0 + CLEARANCE;
			frozenX = boss.getX() + side.x * offset;
			frozenZ = boss.getZ() + side.z * offset;
			Vec3 from = new Vec3(frozenX, startY, frozenZ);
			HitResult floor = level.clip(new ClipContext(from, from.add(0.0, -FLOOR_SEARCH, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
			targetY = floor.getType() == HitResult.Type.MISS ? boss.getY() : floor.getLocation().y + 0.5;
		}
		double t = Math.min(1.0, (tickCount - LOW_AT + 1) / (double) DESCEND_TICKS);
		setPos(startX + (frozenX - startX) * t, startY + (targetY - startY) * t, startZ + (frozenZ - startZ) * t);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (!low() || !running() || !(source.getEntity() instanceof Player player)) {
			return false;
		}
		Integer last = lastHit.get(player.getUUID());
		if (last != null && tickCount - last < HIT_GAP_TICKS) {
			return false;
		}
		lastHit.put(player.getUUID(), tickCount);
		int hits = b() + 1;
		entityData.set(B, hits);
		if (hits >= HITS) {
			VaelithEntity boss = owner(level);
			if (boss != null) {
				boss.clockSmashed(level);
			}
			beginTail(SMASH_TAIL_TICKS);
		}
		return true;
	}
}
