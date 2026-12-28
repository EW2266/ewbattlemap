package io.github.ew2266.battlemap;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Every translation has exactly the English file's keys, with the same placeholders. */
class LangFilesTest {
    private static final Path DIR = Path.of("src/main/resources/assets/ewbattlemap/lang");
    private static final Pattern PLACEHOLDER = Pattern.compile("%(\\d+\\$)?[^ ]");

    @ParameterizedTest
    @ValueSource(strings = {"zh_cn", "zh_tw", "ja_jp"})
    void matchesEnglish(String lang) throws Exception {
        JsonObject en = read("en_us");
        JsonObject other = read(lang);
        assertEquals(en.keySet(), other.keySet());
        for (String key : en.keySet()) {
            assertEquals(placeholders(en.get(key).getAsString()), placeholders(other.get(key).getAsString()), key);
        }
    }

    private static JsonObject read(String lang) throws Exception {
        return JsonParser.parseString(Files.readString(DIR.resolve(lang + ".json"))).getAsJsonObject();
    }

    private static List<String> placeholders(String text) {
        List<String> out = new ArrayList<>();
        Matcher m = PLACEHOLDER.matcher(text);
        while (m.find()) out.add(m.group());
        out.sort(null);
        return out;
    }
}
