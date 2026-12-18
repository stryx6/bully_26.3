package net.kraftattacke.bully.lang;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Every language file must have the same keys, in the same order, and the same format placeholders as en_us.json. */
class LangFilesTest {

	private static final String[] NAMESPACES = {"bully", "utilitymenu"};
	private static final String[] LANGUAGES = {"de_de", "es_es", "fr_fr", "pt_br", "ru_ru", "pl_pl", "it_it", "zh_cn", "ja_jp", "ko_kr"};
	/** Same shape Minecraft itself looks for: %s, %1$s, %% */
	private static final Pattern PLACEHOLDER = Pattern.compile("%(?:(\\d+)\\$)?([A-Za-z%])");

	@Test
	void everyLanguageMatchesEnglish() throws IOException {
		for (String namespace : NAMESPACES) {
			Map<String, String> english = load(namespace, "en_us");
			for (String language : LANGUAGES) {
				String name = namespace + "/" + language;
				Map<String, String> translated = load(namespace, language);

				List<String> missing = new ArrayList<>(english.keySet());
				missing.removeAll(translated.keySet());
				List<String> extra = new ArrayList<>(translated.keySet());
				extra.removeAll(english.keySet());
				assertTrue(missing.isEmpty(), name + " is missing keys: " + missing);
				assertTrue(extra.isEmpty(), name + " has extra keys: " + extra);
				assertEquals(new ArrayList<>(english.keySet()), new ArrayList<>(translated.keySet()), name + " has the keys in a different order");

				for (Map.Entry<String, String> entry : english.entrySet()) {
					String value = translated.get(entry.getKey());
					assertTrue(!value.isBlank(), name + " has an empty value for " + entry.getKey());
					assertEquals(placeholders(entry.getValue()), placeholders(value), name + " has different placeholders for " + entry.getKey() + ": " + value);
				}
			}
		}
	}

	/** Argument numbers and number of %%, so reordered %1$s/%2$s are fine but a lost or added one is not. */
	private static List<String> placeholders(String text) {
		List<String> found = new ArrayList<>();
		Matcher matcher = PLACEHOLDER.matcher(text);
		int next = 1;
		while (matcher.find()) {
			if (matcher.group(2).equals("%")) {
				found.add("%%");
			} else {
				found.add(matcher.group(1) != null ? matcher.group(1) : String.valueOf(next++));
			}
		}
		found.sort(null);
		return found;
	}

	private static Map<String, String> load(String namespace, String language) throws IOException {
		Path file = Path.of("src/main/resources/assets", namespace, "lang", language + ".json");
		assertTrue(Files.exists(file), "missing language file " + file);
		Map<String, String> entries = new LinkedHashMap<>();
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
			json.entrySet().forEach(entry -> entries.put(entry.getKey(), entry.getValue().getAsString()));
		}
		return entries;
	}
}
