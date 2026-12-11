package net.kraftattacke.bully.item;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.network.WandStylePayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Per-player wand look. The wish is kept per player UUID in config/bully_looks.json; the look itself lives on every wand
 * stack (custom data + custom_model_data), so other players see the style of the wand in your hand. Wands in the
 * inventory are switched when you pick a style, on join, and once a second (craft / pickup / chest).
 */
public final class WandStyles {
	/** Command name -> stored style ("" = the classic wand). */
	public static final List<String> NAMES = List.of("classic", "twisted", "halo", "rune");

	private static final Gson GSON = new Gson();
	private static final Map<UUID, String> WISHES = new ConcurrentHashMap<>();

	private WandStyles() {
	}

	public static void register() {
		load();
		PayloadTypeRegistry.serverboundPlay().register(WandStylePayload.TYPE, WandStylePayload.CODEC);
		// the client config only sets a default: a style the player already chose is kept
		ServerPlayNetworking.registerGlobalReceiver(WandStylePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (NAMES.contains(payload.style()) && !WISHES.containsKey(player.getUUID())) {
				set(player, payload.style());
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> apply(handler.getPlayer()));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 == 0) {
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					apply(player);
				}
			}
		});
	}

	/** Remembers the player's look and switches all their wands. {@code name} must be one of {@link #NAMES}. */
	public static void set(ServerPlayer player, String name) {
		WISHES.put(player.getUUID(), name);
		save();
		apply(player);
	}

	private static void apply(ServerPlayer player) {
		String name = WISHES.get(player.getUUID());
		if (name == null) {
			return;
		}
		String style = name.equals("classic") ? "" : name;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.is(ModItems.MAGIC_WAND) && !MagicWandItem.wandStyle(stack).equals(style)) {
				MagicWandItem.setWandStyle(stack, style);
			}
		}
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("bully_looks.json");
	}

	private static void load() {
		try {
			if (Files.exists(file())) {
				Map<UUID, String> read = GSON.fromJson(Files.readString(file()), new TypeToken<Map<UUID, String>>() { }.getType());
				if (read != null) {
					WISHES.putAll(read);
				}
			}
		} catch (Exception error) {
			Bully.LOGGER.warn("Could not read {}: {}", file(), error.toString());
		}
	}

	private static void save() {
		try {
			Files.writeString(file(), GSON.toJson(WISHES));
		} catch (IOException error) {
			Bully.LOGGER.warn("Could not write {}: {}", file(), error.toString());
		}
	}
}
