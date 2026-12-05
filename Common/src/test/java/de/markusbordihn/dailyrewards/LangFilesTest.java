/*
 * Copyright 2026 Markus Bordihn
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
 * associated documentation files (the "Software"), to deal in the Software without restriction,
 * including without limitation the rights to use, copy, modify, merge, publish, distribute,
 * sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or
 * substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT
 * NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM,
 * DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package de.markusbordihn.dailyrewards;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LangFilesTest {

  private static final Pattern PLACEHOLDER = Pattern.compile("%(\\d+\\$)?[sd]");

  @DisplayName("Translations have the keys and placeholders of en_us")
  @ParameterizedTest
  @ValueSource(strings = {"de_de", "ja_jp", "pt_br", "ru_ru", "zh_cn"})
  void translationMatchesEnglish(String language) throws Exception {
    JsonObject english = readLanguage("en_us");
    JsonObject translation = readLanguage(language);

    assertEquals(english.keySet(), translation.keySet(), language + " keys differ from en_us");
    for (Map.Entry<String, ?> entry : english.entrySet()) {
      String key = entry.getKey();
      assertEquals(
          placeholders(english.get(key).getAsString()),
          placeholders(translation.get(key).getAsString()),
          language + " placeholders differ for " + key);
    }
  }

  private static JsonObject readLanguage(String language) throws Exception {
    String resource = "/assets/daily_rewards/lang/" + language + ".json";
    try (InputStream inputStream = LangFilesTest.class.getResourceAsStream(resource)) {
      assertNotNull(inputStream, "Missing " + resource);
      try (Reader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8)) {
        return JsonParser.parseReader(reader).getAsJsonObject();
      }
    }
  }

  private static List<String> placeholders(String text) {
    List<String> placeholders = new ArrayList<>();
    Matcher matcher = PLACEHOLDER.matcher(text);
    while (matcher.find()) {
      placeholders.add(matcher.group());
    }
    Collections.sort(placeholders);
    return placeholders;
  }
}
