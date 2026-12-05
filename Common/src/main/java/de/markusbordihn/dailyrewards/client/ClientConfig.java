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

package de.markusbordihn.dailyrewards.client;

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.config.PropertiesReader;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class ClientConfig {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final String FILE_NAME = "client.cfg";
  private static final String STYLE_PREFIX = "style.";
  private static final String INVENTORY_BUTTON = "inventoryButton";
  private static final String INVENTORY_BUTTON_OFFSET_X = "inventoryButtonOffsetX";
  private static final String INVENTORY_BUTTON_OFFSET_Y = "inventoryButtonOffsetY";
  private static final Map<String, String> DEFAULTS =
      Map.of(
          INVENTORY_BUTTON, "true", INVENTORY_BUTTON_OFFSET_X, "0", INVENTORY_BUTTON_OFFSET_Y, "0");
  private static final Properties properties = new Properties();
  private static final PropertiesReader values =
      new PropertiesReader(properties, problem -> log.warn("{}: {}", FILE_NAME, problem));
  private static boolean loaded = false;

  private ClientConfig() {}

  private static Path getFile() {
    return Constants.CONFIG_DIR.resolve(Constants.MOD_ID).resolve(FILE_NAME);
  }

  private static void load() {
    if (loaded) {
      return;
    }
    loaded = true;
    Path file = getFile();
    if (Files.exists(file)) {
      try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
        properties.load(reader);
      } catch (IOException exception) {
        log.error("Unable to read {}: {}", file, exception.getMessage());
      }
    }
    if (!properties.keySet().containsAll(DEFAULTS.keySet())) {
      DEFAULTS.forEach(properties::putIfAbsent);
      save();
    }
  }

  private static void save() {
    Path file = getFile();
    try {
      Files.createDirectories(file.getParent());
      try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
        properties.store(writer, "Daily Rewards client preferences");
      }
    } catch (IOException exception) {
      log.error("Unable to write {}: {}", file, exception.getMessage());
    }
  }

  private static int getInt(String key) {
    load();
    return values.getInt(key, Integer.parseInt(DEFAULTS.get(key)));
  }

  public static boolean isInventoryButtonEnabled() {
    load();
    return values.getBoolean(
        INVENTORY_BUTTON, Boolean.parseBoolean(DEFAULTS.get(INVENTORY_BUTTON)));
  }

  public static int getInventoryButtonOffsetX() {
    return getInt(INVENTORY_BUTTON_OFFSET_X);
  }

  public static int getInventoryButtonOffsetY() {
    return getInt(INVENTORY_BUTTON_OFFSET_Y);
  }

  public static ScreenStyle getPreferredStyle(String trackId) {
    load();
    return ScreenStyle.parse(properties.getProperty(STYLE_PREFIX + trackId), null);
  }

  public static void setPreferredStyle(String trackId, ScreenStyle style) {
    load();
    properties.setProperty(STYLE_PREFIX + trackId, style.id());
    save();
  }
}
