package net.kraftattacke.bully.client.attack;

import java.util.HashSet;
import java.util.Set;

import com.mojang.blaze3d.vertex.PoseStack;
import net.kraftattacke.bully.client.vfx.BossSeals;
import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxDraw;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.kraftattacke.bully.client.vfx.FxPalette;
import net.kraftattacke.bully.client.vfx.FxPost;
import net.kraftattacke.bully.client.vfx.FxScene;
import net.kraftattacke.bully.client.vfx.LightBladeModel;
import net.kraftattacke.bully.client.vfx.RuneRing;
import net.kraftattacke.bully.client.vfx.SealTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Vaelith's halo throw, halo laser, light chain, blade circle and wing clip cage on the shared effect layer (the same one the wand
 * spells use). The painters only copy what the attack entity says into a Snap and hand a per-frame effect to FxScene, so the timing
 * stays the entity's: the telegraph, the hit and the end all happen on the ticks the server uses.
 */
final class BossHaloFx {
	private static final int WHITE = FxPalette.LANCE_WHITE_HOT, PALE = FxPalette.LANCE_PALE, YELLOW = FxPalette.LANCE_YELLOW, GOLD = FxPalette.LANCE_GOLD,
			ORANGE = FxPalette.LANCE_ORANGE, RED = FxPalette.LANCE_RED;
	private static final Vec3 UP = new Vec3(0, 1, 0), EAST = new Vec3(1, 0, 0), NORTH = new Vec3(0, 0, -1);

	private static final RuneRing HALO_SEAL = new RuneRing(BossSeals.HALO), CHAIN_SEAL = new RuneRing(BossSeals.CHAIN),
			BLADE_SEAL = new RuneRing(BossSeals.BLADES), CAGE_SEAL = new RuneRing(BossSeals.CAGE);
	private static final SealTexture HALO_DISC = SealTexture.of(BossSeals.HALO);

	/** Entities that already left their one-shot aftermath behind, and where each chain first caught its target. */
	private static final Set<Integer> LASER_SCORCHED = new HashSet<>(), CHAIN_SNAPPED = new HashSet<>(), CAGE_CLOSED = new HashSet<>(), BLADES_ENDED = new HashSet<>();
	private static final java.util.Map<Integer, Vec3> CHAIN_ANCHOR = new java.util.HashMap<>();

	private BossHaloFx() {
	}

	/** What a painter needs from the render state, copied so the effect can run later in the frame. */
	private record Snap(int id, Vec3 pos, Vec3 dir, double age, double end, double radius, double length, int a, int b, int lifetime, Vec3 target, boolean fallen) {
		static Snap of(SeraphAttackRenderer.State s) {
			Vector3f d = s.dir();
			return new Snap(s.entityId, new Vec3(s.x, s.y, s.z), new Vec3(d.x, d.y, d.z), s.age, s.end, s.radius, s.length, s.a, s.b, s.lifetime,
					s.target == null ? null : new Vec3(s.target.x, s.target.y, s.target.z), LightBladeModel.isFallen(s.color));
		}

		/** 1 while the attack runs, 1 -> 0 over `ticks` of its tail. */
		double tail(double ticks) {
			return end < 0 ? 1.0 : 1.0 - FxDraw.smooth(end / ticks);
		}
	}

	// ------------------------------------------------------------------ halo throw

	static void halo(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		Snap n = Snap.of(s);
		FxScene.addThisFrame(d -> drawHalo(d, n));
	}

	private static boolean drawHalo(FxDraw d, Snap n) {
		double k = FxDraw.smooth(n.age / 2.0) * n.tail(6.0);
		if (k <= 0.01) {
			return true;
		}
		Vec3 at = n.pos, f = n.dir;
		double radius = 1.5;
		// the hoop leans back like a thrown disc, so the thrower's side shows its face
		Vec3 side = f.cross(UP);
		side = side.lengthSqr() < 1.0E-4 ? EAST : side.normalize();
		Vec3 normal = UP.scale(Math.cos(0.7)).subtract(f.scale(Math.sin(0.7))).normalize();
		Vec3 e2 = normal.cross(side);
		Vec3 e1 = d.camera.subtract(at).dot(normal) < 0.0 ? side.scale(-1.0) : side;

		if (n.end < 0.0) {
			trail(d, n, at, f, k);
		}
		// two ghosts behind the ring, then the ring itself: the outer band turns one way, the inner seal the other
		for (int ghost = 2; ghost >= 0; ghost--) {
			Vec3 centre = at.subtract(f.scale(0.9 * ghost));
			double alpha = k * (ghost == 0 ? 1.0 : 0.3 / ghost);
			for (int ring = 0; ring < 2; ring++) {
				if (ghost > 0 && ring == 1) {
					continue;
				}
				double spin = (ring == 0 ? 0.45 : -0.7) * n.age - ghost * 0.25;
				Vec3 r1 = e1.scale(Math.cos(spin)).add(e2.scale(Math.sin(spin)));
				Vec3 r2 = e1.scale(-Math.sin(spin)).add(e2.scale(Math.cos(spin)));
				if (ghost == 0) {
					d.disc(Layer.BODY, HALO_DISC, ring, centre, r1, r2, radius, -Math.PI, Math.PI, 0xFFFFFF, 0.9 * alpha);
				}
				d.disc(Layer.GLOW, HALO_DISC, ring, centre, r1, r2, radius, -Math.PI, Math.PI, 0xFFFFFF, 1.5 * alpha);
			}
		}
		d.glow(at, 2.4, GOLD, 0.7 * k);
		d.star(at, 1.1, n.age * 0.3, WHITE, 0.5 * k);
		light(d, at, 0.5 * k, 0.0);
		if (n.end >= 0.0) { // where it stopped: a ring of light goes out
			double u = n.end / 6.0;
			d.sprite(Layer.GLOW, Cell.RING, at, 1.2 + 2.6 * u, 0.0, YELLOW, 1.8 * (1.0 - u));
			d.star(at, 1.6 * (1.0 - u) + 0.3, 0.4, WHITE, 1.0 - u);
		}
		return true;
	}

	/** The comet behind the ring, the path ahead as a thin line, and a few embers shaken off. */
	private static void trail(FxDraw d, Snap n, Vec3 at, Vec3 f, double k) {
		d.ribbon(Layer.GLOW, Cell.CORE, at.subtract(f.scale(7.0)), at, 0.02, 0.3, 5.0, 0.0, ORANGE, 0.0, YELLOW, 0.9 * k);
		double ahead = Math.min(40.0, Math.max(0.0, (n.lifetime - n.age) * 1.3));
		Vec3 end = at.add(f.scale(ahead));
		BlockHitResult hit = clip(at, end);
		if (hit != null) {
			end = hit.getLocation();
		}
		double flicker = 0.7 + 0.3 * Math.sin(n.age * 1.9);
		d.ribbon(Layer.GLOW, Cell.CORE, at, end, 0.025, 0.025, 5.0, 0.0, YELLOW, 0.55 * k * flicker, YELLOW, 0.12 * k);
		for (int i = 0; i < 6; i++) {
			double life = (n.age * 0.11 + i / 6.0) % 1.0;
			Vec3 p = at.subtract(f.scale(0.8 + 4.5 * life)).add(hash(n.id + i, 0).scale(0.9 * life + 0.15));
			d.star(p, 0.2 * (1.0 - life), n.age * 0.4 + i, life < 0.4 ? WHITE : ORANGE, 0.9 * (1.0 - life) * k);
		}
	}

	// ------------------------------------------------------------------ halo laser

	private static final double LASER_LOCK = 25.0, LASER_FIRE = 30.0, LASER_END = 38.0;

	static void laser(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		Snap n = Snap.of(s);
		FxScene.addThisFrame(d -> drawLaser(d, n));
	}

	private static boolean drawLaser(FxDraw d, Snap n) {
		Vec3 from = n.pos, dir = n.dir;
		Vec3 far = from.add(dir.scale(n.length));
		BlockHitResult hit = clip(from, far);
		Vec3 end = hit != null ? hit.getLocation() : far;
		Vec3 normal = hit != null ? normalOf(hit.getDirection()) : dir.scale(-1.0);
		boolean late = n.end >= 0.0;
		double out = late ? FxDraw.smooth(n.end / 6.0) : 0.0;

		// the aperture: a halo seal opens round the muzzle, the beam runs through its centre
		Vec3 e1 = UP.cross(dir);
		e1 = e1.lengthSqr() < 1.0E-4 ? EAST : e1.normalize();
		Vec3 e2 = dir.cross(e1);
		Vec3 muzzle = from.add(dir.scale(1.5));
		HALO_SEAL.draw(d, muzzle, e1, e2, n.b > 0 ? 1.0 : 1.7, n.age, out, 1.0, false);

		if (n.age < LASER_FIRE + 1.5) {
			aim(d, n, from, dir, end, hit, normal);
		}
		double t = n.age - LASER_FIRE;
		if (t <= 0.0) {
			return true;
		}
		double grow = FxDraw.smooth(t / 2.0);
		double k = grow * n.tail(8.0);
		if (k <= 0.01) {
			return true;
		}
		double pulse = 1.0 + 0.07 * Math.sin(n.age * 2.3);
		// haze, gold sheath and the white-hot core; the sheath is as wide as the damage line
		d.ribbon(Layer.GLOW, Cell.CORE, from, end, 1.15 * grow * pulse, 1.15 * grow * pulse, 5.0, -n.age * 0.3, ORANGE, 0.35 * k, ORANGE, 0.35 * k);
		d.ribbon(Layer.GLOW, Cell.CORE, from, end, 0.95 * grow * pulse, 0.95 * grow * pulse, 5.0, -n.age * 0.5, GOLD, 1.2 * k, YELLOW, 1.2 * k);
		d.ribbon(Layer.GLOW, Cell.CORE, from, end, 0.24 * grow * pulse, 0.24 * grow * pulse, 5.0, -n.age * 0.8, WHITE, 2.4 * k, WHITE, 2.4 * k);
		d.glow(muzzle, 1.8 * grow, YELLOW, 1.1 * k);
		if (t < 6.0) {
			d.star(muzzle, 2.2 * (1.0 - t / 6.0) + 0.4, t * 0.3, WHITE, 1.0 - t / 6.0);
		}
		length(d, n, from, dir, end, k);
		if (hit != null) {
			impact(d, n, end, normal, k, t);
			if (n.b > 0 ? fanSlot(n) : first(LASER_SCORCHED, n.id)) { // a sweeping fan beam burns a new mark every few ticks
				FxScene.add(new Scorch(end, normal, FxScene.now()));
			}
		}
		float[] at = d.screen(from.add(dir.scale(4.0)));
		if (at != null) {
			FxPost.light((float) (k * 1.2 * (1.0 - 0.5 * d.daylight)), (float) (k * 0.7 * (1.0 - 0.5 * d.daylight)), at[0], at[1]);
		}
		return true;
	}

	private static final java.util.Map<Integer, Integer> FAN_SLOT = new java.util.HashMap<>();

	/** True once per 6 ticks of a fan beam's life. */
	private static boolean fanSlot(Snap n) {
		if (FAN_SLOT.size() > 64) {
			FAN_SLOT.clear();
		}
		int slot = (int) (n.age / 6.0);
		Integer last = FAN_SLOT.put(n.id, slot);
		return last == null || last.intValue() != slot;
	}

	/** Thin flickering aim line, steady and bright after the lock, with the width of the beam drawn as two edge lines. */
	private static void aim(FxDraw d, Snap n, Vec3 from, Vec3 dir, Vec3 end, BlockHitResult hit, Vec3 normal) {
		double show = FxDraw.smooth((n.age - 2.0) / 6.0) * (1.0 - FxDraw.smooth((n.age - LASER_FIRE) / 1.5));
		if (show <= 0.01) {
			return;
		}
		boolean locked = n.age >= LASER_LOCK;
		double flicker = locked ? 0.9 + 0.1 * Math.sin(n.age * 3.0) : 0.55 + 0.45 * Math.sin(n.age * 2.7 + Math.sin(n.age * 5.1) * 2.0);
		d.ribbon(Layer.GLOW, Cell.CORE, from, end, 0.03, 0.03, 5.0, 0.0, WHITE, 1.4 * show * flicker, PALE, 1.0 * show * flicker);
		d.ribbon(Layer.GLOW, Cell.CORE, from, end, 0.12, 0.12, 5.0, 0.0, ORANGE, 0.3 * show, ORANGE, 0.2 * show);
		if (locked) {
			double edge = FxDraw.smooth((n.age - LASER_LOCK) / 3.0) * show * (0.6 + 0.4 * Math.sin(n.age * 1.4));
			Vec3 off = dir.cross(UP);
			off = off.lengthSqr() < 1.0E-4 ? EAST : off.normalize().scale(1.2);
			Vec3 up = dir.cross(off).normalize().scale(1.2);
			d.ribbon(Layer.GLOW, Cell.CORE, from.add(off), end.add(off), 0.02, 0.02, 5.0, 0.0, YELLOW, 0.8 * edge, YELLOW, 0.8 * edge);
			d.ribbon(Layer.GLOW, Cell.CORE, from.subtract(off), end.subtract(off), 0.02, 0.02, 5.0, 0.0, YELLOW, 0.8 * edge, YELLOW, 0.8 * edge);
			d.ribbon(Layer.GLOW, Cell.CORE, from.add(up), end.add(up), 0.02, 0.02, 5.0, 0.0, YELLOW, 0.5 * edge, YELLOW, 0.5 * edge);
			d.ribbon(Layer.GLOW, Cell.CORE, from.subtract(up), end.subtract(up), 0.02, 0.02, 5.0, 0.0, YELLOW, 0.5 * edge, YELLOW, 0.5 * edge);
		}
		if (hit != null) { // where it will land
			double r = (locked ? 1.0 : 1.5 - 0.5 * FxDraw.smooth((n.age - 2.0) / 20.0)) * (1.0 + 0.08 * Math.sin(n.age * 1.3));
			flat(d, Layer.GLOW, Cell.RING, end.add(normal.scale(0.03)), normal, r, locked ? WHITE : YELLOW, 1.6 * show * flicker);
		}
		// motes drawn into the aperture while it charges
		if (n.age < LASER_FIRE) {
			Vec3 e1 = UP.cross(dir);
			e1 = e1.lengthSqr() < 1.0E-4 ? EAST : e1.normalize();
			Vec3 e2 = dir.cross(e1);
			for (int i = 0; i < 8; i++) {
				double f = (n.age * 0.07 + i / 8.0) % 1.0, a = i * 2.4 + n.age * 0.05;
				double r = 3.0 * (1.0 - f);
				Vec3 p = from.add(dir.scale(1.5)).add(e1.scale(Math.cos(a) * r)).add(e2.scale(Math.sin(a) * r));
				d.star(p, 0.22 * (0.3 + f), n.age * 0.3 + i, WHITE, 0.9 * f * show);
			}
		}
	}

	/** Bright motes flowing along the beam. */
	private static void length(FxDraw d, Snap n, Vec3 from, Vec3 dir, Vec3 end, double k) {
		double len = end.subtract(from).length();
		Vec3 e1 = UP.cross(dir);
		e1 = e1.lengthSqr() < 1.0E-4 ? EAST : e1.normalize();
		Vec3 e2 = dir.cross(e1);
		for (int i = 0; i < 14; i++) {
			double along = ((n.age * 0.16 + i * 0.37) % 1.0) * len;
			double a = i * 2.1 + n.age * 0.3;
			Vec3 p = from.add(dir.scale(along)).add(e1.scale(Math.cos(a) * 0.7)).add(e2.scale(Math.sin(a) * 0.7));
			d.star(p, 0.25, a, i % 3 == 0 ? WHITE : PALE, 0.8 * k);
		}
	}

	/** Where the beam ends on a block: a white-hot pool, a ring, sparks along the surface. */
	private static void impact(FxDraw d, Snap n, Vec3 end, Vec3 normal, double k, double t) {
		Vec3 spot = end.add(normal.scale(0.04));
		double r = 1.5 + 0.2 * Math.sin(n.age * 2.0);
		flat(d, Layer.GLOW, Cell.HALO, spot, normal, r * 1.6, ORANGE, 1.4 * k);
		flat(d, Layer.GLOW, Cell.HALO, spot.add(normal.scale(0.01)), normal, r * 0.7, WHITE, 2.2 * k);
		flat(d, Layer.GLOW, Cell.RING, spot.add(normal.scale(0.02)), normal, r * (1.0 + 0.5 * ((n.age * 0.2) % 1.0)), YELLOW, 1.6 * k);
		d.glow(end.add(normal.scale(0.3)), 2.0, YELLOW, 1.2 * k);
		Vec3 u = normal.cross(UP);
		u = u.lengthSqr() < 1.0E-4 ? EAST : u.normalize();
		Vec3 v = normal.cross(u);
		for (int i = 0; i < 8; i++) {
			double life = (n.age * 0.2 + i * 0.125) % 1.0, a = i * 0.785 + hash(n.id + i, 1).x;
			Vec3 out = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
			Vec3 head = spot.add(out.scale(0.6 + 2.4 * life)).add(normal.scale(0.9 * life * (1.0 - life) * 2.0));
			d.streak(head.subtract(out.scale(0.5)), head, 0.05, life < 0.4 ? WHITE : ORANGE, 1.3 * (1.0 - life) * k);
		}
	}

	/** The mark the beam leaves on the block, lasting a few seconds. */
	private record Scorch(Vec3 at, Vec3 normal, double born) implements FxScene.Effect {
		private static final double LIFE = 100.0;

		@Override
		public boolean draw(FxDraw d) {
			double t = d.time - born;
			if (t < 0.0) {
				return true;
			}
			if (t > LIFE) {
				return false;
			}
			double fade = FxDraw.smooth(t / 3.0) * (1.0 - FxDraw.smooth((t - 50.0) / (LIFE - 50.0)));
			Vec3 spot = at.add(normal.scale(0.015));
			flat(d, Layer.BODY, Cell.DISC_A, spot, normal, 1.6, 0x120A06, 0.7 * fade);
			flat(d, Layer.SHADE, Cell.HALO, spot.add(normal.scale(0.004)), normal, 2.2, 0xFFFFFF, 0.35 * fade);
			// the embers of the burn glow and go out
			double heat = Math.max(0.0, 1.0 - t / 40.0);
			flat(d, Layer.GLOW, Cell.HALO, spot.add(normal.scale(0.008)), normal, 1.1, ORANGE, 1.2 * heat);
			flat(d, Layer.GLOW, Cell.RING, spot.add(normal.scale(0.01)), normal, 0.9 + 1.8 * FxDraw.smooth(t / 14.0), YELLOW, 1.6 * (1.0 - FxDraw.smooth(t / 14.0)));
			return true;
		}
	}

	// ------------------------------------------------------------------ light chain

	static void chain(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		Snap n = Snap.of(s);
		FxScene.addThisFrame(d -> drawChain(d, n));
	}

	private static boolean drawChain(FxDraw d, Snap n) {
		Vec3 to = n.target != null ? n.target : n.dir.scale(n.length);
		double len = to.length();
		if (len < 0.3) {
			return true;
		}
		boolean judgement = n.b == 1;
		double size = judgement ? 1.8 : 1.3;
		Vec3 from = n.pos, tip = from.add(to), dir = to.scale(1.0 / len);
		double k = FxDraw.smooth(n.age / 1.0) * FxDraw.smooth((n.lifetime - n.age) / 1.5);
		double reach = FxDraw.smooth(n.age / 3.0);
		double bite = FxDraw.smooth((n.age - (n.lifetime - 2.0)) / 1.0);
		double tighten = FxDraw.smooth(n.age / 24.0);
		double unwrite = FxDraw.smooth((n.age - (n.lifetime - 4.0)) / 4.0);

		// the seal the chain leaves from, standing in the air facing its target
		Vec3 e1 = UP.cross(dir);
		e1 = e1.lengthSqr() < 1.0E-4 ? EAST : e1.normalize();
		Vec3 e2 = dir.cross(e1);
		CHAIN_SEAL.draw(d, from.add(dir.scale(0.9)), e1, e2, 1.5 * size, n.age, unwrite, 1.0, false);
		// and the seal on the ground where the target stood when it was caught
		if (n.target != null) {
			Vec3 anchor = CHAIN_ANCHOR.computeIfAbsent(n.id, id -> from.add(to));
			if (CHAIN_ANCHOR.size() > 32) {
				CHAIN_ANCHOR.clear();
			}
			CHAIN_SEAL.draw(d, new Vec3(anchor.x, groundY(anchor.add(0, 0.5, 0)) + 0.03, anchor.z), EAST, NORTH, (judgement ? 4.0 : 3.0) * (1.0 - 0.25 * tighten), n.age, unwrite, 1.0, true);
		}

		// the links: long ones side on, short ones edge on, a light pulse running out along them
		double step = 0.55 * size;
		int links = Math.min(90, Math.max(1, (int) (len * reach / step)));
		double sag = 0.6 * (1.0 - bite) * Math.min(1.0, len / 12.0);
		Vec3 last = from;
		for (int i = 0; i < links; i++) {
			double t = (i + 0.5) * step / len;
			Vec3 p = from.add(to.scale(t)).subtract(UP.scale(sag * 4.0 * t * (1.0 - t)));
			Vec3 local = p.subtract(last);
			double pulse = Math.max(0.0, 1.0 - Math.abs(((n.age * 0.07) % 1.0) - t) * 7.0);
			double glow = (1.0 + 1.6 * pulse + 0.6 * bite) * k;
			// a solid gold bead keeps the link readable against the sky, the light on top makes it shine
			d.sprite(Layer.BODY, Cell.SOFT_A, p, (i % 2 == 0 ? 0.2 : 0.14) * size, 0.0, GOLD, 0.95 * k);
			if (local.lengthSqr() > 1.0E-6) {
				Vec3 along = local.normalize().scale((i % 2 == 0 ? 0.3 : 0.18) * size);
				d.streak(p.subtract(along), p.add(along), (i % 2 == 0 ? 0.1 : 0.06) * size, i % 2 == 0 ? YELLOW : WHITE, 1.2 * glow);
			}
			d.ribbon(Layer.GLOW, Cell.CORE, last, p, 0.035 * size, 0.035 * size, 5.0, 0.0, GOLD, 0.7 * k, GOLD, 0.7 * k);
			last = p;
		}
		d.ribbon(Layer.GLOW, Cell.CORE, last, from.add(to.scale(reach)), 0.035 * size, 0.035 * size, 5.0, 0.0, GOLD, 0.7 * k, GOLD, 0.7 * k);
		d.glow(from, 1.0 * size, YELLOW, 0.9 * k);

		// at the target: three hoops of links wrap round it and tighten, the bite flashes
		if (n.target != null && n.age > 2.0) {
			double appear = FxDraw.smooth((n.age - 3.0) / 4.0) * k;
			double radius = (1.15 - 0.65 * tighten) * (judgement ? 1.15 : 1.0);
			for (int h = -1; h <= 1; h++) {
				for (int j = 0; j < 7; j++) {
					double a = n.age * 0.22 * (h == 0 ? -1.0 : 1.0) + j * Math.PI * 2.0 / 7.0;
					Vec3 p = tip.add(Math.cos(a) * radius, h * 0.5, Math.sin(a) * radius);
					d.sprite(Layer.BODY, Cell.SOFT_A, p, 0.15 * size, 0.0, GOLD, 0.95 * appear);
					d.star(p, 0.17 * size, a, j % 2 == 0 ? YELLOW : WHITE, 0.8 * appear);
				}
			}
			d.glow(tip, (1.0 + 1.6 * bite) * size, judgement ? WHITE : YELLOW, (0.5 + 1.8 * bite) * k);
			if (bite > 0.01) {
				d.star(tip, 1.8 * bite, n.age * 0.4, WHITE, bite);
				light(d, tip, 0.8 * bite, 0.4 * bite);
				if (first(CHAIN_SNAPPED, n.id)) {
					FxScene.add(new Pulse(tip, groundY(tip.add(0, 0.5, 0)), 1.4 * size, FxScene.now(), YELLOW));
				}
			}
		}
		return true;
	}

	// ------------------------------------------------------------------ blade circle

	static void bladeCircle(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		Snap n = Snap.of(s);
		FxScene.addThisFrame(d -> drawBladeCircle(d, n));
	}

	private static boolean drawBladeCircle(FxDraw d, Snap n) {
		double k = FxDraw.smooth(n.age / 4.0) * FxDraw.smooth((n.lifetime - n.age) / 4.0);
		if (k <= 0.01) {
			return true;
		}
		int count = n.a > 0 ? n.a : 8;
		double r = n.radius, height = n.length > 0 ? n.length : 2.4;
		Vec3 c = n.pos;
		double ground = groundY(c);
		double unwrite = FxDraw.smooth((n.age - (n.lifetime - 6.0)) / 6.0);
		// the seal on the floor goes first and marks everything the blades will sweep
		// the server hurts from tick 6 on, so the seal is written by tick 4 (it opens over 10 of its own ticks) and the blades come up 2 to 6
		BLADE_SEAL.draw(d, new Vec3(c.x, ground + 0.03, c.z), EAST, NORTH, r + 1.0, n.age < 4.0 ? n.age * 2.5 : n.age + 6.0, unwrite, 1.0, true);

		double rise = FxDraw.smooth((n.age - 2.0) / 4.0);
		double feet = c.y - 1.2; // the blades hurt around the boss, not around the floor
		for (int i = 0; i < count; i++) {
			double a = i * Math.PI * 2.0 / count + n.age * 0.18;
			Vec3 radial = new Vec3(Math.cos(a), 0, Math.sin(a)), tangent = new Vec3(-radial.z, 0, radial.x);
			Vec3 base = new Vec3(c.x + radial.x * r, feet + 0.05, c.z + radial.z * r);
			// leaning into the turn, with a streak of light behind
			Vec3 tipPos = base.add(0, height * rise, 0).add(tangent.scale(0.5 * rise));
			Vec3 behind = new Vec3(c.x + Math.cos(a - 0.5) * r, feet + height * 0.5 * rise, c.z + Math.sin(a - 0.5) * r);
			d.streak(behind, base.add(0, height * 0.5 * rise, 0), 0.12, YELLOW, 0.9 * k);
			lightBlade(d, base.subtract(0, 0.1, 0), tipPos, tangent, k, n.fallen);
			d.glow(base.add(0, 0.2, 0), 0.9, ORANGE, 0.6 * k);
			d.star(tipPos, 0.35, n.age * 0.3 + i, WHITE, 0.7 * k * rise);
		}
		light(d, c.add(0, 1.0, 0), 0.4 * k, 0.0);
		if (n.age >= n.lifetime - 1.0 && first(BLADES_ENDED, n.id)) {
			FxScene.add(new Pulse(new Vec3(c.x, ground + 0.5, c.z), ground, 3.0, FxScene.now(), YELLOW));
		}
		return true;
	}

	/** One light sword from its pommel to its tip, the guard across `span`, fatter than life so it reads from across the arena. */
	private static void lightBlade(FxDraw d, Vec3 pommel, Vec3 tip, Vec3 span, double alpha, boolean fallen) {
		Vec3 axis = tip.subtract(pommel);
		if (axis.length() < 0.2) {
			return;
		}
		LightBladeModel.draw(d, tip, axis.normalize(), span, axis.length(), 1.6, null, alpha, fallen);
	}

	// ------------------------------------------------------------------ wing clip cage

	private static final double CAGE_ARMED = 24.0;

	static void cage(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		Snap n = Snap.of(s);
		FxScene.addThisFrame(d -> drawCage(d, n));
	}

	private static boolean drawCage(FxDraw d, Snap n) {
		double k = FxDraw.smooth(n.age / 4.0) * FxDraw.smooth((n.lifetime - n.age) / 4.0);
		if (k <= 0.01) {
			return true;
		}
		int slots = n.a > 0 ? n.a : 10;
		double r = n.radius, height = 2.6;
		Vec3 c = n.pos;
		double ground = groundY(c.add(0, 0.5, 0));
		double armed = FxDraw.smooth((n.age - (CAGE_ARMED - 2.0)) / 4.0);
		double unwrite = FxDraw.smooth((n.age - (n.lifetime - 5.0)) / 5.0);
		// the seal marks the whole ring first, and closes in with it
		CAGE_SEAL.draw(d, new Vec3(c.x, ground + 0.03, c.z), EAST, NORTH, r + 0.8, n.age, unwrite, 1.0, true);

		double rise = FxDraw.smooth(n.age / 6.0);
		double gapAngle = (n.b + 0.5) * Math.PI * 2.0 / slots;
		for (int i = 0; i < slots; i++) {
			if ((i - n.b + slots) % slots < 2) {
				continue;
			}
			double a = i * Math.PI * 2.0 / slots;
			Vec3 radial = new Vec3(Math.cos(a), 0, Math.sin(a));
			Vec3 base = new Vec3(c.x + radial.x * r, ground + 0.05, c.z + radial.z * r);
			double h = height * (0.45 + 0.55 * armed) * rise;
			Vec3 tipPos = base.add(0, h, 0).subtract(radial.scale(0.4 * armed));
			double alpha = k * (0.4 + 0.6 * armed);
			if (armed < 0.99) { // harmless until it closes: a pale pillar says so
				d.ribbon(Layer.GLOW, Cell.CORE, base, base.add(0, 4.0, 0), 0.06, 0.03, 5.0, 0.0, PALE, 0.5 * k * (1.0 - armed) * (0.7 + 0.3 * Math.sin(n.age * 0.8 + i)), PALE, 0.0);
			}
			lightBlade(d, base.subtract(0, 0.1, 0), tipPos, new Vec3(-radial.z, 0, radial.x), alpha, n.fallen);
			d.glow(base.add(0, 0.2, 0), 1.0, armed > 0.5 ? RED : PALE, 0.7 * k);
		}
		// the way out: a white pillar and a glint on the ground in the gap
		Vec3 gap = new Vec3(c.x + Math.cos(gapAngle) * r, ground + 0.1, c.z + Math.sin(gapAngle) * r);
		double beat = 0.75 + 0.25 * Math.sin(n.age * 0.5);
		d.ribbon(Layer.GLOW, Cell.CORE, gap, gap.add(0, 4.5, 0), 0.4, 0.12, 5.0, 0.0, WHITE, 0.9 * k * beat, PALE, 0.15 * k);
		d.glow(gap.add(0, 0.4, 0), 1.6, PALE, 0.9 * k * beat);
		d.star(gap.add(0, 0.5, 0), 0.8 * beat, n.age * 0.1, WHITE, 0.8 * k);
		if (armed > 0.01) {
			light(d, c.add(0, 1.0, 0), 0.4 * armed * k, 0.0);
		}
		if (n.age >= n.lifetime - 1.0 && first(CAGE_CLOSED, n.id)) {
			FxScene.add(new Pulse(new Vec3(c.x, ground + 0.5, c.z), ground, 2.5, FxScene.now(), YELLOW));
		}
		return true;
	}

	// ------------------------------------------------------------------ one-shot aftermath

	/** A short burst where a chain bit, a cage closed or the blades left: a flash, a ring on the floor, sparks going up. */
	private record Pulse(Vec3 at, double ground, double size, double born, int tint) implements FxScene.Effect {
		private static final double LIFE = 16.0;

		@Override
		public boolean draw(FxDraw d) {
			double t = d.time - born;
			if (t < 0.0) {
				return true;
			}
			if (t > LIFE) {
				return false;
			}
			double f = t / LIFE;
			d.glow(at, 2.2 * size * (0.6 + 0.4 * (1.0 - f)), tint, 1.6 * (1.0 - f));
			d.star(at, 1.8 * size * (1.0 - f) + 0.2, 0.3, WHITE, 1.0 - f);
			Vec3 floor = new Vec3(at.x, ground + 0.04, at.z);
			flat(d, Layer.GLOW, Cell.RING, floor, UP, size * (0.8 + 2.2 * FxDraw.smooth(f)), tint, 2.0 * (1.0 - f));
			for (int i = 0; i < 8; i++) {
				double a = i * 0.785 + 0.3;
				Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
				Vec3 head = floor.add(out.scale(size * (0.5 + 1.6 * f))).add(0, size * 1.6 * f * (1.0 - 0.4 * f), 0);
				d.streak(head.subtract(out.scale(0.4)).subtract(0, 0.4, 0), head, 0.05, i % 2 == 0 ? WHITE : ORANGE, 1.3 * (1.0 - f));
			}
			return true;
		}
	}

	// ------------------------------------------------------------------ helpers

	/** Bloom towards a point, dimmed a little by day like the spells do. */
	private static void light(FxDraw d, Vec3 at, double strength, double shafts) {
		float[] screen = d.screen(at);
		if (screen != null) {
			float day = 1.0F - 0.5F * (float) d.daylight;
			FxPost.light((float) strength * day, (float) shafts * day, screen[0], screen[1]);
		}
	}

	/** First time an entity asks: true, afterwards false. The sets are small and cleared when they grow. */
	private static boolean first(Set<Integer> seen, int id) {
		if (seen.size() > 64) {
			seen.clear();
		}
		return seen.add(id);
	}

	private static BlockHitResult clip(Vec3 from, Vec3 to) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			return null;
		}
		BlockHitResult hit = client.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player));
		return hit.getType() == HitResult.Type.BLOCK ? hit : null;
	}

	/** Top of the block under a point (looking down at most 5 blocks), or the point's own height when there is none. */
	private static double groundY(Vec3 above) {
		BlockHitResult hit = clip(above, above.add(0, -5.0, 0));
		return hit != null ? hit.getLocation().y : above.y - 0.5;
	}

	private static Vec3 normalOf(Direction face) {
		return new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
	}

	/** A small stable random offset for an id and a slot, in -0.5..0.5 per axis. */
	private static Vec3 hash(int id, int slot) {
		double x = Math.sin(id * 12.9898 + slot * 78.233) * 43758.5453, y = Math.sin(id * 39.346 + slot * 11.135) * 24634.6345, z = Math.sin(id * 73.156 + slot * 52.235) * 12414.4321;
		return new Vec3(x - Math.floor(x) - 0.5, y - Math.floor(y) - 0.5, z - Math.floor(z) - 0.5);
	}

	/** A quad lying on a surface with the given normal, centred at `centre`, half size `radius`. */
	private static void flat(FxDraw d, Layer layer, Cell cell, Vec3 centre, Vec3 normal, double radius, int rgb, double alpha) {
		Vec3 u = normal.cross(UP);
		u = u.lengthSqr() < 1.0E-4 ? EAST : u.normalize();
		Vec3 v = normal.cross(u);
		Vec3 a = u.scale(radius), b = v.scale(radius);
		d.quad(layer, cell, centre.subtract(a).subtract(b), centre.add(a).subtract(b), centre.add(a).add(b), centre.subtract(a).add(b), 0, 1, 0, 1, rgb, alpha);
	}
}
