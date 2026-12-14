package net.kraftattacke.bully.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.kraftattacke.bully.Bully;

/**
 * All tunable gameplay values, saved as config/bully.json. Edit the file and restart (or re-open a world)
 * to apply. Fields are public so GSON reads and writes them; defaults here match the original hard-coded values.
 */
public final class BullyConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static BullyConfig instance;

	/** Bully menu (dupe + command) is off by default. On a server, only the server's config/bully.json controls this. */
	public boolean bullyMenuEnabled = false;
	/** Utility menu (portable workbenches) is on by default. */
	public boolean utilityMenuEnabled = true;
	public Portable portable = new Portable();
	public SwordCoating swordCoating = new SwordCoating();
	public MagicWand magicWand = new MagicWand();
	public Features features = new Features();
	public SeraphBoss seraphBoss = new SeraphBoss();
	public ElytraBoost elytraBoost = new ElytraBoost();
	public Visuals visuals = new Visuals();
	/** Celestial Ruins sky structure: share of spawn slots (0..1) that really get one. Lower = rarer. Needs features.celestialRuins. */
	public float celestialRuinsChance = 1.0F;
	/** Himmelruine: number of floating side islands around the core (12-36, both rings and the corners together). Changing it changes new structures only. */
	public int celestialRuinsIslands = 24;
	/** Himmelruine: let some side islands carry a waterfall. */
	public boolean celestialRuinsWaterfalls = true;
	/** Himmelruine: density of grass, flowers, shrubs and trees on the side islands (0 = bare, 1 = default, 2 = dense). */
	public float celestialRuinsVegetation = 1.0F;

	/** Client-only looks: each player's own config decides what they see, also on servers. */
	public static final class Visuals {
		/** Seconds the magic circles stay hanging in the air (pinned where you cast) after a wand cast. */
		public float circleHoldSeconds = 1.5F;
		/** Camera shake from big boss impacts. */
		public boolean screenShake = true;
		/** Bloom pass over spell effects (a soft glow spilling past bright lights). Off = halo sprites only. */
		public boolean bloom = true;
		/** Impact frames on the decisive hit of a spell: two inverted frames and a white flash. Turn off if flashing bothers you. */
		public boolean impactFrames = true;
		/** true = scythes use the 3D model in hand; false = the classic 2D sprite. Inventory always shows the sprite. */
		public boolean scythe3d = true;
	}


	/** Everything defaults to on; set one to false to make that content unobtainable (existing items stay but do nothing). */
	public static final class Features {
		public boolean maceGuard = true;
		public boolean pull = true;
		public boolean hungerLeech = true;
		public boolean elytraBoost = true;
		public boolean grievousWoundsPotions = true;
		public boolean scythes = true;
		public boolean swordCoating = true;
		public boolean magicWand = true;
		public boolean vaelith = true;
		public boolean celestialRuins = true;
		public boolean seraphBow = true;

		public boolean isEnabled(String name) {
			return switch (name) {
				case "mace_guard" -> maceGuard;
				case "pull" -> pull;
				case "hunger_leech" -> hungerLeech;
				case "elytra_boost" -> elytraBoost;
				case "grievous_wounds_potions" -> grievousWoundsPotions;
				case "scythes" -> scythes;
				case "sword_coating" -> swordCoating;
				case "magic_wand" -> magicWand;
				case "vaelith" -> vaelith;
				case "celestial_ruins" -> celestialRuins;
				case "seraph_bow" -> seraphBow;
				default -> true;
			};
		}
	}

	public static final class SeraphBoss {
		/** Health of each phase bar (phase 1 / 2 / 3), multiplied by the multiplayer scaling. */
		public double[] phaseHealth = {300.0D, 450.0D, 600.0D};
		/** Damage taken outside a punish window (after big attacks, while stunned the boss takes full damage). */
		public float punishDamageFactor = 0.7F;
		/** Multiplier on all damage the boss deals. */
		public float damageMultiplier = 1.0F;
		/** Extra max health for the second fighter (0.5 = +50 %). A fighter is a player who dealt at least fighterDamageShare of the current phase's base health. */
		public double healthPerExtraPlayer = 0.5D;
		/** Extra max health for every fighter beyond the second (0.25 = +25 % each). */
		public double healthPerFurtherPlayer = 0.25D;
		/** Share of the current phase's base health a player must deal in total to count as a fighter (keeps bots and bystanders out). */
		public double fighterDamageShare = 0.05D;
		/** Each fighter beyond the first adds one extra roll with this chance for Dark Star, Halo Shard and Ascension template. */
		public double lootChancePerExtraPlayer = 0.5D;
		public float maxHitDamage = 80.0F;
		public float maxArrowDamage = 18.0F;
		/** A single hit of at least this much staggers the boss for 1 s (10 s cooldown). */
		public float staggerDamage = 60.0F;
		public int respawnDays = 10;
		public boolean buildLock = true;
	}

	public static final class ElytraBoost {
		public int cooldownSecondsLevel1 = 60;
		public int cooldownSecondsLevel2 = 45;
		public int cooldownSecondsLevel3 = 30;
	}

	public static final class Portable {
		/** Portable anvil degrades in this fraction of a placed anvil's uses (0.75 = needs 75% as many uses). */
		public float anvilDegradeUseFraction = 0.75F;
	}

	public static final class SwordCoating {
		public int hitsPerPotion = 10;
		public float durationScale = 0.25F;
		public int anvilCost = 0;
		public int instantHitsPerPotion = 3;
		public double instantEffectScale = 0.5D;
	}

	public static final class MagicWand {
		public int minChargeTicks = 10;
		public int fullChargeTicks = 200;
		public int chargeStepTicks = 20;
		/** "enhanced" = improved spells + Storm, Black Hole, Shadow Step; "classic" = the original three spells exactly as before. */
		public String spellSet = "enhanced";
		public Enhanced enhanced = new Enhanced();
		public Ascension ascension = new Ascension();
		public EmberLance emberLance = new EmberLance();
		public FrostBurst frostBurst = new FrostBurst();
		public LifeBloom lifeBloom = new LifeBloom();
	}

	public static final class Enhanced {
		// Ember Lance: impact shockwave pushes enemies away (particles only, never touches blocks)
		public double emberBlastRadius = 3.5;
		public double emberChargedBlastRadiusBonus = 2.5;
		public double emberKnockback = 1.4;
		// Elemental reactions: two different elements on the same enemy within the window trigger a bonus hit
		public boolean reactionsEnabled = true;
		public int reactionWindowTicks = 240;
		public float reactionDamage = 12.0F;
		// Frost Burst: frost field on the ground
		public float frostFieldSeconds = 5.0F;
		public float frostChargedFieldSecondsBonus = 3.0F;
		public int frostFieldSlownessLevel = 2;
		public float frostShatterDamage = 4.0F;
		// Life Bloom: bloom zone that heals every second
		public float bloomZoneSeconds = 5.0F;
		public float bloomChargedZoneSecondsBonus = 3.0F;
		public float bloomHealPerSecond = 2.0F;
		public float bloomChargedHealPerSecondBonus = 2.0F;
		public float bloomHostileDamagePerSecond = 1.5F;
		// Storm (yellow)
		public double stormRange = 30.0;
		public double stormHitRadius = 3.5;
		public double stormBaseRadius = 5.0;
		public double stormChargedRadiusBonus = 3.0;
		public int stormBaseStrikes = 8;
		public int stormChargedStrikesBonus = 10;
		public float stormStrikeDamage = 10.0F;
		public float stormChargedStrikeDamageBonus = 12.0F;
		public int stormStunTicks = 20;
		public int stormCooldownTicks = 60;
		// Black Hole (purple)
		public double holeRange = 48.0;
		public double holeBaseRadius = 6.0;
		public double holeChargedRadiusBonus = 3.0;
		public float holeSeconds = 5.0F;
		public double holePullStrength = 0.30;
		public double holeFlingSpeed = 1.8;
		public float holeBaseDamage = 25.0F;
		public float holeChargedDamageBonus = 30.0F;
		public int holeCooldownTicks = 100;
		// Shadow Step (black)
		public double shadowMinDistance = 4.0;
		public double shadowMaxDistance = 24.0;
		public int shadowCooldownTicks = 15;
	}

	/** Bonuses of a wand upgraded with the Ascension template and a Halo Shard. */
	public static final class Ascension {
		public float damageMultiplier = 1.5F;
		public float cooldownMultiplier = 0.7F;
		public float durabilityMultiplier = 2.0F;
	}

	public static final class EmberLance {
		public double baseRange = 40.0;
		public double chargedRangeBonus = 20.0;
		public float baseDamage = 12.0F;
		public float chargedDamageBonus = 60.0F;
		public float baseFireSeconds = 5.0F;
		public float chargedFireSecondsBonus = 5.0F;
		public int cooldownTicks = 10;
		public int shieldBurnBaseDamage = 10;
		public int shieldBurnChargedDamageBonus = 14;
		public int shieldStunBaseTicks = 50;
		public int shieldStunChargedTicksBonus = 50;
	}

	public static final class FrostBurst {
		public double baseRange = 30.0;
		public double chargedRangeBonus = 15.0;
		public double baseRadius = 3.0;
		public double chargedRadiusBonus = 3.0;
		public float baseDamage = 8.0F;
		public float chargedDamageBonus = 8.0F;
		public int cooldownTicks = 24;
		public float slownessSeconds = 5.0F;
		public float chargedSlownessSecondsBonus = 25.0F;
	}

	public static final class LifeBloom {
		public double baseRange = 20.0;
		public double chargedRangeBonus = 10.0;
		public double baseRadius = 4.0;
		public double chargedRadiusBonus = 4.0;
		public float selfHeal = 3.0F;
		public float chargedSelfHealBonus = 5.0F;
		public float allyHeal = 3.0F;
		public float chargedAllyHealBonus = 3.0F;
		public float hostileDamage = 4.0F;
		public float chargedHostileDamageBonus = 4.0F;
		public int cooldownTicks = 40;
		public float saturationSeconds = 5.0F;
		public float chargedSaturationSecondsBonus = 5.0F;
		public float regenSeconds = 5.0F;
		public float chargedRegenSecondsBonus = 5.0F;
		public float absorptionSeconds = 6.0F;
		public float chargedAbsorptionSecondsBonus = 4.0F;
		public float poisonSeconds = 5.0F;
		public float chargedPoisonSecondsBonus = 25.0F;
		public float witherSeconds = 5.0F;
		public float chargedWitherSecondsBonus = 25.0F;
		public float darknessSeconds = 5.0F;
		public float chargedDarknessSecondsBonus = 25.0F;
		public float grievousWoundsSeconds = 5.0F;
		public float chargedGrievousWoundsSecondsBonus = 10.0F;
		public float weaknessSeconds = 5.0F;
		public float chargedWeaknessSecondsBonus = 25.0F;
	}

	public static BullyConfig get() {
		if (instance == null) {
			load();
		}
		return instance;
	}

	/** A fresh instance with the hard-coded defaults, used as the "reset" value in the config screen. */
	public static BullyConfig defaults() {
		return new BullyConfig();
	}

	/** Reads config/bully.json, creating it from defaults when missing or unreadable. */
	public static void load() {
		Path path = configPath();
		if (Files.exists(path)) {
			try {
				instance = GSON.fromJson(Files.readString(path), BullyConfig.class);
			} catch (Exception error) {
				Bully.LOGGER.warn("Could not read {}, using defaults: {}", path, error.toString());
			}
		}
		if (instance == null) {
			instance = new BullyConfig();
		}
		save();
	}

	/** Writes the current values back to config/bully.json. */
	public static void save() {
		Path path = configPath();
		try {
			Files.createDirectories(path.getParent());
			Files.writeString(path, GSON.toJson(instance));
		} catch (IOException error) {
			Bully.LOGGER.warn("Could not write {}: {}", path, error.toString());
		}
	}

	private static Path configPath() {
		return FabricLoader.getInstance().getConfigDir().resolve("bully.json");
	}

	private BullyConfig() {
	}
}
