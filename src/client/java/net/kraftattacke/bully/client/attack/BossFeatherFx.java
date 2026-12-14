package net.kraftattacke.bully.client.attack;

import java.util.HashMap;
import java.util.Map;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FeatherSeal;
import net.kraftattacke.bully.client.vfx.FxDraw;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.kraftattacke.bully.client.vfx.FxScene;
import net.kraftattacke.bully.client.vfx.FxTexture;
import net.kraftattacke.bully.client.vfx.ResourceFxTexture;
import net.kraftattacke.bully.client.vfx.RuneRing;
import net.kraftattacke.bully.entity.SeraphState;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Looks of the feather attacks: rain, wave and the Feather Reflection screen. A feather is a blade of light: white-hot core, gold vanes,
 * a dark crimson quill. Everything is drawn on the shared effect layer; the attack entities only say where and when.
 */
public final class BossFeatherFx {
	private static final int GOLD = 0xFFD36A, PALE = 0xFFE9A8, WHITE = 0xFFF8E0, EMBER = 0xFF7A2A;
	/** Phase 3 tints the feather toward ember. */
	private static final int FALLEN_TINT = 0xFFD8A8;
	private static final FxTexture FEATHER = new ResourceFxTexture(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/effect/feather.png"));
	private static final float[][] FEATHER_UV = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
	private static final RuneRing RAIN_SEAL = new RuneRing(FeatherSeal.RAIN);
	private static final Vec3 EX = new Vec3(1, 0, 0), EZ = new Vec3(0, 0, 1), UP = new Vec3(0, 1, 0);

	/** Boss id -> {state, game time it started in}: the client never sees the server's attackTicks. */
	private static final Map<Integer, long[]> STARTED = new HashMap<>();
	private static long clock;

	private BossFeatherFx() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(BossFeatherFx::tick);
		LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> bossFrame());
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null) {
			STARTED.clear();
			return;
		}
		clock = mc.level.getGameTime();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof VaelithEntity b) {
				int st = b.getAttackState();
				long[] old = STARTED.get(b.getId());
				if (old == null || old[0] != st) {
					STARTED.put(b.getId(), new long[] {st, clock});
				}
			}
		}
	}

	// ------------------------------------------------------------------ boss side: wave wind-up and the wing flare

	private static void bossFrame() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.isPaused()) {
			return;
		}
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof VaelithEntity b) || !b.isAlive()) {
				continue;
			}
			int st = b.getAttackState();
			long[] started = STARTED.get(b.getId());
			if (started == null || started[0] != st || (st != SeraphState.FEATHER_WAVE && st != SeraphState.REFLECT)) {
				continue;
			}
			float t = mc.level.getGameTime() - started[1] + pt;
			Vec3 pos = b.getPosition(pt);
			float yaw = Mth.rotLerp(pt, b.yRotO, b.getYRot());
			boolean fallen = b.syncedPhase() >= 3;
			double ground = groundUnder(mc, pos);
			if (st == SeraphState.FEATHER_WAVE && t < 12) {
				thisFrame(d -> waveWindUp(d, pos, yaw, t, ground, fallen));
			} else if (st == SeraphState.REFLECT) {
				thisFrame(d -> wingFlare(d, pos, yaw, t, fallen));
			}
		}
	}

	/** Seven feathers unfold in an arc in front of the wings and seven lanes light up on the floor: the fan goes along these lines (fires at tick 9). */
	private static void waveWindUp(FxDraw d, Vec3 pos, float yaw, float t, double ground, boolean fallen) {
		double grow = FxDraw.smooth(t / 8.0), charge = Mth.clamp(t / 9.0F, 0, 1);
		Vec3 origin = pos.add(0, 2.4, 0);
		double yr = Math.toRadians(yaw);
		for (int i = -3; i <= 3; i++) {
			double a = yr - Math.toRadians(i * 14.0);
			Vec3 dir = new Vec3(-Math.sin(a), 0, Math.cos(a));
			Vec3 lane0 = new Vec3(pos.x, ground + 0.06, pos.z).add(dir.scale(1.5)), lane1 = lane0.add(dir.scale(14.0));
			groundLine(d, lane0, lane1, 0.09 + 0.06 * charge, i % 2 == 0 ? GOLD : PALE, 0.8 + 1.4 * charge);
			Vec3 from = origin.add(dir.scale(0.7)), to = from.add(dir.scale(1.7 * grow));
			feather(d, from, to, 0.2, 0.55 + 0.45 * charge, fallen);
		}
		wingGlow(d, origin.add(0, -0.4, 0), 1.1 * grow, 0.6 + 0.8 * charge);
	}

	/**
	 * Feather Reflection: for ten ticks the wings flare open into two fans of light blades with a white flash at the shoulders; then the fans
	 * stay spread, shimmering, for as long as the screen stands.
	 */
	private static void wingFlare(FxDraw d, Vec3 pos, float yaw, float t, boolean fallen) {
		double open = FxDraw.smooth(t / 10.0), yr = Math.toRadians(yaw);
		Vec3 fwd = new Vec3(-Math.sin(yr), 0, Math.cos(yr)), side = new Vec3(fwd.z, 0, -fwd.x);
		for (int s = -1; s <= 1; s += 2) {
			Vec3 root = pos.add(0, 2.1, 0).add(side.scale(0.4 * s)).subtract(fwd.scale(0.35));
			for (int i = 0; i < 6; i++) {
				// fans from straight out to straight up, each blade a little longer than the one before
				double ang = Math.toRadians(5 + i * 17.0) * (0.35 + 0.65 * open);
				Vec3 dir = side.scale(Math.cos(ang) * s).add(UP.scale(Math.sin(ang))).subtract(fwd.scale(0.25)).normalize();
				double len = (1.6 + 0.35 * i) * open;
				double shimmer = 0.8 + 0.2 * Math.sin(d.time * 0.5 + i * 1.3 + s);
				feather(d, root.add(dir.scale(0.3)), root.add(dir.scale(0.3 + len)), 0.22, shimmer * Math.min(1.0, 0.4 + open), fallen);
			}
		}
		Vec3 chest = pos.add(0, 1.9, 0);
		double flash = t < 10 ? FxDraw.smooth(t / 10.0) : 0.35 + 0.1 * Math.sin(d.time * 0.4);
		wingGlow(d, chest, 2.2 * open, flash);
	}

	private static void wingGlow(FxDraw d, Vec3 at, double radius, double strength) {
		if (radius > 0.01) {
			d.glow(at, radius, GOLD, strength * 0.6);
		}
	}

	// ------------------------------------------------------------------ wave feather in flight

	/** One feather of the wave: a blade of light with a short golden trail. A hit or the end of its flight (end >= 0) pops it in a small flare. */
	static void waveFeather(SeraphAttackRenderer.State s) {
		float k = SeraphFx.smooth(s.age / 1.5F) * s.tailFade(6.0F);
		if (k <= 0.01F) {
			return;
		}
		Vec3 p = new Vec3(s.x, s.y, s.z), dir = dirOf(s);
		boolean fallen = SeraphFx.dark(s.color);
		float age = s.age, end = s.end;
		thisFrame(d -> {
			Vec3 tip = p.add(dir.scale(0.9)), tail = p.subtract(dir.scale(0.9));
			d.streak(tail.subtract(dir.scale(2.6)), tail, 0.09, GOLD, 0.7 * k);
			feather(d, tail, tip, 0.2, k, fallen);
			if (age < 5) { // the flare where it left the wing
				d.glow(p, 0.5 + 0.12 * (5 - age), PALE, 0.6 * (5 - age) / 5.0);
			}
			if (end >= 0) {
				double f = Math.min(1.0, end / 6.0);
				d.glow(tip, 0.7 + 1.2 * f, GOLD, 0.9 * (1.0 - f));
				d.star(tip, 0.5 + 0.7 * f, f * 2.0, WHITE, 0.9 * (1.0 - f));
			}
		});
	}

	// ------------------------------------------------------------------ rain

	/** Age at which the rain feather strikes (the entity's A field carries it too). */
	private static final float STRIKE = 16.0F;

	/**
	 * Feather rain. A double ring of light on the floor is the marker: it fills from the middle outward and the fill reaches the rim exactly
	 * when the feather lands. The feather falls as a long blade with a streak behind it; on impact a light splash and shards fly out.
	 */
	static void rainFeather(SeraphAttackRenderer.State s) {
		float strike = s.a > 0 ? s.a : STRIKE;
		Vec3 spot = new Vec3(s.x, s.y + 0.06, s.z);
		double radius = s.radius, fall = s.length;
		float age = s.age, life = s.lifetime;
		boolean fallen = SeraphFx.dark(s.color);
		int seed = Mth.floor(s.x * 31 + s.z * 17);
		thisFrame(d -> {
			if (age < strike) {
				rainMarker(d, spot, radius, age / strike, age, seed, fallen);
				rainFall(d, spot, radius, fall, age / strike, fallen);
			} else {
				rainSplash(d, spot, radius, (age - strike) / Math.max(1.0F, life - strike), seed, fallen);
			}
		});
	}

	private static void rainMarker(FxDraw d, Vec3 at, double r, double f, double age, int seed, boolean fallen) {
		double in = FxDraw.smooth(age / 3.0);
		int rim = fallen ? EMBER : GOLD;
		// dark floor so the marker reads on snow and sand too, then the fill, then the seal on top
		flat(d, Layer.BODY, Cell.DISC_A, at, r * 1.0, fallen ? 0x3A0509 : 0x4A1A06, 0.55 * in);
		flat(d, Layer.GLOW, Cell.HALO, at.add(0, 0.01, 0), r * f * 1.05, rim, (1.0 + 1.4 * f) * in);
		if (f > 0.05) { // the edge of the fill
			flat(d, Layer.GLOW, Cell.RING, at.add(0, 0.03, 0), r * f / 0.78, WHITE, 2.0 * in);
		}
		// every spot gets its seal turned a different way
		double turn = seed * 0.7;
		Vec3 e1 = new Vec3(Math.cos(turn), 0, -Math.sin(turn)), e2 = new Vec3(-Math.sin(turn), 0, -Math.cos(turn));
		RAIN_SEAL.draw(d, at.add(0, 0.02, 0), e1, e2, r * 1.05, age, 0, in, true);
	}

	private static void rainFall(FxDraw d, Vec3 at, double r, double fall, double f, boolean fallen) {
		double h = fall * (1.0 - f * f);
		Vec3 tip = at.add(0, h, 0), tail = tip.add(0, 2.4, 0);
		d.streak(tail, tail.add(0, 5.0, 0), 0.1, GOLD, 0.45 * Math.min(1.0, f * 6.0 + 0.3));
		feather(d, tail, tip, 0.22, 1.0, fallen);
		d.glow(tip, 0.55, PALE, 0.5);
	}

	private static void rainSplash(FxDraw d, Vec3 at, double r, double t, int seed, boolean fallen) {
		double fade = 1.0 - FxDraw.smooth(t);
		double ring = r * (0.5 + 0.9 * (1.0 - fade * fade));
		d.glow(at.add(0, 0.35, 0), r * 0.9, GOLD, 1.1 * fade * fade);
		flat(d, Layer.GLOW, Cell.RING, at.add(0, 0.03, 0), ring / 0.78, WHITE, 2.4 * fade);
		flat(d, Layer.GLOW, Cell.RING, at.add(0, 0.02, 0), ring * 0.85 / 0.78, fallen ? EMBER : GOLD, 1.8 * fade);
		java.util.Random rnd = new java.util.Random(seed);
		for (int i = 0; i < 9; i++) { // light shards on ballistic arcs
			double a = i * Math.PI * 2 / 9 + rnd.nextDouble() * 0.5, speed = 1.6 + rnd.nextDouble() * 1.8, rise = 3.4 + rnd.nextDouble() * 2.0;
			Vec3 head = at.add(Math.cos(a) * speed * t * 1.6, rise * t - 5.5 * t * t + 0.1, Math.sin(a) * speed * t * 1.6);
			Vec3 back = at.add(Math.cos(a) * speed * (t - 0.12) * 1.6, rise * (t - 0.12) - 5.5 * (t - 0.12) * (t - 0.12) + 0.1, Math.sin(a) * speed * (t - 0.12) * 1.6);
			if (t > 0.12) {
				d.streak(back, head, 0.05, i % 3 == 0 ? EMBER : PALE, 0.9 * fade);
			}
			d.star(head, 0.12, a, WHITE, 0.9 * fade);
		}
	}

	// ------------------------------------------------------------------ feather reflection screen

	private static final int SHIELD_FEATHERS = 13;
	private static final double SHIELD_SPREAD = 1.05, SHIELD_HEIGHT = 4.0, SHIELD_BASE = -0.8;

	/**
	 * The screen: 13 upright feathers on an arc in front of the boss with a sheet of light between them. A pale sheen band sweeps across it
	 * the whole time, so it reads as a mirror. When it ends or breaks (A = 1) every feather snaps in two and the halves fly apart.
	 */
	static void featherShield(SeraphAttackRenderer.State s) {
		float sh = s.end < 0 ? 0 : Mth.clamp(s.end / 4.0F, 0, 1);
		float k = SeraphFx.envelope(s.age, s.lifetime, 2.0F, 4.0F) * (1.0F - SeraphFx.smooth(sh));
		if (k <= 0.01F) {
			return;
		}
		Vec3 c = new Vec3(s.x, s.y, s.z);
		double yaw = Math.toRadians(s.yaw), r = s.radius, age = s.age;
		boolean fallen = SeraphFx.dark(s.color);
		float end = s.end;
		thisFrame(d -> {
			Vec3[] foot = new Vec3[SHIELD_FEATHERS], top = new Vec3[SHIELD_FEATHERS];
			for (int i = 0; i < SHIELD_FEATHERS; i++) {
				double t = (i - (SHIELD_FEATHERS - 1) * 0.5) / ((SHIELD_FEATHERS - 1) * 0.5);
				double open = FxDraw.smooth((age - 1.0 - Math.abs(t) * 3.0) / 2.0); // middle feathers first
				double a = t * SHIELD_SPREAD - yaw, h = SHIELD_HEIGHT * (0.8 + 0.2 * (1.0 - Math.abs(t))) * open;
				Vec3 out = new Vec3(Math.sin(a), 0, Math.cos(a)), along = new Vec3(out.z, 0, -out.x);
				foot[i] = c.add(out.scale(r)).add(0, SHIELD_BASE, 0);
				top[i] = foot[i].add(along.scale(t * h * 0.25)).add(0, h, 0);
			}
			if (sh <= 0) {
				shieldSheet(d, foot, top, age, k);
				shieldFloor(d, c, yaw, r, age, k, fallen);
			}
			for (int i = 0; i < SHIELD_FEATHERS; i++) {
				if (foot[i].distanceToSqr(top[i]) < 0.01) {
					continue;
				}
				if (sh <= 0) {
					feather(d, foot[i], top[i], 0.26, k, 0.2, fallen);
					continue;
				}
				// snapped in the middle, both halves fly outward, twist and drop
				double j = Math.sin(i * 12.9898 + 4.1);
				Vec3 mid = foot[i].add(top[i]).scale(0.5), out = foot[i].subtract(c).multiply(1, 0, 1).normalize();
				Vec3 fly = out.scale(sh * (1.8 + 0.6 * j)).add(0, sh * 0.5 - sh * sh * 2.0, 0), lift = fly.add(0, sh * 0.6, 0);
				feather(d, foot[i].add(fly), mid.add(fly), 0.26, k, 0.2, fallen);
				feather(d, mid.add(lift), top[i].add(lift), 0.26, k, 0.2, fallen);
			}
			if (end >= 0 && end < 3) { // flash where it broke
				double f = end / 3.0;
				Vec3 mid = c.add(new Vec3(Math.sin(-yaw), 0, Math.cos(-yaw)).scale(r)).add(0, 1.2, 0);
				d.glow(mid, 2.5 * (0.6 + f), GOLD, 1.2 * (1.0 - f));
			}
		});
	}

	/** Pale sheet between the feathers; a band of light runs across it and a faint rim lights its top edge. */
	private static void shieldSheet(FxDraw d, Vec3[] foot, Vec3[] top, double age, double k) {
		double band = -1.4 + 2.8 * ((age * 0.045) % 1.0);
		for (int i = 0; i < SHIELD_FEATHERS - 1; i++) {
			double t0 = (i - (SHIELD_FEATHERS - 1) * 0.5) / ((SHIELD_FEATHERS - 1) * 0.5), t1 = t0 + 2.0 / (SHIELD_FEATHERS - 1);
			double s0 = Math.exp(-Math.pow((t0 - band) / 0.2, 2)), s1 = Math.exp(-Math.pow((t1 - band) / 0.2, 2));
			Vec3 a = foot[i], b = foot[i + 1], c = top[i + 1].subtract(0, 0.4, 0), e = top[i].subtract(0, 0.4, 0);
			d.quadGradient(Layer.BODY, Cell.HALO, a, b, c, e, 0.5F, 0.5F, 0.5F, 0.5F, PALE, (0.12 + 0.2 * s0) * k, PALE, (0.12 + 0.2 * s1) * k);
			d.quadGradient(Layer.GLOW, Cell.HALO, a, b, c, e, 0.5F, 0.5F, 0.5F, 0.5F, GOLD, (0.4 + 2.5 * s0) * k, GOLD, (0.4 + 2.5 * s1) * k);
			d.streak(top[i], top[i + 1], 0.05, PALE, 0.5 * k);
		}
	}

	/** Line-art arc on the floor under the screen: two thin lines, beads between them. */
	private static void shieldFloor(FxDraw d, Vec3 c, double yaw, double r, double age, double k, boolean fallen) {
		double mid = Math.PI / 2 + yaw, half = SHIELD_SPREAD + 0.1;
		Vec3 at = c.add(0, SHIELD_BASE + 0.05, 0);
		arc(d, at, mid, half, r, 0.07, fallen ? EMBER : GOLD, 1.8 * k);
		arc(d, at, mid, half, r - 0.4, 0.045, PALE, 1.3 * k);
		for (int i = 0; i < 9; i++) {
			double a = mid - half + (i + 0.5) * 2 * half / 9;
			d.sprite(Layer.GLOW, Cell.HALO, at.add(Math.cos(a) * (r - 0.2), 0.02, Math.sin(a) * (r - 0.2)), 0.13, 0, WHITE, (1.6 + 0.8 * Math.sin(age * 0.3 + i)) * k);
		}
	}

	private static void arc(FxDraw d, Vec3 at, double mid, double half, double r, double width, int rgb, double alpha) {
		int n = 18;
		for (int i = 0; i < n; i++) {
			double a0 = mid - half + 2 * half * i / n, a1 = mid - half + 2 * half * (i + 1) / n;
			groundLine(d, at.add(Math.cos(a0) * r, 0, Math.sin(a0) * r), at.add(Math.cos(a1) * r, 0, Math.sin(a1) * r), width, rgb, alpha);
		}
	}

	/** A line of light lying on the floor (a camera-facing streak vanishes seen from the side). */
	private static void groundLine(FxDraw d, Vec3 a, Vec3 b, double half, int rgb, double alpha) {
		Vec3 axis = b.subtract(a);
		if (axis.lengthSqr() < 1.0E-6) {
			return;
		}
		Vec3 side = new Vec3(axis.z, 0, -axis.x).normalize().scale(half);
		d.quad(Layer.GLOW, Cell.CORE, a.subtract(side), a.add(side), b.add(side), b.subtract(side), 0, 1, 0, 1, rgb, alpha);
	}

	/** A sprite lying flat on the floor, half size r. */
	private static void flat(FxDraw d, Layer layer, Cell cell, Vec3 at, double r, int rgb, double alpha) {
		d.quad(layer, cell, at.add(-r, 0, -r), at.add(r, 0, -r), at.add(r, 0, r), at.add(-r, 0, r), 0, 1, 0, 1, rgb, alpha);
	}

	// ------------------------------------------------------------------ shared pieces

	/** A feather of light from the painted sprite: white-hot quill, pale gold vanes, crimson at the tail. Phase 3 shifts it toward ember. */
	private static void feather(FxDraw d, Vec3 tail, Vec3 tip, double half, double alpha, boolean fallen) {
		feather(d, tail, tip, half, alpha, 0.6, fallen);
	}

	/** glow = how much light is laid over the painted body; a crowd of feathers like the screen wants less so the vanes stay readable. */
	private static void feather(FxDraw d, Vec3 tail, Vec3 tip, double half, double alpha, double glow, boolean fallen) {
		Vec3 axis = tip.subtract(tail);
		if (axis.lengthSqr() < 1.0E-6) {
			return;
		}
		Vec3 side = d.sideOf(axis.normalize(), tail.add(tip).scale(0.5), half * 1.3);
		Vec3[] corners = {tail.subtract(side), tip.subtract(side), tip.add(side), tail.add(side)};
		int tint = fallen ? FALLEN_TINT : 0xFFFFFF;
		d.texturedQuad(Layer.BODY, FEATHER, corners, FEATHER_UV, tint, 0.95 * alpha);
		d.texturedQuad(Layer.GLOW, FEATHER, corners, FEATHER_UV, tint, glow * alpha);
	}

	private static void thisFrame(java.util.function.Consumer<FxDraw> draw) {
		FxScene.addThisFrame(d -> {
			draw.accept(d);
			return true;
		});
	}

	private static Vec3 dirOf(SeraphAttackRenderer.State s) {
		org.joml.Vector3f v = s.dir();
		return new Vec3(v.x, v.y, v.z);
	}

	private static double groundUnder(Minecraft mc, Vec3 pos) {
		Vec3 above = pos.add(0, 0.6, 0);
		BlockHitResult hit = mc.level.clip(new ClipContext(above, above.add(0, -24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
		return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().y : pos.y;
	}
}
