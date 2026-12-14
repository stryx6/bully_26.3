package net.kraftattacke.bully.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.item.MagicWandItem;
import net.kraftattacke.bully.item.ModItems;
import net.kraftattacke.bully.network.MagicWandBeamPayload;
import net.minecraft.client.Camera;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

public final class MagicWandVisuals {
	private static final int FULL_BRIGHT_LIGHT = 0xF000F0;
	private static final int CIRCLE_ALPHA = 235;
	private static final java.util.Map<java.util.UUID, Float> LAST_CHARGE = new java.util.HashMap<>();
	private static final java.util.Set<java.util.UUID> FULLY_CHARGED = new java.util.HashSet<>();
	private static long lastCueTick = -1;
	private static final int BEAM_LIFETIME_TICKS = 20;
	private static final int CIRCLE_LIFETIME_TICKS = 55; // unused; see circleLifetime()
	private static final int CIRCLE_FADE_TICKS = 12;
	private static final java.util.Map<java.util.UUID, Double> PHASE = new java.util.HashMap<>();
	private static final java.util.Map<java.util.UUID, Double> LAST_ANIM = new java.util.HashMap<>();
	private static final java.util.Map<java.util.UUID, Double> FULL_AT = new java.util.HashMap<>();
	/** Ground circle left behind after the cast: player -> {mode index, radius, game tick it ends}. */
	private static final java.util.Map<java.util.UUID, Object[]> GROUND_GHOSTS = new java.util.HashMap<>();
	private static final double BEAM_RADIUS = 0.09;
	private static final double CHARGED_TEXTURE_BACK_OFFSET = 0.20;
	private static final double CIRCLE_FORWARD_OFFSET = 2.0;
	private static final double CIRCLE_VERTICAL_OFFSET = 0.0;
	private static final double CIRCLE_HAND_OFFSET = 0.0;
	private static final double CIRCLE_TEXTURE_PIXELS = 32.0;
	private static final double CIRCLE_DEPTH_PIXELS = 1.0;
	private static final double CIRCLE_GROUND_MARGIN = 0.035;
	private static final double MIN_CAMERA_RAY_DISTANCE = 0.35;
	private static final double CHARGED_TEXTURE_SIZE_MULTIPLIER = 1.33;
	private static final List<BeamEffect> BEAMS = new ArrayList<>();

	/** Per-element look so the three circles do not move alike: degrees per tick for each layer, pulse strength/speed, size. */
	private record ModeStyle(double innerSpin, double outerSpin, double groundScale) {
	}

	private static ModeStyle style(String modeId) {
		return switch (modeId) {
			case "blue" -> new ModeStyle(-2.0, 1.2, 1.1);
			case "green" -> new ModeStyle(3.5, -3.5, 1.0);
			case "yellow" -> new ModeStyle(9.0, -5.0, 1.05);
			case "purple" -> new ModeStyle(-2.0, 1.2, 1.0); // slow and calm: the black hole circle should not whirl
			case "black" -> new ModeStyle(1.5, -1.5, 1.0);
			default -> new ModeStyle(6.0, -3.0, 0.95);
		};
	}

	/** The solid floor straight below the player (within 64 blocks), or null in open air over the void; keeps ground circles on real ground while flying. */
	private static Vec3 groundBelow(Minecraft client, AbstractClientPlayer player, Vec3 feet) {
		if (player.onGround()) {
			return feet;
		}
		BlockHitResult hit = client.level.clip(new ClipContext(feet.add(0.0, 0.2, 0.0), feet.add(0.0, -64.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return hit.getType() == HitResult.Type.BLOCK ? new Vec3(feet.x, hit.getLocation().y, feet.z) : null;
	}

	/** How long the circles stay in the air after the cast: the configured hold time plus a short fade. */
	private static int circleLifetime() {
		return Math.round(net.kraftattacke.bully.config.BullyConfig.get().visuals.circleHoldSeconds * 20.0F) + CIRCLE_FADE_TICKS;
	}

	/** Smooth animation clock in ticks, independent of the 20 TPS game time. */
	private static double animTime() {
		return (System.nanoTime() / 1_000_000L % 100_000_000L) / 50.0;
	}

	private static Vec3[] rotate(Vec3 right, Vec3 up, double degrees) {
		double radians = Math.toRadians(degrees);
		double cos = Math.cos(radians);
		double sin = Math.sin(radians);
		return new Vec3[] {right.scale(cos).add(up.scale(sin)), right.scale(-sin).add(up.scale(cos))};
	}

	/** Four concentric circle layers spinning against each other. Flat ones lie on the ground, top face at center. */
	private static void submitCircleStack(LevelRenderContext context, String ringSuffix, String variant, String modeId, Vec3 center, Vec3 normal, Vec3 right, Vec3 up,
			double radius, double time, int alpha, boolean flat, Vec3 cameraPosition) {
		ModeStyle style = style(modeId);
		String secondRing = ringSuffix.equals("_star") ? "_charged" : "_star";
		int runeAlpha = (int) (alpha * (0.65 + 0.35 * Math.sin(time * 0.28)));
		Object[][] layers = {
				{ringSuffix, 1.0, style.outerSpin()},
				{secondRing, 0.70, -style.outerSpin() * 0.8},
				{"_runes", 0.40, style.innerSpin() * 0.6},
				{"", 0.30, style.innerSpin()}
		};
		for (int i = 0; i < layers.length; i++) {
			double layerRadius = radius * (double) layers[i][1];
			Vec3[] basis = rotate(right, up, (double) layers[i][2] * time);
			Vec3 layerCenter = center.add(normal.scale(0.02 * i));
			if (flat) {
				layerCenter = layerCenter.subtract(normal.scale(layerRadius * CIRCLE_DEPTH_PIXELS / CIRCLE_TEXTURE_PIXELS));
			}
			Identifier texture = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/effect/magic_circle_" + modeId + variant + layers[i][0] + ".png");
			submitTexturedVolume(context, texture, layerCenter, normal, basis[0], basis[1], layerRadius, i == 2 ? runeAlpha : alpha, flat, cameraPosition);
		}
	}

	/** start = charge (0..1) at which this circle appears.
	 * Where one hovering circle sits relative to the caster: side/up/back in the aim frame, plus the beam it fires (0 = none).
	 *  ring = big first layer, variant = texture set ("" main, "_sat" satellites, "_gnd" ground/accent). */
	private record Emitter(double side, double up, double back, double radius, double beamRadius, String ring, String variant, double start) {
	}

	/** Every spell gets its own arrangement of circles above and behind the caster (kept high so the third-person camera is not inside them). */
	/** Each spell breathes differently: ice shivers, life swells slowly, storm jitters, the black hole heaves, fire throbs. */
	private static double pulseScale(String modeId, double time, int i) {
		return switch (modeId) {
			case "blue" -> 1.0 + 0.03 * Math.sin(time * 0.30 + i);
			case "green" -> 1.0 + 0.09 * Math.sin(time * 0.16 + i * 0.8);
			case "yellow" -> 1.0 + 0.06 * Math.sin(time * 0.9 + i * 2.0);
			case "purple" -> 1.0 + 0.08 * Math.sin(time * 0.10 + i * 0.5);
			default -> 1.0 + 0.05 * Math.sin(time * 0.40 + i);
		};
	}

	private static double flicker(String modeId, double time, int i) {
		return modeId.equals("yellow") ? 0.72 + 0.28 * Math.sin(time * 1.9 + i * 3.0) : 1.0;
	}

	private static double sway(String modeId, double time, int i) {
		return switch (modeId) {
			case "blue" -> 0.12 * Math.sin(time * 0.15 + i);
			case "green" -> 0.10 * Math.sin(time * 0.10 + i);
			case "purple" -> 0.06 * Math.sin(time * 0.08);
			default -> 0.0;
		};
	}

	private static List<Emitter> emitters(String modeId, double time) {
		List<Emitter> list = new ArrayList<>();
		switch (modeId) {
			// Ice: a wide fan of seven lances, with a second tier of smaller circles above.
			case "blue" -> {
				double[] side = {-4.8, -3.8, -2.1, 0.0, 2.1, 3.8, 4.8};
				double[] height = {1.6, 2.2, 2.7, 2.9, 2.7, 2.2, 1.6};
				double[] radius = {0.75, 0.9, 1.0, 1.15, 1.0, 0.9, 0.75};
				double[] beam = {0.04, 0.05, 0.06, 0.08, 0.06, 0.05, 0.04};
				for (int i = 0; i < side.length; i++) {
					double[] start = {0.45, 0.30, 0.15, 0.0, 0.15, 0.30, 0.45};
						list.add(new Emitter(side[i], height[i], 1.5, radius[i], beam[i], "_star", i == 3 ? "" : "_sat", start[i]));
				}
				list.add(new Emitter(-1.1, 4.3, 1.9, 0.55, 0.0, "_charged", "_gnd", 0.55));
				list.add(new Emitter(1.1, 4.3, 1.9, 0.55, 0.0, "_charged", "_gnd", 0.55));
				list.add(new Emitter(-3.0, 3.9, 1.8, 0.50, 0.0, "_charged", "_gnd", 0.70));
				list.add(new Emitter(3.0, 3.9, 1.8, 0.50, 0.0, "_charged", "_gnd", 0.70));
			}
			// Life: a big rune circle, four small ones orbiting it, four tiny ones orbiting the other way.
			case "green" -> {
				list.add(new Emitter(0.0, 2.1, 1.8, 1.20, 0.08, "_charged", "", 0.0));
				list.add(new Emitter(-2.6, 1.9, 1.5, 0.7, 0.04, "_star", "_sat", 0.35));
				list.add(new Emitter(2.6, 1.9, 1.5, 0.7, 0.04, "_star", "_sat", 0.35));
				list.add(new Emitter(0.0, 3.6, 1.3, 0.55, 0.0, "_charged", "_gnd", 0.65));
			}
			// Storm: a wide arc of crackling circles high above the caster.
			case "yellow" -> {
				// Storm has no circles in the air: its look is the thunder cloud and bolts from SpellFx.
			}
			// Black hole: one big slow gate behind the caster and a smaller one right behind it on the same centre line, so it reads as one clean portal.
			case "purple" -> {
				list.add(new Emitter(0.0, 2.4, 2.4, 1.7, 0.1, "_charged", "", 0.0));
				list.add(new Emitter(0.0, 2.4, 3.1, 1.05, 0.0, "_star", "_sat", 0.5));
			}
			// Shadow step: a single dark circle in front of the caster, two small ones beside it.
			case "black" -> {
				// Shadow Step has no circles; its charge look is drawn by SpellFx.charging.
			}
			// Fire: three rings behind each other growing toward the back (the beam leaves the rear one), and a crown of six small rings around it.
			default -> {
				list.add(new Emitter(0.0, 1.7, 0.9, 0.80, 0.0, "_charged", "", 0.0));
				list.add(new Emitter(0.0, 1.9, 1.8, 1.15, 0.0, "_charged", "", 0.25));
				list.add(new Emitter(0.0, 2.2, 2.9, 1.60, 0.15, "_charged", "", 0.50));
				for (int i = 0; i < 6; i++) {
					double angle = Math.toRadians(30.0 + 60.0 * i);
					list.add(new Emitter(Math.cos(angle) * 2.2, 2.2 + Math.sin(angle) * 2.2, 2.9, 0.40, 0.0, "_star", "_sat", 0.70));
				}
			}
		}
		return list;
	}

	private MagicWandVisuals() {
	}

	public static void register() {
		MagicWandTargeting.register();
		ClientPlayNetworking.registerGlobalReceiver(MagicWandBeamPayload.TYPE, (payload, context) -> addBeam(context.client(), payload));
		LevelRenderEvents.COLLECT_SUBMITS.register(MagicWandVisuals::render);
	}

	private static void addBeam(Minecraft client, MagicWandBeamPayload payload) {
		if (client.level == null) {
			return;
		}

		AbstractClientPlayer caster = shooterNear(client, payload.start());
		Vec3 eye = caster != null ? caster.getEyePosition() : payload.start();
		Vec3 aim = payload.end().subtract(eye);
		Vec3 dir = aim.length() < 0.5 ? new Vec3(0.0, 0.0, 1.0) : aim.normalize();
		// The circles are pinned to where and how the caster stood when firing; they do not follow the player afterwards.
		if (normalizeMode(payload.modeId()).equals("red")) {
			castEmberLance(client, caster, payload);
			return;
		}
		if (normalizeMode(payload.modeId()).equals("blue")) {
			castFrostBurst(client, caster, payload);
			return;
		}
		if (normalizeMode(payload.modeId()).equals("yellow")) {
			castStorm(client, caster, payload);
			return;
		}
		if (normalizeMode(payload.modeId()).equals("purple")) {
			castBlackHole(client, caster, payload);
			return;
		}
		if (normalizeMode(payload.modeId()).equals("green")) {
			castLifeBloom(client, caster, payload);
			return;
		}
		BeamEffect effect = new BeamEffect(payload.start(), payload.end(), normalizeMode(payload.modeId()), client.level.getGameTime(), eye, dir,
				caster != null ? LAST_CHARGE.getOrDefault(caster.getUUID(), 1.0F) : 1.0F, caster != null ? PHASE.getOrDefault(caster.getUUID(), 0.0) : 0.0);
		BEAMS.add(effect);
		spawnMuzzleBlast(client, effect);
		if (BEAMS.size() > 64) {
			BEAMS.removeFirst();
		}
	}

	/** Ember Lance is drawn by the effect layer; in first person the lance leaves the wand crystal on screen. */
	private static void castEmberLance(Minecraft client, AbstractClientPlayer caster, MagicWandBeamPayload payload) {
		float charge = caster != null ? LAST_CHARGE.getOrDefault(caster.getUUID(), 1.0F) : 1.0F;
		boolean firstPerson = caster != null && caster == client.player && client.options.getCameraType() == CameraType.FIRST_PERSON && client.getCameraEntity() == client.player;
		java.util.function.Supplier<Vec3> tip = firstPerson
				? () -> firstPersonCrystalPosition(client, client.gameRenderer.mainCamera(), client.gameRenderer.mainCamera().position())
				: payload::start;
		net.kraftattacke.bully.client.vfx.EmberLance.cast(caster != null ? caster.getUUID() : new java.util.UUID(0L, 0L), tip, payload.start(), payload.end(), charge);
	}

	/** Frost Burst is drawn by the effect layer: the crystals leave the seal behind the caster, or the wand crystal in first person. */
	private static void castFrostBurst(Minecraft client, AbstractClientPlayer caster, MagicWandBeamPayload payload) {
		float charge = caster != null ? LAST_CHARGE.getOrDefault(caster.getUUID(), 1.0F) : 1.0F;
		boolean firstPerson = caster != null && caster == client.player && client.options.getCameraType() == CameraType.FIRST_PERSON && client.getCameraEntity() == client.player;
		java.util.function.Supplier<Vec3> tip = firstPerson
				? () -> firstPersonCrystalPosition(client, client.gameRenderer.mainCamera(), client.gameRenderer.mainCamera().position())
				: payload::start;
		net.kraftattacke.bully.client.vfx.FrostBurst.cast(caster != null ? caster.getUUID() : new java.util.UUID(0L, 0L), tip, payload.start(), payload.end(), charge);
	}

	/** Storm is drawn by the effect layer; the seals fire up into the cloud, and in first person one bolt leaves the wand crystal. */
	private static void castStorm(Minecraft client, AbstractClientPlayer caster, MagicWandBeamPayload payload) {
		float charge = caster != null ? LAST_CHARGE.getOrDefault(caster.getUUID(), 1.0F) : 1.0F;
		boolean firstPerson = caster != null && caster == client.player && client.options.getCameraType() == CameraType.FIRST_PERSON && client.getCameraEntity() == client.player;
		java.util.function.Supplier<Vec3> tip = firstPerson
				? () -> firstPersonCrystalPosition(client, client.gameRenderer.mainCamera(), client.gameRenderer.mainCamera().position())
				: payload::start;
		net.kraftattacke.bully.client.vfx.StormSpell.cast(caster != null ? caster.getUUID() : new java.util.UUID(0L, 0L), tip, payload.end(), charge);
	}

	/** Black Hole is drawn by the effect layer; the thread leaves the wand crystal in first person. */
	private static void castBlackHole(Minecraft client, AbstractClientPlayer caster, MagicWandBeamPayload payload) {
		boolean firstPerson = caster != null && caster == client.player && client.options.getCameraType() == CameraType.FIRST_PERSON && client.getCameraEntity() == client.player;
		java.util.function.Supplier<Vec3> tip = firstPerson
				? () -> firstPersonCrystalPosition(client, client.gameRenderer.mainCamera(), client.gameRenderer.mainCamera().position())
				: payload::start;
		net.kraftattacke.bully.client.vfx.BlackHole.cast(caster != null ? caster.getUUID() : new java.util.UUID(0L, 0L), tip, payload.end());
	}

	/** Life Bloom is drawn by the effect layer too; in first person the seed leaves the wand crystal on screen. */
	private static void castLifeBloom(Minecraft client, AbstractClientPlayer caster, MagicWandBeamPayload payload) {
		boolean firstPerson = caster != null && caster == client.player && client.options.getCameraType() == CameraType.FIRST_PERSON && client.getCameraEntity() == client.player;
		java.util.function.Supplier<Vec3> tip = firstPerson
				? () -> firstPersonCrystalPosition(client, client.gameRenderer.mainCamera(), client.gameRenderer.mainCamera().position())
				: payload::start;
		net.kraftattacke.bully.client.vfx.LifeBloom.cast(caster != null ? caster.getUUID() : new java.util.UUID(0L, 0L), tip, payload.start(), payload.end());
	}

	private static void render(LevelRenderContext context) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			BEAMS.clear();
			return;
		}

		Camera camera = client.gameRenderer.mainCamera();
		Vec3 cameraPosition = camera.position();
		renderChargingTextures(context, client, camera, cameraPosition);
		renderBeams(context, client, cameraPosition);
	}

	private static void renderChargingTextures(LevelRenderContext context, Minecraft client, Camera camera, Vec3 cameraPosition) {
		float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		long gameTime = client.level.getGameTime();
		boolean newTick = gameTime != lastCueTick;
		lastCueTick = gameTime;
		for (AbstractClientPlayer player : client.level.players()) {
			ItemStack stack = player.getUseItem();
			if (!player.isUsingItem() || stack.isEmpty() || stack.getItem() != ModItems.MAGIC_WAND) {
				FULLY_CHARGED.remove(player.getUUID());
				FULL_AT.remove(player.getUUID());
				renderGroundGhost(context, player, partialTick, gameTime, cameraPosition);
				continue;
			}

			float charge = Math.min(1.0F, player.getTicksUsingItem() / (float) MagicWandItem.fullChargeTicks());
			boolean full = charge >= 1.0F;
			LAST_CHARGE.put(player.getUUID(), charge);
			String modeId = normalizeMode(MagicWandItem.getModeId(stack));
			if (modeId.equals("blue")) {
				// Frost Burst has its own effect layer: a ground circle and a frost seal with crystals
				boolean firstPerson = player == client.player && client.options.getCameraType() == CameraType.FIRST_PERSON && client.getCameraEntity() == client.player;
				net.kraftattacke.bully.client.vfx.FrostBurst.charging(player, partialTick, firstPerson);
				continue;
			}
			if (modeId.equals("red")) {
				// Ember Lance has its own effect layer: a ground circle and a back circle
				boolean firstPerson = player == client.player && client.options.getCameraType() == CameraType.FIRST_PERSON && client.getCameraEntity() == client.player;
				net.kraftattacke.bully.client.vfx.EmberLance.charging(player, partialTick, firstPerson);
				continue;
			}
			if (modeId.equals("yellow")) {
				// Storm has its own effect layer: a ground circle and crackling seals behind the caster
				boolean firstPerson = player == client.player && client.options.getCameraType() == CameraType.FIRST_PERSON && client.getCameraEntity() == client.player;
				net.kraftattacke.bully.client.vfx.StormSpell.charging(player, partialTick, firstPerson);
				continue;
			}
			if (modeId.equals("black")) {
				boolean firstPerson = player == client.player && client.options.getCameraType() == CameraType.FIRST_PERSON && client.getCameraEntity() == client.player;
				net.kraftattacke.bully.client.vfx.ShadowStep.charging(player, partialTick, firstPerson);
				continue;
			}
			if (modeId.equals("purple")) {
				// Black Hole has its own effect layer too: a ground circle and a small void behind the caster
				boolean firstPerson = player == client.player && client.options.getCameraType() == CameraType.FIRST_PERSON && client.getCameraEntity() == client.player;
				net.kraftattacke.bully.client.vfx.BlackHole.charging(player, partialTick, firstPerson);
				continue;
			}
			if (modeId.equals("green")) {
				// Life Bloom has its own effect layer: a ground circle and a blossom seal behind the back
				boolean firstPerson = player == client.player && client.options.getCameraType() == CameraType.FIRST_PERSON && client.getCameraEntity() == client.player;
				net.kraftattacke.bully.client.vfx.LifeBloom.charging(player, partialTick, firstPerson);
				continue;
			}
			Vec3 feet = player.getPosition(partialTick);
			Vec3 ground = groundBelow(client, player, feet);
			double groundRadius = (1.7 + charge * 2.3) * style(modeId).groundScale();
			GROUND_GHOSTS.remove(player.getUUID());
			// Spin is doubled when the charge completes and eases back to normal speed over two seconds.
			double now = animTime();
			double sinceFull = full ? now - FULL_AT.computeIfAbsent(player.getUUID(), id -> now) : 1000.0;
			double time = advancePhase(player.getUUID(), 1.0 + Math.max(0.0, 1.0 - sinceFull / 40.0));
			if (!modeId.equals("black")) {
				if (ground != null) {
				GROUND_GHOSTS.put(player.getUUID(), new Object[] {modeId, groundRadius, 0L, ground});
				submitCircleStack(context, "_star", "_gnd", modeId, ground.add(0.0, 0.03, 0.0), new Vec3(0.0, 1.0, 0.0), new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 0.0, 1.0), groundRadius, time, CIRCLE_ALPHA, true, cameraPosition);
				}
				submitEmitterCircles(context, modeId, player.getEyePosition(partialTick), player.getViewVector(partialTick), charge, time, CIRCLE_ALPHA, cameraPosition, null, gameTime, 0);
			}
			if (modeId.equals("black")) {
				Vec3 landing = MagicWandItem.shadowStepTarget(client.level, player, charge);
				if (landing != null) {
					BlockHitResult down = client.level.clip(new ClipContext(landing.add(0.0, 0.3, 0.0), landing.add(0.0, -3.5, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
					SpellFx.preview(context, down.getType() == HitResult.Type.BLOCK ? new Vec3(landing.x, down.getLocation().y, landing.z) : landing, cameraPosition);
				}
			}
			if (ground != null) {
				SpellFx.charging(context, modeId, ground, charge, full, cameraPosition);
			}

			if (full && !modeId.equals("black") && !modeId.equals("yellow") && !modeId.equals("purple")) {
				// Unmistakable "ready" cue: faster spin, a one-time burst, and sparks rising from the circle.
				ParticleOptions cue = switch (modeId) {
					case "blue" -> ParticleTypes.END_ROD;
					case "green" -> ParticleTypes.HAPPY_VILLAGER;
					case "yellow" -> ParticleTypes.ELECTRIC_SPARK;
					case "purple" -> ParticleTypes.PORTAL;
					case "black" -> ParticleTypes.LARGE_SMOKE;
					default -> ParticleTypes.FLAME;
				};
					boolean ice = modeId.equals("blue");
					int burst = switch (modeId) { case "red", "blue", "green" -> ice ? 16 : 48; default -> 6; };
					if (FULLY_CHARGED.add(player.getUUID())) {
						for (int i = 0; i < burst; i++) {
							double angle = Math.PI * 2.0 * i / burst;
						client.level.addParticle(cue, feet.x + Math.cos(angle) * groundRadius, feet.y + 0.1, feet.z + Math.sin(angle) * groundRadius,
								Math.cos(angle) * 0.1, 0.25, Math.sin(angle) * 0.1);
					}
					} else if (newTick && (!ice || gameTime % 3 == 0)) {
						for (int i = 0; i < (modeId.equals("yellow") || modeId.equals("purple") || modeId.equals("black") ? 1 : (ice ? 1 : 4)); i++) {
						double angle = Math.random() * Math.PI * 2.0;
						double radius = groundRadius * (0.5 + Math.random() * 0.5);
						client.level.addParticle(cue, feet.x + Math.cos(angle) * radius, feet.y + 0.1, feet.z + Math.sin(angle) * radius, 0.0, 0.12, 0.0);
					}
				}
			}
		}
	}

	/** Spin clock per player that can change speed without the circles jumping: it adds up elapsed time times the current multiplier. */
	private static double advancePhase(java.util.UUID id, double multiplier) {
		double now = animTime();
		Double last = LAST_ANIM.put(id, now);
		double phase = PHASE.getOrDefault(id, 0.0) + (last == null ? 0.0 : Math.min(5.0, now - last)) * multiplier;
		PHASE.put(id, phase);
		return phase;
	}

	/** After the cast the ground circle fades out slowly instead of vanishing at once. */
	private static void renderGroundGhost(LevelRenderContext context, AbstractClientPlayer player, float partialTick, long gameTime, Vec3 cameraPosition) {
		Object[] ghost = GROUND_GHOSTS.get(player.getUUID());
		if (ghost == null) {
			return;
		}
		long end = (long) ghost[2];
		if (end == 0L) {
			end = gameTime + circleLifetime();
			ghost[2] = end;
		}
		double remaining = end - gameTime - partialTick;
		if (remaining <= 0.0) {
			GROUND_GHOSTS.remove(player.getUUID());
			return;
		}
		int alpha = (int) (CIRCLE_ALPHA * Mth.clamp(remaining / CIRCLE_FADE_TICKS, 0.0, 1.0));
		String modeId = (String) ghost[0];
		submitCircleStack(context, "_star", "_gnd", modeId, ((Vec3) ghost[3]).add(0.0, 0.03, 0.0), new Vec3(0.0, 1.0, 0.0),
				new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 0.0, 1.0), (double) ghost[1], advancePhase(player.getUUID(), 1.0), alpha, true, cameraPosition);
	}

	private static void renderBeams(LevelRenderContext context, Minecraft client, Vec3 cameraPosition) {
		Camera camera = client.gameRenderer.mainCamera();
		long gameTime = client.level.getGameTime();
		Iterator<BeamEffect> iterator = BEAMS.iterator();
		while (iterator.hasNext()) {
			BeamEffect beam = iterator.next();
			int age = (int) (gameTime - beam.startedAtGameTime());
			if (age > circleLifetime()) {
				iterator.remove();
				continue;
			}

			boolean beamLive = age <= BEAM_LIFETIME_TICKS;
			float fade = 1.0F - Math.min(age, BEAM_LIFETIME_TICKS) / (float) BEAM_LIFETIME_TICKS;
			int alpha = Mth.clamp((int) (230 * fade), 40, 230);
			AbstractClientPlayer shooter = shooterNear(client, beam.start());
			boolean firstPersonShot = shooter != null && shooter == client.player && client.options.getCameraType() == CameraType.FIRST_PERSON
						&& client.getCameraEntity() == client.player && cameraPosition.distanceToSqr(client.player.getEyePosition()) < 1.0; // a freecam is not the player's own view: shoot from the player then
			if (beamLive && (shooter == null || firstPersonShot)) {
				// First person: the beam leaves the wand crystal. Everyone else sees it leave the circles.
				Vec3 start = firstPersonShot ? firstPersonCrystalPosition(client, camera, cameraPosition) : beam.start();
				submitBeam(context, beam, start, cameraPosition, gameTime, alpha, BEAM_RADIUS);
			}
			submitEmitters(context, beam, cameraPosition, gameTime, age, alpha, !firstPersonShot && beamLive);
		}
	}

	private static AbstractClientPlayer shooterNear(Minecraft client, Vec3 start) {
		AbstractClientPlayer best = null;
		double bestDistance = 16.0;
		for (AbstractClientPlayer player : client.level.players()) {
			double distance = player.getEyePosition().distanceToSqr(start);
			if (distance < bestDistance) {
				bestDistance = distance;
				best = player;
			}
		}
		return best;
	}

	private static void submitTexturedVolume(LevelRenderContext context, Identifier texture, Vec3 center, Vec3 forward, Vec3 right, Vec3 up, double halfSize, int alpha, boolean topOnly, Vec3 cameraPosition) {
		double halfDepth = halfSize * CIRCLE_DEPTH_PIXELS / CIRCLE_TEXTURE_PIXELS;
		Vec3 depth = forward.normalize().scale(halfDepth);
		Vec3 frontCenter = center.subtract(depth);
		Vec3 backCenter = center.add(depth);
		Vec3 frontLowerLeft = frontCenter.add(right.scale(-halfSize)).add(up.scale(-halfSize)).subtract(cameraPosition);
		Vec3 frontLowerRight = frontCenter.add(right.scale(halfSize)).add(up.scale(-halfSize)).subtract(cameraPosition);
		Vec3 frontUpperRight = frontCenter.add(right.scale(halfSize)).add(up.scale(halfSize)).subtract(cameraPosition);
		Vec3 frontUpperLeft = frontCenter.add(right.scale(-halfSize)).add(up.scale(halfSize)).subtract(cameraPosition);
		Vec3 backLowerLeft = backCenter.add(right.scale(-halfSize)).add(up.scale(-halfSize)).subtract(cameraPosition);
		Vec3 backLowerRight = backCenter.add(right.scale(halfSize)).add(up.scale(-halfSize)).subtract(cameraPosition);
		Vec3 backUpperRight = backCenter.add(right.scale(halfSize)).add(up.scale(halfSize)).subtract(cameraPosition);
		Vec3 backUpperLeft = backCenter.add(right.scale(-halfSize)).add(up.scale(halfSize)).subtract(cameraPosition);
		RenderType renderType = RenderTypes.entityTranslucent(texture);

		context.submitNodeCollector().submitCustomGeometry(new PoseStack(), renderType, (pose, vertices) -> {
			if (!topOnly) {
			addQuad(vertices, pose, frontLowerLeft, frontLowerRight, frontUpperRight, frontUpperLeft, 255, 255, 255, alpha);
			}
			addQuad(vertices, pose, backLowerRight, backLowerLeft, backUpperLeft, backUpperRight, 255, 255, 255, alpha);
			if (topOnly) {
				return;
			}
			addTexturedQuad(vertices, pose, frontLowerLeft, backLowerLeft, backLowerRight, frontLowerRight, 0.0F, 1.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 255, 255, 255, alpha);
			addTexturedQuad(vertices, pose, frontUpperRight, backUpperRight, backUpperLeft, frontUpperLeft, 1.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 255, 255, 255, alpha);
			addTexturedQuad(vertices, pose, frontUpperLeft, backUpperLeft, backLowerLeft, frontLowerLeft, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 1.0F, 255, 255, 255, alpha);
			addTexturedQuad(vertices, pose, frontLowerRight, backLowerRight, backUpperRight, frontUpperRight, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.0F, 1.0F, 0.0F, 255, 255, 255, alpha);
		});
	}

	private static void submitBeam(LevelRenderContext context, BeamEffect beam, Vec3 start, Vec3 cameraPosition, long gameTime, int alpha, double radius) {
		Vec3 end = beam.end();
		Vec3 axis = end.subtract(start);
		double length = axis.length();
		if (length < 0.01) {
			return;
		}

		Vec3 forward = axis.normalize();
		Vec3 right = perpendicularTo(forward).scale(radius);
		Vec3 up = forward.cross(right).normalize().scale(radius);
		Vec3 startRelative = start.subtract(cameraPosition);
		Vec3 endRelative = end.subtract(cameraPosition);
		int color = beamColor(beam.modeId());
		int red = color >> 16 & 0xFF;
		int green = color >> 8 & 0xFF;
		int blue = color & 0xFF;
		float vStart = -(gameTime % 80) * 0.025F;
		float vEnd = vStart + (float) length * 0.45F;
		RenderType renderType = RenderTypes.beaconBeam(BeaconRenderer.BEAM_LOCATION, true);

		context.submitNodeCollector().submitCustomGeometry(new PoseStack(), renderType, (pose, vertices) -> {
			addBeamRibbon(vertices, pose, startRelative, endRelative, right, red, green, blue, alpha, vStart, vEnd);
			addBeamRibbon(vertices, pose, startRelative, endRelative, up, red, green, blue, alpha, vStart, vEnd);
		});
	}

	/**
	 * Where the wand's floating crystal is on screen in first person. Computed from the wand model's
	 * firstperson_righthand display transform (rotation [0,90,-28], translation [13.75,-8.25,-12.75]) and the crystal cube
	 * (center 1/23.5/1) plus vanilla's arm offset: about 0.98 right, 0.03 up, 1.59 ahead of the camera.
	 * The hand is drawn with a fixed 70 degree FOV, so the offset is rescaled to the player's real FOV.
	 */
	private static Vec3 firstPersonCrystalPosition(Minecraft client, Camera camera, Vec3 cameraPosition) {
		double scale = Math.tan(Math.toRadians(client.options.fov().get() / 2.0)) / Math.tan(Math.toRadians(35.0));
		// classic wand: {right, up, ahead} of its crystal. The three 3D styles (halo / twisted / rune) hold the orb at nearly the same screen spot, so they share one value.
		ItemStack held = client.player.getMainHandItem().getItem() == ModItems.MAGIC_WAND ? client.player.getMainHandItem() : client.player.getOffhandItem();
		double[] o = MagicWandItem.wandStyle(held).isEmpty() ? new double[] {0.98, 0.03, 1.59} : new double[] {0.94, 0.27, 1.47};
		Vec3 right = toVec3(camera.leftVector()).scale(-1.0);
		return cameraPosition
				.add(right.scale(o[0] * scale))
				.add(toVec3(camera.upVector()).scale(o[1] * scale))
				.add(toVec3(camera.forwardVector()).scale(o[2]));
	}

	/** After the cast the circles keep their charge size, fire the beams, then fade. */
	private static void submitEmitters(LevelRenderContext context, BeamEffect beam, Vec3 cameraPosition, long gameTime, int age, int beamAlpha, boolean withBeams) {
		int circleAlpha = (int) (CIRCLE_ALPHA * Mth.clamp((circleLifetime() - age) / (double) CIRCLE_FADE_TICKS, 0.0, 1.0));
		if (circleAlpha <= 0) {
			return;
		}
		// The clock keeps running from the value at the cast, so the runes keep turning while the circles hang in place.
		submitEmitterCircles(context, beam.modeId(), beam.eye(), beam.dir(), beam.charge(), beam.phase() + age * 1.3, circleAlpha, cameraPosition, withBeams ? beam : null, gameTime, beamAlpha);
	}

	/** The hovering circles behind the caster; with a beam given they also fire it. */
	private static void submitEmitterCircles(LevelRenderContext context, String modeId, Vec3 eye, Vec3 dir, float charge, double time, int alpha,
			Vec3 cameraPosition, BeamEffect beam, long gameTime, int beamAlpha) {
		Vec3 right = perpendicularTo(dir);
		Vec3 up = right.cross(dir).normalize();
		int idx = -1;
		for (Emitter emitter : emitters(modeId, time)) {
			idx++;
			if (charge <= emitter.start()) {
				continue;
			}
			double local = (charge - emitter.start()) / (1.0 - emitter.start());
			double scale = (0.15 + 0.85 * local) * pulseScale(modeId, time, idx);
			int fadedAlpha = (int) (alpha * Mth.clamp(local * 4.0, 0.0, 1.0) * flicker(modeId, time, idx));
			Vec3 center = eye.add(right.scale(emitter.side())).add(up.scale(emitter.up() + sway(modeId, time, idx))).subtract(dir.scale(emitter.back()));
			// Circles around the third-person camera would hide everything: fade them out when close.
			int visible = (int) (fadedAlpha * Mth.clamp((center.distanceTo(cameraPosition) - 1.5) / 2.0, 0.0, 1.0));
			if (visible > 3) {
				submitCircleStack(context, emitter.ring(), emitter.variant(), modeId, center, dir, right, up, emitter.radius() * scale, time, visible, false, cameraPosition);
			}
			if (beam != null && emitter.beamRadius() > 0.0) {
				submitBeam(context, beam, center, cameraPosition, gameTime, beamAlpha, emitter.beamRadius());
			}
		}
	}

	/** Muzzle blast through every circle at the moment of the cast; a different one per spell. */
	private static void spawnMuzzleBlast(Minecraft client, BeamEffect beam) {
		if (beam.modeId().equals("yellow") || beam.modeId().equals("purple") || beam.modeId().equals("black")) {
			return; // these spells are pure animated models, no particles
		}
		AbstractClientPlayer shooter = shooterNear(client, beam.start());
		if (shooter == null) {
			return;
		}
		Vec3 eye = shooter.getEyePosition();
		Vec3 aim = beam.end().subtract(eye);
		if (aim.length() < 0.5) {
			return;
		}
		Vec3 dir = aim.normalize();
		Vec3 right = perpendicularTo(dir);
		Vec3 up = right.cross(dir).normalize();
		ParticleOptions main = switch (beam.modeId()) {
			case "blue" -> ParticleTypes.SNOWFLAKE;
			case "green" -> ParticleTypes.HAPPY_VILLAGER;
			case "yellow" -> ParticleTypes.ELECTRIC_SPARK;
			case "purple" -> ParticleTypes.PORTAL;
			case "black" -> ParticleTypes.SQUID_INK;
			default -> ParticleTypes.FLAME;
		};
		ParticleOptions accent = switch (beam.modeId()) {
			case "blue" -> ParticleTypes.END_ROD;
			case "green" -> ParticleTypes.COMPOSTER;
			case "yellow" -> ParticleTypes.END_ROD;
			case "purple" -> ParticleTypes.REVERSE_PORTAL;
			case "black" -> ParticleTypes.LARGE_SMOKE;
			default -> ParticleTypes.LARGE_SMOKE;
		};
		float shotCharge = LAST_CHARGE.getOrDefault(shooter.getUUID(), 1.0F);
		for (Emitter emitter : emitters(beam.modeId(), animTime())) {
			if (shotCharge <= emitter.start()) {
				continue;
			}
			Vec3 center = eye.add(right.scale(emitter.side())).add(up.scale(emitter.up())).subtract(dir.scale(emitter.back()));
			for (int i = 0; i < 28; i++) {
				double angle = Math.PI * 2.0 * i / 28.0;
				Vec3 radial = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
				Vec3 position = center.add(radial.scale(emitter.radius() * 0.85));
				Vec3 velocity = dir.scale(0.45).add(radial.scale(0.12));
				client.level.addParticle(i % 3 == 0 ? accent : main, position.x, position.y, position.z, velocity.x, velocity.y, velocity.z);
			}
		}
	}

	private static void addBeamRibbon(VertexConsumer vertices, PoseStack.Pose pose, Vec3 start, Vec3 end, Vec3 offset, int red, int green, int blue, int alpha, float vStart, float vEnd) {
		Vec3 startA = start.add(offset);
		Vec3 startB = start.subtract(offset);
		Vec3 endB = end.subtract(offset);
		Vec3 endA = end.add(offset);
		addVertex(vertices, pose, startA, 0.0F, vStart, red, green, blue, alpha);
		addVertex(vertices, pose, startB, 1.0F, vStart, red, green, blue, alpha);
		addVertex(vertices, pose, endB, 1.0F, vEnd, red, green, blue, alpha);
		addVertex(vertices, pose, endA, 0.0F, vEnd, red, green, blue, alpha);
	}

	private static void addQuad(VertexConsumer vertices, PoseStack.Pose pose, Vec3 lowerLeft, Vec3 lowerRight, Vec3 upperRight, Vec3 upperLeft, int red, int green, int blue, int alpha) {
		addVertex(vertices, pose, lowerLeft, 0.0F, 1.0F, red, green, blue, alpha);
		addVertex(vertices, pose, lowerRight, 1.0F, 1.0F, red, green, blue, alpha);
		addVertex(vertices, pose, upperRight, 1.0F, 0.0F, red, green, blue, alpha);
		addVertex(vertices, pose, upperLeft, 0.0F, 0.0F, red, green, blue, alpha);
	}

	private static void addTexturedQuad(VertexConsumer vertices, PoseStack.Pose pose, Vec3 first, Vec3 second, Vec3 third, Vec3 fourth, float u1, float v1, float u2, float v2, float u3, float v3, float u4, float v4, int red, int green, int blue, int alpha) {
		addVertex(vertices, pose, first, u1, v1, red, green, blue, alpha);
		addVertex(vertices, pose, second, u2, v2, red, green, blue, alpha);
		addVertex(vertices, pose, third, u3, v3, red, green, blue, alpha);
		addVertex(vertices, pose, fourth, u4, v4, red, green, blue, alpha);
	}

	private static void addVertex(VertexConsumer vertices, PoseStack.Pose pose, Vec3 point, float u, float v, int red, int green, int blue, int alpha) {
		vertices.addVertex(pose, (float) point.x, (float) point.y, (float) point.z)
				.setColor(red, green, blue, alpha)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(FULL_BRIGHT_LIGHT)
				.setNormal(pose, 0.0F, 1.0F, 0.0F);
	}

	private static Identifier magicCircleTexture(String modeId, boolean charged) {
		return Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/effect/magic_circle_" + modeId + (charged ? "_charged.png" : ".png"));
	}

	private static String normalizeMode(String modeId) {
		return switch (modeId.toLowerCase(Locale.ROOT)) {
			case "blue" -> "blue";
			case "green" -> "green";
			case "yellow" -> "yellow";
			case "purple" -> "purple";
			case "black" -> "black";
			default -> "red";
		};
	}

	private static int beamColor(String modeId) {
		return switch (normalizeMode(modeId)) {
			case "blue" -> 0x1582E8;
			case "green" -> 0x0DB53A;
			case "yellow" -> 0xE8C20A;
			case "purple" -> 0x8A2BE2;
			case "black" -> 0x0A0710;
			default -> 0xCC2D25;
		};
	}

	private static Vec3 perpendicularTo(Vec3 forward) {
		Vec3 right = forward.cross(new Vec3(0.0, 1.0, 0.0));
		if (right.lengthSqr() < 0.001) {
			return new Vec3(1.0, 0.0, 0.0);
		}
		return right.normalize();
	}

	private static Vec3 toVec3(Vector3fc vector) {
		return new Vec3(vector.x(), vector.y(), vector.z());
	}

	private record BeamEffect(Vec3 start, Vec3 end, String modeId, long startedAtGameTime, Vec3 eye, Vec3 dir, float charge, double phase) {
	}
}
