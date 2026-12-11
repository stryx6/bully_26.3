package net.kraftattacke.bully;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
	public static final Identifier MUSIC_DISC_ONRYO_ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "music_disc.onryo");
	public static final SoundEvent MUSIC_DISC_ONRYO = register(MUSIC_DISC_ONRYO_ID);
	public static final Identifier MUSIC_DISC_ATTACK_ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "music_disc.attack");
	public static final SoundEvent MUSIC_DISC_ATTACK = register(MUSIC_DISC_ATTACK_ID);
	public static final Identifier MUSIC_DISC_ELDERWOOD_ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "music_disc.elderwood");
	public static final SoundEvent MUSIC_DISC_ELDERWOOD = register(MUSIC_DISC_ELDERWOOD_ID);
	public static final Identifier MUSIC_DISC_EVERMERE_ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "music_disc.evermere");
	public static final SoundEvent MUSIC_DISC_EVERMERE = register(MUSIC_DISC_EVERMERE_ID);
	public static final Identifier MUSIC_DISC_FORGOTTEN_TALE_ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "music_disc.forgotten_tale");
	public static final SoundEvent MUSIC_DISC_FORGOTTEN_TALE = register(MUSIC_DISC_FORGOTTEN_TALE_ID);
	public static final Identifier MUSIC_DISC_SHADOWROOT_ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "music_disc.shadowroot");
	public static final SoundEvent MUSIC_DISC_SHADOWROOT = register(MUSIC_DISC_SHADOWROOT_ID);
	public static final Identifier MUSIC_DISC_SILVERROAD_ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "music_disc.silverroad");
	public static final SoundEvent MUSIC_DISC_SILVERROAD = register(MUSIC_DISC_SILVERROAD_ID);
	public static final Identifier MUSIC_DISC_UNDERTALE_ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "music_disc.undertale");
	public static final SoundEvent MUSIC_DISC_UNDERTALE = register(MUSIC_DISC_UNDERTALE_ID);
	public static final Identifier MUSIC_DISC_VAELITH_ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "music_disc.vaelith");
	public static final SoundEvent MUSIC_DISC_VAELITH = register(MUSIC_DISC_VAELITH_ID);

	public static final SoundEvent EMBER_CAST = register(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "spell.ember_cast"));
	public static final SoundEvent EMBER_IMPACT = register(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "spell.ember_impact"));
	public static final SoundEvent FROST_CAST = register(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "spell.frost_cast"));
	public static final SoundEvent FROST_SHATTER = register(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "spell.frost_shatter"));
	public static final SoundEvent BLOOM_CAST = register(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "spell.bloom_cast"));
	public static final SoundEvent BLOOM_CHIME = register(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "spell.bloom_chime"));
	public static final SoundEvent STORM_CAST = register(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "spell.storm_cast"));
	public static final SoundEvent STORM_STRIKE = register(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "spell.storm_strike"));
	public static final SoundEvent HOLE_OPEN = register(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "spell.hole_open"));
	public static final SoundEvent HOLE_COLLAPSE = register(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "spell.hole_collapse"));
	public static final SoundEvent SHADOW_OUT = register(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "spell.shadow_out"));
	public static final SoundEvent SHADOW_IN = register(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "spell.shadow_in"));

	/** Every mod sound by key, for /bully sound. */
	public static final java.util.Map<String, SoundEvent> ALL = new java.util.LinkedHashMap<>();

	// Boss, bow, effects (synthesised by tools/sounds/gen.mjs). Name = key in sounds.json.
	public static final SoundEvent SERAPH_SUMMON = fx("seraph.summon");
	public static final SoundEvent SERAPH_DASH = fx("seraph.dash");
	public static final SoundEvent SERAPH_WING_SWEEP = fx("seraph.wing_sweep");
	public static final SoundEvent SERAPH_HALO_THROW = fx("seraph.halo_throw");
	public static final SoundEvent SERAPH_FEATHER_RAIN = fx("seraph.feather_rain");
	public static final SoundEvent SERAPH_DIVE = fx("seraph.dive");
	public static final SoundEvent SERAPH_DIVE_IMPACT = fx("seraph.dive_impact");
	public static final SoundEvent SERAPH_COLLAPSE_CHARGE = fx("seraph.collapse_charge");
	public static final SoundEvent SERAPH_COLLAPSE_BLAST = fx("seraph.collapse_blast");
	public static final SoundEvent SERAPH_PHASE = fx("seraph.phase");
	public static final SoundEvent SERAPH_HURT = fx("seraph.hurt");
	public static final SoundEvent SERAPH_DEATH = fx("seraph.death");
	public static final SoundEvent SERAPH_STUN = fx("seraph.stun");
	public static final SoundEvent BOW_DRAW1 = fx("bow.draw1");
	public static final SoundEvent BOW_DRAW2 = fx("bow.draw2");
	public static final SoundEvent BOW_DRAW3 = fx("bow.draw3");
	public static final SoundEvent BOW_SHOOT = fx("bow.shoot");
	public static final SoundEvent BOW_HALO_SHOT = fx("bow.halo_shot");
	public static final SoundEvent BOW_IMPACT = fx("bow.impact");
	public static final SoundEvent SHOCKWAVE = fx("fx.shockwave");
	public static final SoundEvent LIGHTNING_ZAP = fx("fx.lightning_zap");
	public static final SoundEvent LIGHTNING_LEAP = fx("fx.lightning_leap");
	public static final SoundEvent ALTAR_ACTIVATE = fx("block.altar_activate");
	public static final SoundEvent RUINS_AMBIENT = fx("ambient.ruins");
	public static final SoundEvent SERAPH_ARROW_CHARGE = fx("seraph.arrow_charge");
	public static final SoundEvent SERAPH_CRYSTAL_BURST = fx("seraph.crystal_burst");
	public static final SoundEvent SERAPH_BOW_REPEL = fx("seraph.bow_repel");
	public static final SoundEvent SERAPH_STAGGER = fx("seraph.stagger");
	public static final SoundEvent SERAPH_STAR_RELEASE = fx("seraph.star_release");
	/** Boss fight music, one streamed track per phase (played client-side by BossMusic). */
	public static final SoundEvent[] SERAPH_MUSIC = {fx("music.seraph_p1"), fx("music.seraph_p2"), fx("music.seraph_p3")};

	private static SoundEvent fx(String key) {
		SoundEvent e = register(Identifier.fromNamespaceAndPath(Bully.MOD_ID, key));
		ALL.put(key, e);
		return e;
	}

	private ModSounds() {
	}

	private static SoundEvent register(Identifier id) {
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void register() {
		Bully.LOGGER.info("Registering sounds for {}", Bully.MOD_ID);
	}
}
