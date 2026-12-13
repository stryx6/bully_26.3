package net.kraftattacke.bully.item;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.kraftattacke.bully.Bully;

/** Spells that keep running for a few seconds (frost field, bloom zone, storm, black hole). Server thread only; effects are particles and entity effects, never blocks. */
public final class SpellZones {
	/** One running spell. tick() runs once per server tick; return false when it is finished. */
	public interface Zone {
		boolean tick();
	}

	private static final List<Zone> ACTIVE = new ArrayList<>();

	private SpellZones() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tickAll());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> ACTIVE.clear());
	}

	private static void tickAll() {
		for (int i = 0; i < ACTIVE.size(); i++) {
			boolean keep;
			try {
				keep = ACTIVE.get(i).tick();
			} catch (RuntimeException error) {
				Bully.LOGGER.warn("Spell zone failed and was removed: {}", error.toString());
				keep = false;
			}
			if (!keep) {
				ACTIVE.remove(i--);
			}
		}
	}

	/** Runs the given number of spell ticks right now; for tests that cast inside one server task and need delayed hits to land. */
	public static void advance(int ticks) {
		for (int i = 0; i < ticks; i++) {
			tickAll();
		}
	}

	public static void add(Zone zone) {
		ACTIVE.add(zone);
	}
}
