package net.kraftattacke.bully.command;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.config.BullyConfig;
import net.kraftattacke.bully.item.MagicWandItem;
import net.kraftattacke.bully.item.SwordCoating;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;

public final class ModCommands {
	private ModCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				dispatcher.register(Commands.literal("bully")
						// COMMANDS_GAMEMASTER is the classic op level 2, like /gamemode.
						.requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
						.then(Commands.literal("reload").executes(ctx -> reload(ctx.getSource())))
						.then(Commands.literal("sound").then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word())
								.suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(net.kraftattacke.bully.ModSounds.ALL.keySet(), b))
								.executes(ctx -> playSound(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name")))))
						.then(Commands.literal("summon_seraph").executes(ctx -> summonSeraph(ctx.getSource())))
						.then(Commands.literal("shockwave")
								.then(Commands.literal("large").executes(ctx -> shockwave(ctx.getSource(), net.kraftattacke.bully.effect.ShockwaveFx.LARGE)))
								.then(Commands.literal("small").executes(ctx -> shockwave(ctx.getSource(), net.kraftattacke.bully.effect.ShockwaveFx.SMALL))))));
	}

	/** Test command: /bully sound <key> plays a mod sound at the caller. */
	private static int playSound(CommandSourceStack source, String name) {
		net.minecraft.sounds.SoundEvent sound = net.kraftattacke.bully.ModSounds.ALL.get(name);
		if (sound == null) {
			source.sendFailure(Component.translatable("message.bully.unknown_sound", name));
			return 0;
		}
		net.minecraft.world.phys.Vec3 p = source.getPosition();
		source.getLevel().playSound(null, p.x, p.y, p.z, sound, net.minecraft.sounds.SoundSource.MASTER, 1.0F, 1.0F);
		return 1;
	}

	/** Test command: plays the shockwave at the caller's position. */
	private static int shockwave(CommandSourceStack source, float radius) {
		net.kraftattacke.bully.effect.ShockwaveFx.send(source.getLevel(), source.getPosition(), radius, net.kraftattacke.bully.effect.ShockwaveFx.GOLD);
		return 1;
	}

	private static int summonSeraph(CommandSourceStack source) {
		net.minecraft.server.level.ServerLevel level = source.getLevel();
		net.kraftattacke.bully.entity.VaelithEntity boss = net.kraftattacke.bully.entity.VaelithEntity.TYPE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		if (boss == null) {
			return 0;
		}
		boss.setPos(source.getPosition().add(0, 6, 0));
		level.addFreshEntity(boss);
		source.sendSuccess(() -> Component.translatable("message.bully.seraph_summoned"), true);
		return 1;
	}

	private static int reload(CommandSourceStack source) {
		try {
			BullyConfig.load();
			SwordCoating.reload();
			MagicWandItem.applyConfig();
		} catch (Exception error) {
			Bully.LOGGER.warn("Failed to reload bully config", error);
			source.sendFailure(Component.translatable("message.bully.config_load_failed"));
			return 0;
		}
		source.sendSuccess(() -> Component.translatable("message.bully.config_reloaded"), true);
		return 1;
	}
}
