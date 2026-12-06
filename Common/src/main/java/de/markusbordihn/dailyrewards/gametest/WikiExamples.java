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

package de.markusbordihn.dailyrewards.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class WikiExamples {

  public static final List<String> PAGES_WITH_TRACKS =
      List.of("Example-Tracks.md", "Reward-Tracks.md", "Rewards-and-Rarities.md", "Advent-Calendar.md");
  public static final String REWARD_FORMAT_PAGE = "Rewards-and-Rarities.md";
  private static final Pattern HEADING = Pattern.compile("^#{2,3} +(.+)$", Pattern.MULTILINE);
  private static final Pattern TABLE_ROW = Pattern.compile("^\\|(.+?)\\|(.+)\\|$", Pattern.MULTILINE);
  private static final Pattern CODE_SPAN = Pattern.compile("`([^`]+)`");
  private static final String MINECRAFT_VERSION = "1.21.11";
  private static final Pattern VERSION_LABEL =
      Pattern.compile("Minecraft (\\d+(?:\\.\\d+)*)( and newer)?:|\\((\\d+(?:\\.\\d+)*)(\\+)?\\)");

  private WikiExamples() {}

  public record Block(String page, String section, String text) {
    public String label() {
      return this.page + " / " + this.section;
    }
  }

  public static Path wikiDirectory() {
    Path workingDirectory = Path.of("").toAbsolutePath();
    Path projectRoot = workingDirectory;
    while (projectRoot != null && !Files.isRegularFile(projectRoot.resolve("settings.gradle"))) {
      projectRoot = projectRoot.getParent();
    }
    if (projectRoot == null) {
      throw new IllegalStateException("No settings.gradle above " + workingDirectory);
    }

    Path wiki = projectRoot.resolve("wiki");
    if (!Files.isRegularFile(wiki.resolve(PAGES_WITH_TRACKS.get(0)))) {
      throw new IllegalStateException(
          "The wiki submodule is missing at " + wiki + ", run: git submodule update --init wiki");
    }
    return wiki;
  }

  public static String markdown(String page) {
    try {
      return Files.readString(wikiDirectory().resolve(page), StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new UncheckedIOException("Unable to read wiki page " + page, exception);
    }
  }

  public static boolean isForMinecraftVersion(String label, String minecraftVersion) {
    Matcher labelMatcher = VERSION_LABEL.matcher(label);
    if (!labelMatcher.find()) {
      return true;
    }

    String labelVersion =
        labelMatcher.group(1) != null ? labelMatcher.group(1) : labelMatcher.group(3);
    boolean andNewer = labelMatcher.group(2) != null || labelMatcher.group(4) != null;
    int comparison = compareVersions(minecraftVersion, labelVersion);
    return andNewer ? comparison >= 0 : comparison == 0;
  }

  private static int compareVersions(String version, String otherVersion) {
    String[] parts = version.split("\\.");
    String[] otherParts = otherVersion.split("\\.");
    for (int i = 0; i < Math.max(parts.length, otherParts.length); i++) {
      int part = i < parts.length ? Integer.parseInt(parts[i]) : 0;
      int otherPart = i < otherParts.length ? Integer.parseInt(otherParts[i]) : 0;
      if (part != otherPart) {
        return Integer.compare(part, otherPart);
      }
    }
    return 0;
  }

  public static List<Block> blocks(String page, String language) {
    String markdown = markdown(page);
    Matcher blockMatcher =
        Pattern.compile("```" + language + "\\R(.*?)```", Pattern.DOTALL).matcher(markdown);
    List<Block> result = new ArrayList<>();
    while (blockMatcher.find()) {
      String textBeforeBlock = markdown.substring(0, blockMatcher.start()).stripTrailing();
      String lineBeforeBlock = textBeforeBlock.substring(textBeforeBlock.lastIndexOf('\n') + 1);
      if (!isForMinecraftVersion(lineBeforeBlock, MINECRAFT_VERSION)) {
        continue;
      }

      Matcher headingMatcher = HEADING.matcher(textBeforeBlock);
      String section = "";
      while (headingMatcher.find()) {
        section = headingMatcher.group(1).trim();
      }
      result.add(new Block(page, section, blockMatcher.group(1)));
    }
    if (result.isEmpty()) {
      throw new IllegalStateException("No ```" + language + " block in " + page);
    }
    return result;
  }

  public static List<Block> trackBlocks() {
    return PAGES_WITH_TRACKS.stream().flatMap(page -> blocks(page, "json").stream()).toList();
  }

  public static List<Block> rewardFormatExamples() {
    Matcher rowMatcher = TABLE_ROW.matcher(markdown(REWARD_FORMAT_PAGE));
    List<Block> result = new ArrayList<>();
    while (rowMatcher.find()) {
      String rewardName = rowMatcher.group(1).trim();
      if (!isForMinecraftVersion(rewardName, MINECRAFT_VERSION)) {
        continue;
      }

      Matcher codeSpanMatcher = CODE_SPAN.matcher(rowMatcher.group(2));
      while (codeSpanMatcher.find()) {
        result.add(
            new Block(REWARD_FORMAT_PAGE, rewardName, "[" + codeSpanMatcher.group(1) + "]"));
      }
    }
    return result;
  }

  public static JsonObject asTrackJson(String text) {
    String trimmed = text.trim();
    if (trimmed.startsWith("\"")) {
      return JsonParser.parseString("{\"type\":\"monthly\"," + trimmed + "}").getAsJsonObject();
    }

    JsonElement json = JsonParser.parseString(trimmed);
    JsonObject track = new JsonObject();
    track.addProperty("type", "once");
    if (json.isJsonArray()) {
      track.add("days", json);
      return track;
    }
    if (isTrack(json.getAsJsonObject())) {
      return json.getAsJsonObject();
    }
    track.add("days", JsonParser.parseString("[" + trimmed + "]"));
    return track;
  }

  private static boolean isTrack(JsonObject json) {
    return json.has("type") || json.has("days") || json.has("months");
  }
}
