package net.kraftattacke.bully.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.phys.Vec3;

/**
 * Code-awarded parts of the Bully advancement tab (data/bully/advancement): summoning Vaelith and the two hidden challenges.
 * Each fighter's death count is noted when they first come near the boss; a kill with an unchanged count is flawless.
 */
final class SeraphAdvancements {
	static final double FIGHT_RANGE = 64.0;
	private static final int SWIFT_TICKS = 5 * 60 * 20;

	/** shortcut: lives only as long as the entity, so a world reload restarts the snapshot (and the swift timer); persist it in NBT if that matters. */
	private final Map<UUID, Integer> deathsAtStart = new HashMap<>();

	static void awardSummon(ServerLevel level, Vec3 pos) {
		for (ServerPlayer p : level.getPlayers(p -> p.position().closerThan(pos, FIGHT_RANGE))) {
			award(p, "summon_vaelith", "summoned");
		}
	}

	/** Called about once a second while the boss lives. */
	void noteFighters(ServerLevel level, Vec3 pos) {
		for (ServerPlayer p : level.getPlayers(p -> p.position().closerThan(pos, FIGHT_RANGE))) {
			deathsAtStart.putIfAbsent(p.getUUID(), deaths(p));
		}
	}

	void awardKill(ServerLevel level, Vec3 pos, int fightTicks) {
		for (ServerPlayer p : level.getPlayers(p -> p.position().closerThan(pos, FIGHT_RANGE))) {
			Integer before = deathsAtStart.get(p.getUUID());
			if (before != null && before == deaths(p)) {
				award(p, "vaelith_flawless", "flawless");
			}
			if (fightTicks <= SWIFT_TICKS) {
				award(p, "vaelith_swift", "swift");
			}
		}
	}

	private static int deaths(ServerPlayer p) {
		return p.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
	}

	private static void award(ServerPlayer p, String path, String criterion) {
		AdvancementHolder adv = p.level().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath("bully", path));
		if (adv != null) {
			p.getAdvancements().award(adv, criterion);
		}
	}
}
