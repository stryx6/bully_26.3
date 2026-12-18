package net.kraftattacke.bully.entity.attack;

import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Chain of light from the boss to its target (A = target entity id, B = 1 for the Judgement Chain). It pulls the target in for 24 ticks.
 * Normal chain: bites for 12 at age 25. Judgement Chain (B = 1): a shield raised during the pull breaks the chain (boss recoils 20 ticks),
 * otherwise a scythe slash of 14 lands 10 ticks after the pull ends if the target is within 5.5 blocks.
 */
public class SeraphChainEntity extends SeraphAttackEntity {
	public static final EntityType<SeraphChainEntity> TYPE = register("seraph_chain", SeraphChainEntity::new, 1.0F, 1.0F, 16);
	private static final int PULL_TICKS = 24, SLASH_DELAY = 10;
	/** Mercy Chain (B = 2): the chain flies out along a fixed line 1.3 blocks a tick (A = -1 while flying), on a hit it marks the target (A = its id), holds MARK_TICKS, yanks YANK_TICKS, then bites for 16. */
	private static final int MERCY = 2, MARK_TICKS = 14, YANK_TICKS = 10;
	private static final double MERCY_SPEED = 1.3, MERCY_REACH = 26.0, HOOK_RADIUS = 1.3;
	private static final float MERCY_DAMAGE = 16.0F;
	private Vec3 launch = Vec3.ZERO;
	private int hookedAt;
	private boolean missed;

	public SeraphChainEntity(EntityType<? extends SeraphChainEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss, LivingEntity target) {
		spawn(boss, target, false);
	}

	public static void spawn(VaelithEntity boss, LivingEntity target, boolean judgement) {
		add(spawn(TYPE, boss, boss.position().add(0, 2.0, 0), PULL_TICKS + 2 + (judgement ? SLASH_DELAY : 0), 0.3F, (float) boss.distanceTo(target), target.getId(), judgement ? 1 : 0));
	}

	public static void spawnMercy(VaelithEntity boss, LivingEntity target) {
		Vec3 from = boss.position().add(0, 2.0, 0);
		SeraphChainEntity e = spawn(TYPE, boss, from, 40, 0.3F, 0.5F, -1, MERCY);
		if (e != null) {
			e.launch = target.position().add(0, 1.0, 0).subtract(from).normalize();
		}
		add(e);
	}

	@Override
	protected boolean cancellable() {
		return true;
	}

	/** Flight, mark, yank, bite. Anything solid between the boss and the chain (or the marked player) snaps it. */
	private void mercyTick(ServerLevel level, VaelithEntity boss) {
		Vec3 from = boss.position().add(0, 2.0, 0);
		setPos(from);
		if (missed) {
			return;
		}
		if (hookedAt == 0) {
			double len = Math.min(tickCount * MERCY_SPEED, MERCY_REACH);
			Vec3 prev = from.add(launch.scale(Math.max(0, len - MERCY_SPEED))), head = from.add(launch.scale(len));
			aim(launch);
			entityData.set(LENGTH, (float) len);
			boolean blocked = level.clip(new net.minecraft.world.level.ClipContext(prev, head, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, boss)).getType() != net.minecraft.world.phys.HitResult.Type.MISS;
			for (Player p : players(level, new net.minecraft.world.phys.AABB(prev, head).inflate(HOOK_RADIUS + 1.0))) {
				Vec3 q = p.position().add(0, p.getBbHeight() / 2, 0), seg = head.subtract(prev);
				double u = Math.max(0.0, Math.min(1.0, q.subtract(prev).dot(seg) / seg.lengthSqr()));
				if (!blocked && q.distanceTo(prev.add(seg.scale(u))) <= HOOK_RADIUS) {
					hookedAt = tickCount;
					entityData.set(A, p.getId());
					entityData.set(LIFETIME, tickCount + MARK_TICKS + YANK_TICKS + 2);
					sparks(level, q, 4, 0.4);
					return;
				}
			}
			if (blocked || len >= MERCY_REACH) {
				missed = true;
				entityData.set(LIFETIME, tickCount + 3);
			}
			return;
		}
		if (!(level.getEntity(a()) instanceof Player target) || !target.isAlive()) {
			discard();
			return;
		}
		Vec3 to = target.position().add(0, 1.0, 0);
		aim(to.subtract(from));
		entityData.set(LENGTH, (float) from.distanceTo(to));
		if (level.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, boss)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
			discard();
			return;
		}
		int t = tickCount - hookedAt;
		Vec3 pull = from.subtract(to);
		if (t > MARK_TICKS && t <= MARK_TICKS + YANK_TICKS && pull.length() > 2.5) {
			target.setDeltaMovement(pull.normalize().scale(1.1));
			target.needsSync = true;
		} else if (t == MARK_TICKS + YANK_TICKS + 1) {
			if (pull.length() <= 5.5) {
				boss.attackHit(level, from, target, MERCY_DAMAGE, boss.phase() >= 2 ? 100 : 0, 0);
				sparks(level, to, 6, 0.5);
			}
			discard();
		}
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		if (b() == MERCY) {
			mercyTick(level, boss);
			return;
		}
		Entity e = level.getEntity(a());
		if (!(e instanceof LivingEntity target) || !target.isAlive()) {
			discard();
			return;
		}
		boolean judgement = b() == 1;
		Vec3 from = boss.position().add(0, 2.0, 0), to = target.position().add(0, 1.0, 0);
		setPos(from);
		aim(to.subtract(from));
		entityData.set(LENGTH, (float) from.distanceTo(to));
		if (judgement && tickCount <= PULL_TICKS && target instanceof Player p && p.isBlocking()) {
			sparks(level, to, 6, 0.4);
			boss.chainBroken(); // beginStun cancels this chain too
			discard();
			return;
		}
		if (tickCount > PULL_TICKS) {
			if (!judgement) {
				boss.attackHit(level, from, target, 12.0F, 0, 0);
				sparks(level, to, 4, 0.4);
				discard();
			} else if (tickCount == PULL_TICKS + SLASH_DELAY + 1) {
				if (from.distanceTo(to) <= 5.5) {
					boss.attackHit(level, from, target, 14.0F, 0, 0);
					sparks(level, to, 6, 0.5);
				}
				discard();
			}
			return;
		}
		Vec3 pull = from.subtract(to);
		if (pull.length() > 3.0) {
			target.setDeltaMovement(target.getDeltaMovement().scale(0.6).add(pull.normalize().scale(judgement ? 0.6 : 0.45)));
			target.needsSync = true;
		}
	}
}
