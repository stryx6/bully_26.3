package net.kraftattacke.bully.entity;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Opt-in (-PtexShots): the Fallen Seraph in each phase from front, 3/4, side, back, a face close-up, a scythe close-up and 20 blocks away.
 * Copy to src/gametest/java/net/kraftattacke/bully/entity/ (gametest is gitignored) and register it like SeraphMotionShotTest in build.gradle.
 */
public final class VaelithTextureShotTest implements FabricClientGameTest {
	private static final Vec3 START = new Vec3(0.5, 101, 0.5);
	// name, camera offset from the boss feet, look-at offset from the boss feet; the boss faces +z
	private static final Object[][] SHOTS = {
		{"front", new Vec3(0, 2.2, 8), new Vec3(0, 2.0, 0)},
		{"q34", new Vec3(-5.7, 2.6, 5.7), new Vec3(0, 2.0, 0)},
		{"side", new Vec3(8, 2.2, 0), new Vec3(0, 2.0, 0)},
		{"back", new Vec3(0, 2.2, -8), new Vec3(0, 2.0, 0)},
		{"face", new Vec3(0.5, 2.5, 2.3), new Vec3(0, 2.35, 0)},
		{"scythe", new Vec3(-2.6, 2.3, 2.4), new Vec3(-1.1, 2.1, 0)},
		{"scythe2", new Vec3(-3.2, 2.9, 0.2), new Vec3(-1.2, 2.2, 0)},
		{"scythe_head", new Vec3(0.9, 3.7, 2.9), new Vec3(-0.6, 3.3, 1.5)},
		{"scythe_back", new Vec3(3.4, 3.1, 1.2), new Vec3(0, 3.0, 1.2)},
		{"blade_a", new Vec3(-0.2, 3.5, 3.3), new Vec3(-1.3, 3.2, 2.2)},
		{"blade_b", new Vec3(-2.4, 3.4, 1.1), new Vec3(-1.3, 3.2, 2.2)},
		{"wing", new Vec3(3.0, 2.3, -2.0), new Vec3(1.3, 2.0, -0.4)},
		{"far", new Vec3(0, 3.0, 20), new Vec3(0, 2.0, 0)},
	};

	@Override
	public void runTest(ClientGameTestContext ctx) {
		try (var world = ctx.worldBuilder().create()) {
			world.getServer().runOnServer(server -> {
				var p = world.getConnection().getServerPlayer();
				var lvl = (ServerLevel) p.level();
				server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 6000");
				p.setGameMode(GameType.SPECTATOR);
				for (int x = -30; x <= 30; x++) for (int z = -30; z <= 30; z++) lvl.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
				TestArena.barrierBox(lvl, -30, 30, -30, 30);
			});
			ctx.getInput().resizeWindow(1600, 900);
			ctx.runOnClient(client -> { if (!client.gui.hud.isHidden()) client.gui.hud.toggle(); });
			for (int phase = 1; phase <= 3; phase++) {
				final int ph = phase;
				VaelithEntity[] boss = new VaelithEntity[1];
				world.getServer().runOnServer(server -> {
					var lvl = (ServerLevel) world.getConnection().getServerPlayer().level();
					boss[0] = VaelithEntity.TYPE.create(lvl, EntitySpawnReason.COMMAND);
					boss[0].setPos(START);
					boss[0].setNoAi(true);
					boss[0].setNoGravity(true);
					lvl.addFreshEntity(boss[0]);
					boss[0].debugAttack("SCYTHE", ph);
				});
				ctx.waitTicks(120); // past the spawn crystal
				for (Object[] shot : SHOTS) {
					world.getServer().runOnServer(server -> {
						boss[0].setYRot(0);
						boss[0].yBodyRot = 0;
						boss[0].setYHeadRot(0);
						Vec3 eye = START.add((Vec3) shot[1]), look = START.add((Vec3) shot[2]).subtract(eye);
						float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
						float pitch = (float) -Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z)));
						var p = world.getConnection().getServerPlayer();
						p.teleportTo((ServerLevel) p.level(), eye.x, eye.y - 1.62, eye.z, java.util.Set.of(), yaw, pitch, false);
					});
					ctx.waitTicks(6);
					ctx.takeScreenshot("tx_p" + ph + "_" + shot[0]);
				}
				world.getServer().runOnServer(server -> boss[0].discard());
				ctx.waitTicks(5);
			}
		}
	}
}
