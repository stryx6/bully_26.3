package net.kraftattacke.bully.client;

import java.util.ArrayList;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.kraftattacke.bully.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Pixel-art spell effects in the style of chunky vanilla particles: a few big 16 px sprites that burst and shrink away,
 * one shock ring and a 2 tick flash. Rendering only, never touches blocks.
 */
public final class PixelFx {
	enum P { FIRE, ICE, LEAF, SHOCK, VOID, SMOKE, STEAM, MAG, BOLT }

	enum S { PUFF, STAR, SHARD, SPARK }

	static final int SPRITE_COUNT = 36;
	// parameters of the particle about to be created (read by PixParticle)
	static int spriteIndex;
	static double vx, vy, vz;
	static float size, gravity, friction;
	static int life;

	private record Later(long tick, Runnable run) {
	}

	private static final ArrayList<Later> LATER = new ArrayList<>();
	private static long clock;
	private static final RandomSource RND = RandomSource.create();

	private PixelFx() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			clock++;
			LATER.removeIf(l -> {
				if (l.tick <= clock) {
					l.run.run();
					return true;
				}
				return false;
			});
		});
	}

	private static void emit(P p, S s, Vec3 pos, double dx, double dy, double dz, float sz, int ticks, float grav) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		net.minecraft.core.particles.SimpleParticleType typed = typedParticle(p, s);
		if (typed != null) {
			StripParticle.useNext = true;
			StripParticle.nextSize = sz;
			StripParticle.nextLife = Math.round(ticks * 1.5F);
			StripParticle.nextGravity = grav;
			StripParticle.nextTint = p == P.SMOKE ? 0.45F : 1.0F;
			// burst out fast and brake hard (ease-out): 1.7x speed, friction 0.8
			StripParticle.nextFriction = 0.8F;
			mc.level.addParticle(typed, pos.x, pos.y, pos.z, dx * 1.7, dy * 1.7, dz * 1.7);
			return;
		}
		spriteIndex = p.ordinal() * 4 + s.ordinal();
		vx = dx;
		vy = dy;
		vz = dz;
		size = sz;
		life = Math.round(ticks * 1.5F);
		gravity = grav;
		friction = 0.86F;
		mc.level.addParticle(ModParticles.PIX, pos.x, pos.y, pos.z, 0, 0, 0);
	}

	/** Element sprites that have their own animated particle type; null = plain pixel sprite. */
	private static net.minecraft.core.particles.SimpleParticleType typedParticle(P p, S s) {
		boolean puff = s == S.PUFF, spark = s == S.SPARK;
		return switch (p) {
			case FIRE -> puff ? ModParticles.FIRE : spark ? ModParticles.EMBER : null;
			case ICE -> puff ? ModParticles.SNOWFLAKE : null;
			case LEAF -> puff ? ModParticles.LEAF : null;
			case VOID -> puff ? ModParticles.SWIRL : null;
			case SHOCK, BOLT -> puff || spark ? ModParticles.ELECTRIC_SPARK : null;
			case SMOKE -> puff ? ModParticles.FIERY_SMOKE : null;
			default -> null;
		};
	}

	private static double rnd(double a) {
		return (RND.nextDouble() * 2 - 1) * a;
	}

	/** n sprites flung out in a ring (horizontal speed v, upward speed up). */
	private static void ring(P p, S s, Vec3 c, int n, double r0, double v, double up, float sz, int ticks, float grav) {
		double off = RND.nextDouble() * Math.PI * 2;
		for (int i = 0; i < n; i++) {
			double a = off + Math.PI * 2 * i / n;
			double ca = Math.cos(a), sa = Math.sin(a);
			emit(p, s, c.add(ca * r0, 0.1, sa * r0), ca * v, up + rnd(0.02), sa * v, sz * (0.8F + RND.nextFloat() * 0.4F), ticks, grav);
		}
	}

	/** n sprites flung out in all directions. */
	private static void sphere(P p, S s, Vec3 c, int n, double v, float sz, int ticks, float grav) {
		for (int i = 0; i < n; i++) {
			Vec3 d = new Vec3(rnd(1), rnd(1), rnd(1));
			if (d.lengthSqr() < 0.01) {
				continue;
			}
			d = d.normalize().scale(v * (0.6 + RND.nextDouble() * 0.6));
			emit(p, s, c, d.x, d.y, d.z, sz * (0.8F + RND.nextFloat() * 0.4F), ticks, grav);
		}
	}

	/** n sprites climbing up in a loose column. */
	private static void column(P p, S s, Vec3 c, int n, double spread, double up, float sz, int ticks) {
		for (int i = 0; i < n; i++) {
			emit(p, s, c.add(rnd(spread), 0.2 + i * 0.22, rnd(spread)), rnd(0.02), up, rnd(0.02), sz * (0.8F + RND.nextFloat() * 0.5F), ticks, -0.005F);
		}
	}

	/** n sprites that start on a sphere and rush into the centre. */
	private static void implode(P p, S s, Vec3 c, int n, double r, float sz, int ticks) {
		for (int i = 0; i < n; i++) {
			Vec3 d = new Vec3(rnd(1), rnd(0.5), rnd(1));
			if (d.lengthSqr() < 0.01) {
				continue;
			}
			d = d.normalize();
			emit(p, s, c.add(d.scale(r)), -d.x * r / ticks * 1.4, -d.y * r / ticks * 1.4, -d.z * r / ticks * 1.4, sz, ticks, 0.0F);
		}
	}

	/** One big sprite that exists for two ticks: the impact flash. */
	private static void flash(P p, Vec3 c, float sz) {
		emit(p, S.STAR, c, 0, 0, 0, sz, 2, 0.0F);
	}

	/** Tick clock with the partial tick, for effects that must stay in step with the game. */
	public static double now() {
		return clock + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
	}

	/** A bolt made of flame tongues and ember sparks that flies from a to b. */
	static void fireBolt(Vec3 from, Vec3 to, int ticks) {
		for (int i = 0; i <= ticks; i++) {
			Vec3 p = from.lerp(to, (double) i / ticks);
			final int k = i;
			later(i, () -> {
				emit(P.FIRE, S.PUFF, p, rnd(0.02), 0.02, rnd(0.02), 1.0F, 6, 0.0F);
				emit(P.FIRE, S.PUFF, p.add(rnd(0.12), rnd(0.12), rnd(0.12)), rnd(0.03), 0.03, rnd(0.03), 0.6F, 8, 0.0F);
				emit(P.FIRE, S.SPARK, p.add(rnd(0.15), rnd(0.15), rnd(0.15)), rnd(0.06), rnd(0.06), rnd(0.06), 0.4F, 8, 0.02F);
			});
		}
		later(0, () -> flash(P.FIRE, from, 1.2F));
	}

	/** Flame puffs left behind a flying orb. */
	static void trail(Vec3 from, Vec3 to, int ticks) {
		for (int i = 0; i < ticks; i++) {
			Vec3 p = from.lerp(to, (double) i / ticks);
			later(i, () -> emit(P.FIRE, S.PUFF, p, rnd(0.02), rnd(0.02) + 0.01, rnd(0.02), 0.32F, 9, 0.0F));
		}
	}

	private static void later(int ticks, Runnable r) {
		LATER.add(new Later(clock + ticks, r));
	}

	/** Spell body effects. Here the last parameter is the real duration in ticks, not a delay. */
	private static boolean handleZone(String kind, Vec3 pos, Vec3 pos2, float r, int dur) {
		dur = Math.max(6, dur);
		int d = dur;
		switch (kind) {
			case "ember" -> {
				// the bolt is a server entity now (EmberBoltEntity)
			}
			// circle spells keep their GeckoLib models (return false), only extra sprites are added here
			case "frost" -> {
				for (int i = 0; i < 7; i++) {
					emit(P.ICE, S.PUFF, pos.add(rnd(0.7 * r), 0.8 + RND.nextDouble() * 1.4, rnd(0.7 * r)), rnd(0.01), -0.02, rnd(0.01), 0.5F, 22, 0.0F);
				}
				return false;
			}
			case "bloom" -> {
				for (int i = 0; i < 5; i++) {
					later(4 + i * 3, () -> {
						emit(P.LEAF, S.STAR, pos.add(rnd(0.7 * r), 0.3 + RND.nextDouble() * 1.4, rnd(0.7 * r)), 0, 0.01, 0, 0.55F, 20, 0.0F);
						emit(P.LEAF, S.PUFF, pos.add(rnd(0.7 * r), 0.3, rnd(0.7 * r)), rnd(0.02), 0.04, rnd(0.02), 0.5F, 18, 0.0F);
					});
				}
				return false;
			}
			case "vines" -> {
				return false;
			}
			case "shadow" -> {
				implode(P.SMOKE, S.PUFF, pos.add(0, 1.0, 0), 8, 1.3, 0.9F, 9);
				later(10, () -> {
					Vec3 c2 = pos2.add(0, 1.0, 0);
					sphere(P.SMOKE, S.PUFF, c2, 10, 0.16, 1.0F, 20, 0.0F);
					sphere(P.MAG, S.STAR, c2, 5, 0.18, 0.6F, 16, 0.0F);
				});
				return false;
			}
			case "storm_ring" -> {
				for (int i = 0; i < d; i += 3) {
					later(i, () -> emit(P.BOLT, S.SPARK, pos.add(rnd(0.5 * r), 8.2, rnd(0.5 * r)), 0, -0.05, 0, 0.6F, 6, 0.0F));
				}
				return false;
			}
			case "bolt" -> {
				return false;
			}
			case "hole" -> {
				GeoFx.hole(pos, r, d);
				for (int t = 0; t < d; t += 2) {
					later(t, () -> {
						for (int i = 0; i < 4; i++) {
							Vec3 o = new Vec3(rnd(1), rnd(0.4), rnd(1)).normalize().scale(r * (0.75 + RND.nextDouble() * 0.3));
							Vec3 tg = new Vec3(-o.z, 0, o.x).normalize().scale(0.18);
							boolean star = i == 3;
							emit(star ? P.MAG : P.VOID, star ? S.STAR : S.PUFF, pos.add(o), -o.x / 8 + tg.x, -o.y / 8, -o.z / 8 + tg.z, star ? 0.5F : 0.45F, 12, 0.0F);
						}
					});
				}
			}
			default -> {
				return false;
			}
		}
		return !(kind.equals("frost") || kind.equals("bloom") || kind.equals("vines") || kind.equals("shadow") || kind.equals("storm_ring") || kind.equals("bolt"));
	}

	/** Handles reaction and impact kinds. Returns false for kinds that are not pixel effects. */
	public static boolean handle(String kind, Vec3 pos, Vec3 pos2, float rawRadius, int delay) {
		final float radius = kind.startsWith("rx_") ? rawRadius * 2.0F : rawRadius; // reactions read as a real impact from far away
		if (handleZone(kind, pos, pos2, radius, delay)) {
			return true;
		}
		Runnable run = switch (kind) {
			case "rx_steam" -> () -> {
				column(P.STEAM, S.PUFF, pos, 12, 0.3 * radius, 0.07, 0.9F * radius, 18);
				ring(P.STEAM, S.STAR, pos.add(0, 0.4, 0), 8, 0.3, 0.1 * radius, 0.04, 0.8F * radius, 14, 0.0F);
				sphere(P.STEAM, S.SHARD, pos.add(0, 0.9, 0), 6, 0.1 * radius, 0.8F * radius, 16, -0.004F);
				SpellFx.ring(pos, 1.6F * radius, 0xDCE6F0, 8);
			};
			case "rx_frost" -> () -> {
				GeoFx.spikes("spike_ice", pos, 0.5, 1.3 * radius, 4, 16);
				ring(P.ICE, S.SHARD, pos.add(0, 0.3, 0), 8, 0.2, 0.17 * radius, 0.07, 0.65F * radius, 14, 0.012F);
				sphere(P.ICE, S.PUFF, pos.add(0, 0.9, 0), 6, 0.12 * radius, 0.55F * radius, 16, 0.004F);
				ring(P.BOLT, S.SPARK, pos.add(0, 0.9, 0), 6, 0.2, 0.12 * radius, 0.03, 0.5F * radius, 8, 0.0F);
				flash(P.ICE, pos.add(0, 0.9, 0), 1.6F * radius);
				SpellFx.ring(pos, 1.7F * radius, 0x9FE0FF, 8);
			};
			case "rx_fire" -> () -> {
				flash(P.FIRE, pos.add(0, 0.7, 0), 1.4F * radius);
				ring(P.FIRE, S.PUFF, pos.add(0, 0.2, 0), 12, 0.3, 0.15 * radius, 0.05, 0.9F * radius, 14, -0.004F);
				column(P.FIRE, S.PUFF, pos, 6, 0.2 * radius, 0.08, 0.9F * radius, 14);
				ring(P.FIRE, S.SPARK, pos.add(0, 0.5, 0), 6, 0.2, 0.2 * radius, 0.1, 0.4F * radius, 12, 0.02F);
				SpellFx.ring(pos, 1.7F * radius, 0xFF8A2A, 8);
			};
			case "rx_shock" -> () -> {
				GeoFx.bolt(pos, 4.5, 0.06);
				Vec3 c = pos.add(0, 0.9, 0);
				flash(P.SHOCK, c, 2.0F * radius);
				sphere(P.SHOCK, S.PUFF, c, 10, 0.32 * radius, 0.7F * radius, 9, 0.0F);
				sphere(P.BOLT, S.STAR, c, 6, 0.2 * radius, 0.5F * radius, 8, 0.0F);
				SpellFx.ring(pos, 1.8F * radius, 0xFFF080, 7);
			};
			case "rx_void" -> () -> {
				Vec3 c = pos.add(0, 0.9, 0);
				implode(P.VOID, S.PUFF, c, 12, 1.7 * radius, 0.8F * radius, 9);
				implode(P.MAG, S.STAR, c, 6, 1.4 * radius, 0.6F * radius, 9);
				flash(P.MAG, c, 1.2F * radius);
				SpellFx.ring(pos, 0.5F * radius, 0x9B30FF, 8);
			};
			case "rx_vstar" -> () -> {
				Vec3 c = pos.add(0, 0.9, 0);
				sphere(P.MAG, S.STAR, c, 8, 0.2 * radius, 1.0F * radius, 12, 0.0F);
				sphere(P.VOID, S.PUFF, c, 5, 0.1 * radius, 0.8F * radius, 10, 0.0F);
			};
			case "rx_bloom" -> () -> {
				GeoFx.spikes("spike_leaf", pos, 0.5, 1.0 * radius, 5, 16);
				ring(P.LEAF, S.PUFF, pos.add(0, 0.2, 0), 8, 0.3, 0.1 * radius, 0.07, 0.7F * radius, 14, 0.0F);
				ring(P.LEAF, S.STAR, pos.add(0, 0.6, 0), 5, 0.2, 0.06 * radius, 0.1, 0.5F * radius, 12, 0.0F);
				SpellFx.ring(pos, 1.5F * radius, 0x7CE05A, 8);
			};
			case "ix_ember" -> () -> {
				Vec3 c = pos.add(0, 0.6, 0);
				flash(P.FIRE, c, 2.2F * radius);
				ring(P.FIRE, S.PUFF, pos.add(0, 0.2, 0), 10, 0.2, 0.2 * radius, 0.06, 0.9F * radius, 18, -0.004F);
				sphere(P.FIRE, S.PUFF, c, 10, 0.2 * radius, 0.8F * radius, 20, -0.003F);
				sphere(P.FIRE, S.SPARK, c, 10, 0.3 * radius, 0.4F * radius, 12, 0.02F);
				SpellFx.ring(pos, 2.2F * radius, 0xFF8A2A, 5);
			};
			case "ix_frost" -> () -> {
				flash(P.ICE, pos.add(0, 0.5, 0), 1.8F * radius);
				ring(P.ICE, S.STAR, pos.add(0, 0.8, 0), 8, 0.3 * radius, 0.07 * radius, 0.03, 0.4F * radius, 14, 0.0F);
				SpellFx.ring(pos, 2.0F * radius, 0x9FE0FF, 8);
			};
			case "ix_bloom" -> () -> {
				ring(P.LEAF, S.STAR, pos.add(0, 0.3, 0), 6, 0.3 * radius, 0.07 * radius, 0.07, 0.4F * radius, 16, 0.0F);
				ring(P.LEAF, S.STAR, pos.add(0, 0.5, 0), 6, 0.2, 0.05 * radius, 0.1, 0.45F * radius, 14, 0.0F);
				SpellFx.ring(pos, 1.8F * radius, 0x7CE05A, 9);
			};
			case "ix_storm" -> () -> {
				flash(P.BOLT, pos.add(0, 0.6, 0), 1.6F * radius);
				ring(P.BOLT, S.SPARK, pos.add(0, 0.1, 0), 6, 0.1, 0.22 * radius, 0.1, 0.45F * radius, 8, 0.02F);
				SpellFx.ring(pos, 1.2F * radius, 0xAFF0FF, 6);
			};
			case "ix_hole" -> () -> {
				Vec3 c = pos.add(0, 0.9, 0);
				flash(P.MAG, c, 1.6F * radius);
				sphere(P.VOID, S.PUFF, c, 6, 0.24 * radius, 0.45F * radius, 14, 0.0F);
				sphere(P.MAG, S.STAR, c, 8, 0.2 * radius, 0.5F * radius, 12, 0.0F);
				SpellFx.ring(pos, 1.6F * radius, 0xB050FF, 9);
			};
			case "ix_shadow" -> () -> {
				column(P.SMOKE, S.PUFF, pos, 7, 0.3 * radius, 0.06, 0.7F * radius, 16);
				ring(P.SMOKE, S.PUFF, pos.add(0, 0.2, 0), 6, 0.3, 0.1 * radius, 0.03, 0.6F * radius, 14, 0.0F);
				sphere(P.MAG, S.STAR, pos.add(0, 0.9, 0), 6, 0.15 * radius, 0.4F * radius, 10, 0.0F);
				SpellFx.ring(pos, 1.6F * radius, 0x6A4A9A, 8);
			};
			default -> null;
		};
		if (run == null) {
			return false;
		}
		if (delay <= 0) {
			run.run();
		} else {
			LATER.add(new Later(clock + delay, run));
		}
		return true;
	}
}
