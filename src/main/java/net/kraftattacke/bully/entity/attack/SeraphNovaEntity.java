package net.kraftattacke.bully.entity.attack;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Arena nova: a ground wave (band 3 blocks wide) that grows 1.5 blocks per tick from the boss to 70 blocks. A player standing on the ground inside the band
 * and not behind a block takes 40 + Grievous Wounds once; jumping over the wave avoids it. RADIUS = current radius.
 */
public class SeraphNovaEntity extends SeraphAttackEntity {
	public static final EntityType<SeraphNovaEntity> TYPE = register("seraph_nova", SeraphNovaEntity::new, 1.0F, 1.0F, 32);
	public static final double SPEED = 1.5, RANGE = 70.0;
	private final Set<UUID> hit = new HashSet<>();

	public SeraphNovaEntity(EntityType<? extends SeraphNovaEntity> type, Level level) {
		super(type, level);
	}

	public static void spawn(VaelithEntity boss, Vec3 groundPos) {
		add(spawn(TYPE, boss, groundPos, (int) (RANGE / SPEED) + 2, 0.0F, 0.4F, 0, 0));
	}

	@Override
	protected void serverTick(ServerLevel level, VaelithEntity boss) {
		double r = tickCount * SPEED;
		setRadius((float) r);
		for (ServerPlayer p : level.players()) {
			if (p.isCreative() || p.isSpectator() || hit.contains(p.getUUID())) {
				continue;
			}
			double d = Math.hypot(p.getX() - getX(), p.getZ() - getZ());
			if (d > r || d < r - SPEED * 2) {
				continue;
			}
			hit.add(p.getUUID());
			boolean covered = level.clip(new ClipContext(boss.position().add(0, 1.5, 0), p.position().add(0, 1.0, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss)).getType() != HitResult.Type.MISS;
			if (!p.onGround() || covered) {
				continue; // jumped over the wave or hid behind a block
			}
			boss.attackHit(level, p, 40.0F, 100, 0);
		}
	}
}
