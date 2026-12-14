package net.kraftattacke.bully.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.SeraphCinematics.Kind;
import net.kraftattacke.bully.network.SeraphCinematicPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Client half of the Fallen Seraph cinematics: one timeline at a time (impact frame, light pillar, inward glow,
 * shockwave flash, title card) plus camera shake for attack impacts. Shake is applied in GameRendererShakeMixin.
 */
public final class SeraphCinematicsClient {
	static final int GOLD = 0xFFC24A, WARM = 0xFFE08A, WHITE = 0xFFFFFF, GREY = 0x4A4743, BLACK = 0x121110;
	private static final RandomSource RNG = RandomSource.create();

	private static Kind kind;
	private static int age = -1, entityId;
	private static Vec3 origin = Vec3.ZERO;
	/** Short camera kick for the caster of a spell (strength units like impact shake). */
	public static void kick(float strength) {
		impactShake = Math.max(impactShake, strength);
	}

	/** Shake from one-shot impacts, in "strength" units (1.0 = about 2.5 degrees), decays every tick. */
	private static float impactShake;
	private static float flash;
	private static int flashRgb = WHITE;
	private static long clock;

	private SeraphCinematicsClient() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(SeraphCinematicPayload.TYPE, (p, ctx) -> receive(p));
		ClientTickEvents.END_CLIENT_TICK.register(SeraphCinematicsClient::tick);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "seraph_cinematic"), SeraphCinematicsClient::hud);
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(SeraphCinematicsClient::render);
	}

	static void receive(SeraphCinematicPayload p) {
		Kind k = Kind.values()[Mth.clamp(p.kind(), 0, Kind.values().length - 1)];
		Vec3 pos = new Vec3(p.x(), p.y(), p.z());
		if (k == Kind.TELEGRAPH) {
			TELEGRAPHS.add(new Telegraph(pos, Math.max(0.5F, p.strength()), Math.max(1, p.ticks()), clock, phaseTint(p.entityId())));
			return;
		}
		if (k == Kind.MELEE) {
			net.kraftattacke.bully.client.vfx.BossMeleeFx.receive(p);
			return;
		}
		if (k == Kind.SLASH || k == Kind.BLADE) {
			SeraphSlashFx.receive(p, k, clock, bossPhase(p.entityId()));
			return;
		}
		if (k == Kind.IMPACT) {
			Minecraft mc = Minecraft.getInstance();
			double d = mc.player == null ? 0 : Math.sqrt(mc.player.distanceToSqr(pos));
			impactShake = Math.max(impactShake, p.strength() * (float) Math.max(0.0, 1.0 - d / 32.0));
			burst(pos, color(), (int) (2 + 4 * p.strength()), 0.25 + 0.4 * p.strength());
			return;
		}
		kind = k;
		age = 0;
		entityId = p.entityId();
		origin = pos;
	}

	// ------------------------------------------------------------------ timeline

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.isPaused()) {
			if (mc.level == null) {
				age = -1;
			}
			return;
		}
		clock++;
		impactShake *= 0.82F;
		flash *= 0.8F;
		arenaPhase = 0;
		watchBosses(mc);
		net.kraftattacke.bully.client.vfx.BossMeleeFx.tick(mc);
		tickTelegraphs();
		tickArena(mc);
		if (age < 0) {
			return;
		}
		Entity boss = mc.level.getEntity(entityId);
		if (boss != null) {
			origin = boss.position();
		}
		Vec3 core = origin.add(0, 1.8, 0);
		int t = age++;
		switch (kind) {
			case PHASE_2, PHASE_3 -> tickPhase(t, core);
			case INTRO -> tickIntro(t, core);
			case DEATH -> tickDeath(t, core);
			default -> {
			}
		}
		if (age > length(kind)) {
			age = -1;
		}
	}

	// ------------------------------------------------------------------ ground telegraphs

	private record Telegraph(Vec3 pos, float radius, int ticks, long start, int rgb) {
	}

	private static final java.util.List<Telegraph> TELEGRAPHS = new java.util.ArrayList<>();

	static int bossPhase(int bossId) {
		Minecraft mc = Minecraft.getInstance();
		Entity e = mc.level == null ? null : mc.level.getEntity(bossId);
		return e instanceof net.kraftattacke.bully.entity.VaelithEntity s ? s.syncedPhase() : 1;
	}

	/** Steady tint for telegraphs: warm gold in phase 1, gold after (warnings must read, so never the dark weapon colors). */
	private static int phaseTint(int bossId) {
		Minecraft mc = Minecraft.getInstance();
		Entity e = mc.level == null ? null : mc.level.getEntity(bossId);
		return e instanceof net.kraftattacke.bully.entity.VaelithEntity s && s.syncedPhase() >= 2 ? GOLD : WARM;
	}

	private static void tickTelegraphs() {
		TELEGRAPHS.removeIf(g -> clock - g.start() > g.ticks() + fade(g));
		for (Telegraph g : TELEGRAPHS) {
			long t = clock - g.start();
			if (t < g.ticks() && t % 3 == 0) { // a spark now and then on the rim, the rendered ring does the work
				double a = RNG.nextDouble() * Math.PI * 2;
				particle(dust(g.rgb(), 0.5F), g.pos().add(Math.cos(a) * g.radius(), 0.15, Math.sin(a) * g.radius()), new Vec3(0, 0.04, 0));
			} else if (t == g.ticks() && g.ticks() > 0) { // lands
			}
		}
	}

	/** Landing frame length: telegraphs flash briefly, cinematic ground rings (ticks 0) sweep outward longer. */
	private static int fade(Telegraph g) {
		return g.ticks() == 0 ? 14 : 6;
	}

	/** Ring that tightens from 1.4x to the hit radius and fills from the center: the fill reaching the rim = the hit. */
	private static void renderTelegraphs(net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext context) {
		if (TELEGRAPHS.isEmpty()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		float now = clock + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		for (Telegraph g : TELEGRAPHS) {
			float t = now - g.start();
			Vec3 at = g.pos().add(0, 0.06, 0);
			if (t < g.ticks()) {
				float f = t / g.ticks();
				SpellFx.colored(g.rgb(), () -> {
					SpellFx.flat(context, SpellFx.tex("ring"), at, g.radius() * (1.4 - 0.4 * f), t * 4.0, (int) (110 + 145 * f), cam);
					SpellFx.flat(context, SpellFx.tex("shockwave"), at.add(0, 0.01, 0), g.radius() * f, 0.0, (int) (60 + 120 * f), cam);
				});
			} else {
				float fade = Mth.clamp(1.0F - (t - g.ticks()) / fade(g), 0.0F, 1.0F);
				boolean sweep = g.ticks() == 0;
				double r = g.radius() * (sweep ? 0.2 + 0.8 * Math.sqrt(1.0F - fade) : 1.0 + 0.3 * (1.0F - fade));
				SpellFx.colored(sweep ? g.rgb() : WHITE, () -> SpellFx.flat(context, SpellFx.tex("ring"), at, r, 0.0, (int) (255 * fade), cam));
				if (sweep) { // white-hot inner edge
					SpellFx.colored(WHITE, () -> SpellFx.flat(context, SpellFx.tex("ring"), at.add(0, 0.01, 0), r * 0.92, 0.0, (int) (200 * fade), cam));
				}
			}
		}
	}

	// ------------------------------------------------------------------ punish window signal

	/** Boss id -> ground point under it and the clock when its punish window opened. */
	private record Punish(Vec3 ground, long since) {
	}

	private static final java.util.Map<Integer, Punish> PUNISH = new java.util.HashMap<>();

	/** Open window: a warm white ring on the ground under the boss breathes; on opening it sweeps out once. Effects only, no model glow. */
	private static void tickPunish(Minecraft mc, net.kraftattacke.bully.entity.VaelithEntity b) {
		if (!b.isPunishWindow() || b.isDeadOrDying()) {
			PUNISH.remove(b.getId());
			return;
		}
		Vec3 ground = groundBelow(mc, b.position());
		Punish old = PUNISH.get(b.getId());
		if (old == null) {
			groundRing(ground, WARM, 5.0F); // "now!" cue
		}
		PUNISH.put(b.getId(), new Punish(ground, old == null ? clock : old.since()));
		if (clock % 5 == 0) {
			double a = RNG.nextDouble() * Math.PI * 2;
			particle(dust(GOLD, 0.5F), ground.add(Math.cos(a) * 2.2, 0.1, Math.sin(a) * 2.2), new Vec3(0, 0.05, 0));
		}
	}

	/** First solid block top within 16 blocks below p (the boss hovers), else p itself. */
	private static Vec3 groundBelow(Minecraft mc, Vec3 p) {
		net.minecraft.core.BlockPos.MutableBlockPos m = net.minecraft.core.BlockPos.containing(p).mutable();
		for (int i = 0; i < 16; i++, m.move(0, -1, 0)) {
			if (!mc.level.getBlockState(m).getCollisionShape(mc.level, m).isEmpty()) {
				return new Vec3(p.x, m.getY() + 1.0, p.z);
			}
		}
		return p;
	}

	private static void renderPunish(net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext context, Vec3 cam, float now) {
		PUNISH.values().removeIf(w -> now - w.since() > 200); // stale entries (boss unloaded)
		for (Punish w : PUNISH.values()) {
			float t = now - w.since();
			float pulse = 0.75F + 0.25F * Mth.sin(t * 0.35F);
			Vec3 at = w.ground().add(0, 0.05, 0);
			SpellFx.colored(WARM, () -> SpellFx.flat(context, SpellFx.tex("ring"), at, 2.4 * pulse + 0.3, t * 2.0, (int) (200 * pulse), cam));
			SpellFx.colored(WHITE, () -> SpellFx.flat(context, SpellFx.tex("shockwave"), at.add(0, 0.01, 0), 2.2, 0.0, (int) (70 * pulse), cam));
		}
	}

	// ------------------------------------------------------------------ phase arena: ambient particles + weather

	/** Highest phase of a living boss within 64 blocks, 0 if none (set every tick in watchBosses). */
	private static int arenaPhase;
	/** The boss's real phase-3 storm darkens the sky to night; capping thunder keeps it dark-clouded, not black. */
	private static final float THUNDER_CAP = 0.45F;
	/** Server thunder level hidden by the cap, -1 = not capping. */
	private static float realThunder = -1;

	private static void tickArena(Minecraft mc) {
		var level = mc.level;
		if (mc.player != null && arenaPhase >= 2) {
			Vec3 me = mc.player.position();
			for (int i = 0; i < (clock % (arenaPhase == 2 ? 4 : 2) == 0 ? 1 : 0); i++) {
				Vec3 p = me.add(RNG.nextGaussian() * 10, RNG.nextDouble() * 8 - 2, RNG.nextGaussian() * 10);
				if (arenaPhase == 2) { // gold and grey embers drift up
					particle(dust(RNG.nextInt(3) == 0 ? GREY : GOLD, 0.5F), p, new Vec3(0, 0.03, 0));
				} else { // black ash with gold sparks falls
					particle(RNG.nextBoolean() ? ParticleTypes.ASH : dust(RNG.nextInt(3) == 0 ? GOLD : BLACK, 0.5F), p.add(0, 6, 0), new Vec3(0, -0.06, 0));
				}
			}
			if (arenaPhase >= 3 && RNG.nextInt(160) == 0) {
				level.setSkyFlashTime(2); // distant lightning, sky only
			}
		}
		float th = level.getThunderLevel(1.0F);
		if (arenaPhase >= 3) {
			if (th > THUNDER_CAP + 1e-4F) { // server sent more thunder: remember it, show the cap
				realThunder = th;
				level.setThunderLevel(THUNDER_CAP);
			} else if (th < THUNDER_CAP - 1e-4F) {
				realThunder = -1; // under the cap, nothing hidden
			}
		} else if (realThunder >= 0) { // fight over: hand the real value back
			level.setThunderLevel(realThunder);
			realThunder = -1;
		}
	}

	// ------------------------------------------------------------------ rendered light beam

	/** Beam strength 0..1 for the current frame: a camera-facing column of light, readable even in daylight. */
	private static float beam(float t) {
		return switch (kind) {
			case PHASE_2, PHASE_3 -> t < 50 ? 0 : t < 100 ? (t - 50) / 50.0F : t < 112 ? 1.0F - (t - 100) / 12.0F : 0;
			case INTRO -> t < 65 ? 0 : t < 70 ? (t - 65) / 5.0F : t < 100 ? 1.0F - (t - 70) / 30.0F : 0;
			case DEATH -> t < 40 ? 0 : t < 120 ? (t - 40) / 80.0F : t < 135 ? 1.0F - (t - 120) / 15.0F : 0;
			default -> 0;
		};
	}

	private static void render(net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext context) {
		renderTelegraphs(context);
		Minecraft mc0 = Minecraft.getInstance();
		net.kraftattacke.bully.client.vfx.BossStateFx.frame(mc0);
		SeraphSlashFx.render(context, mc0.gameRenderer.mainCamera().position(), clock + mc0.getDeltaTracker().getGameTimeDeltaPartialTick(false));
		if (!PUNISH.isEmpty()) {
			Minecraft m = Minecraft.getInstance();
			renderPunish(context, m.gameRenderer.mainCamera().position(), clock + m.getDeltaTracker().getGameTimeDeltaPartialTick(false));
		}
		if (age < 0) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		float t = age + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		float b = beam(t);
		if (b < 0.02F) {
			return;
		}
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		Vec3 base = origin.add(0, -0.5, 0);
		float pulse = 0.85F + 0.15F * Mth.sin(t * 0.9F);
		SpellFx.colored(beamColor(), () -> {
			SpellFx.standing(context, SpellFx.tex("beam"), base, 0.4 + 2.2 * b, 80.0, 0.9 * b * pulse, cam); // outer glow
			SpellFx.flat(context, SpellFx.tex("ring"), origin.add(0, 0.08, 0), 1.5 + 4.0 * b, t * 3.0, (int) (230 * b), cam);
		});
		SpellFx.colored(WHITE, () -> {
			SpellFx.standing(context, SpellFx.tex("beam"), base, 0.15 + 0.8 * b, 80.0, b, cam); // hot core
			SpellFx.billboard(context, SpellFx.tex("flash"), origin.add(0, 1.8, 0), 1.0 + 2.5 * b * pulse, (int) (255 * b), cam);
		});
	}

	/** Phase changes and death need no packet: they follow the boss's synced transitionTick() and health. */
	private static void watchBosses(Minecraft mc) {
		if (mc.player == null) {
			return;
		}
		for (var b : mc.level.getEntitiesOfClass(net.kraftattacke.bully.entity.VaelithEntity.class, mc.player.getBoundingBox().inflate(96.0))) {
			if (!b.isDeadOrDying() && b.distanceToSqr(mc.player) < 64 * 64) {
				arenaPhase = Math.max(arenaPhase, b.syncedPhase());
			}
			tickPunish(mc, b);
			int tt = b.transitionTick();
			if (tt > 0 && (age < 0 || entityId != b.getId() || (kind != Kind.PHASE_2 && kind != Kind.PHASE_3))) {
				int next = tt < net.kraftattacke.bully.entity.VaelithEntity.TRANSITION_SWITCH ? b.syncedPhase() + 1 : b.syncedPhase(); // PHASE flips at TRANSITION_SWITCH
				kind = next <= 2 ? Kind.PHASE_2 : Kind.PHASE_3;
				entityId = b.getId();
				age = tt - 1; // join mid-cutscene in step with the server
				origin = b.position();
			} else if (b.isDeadOrDying() && (age < 0 || kind != Kind.DEATH || entityId != b.getId())) {
				kind = Kind.DEATH;
				entityId = b.getId();
				age = 0;
				origin = b.position();
			}
		}
	}

	/** User: far fewer particles. The rendered beam, ground rings, HUD flash and camera carry the scene; particles only accent. */
	private static void tickPhase(int t, Vec3 core) {
		int c = color();
		if (t == 0) { // bar breaks: a few shards of light fly off
			burst(core, c, 6, 0.9);
			flash(WHITE, 1.0F);
		}
		if (t < 20 && t % 5 == 0) { // embers drift down
			particle(dust(c, 0.6F), core.add(RNG.nextGaussian() * 1.2, RNG.nextGaussian(), RNG.nextGaussian() * 1.2), new Vec3(0, -0.05, 0));
		}
		if (t >= 50 && t < 100 && t % 3 == 0) { // rises: the beam is rendered, a few motes are pulled inward
			inward(core, c, 1 + (int) ((t - 50) / 25.0F), 9.0);
		}
		if (t == 100) { // shockwave: rendered ground ring + flash
			groundRing(origin, beamColor(), 9.0F);
			burst(core, c, 8, 1.2);
			flash(beamColor(), 0.85F);
		}
	}

	private static void tickIntro(int t, Vec3 core) {
		if (t < 50 && t % 5 == 0) {
			inward(origin.add(0, 6.6, 0), GOLD, 1, 6.0);
		}
		if (t == 50) { // crystal shatters
			flash(WHITE, 1.0F);
			burst(origin.add(0, 6.6, 0), GOLD, 8, 1.0);
		}
		if (t == 65) { // lands on the altar
			flash(GOLD, 0.6F);
			groundRing(origin, GOLD, 6.0F);
		}
	}

	private static void tickDeath(int t, Vec3 core) {
		int c = color();
		if (t == 0) {
			flash(WHITE, 1.0F);
			burst(core, c, 6, 0.8);
		}
		if (t >= 40 && t < 120 && t % 3 == 0) { // cracks of light grow
			inward(core, WHITE, 1 + (int) ((t - 40) / 40.0F), 7.0);
		}
		if (t == 120) { // light explosion
			flash(WHITE, 1.0F);
			groundRing(origin, WHITE, 12.0F);
			burst(core, GOLD, 10, 1.6);
		}
	}

	/** Rendered white-hot ring on the ground that flares and fades (reuses the telegraph's landing frame). */
	private static void groundRing(Vec3 at, int rgb, float radius) {
		TELEGRAPHS.add(new Telegraph(at, radius, 0, clock, rgb));
	}

	static int length(Kind k) {
		return switch (k) {
			case INTRO -> 140;
			case PHASE_2, PHASE_3 -> 160;
			case DEATH -> 200;
			default -> 0;
		};
	}

	/** No violet (user rule). Phase 1 / intro gold+warm, phase 2 gold+red, phase 3 dark red+gold, death gold+white (the light returns). */
	private static int color() {
		Kind k = kind == null ? Kind.IMPACT : kind;
		int phase;
		if (age >= 0 && k != Kind.IMPACT) {
			phase = switch (k) {
				case PHASE_2 -> 2;
				case PHASE_3 -> 3;
				case DEATH -> 4;
				default -> 1;
			};
		} else {
			Minecraft mc = Minecraft.getInstance();
			Entity e = mc.level == null ? null : mc.level.getEntity(entityId);
			phase = e instanceof net.kraftattacke.bully.entity.VaelithEntity s ? s.syncedPhase() : 1;
		}
		int r = RNG.nextInt(3);
		return switch (phase) {
			case 2 -> r == 0 ? GREY : GOLD;
			case 3 -> r == 0 ? BLACK : GOLD;
			case 4 -> r == 0 ? WHITE : GOLD;
			default -> r == 0 ? WARM : GOLD;
		};
	}

	/** Tint of the rendered light beam and HUD flashes: one steady color per cutscene. */
	private static int beamColor() {
		return switch (kind) {
			case PHASE_2 -> GOLD;
			case PHASE_3 -> BLACK; // dark outer beam, the white core carries it
			case DEATH -> WHITE;
			default -> WARM;
		};
	}

	// ------------------------------------------------------------------ camera

	/** Current shake in strength units: impacts plus the timeline's own curve. */
	static float shake(float partial) {
		float s = impactShake;
		if (age >= 0) {
			float t = age + partial;
			s = Math.max(s, switch (kind) {
				case PHASE_2, PHASE_3 -> t < 12 ? 1.0F - t / 12.0F : t < 50 ? 0.0F : t < 100 ? 0.05F + (t - 50) / 50.0F * 0.35F : t < 125 ? 1.2F * (1.0F - (t - 100) / 25.0F) : 0.0F;
				case INTRO -> t > 50 && t < 60 ? 0.5F : t > 65 && t < 85 ? 0.9F * (1.0F - (t - 65) / 20.0F) : 0.0F;
				case DEATH -> t < 40 ? 0.05F : t < 120 ? (t - 40) / 80.0F * 0.15F : t < 150 ? 0.35F * (1.0F - (t - 120) / 30.0F) : 0.0F; // user: much less shake
				default -> 0.0F;
			});
		}
		return s;
	}

	/** Roll and pitch offsets in degrees for the camera this frame. */
	public static float[] shakeAngles(float partial) {
		float s = shake(partial);
		if (s < 0.01F) {
			return null;
		}
		float t = clock + partial;
		float amp = s * 2.5F;
		return new float[]{amp * (Mth.sin(t * 2.1F) * 0.6F + Mth.sin(t * 5.3F) * 0.4F), amp * (Mth.sin(t * 1.7F + 1.3F) * 0.5F + Mth.sin(t * 4.1F) * 0.5F)};
	}

	// ------------------------------------------------------------------ HUD: impact frame, flash, title

	private static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
		float partial = delta.getGameTimeDeltaPartialTick(false);
		int w = g.guiWidth(), h = g.guiHeight();
		if (age >= 0) {
			float t = age + partial;
			int start = kind == Kind.INTRO ? 50 : 0;
			if (kind == Kind.INTRO && t >= 50) { // phase changes never darken the screen
				impactFrame(g, w, h, t - start);
			}
			title(g, w, h, t);
		}
		if (flash > 0.02F) {
			g.fill(0, 0, w, h, argb(Math.min(0.85F, flash), flashRgb));
		}
	}

	/** Two hard frames like an anime hit: white, then black, then the world fades back in. */
	private static void impactFrame(GuiGraphicsExtractor g, int w, int h, float t) {
		if (t < 0 || t >= 6) {
			return;
		}
		if (t < 1.5F) {
			g.fill(0, 0, w, h, argb(0.9F, WHITE));
		} else if (t < 3.0F) {
			g.fill(0, 0, w, h, argb(0.85F, 0x000000));
		} else {
			g.fill(0, 0, w, h, argb(0.6F * (6.0F - t) / 3.0F, 0x000000));
		}
	}

	private static void title(GuiGraphicsExtractor g, int w, int h, float t) {
		float from = switch (kind) {
			case INTRO -> 70;
			case PHASE_2, PHASE_3 -> 110;
			case DEATH -> 130;
			default -> -1;
		};
		float a = t < from ? 0 : t < from + 8 ? (t - from) / 8.0F : t < from + 40 ? 1.0F : t < from + 50 ? 1.0F - (t - from - 40) / 10.0F : 0;
		if (a < 0.03F) {
			return;
		}
		String key = "cinematic.bully.seraph." + kind.name().toLowerCase(java.util.Locale.ROOT);
		int c = kind == Kind.INTRO || kind == Kind.PHASE_2 ? GOLD : kind == Kind.PHASE_3 ? GOLD : WHITE;
		float grow = 1.0F + 0.06F * Math.min(1.0F, (t - from) / 50.0F); // slow push-in
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(w / 2.0F, h * 0.32F);
		pose.scale(3.0F * grow, 3.0F * grow);
		g.centeredText(Minecraft.getInstance().font, Component.translatable(key + ".title"), 0, -4, argb(a, c));
		pose.popMatrix();
		pose.pushMatrix();
		pose.translate(w / 2.0F, h * 0.32F + 22);
		pose.scale(1.3F, 1.3F);
		g.centeredText(Minecraft.getInstance().font, Component.translatable(key + ".subtitle"), 0, 0, argb(a * 0.9F, 0xE8E0D0));
		pose.popMatrix();
	}

	// ------------------------------------------------------------------ particles

	private static void flash(int rgb, float strength) {
		flash = Math.max(flash, strength);
		flashRgb = rgb;
	}

	private static DustParticleOptions dust(int rgb, float scale) {
		return new DustParticleOptions(rgb, scale);
	}

	private static void particle(ParticleOptions type, Vec3 p, Vec3 v) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) {
			mc.level.addAlwaysVisibleParticle(type, true, p.x, p.y, p.z, v.x, v.y, v.z);
		}
	}

	private static void burst(Vec3 c, int rgb, int n, double speed) {
		for (int i = 0; i < n; i++) {
			Vec3 d = new Vec3(RNG.nextGaussian(), RNG.nextGaussian(), RNG.nextGaussian()).normalize().scale(speed * (0.4 + RNG.nextDouble() * 0.6));
			particle(dust(rgb, 0.6F), c, d);
		}
	}

	/** Motes from all around that fly into the core. */
	private static void inward(Vec3 core, int rgb, int n, double radius) {
		for (int i = 0; i < n; i++) {
			Vec3 d = new Vec3(RNG.nextGaussian(), RNG.nextGaussian() * 0.6, RNG.nextGaussian()).normalize();
			Vec3 p = core.add(d.scale(radius * (0.7 + RNG.nextDouble() * 0.3)));
			particle(dust(rgb, 0.5F), p, d.scale(-radius / 14.0));
		}
	}

	private static int argb(float a, int rgb) {
		return ((int) (Mth.clamp(a, 0.0F, 1.0F) * 255) << 24) | (rgb & 0xFFFFFF);
	}
}
