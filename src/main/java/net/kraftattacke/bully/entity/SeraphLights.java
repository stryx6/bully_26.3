package net.kraftattacke.bully.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Real world light for the Fallen Seraph's effects (never the model itself): temporary minecraft:light blocks that
 * follow its arrows, rise as a column during phase changes and death, ring outward with the shockwave and flash on
 * impacts. Lights only go into air, are removed only if still a light block, and are cleared on save and stop.
 */
public final class SeraphLights {
	private static final double RANGE = 96.0;
	private static Map<Key, Integer> placed = new HashMap<>();
	private static final List<Flash> FLASHES = new ArrayList<>();

	private SeraphLights() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(SeraphLights::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(SeraphLights::clearAll);
		ServerLifecycleEvents.BEFORE_SAVE.register((server, flush, force) -> clearAll(server));
	}

	/** Short light flash (level 15) at an impact point. */
	public static void flash(ServerLevel level, Vec3 pos, int ticks) {
		FLASHES.add(new Flash(level.dimension(), BlockPos.containing(pos), ticks));
	}

	private static void tick(MinecraftServer server) {
		Map<Key, Integer> want = new HashMap<>();
		Set<Integer> seen = new HashSet<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerLevel level = (ServerLevel) player.level();
			var box = player.getBoundingBox().inflate(RANGE);
			for (VaelithEntity boss : level.getEntitiesOfClass(VaelithEntity.class, box)) {
				if (seen.add(boss.getId())) {
					bossLights(level, boss, want);
				}
			}
			for (SeraphArrow arrow : level.getEntitiesOfClass(SeraphArrow.class, box)) {
				if (seen.add(arrow.getId())) {
					want(level, BlockPos.containing(arrow.position()), 12, want);
				}
			}
		}
		FLASHES.removeIf(f -> f.ticks-- <= 0);
		for (Flash f : FLASHES) {
			ServerLevel level = server.getLevel(f.dimension);
			if (level != null) {
				want(level, f.pos, 15, want);
				want(level, f.pos.above(), 15, want);
			}
		}
		apply(server, want);
	}

	private static void bossLights(ServerLevel level, VaelithEntity boss, Map<Key, Integer> want) {
		BlockPos feet = boss.blockPosition();
		int tt = boss.transitionTick();
		boolean dying = boss.isDeadOrDying();
		if (boss.isPunishWindow() && !dying) { // light pool on the ground under the boss while it is open
			BlockPos p = feet;
			for (int i = 0; i < 16 && level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty(); i++) {
				p = p.below();
			}
			want(level, p, 12, want);
		}
		if (tt <= 0 && !dying) {
			return; // idle boss: no light on the model (user rule), effects only
		}
		if (dying || (tt >= 50 && tt < 112)) { // the light pillar: column of light up to 24 blocks
			for (int y = 0; y <= 24; y += 4) {
				want(level, feet.above(y), 15, want);
			}
		}
		if (tt >= 100 && tt < 116) { // shockwave: ring of light flying outward
			double r = (tt - 100) * 1.5 + 1.0;
			for (int i = 0; i < 12; i++) {
				double a = Math.PI * 2 * i / 12;
				want(level, BlockPos.containing(boss.getX() + Math.cos(a) * r, boss.getY() + 1, boss.getZ() + Math.sin(a) * r), 15, want);
			}
		}
	}

	private static void want(ServerLevel level, BlockPos pos, int light, Map<Key, Integer> want) {
		Key key = new Key(level.dimension(), pos.immutable());
		BlockState s = level.getBlockState(key.pos);
		if (s.isAir() || (s.getBlock() == Blocks.LIGHT && placed.containsKey(key))) {
			want.merge(key, light, Math::max);
		}
	}

	private static void apply(MinecraftServer server, Map<Key, Integer> want) {
		for (Key key : placed.keySet()) {
			if (!want.containsKey(key)) {
				remove(server, key);
			}
		}
		for (Map.Entry<Key, Integer> e : want.entrySet()) {
			if (e.getValue().equals(placed.get(e.getKey()))) {
				continue;
			}
			ServerLevel level = server.getLevel(e.getKey().dimension);
			if (level != null) {
				level.setBlock(e.getKey().pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, e.getValue()), 3);
			}
		}
		placed = want;
	}

	private static void remove(MinecraftServer server, Key key) {
		ServerLevel level = server.getLevel(key.dimension);
		if (level != null && level.getBlockState(key.pos).getBlock() == Blocks.LIGHT) {
			level.setBlock(key.pos, Blocks.AIR.defaultBlockState(), 3);
		}
	}

	private static void clearAll(MinecraftServer server) {
		placed.keySet().forEach(k -> remove(server, k));
		placed = new HashMap<>();
		FLASHES.clear();
	}

	private record Key(ResourceKey<Level> dimension, BlockPos pos) {
	}

	private static final class Flash {
		final ResourceKey<Level> dimension;
		final BlockPos pos;
		int ticks;

		Flash(ResourceKey<Level> dimension, BlockPos pos, int ticks) {
			this.dimension = dimension;
			this.pos = pos;
			this.ticks = ticks;
		}
	}
}
