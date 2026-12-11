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

	public static final SoundEvent SHOCKWAVE = fx("fx.shockwave");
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
