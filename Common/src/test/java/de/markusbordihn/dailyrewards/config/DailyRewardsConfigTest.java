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

package de.markusbordihn.dailyrewards.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.data.config.ClassicView;
import de.markusbordihn.dailyrewards.data.config.DateFormat;
import de.markusbordihn.dailyrewards.data.config.JoinReminder;
import de.markusbordihn.dailyrewards.data.config.TrackSourceMode;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DailyRewardsConfigTest {

  private static final Map<String, String> DOCUMENTED_DEFAULTS =
      Map.ofEntries(
          Map.entry("rewardTimePerDay", "30"),
          Map.entry("timeZone", "server"),
          Map.entry("resetHour", "0"),
          Map.entry("preset", "modern"),
          Map.entry("forceScreen", ""),
          Map.entry("allowPlayerScreenSwitch", "false"),
          Map.entry("classicView", "compact"),
          Map.entry("dateFormat", "day_first"),
          Map.entry("allowPlayerCommand", "true"),
          Map.entry("showUnclaimedRewardsOnPlayerJoin", "true"),
          Map.entry("showRewardMenuOnPlayerJoin", "false"),
          Map.entry("joinReminder", "once_per_day"),
          Map.entry("showReceivedRewardMessage", "true"),
          Map.entry("showRewardClaimCommandMessage", "true"),
          Map.entry("showRewardToast", "true"),
          Map.entry("trackSource", "world"),
          Map.entry("keepUnclaimedRewards", "true"),
          Map.entry("fullInventory", "keep"));

  @TempDir static Path defaultsRoot;
  private static Path originalConfigDirectory;
  private static String defaultConfig;

  @TempDir Path root;

  @BeforeAll
  static void captureWrittenDefaults() throws IOException {
    originalConfigDirectory = Constants.CONFIG_DIR;
    Constants.CONFIG_DIR = defaultsRoot;
    DailyRewardsConfig.load();
    defaultConfig = Files.readString(DailyRewardsConfig.getConfigFile(), StandardCharsets.UTF_8);
  }

  @AfterAll
  static void restoreConfigDirectory() {
    Constants.CONFIG_DIR = originalConfigDirectory;
  }

  @BeforeEach
  void useEmptyConfigDirectory() {
    Constants.CONFIG_DIR = this.root;
  }

  @AfterEach
  void resetToDefaults() throws IOException {
    this.writeConfig(defaultConfig);
    DailyRewardsConfig.load();
  }

  private void writeConfig(String content) throws IOException {
    Files.createDirectories(DailyRewardsConfig.getConfigDirectory());
    Files.writeString(DailyRewardsConfig.getConfigFile(), content, StandardCharsets.UTF_8);
  }

  private String readConfig() throws IOException {
    return Files.readString(DailyRewardsConfig.getConfigFile(), StandardCharsets.UTF_8);
  }

  private static Properties parse(String content) throws IOException {
    Properties properties = new Properties();
    properties.load(new StringReader(content));
    return properties;
  }

  private static void assertProblemMentions(String text) {
    assertTrue(
        DailyRewardsConfig.getProblems().stream().anyMatch(problem -> problem.contains(text)),
        "No problem mentions " + text + ": " + DailyRewardsConfig.getProblems());
  }

  @Test
  @DisplayName("A new daily_rewards.cfg contains the documented defaults")
  void newConfigContainsDocumentedDefaults() throws IOException {
    Properties written = parse(defaultConfig);

    assertEquals(DOCUMENTED_DEFAULTS.keySet(), written.stringPropertyNames());
    DOCUMENTED_DEFAULTS.forEach(
        (key, value) -> assertEquals(value, written.getProperty(key), "default of " + key));
  }

  @Test
  @DisplayName("Load, write and load again keeps every value")
  void loadWriteLoadKeepsEveryValue() throws IOException {
    this.writeConfig(
        """
        rewardTimePerDay=45
        timeZone=America/New_York
        resetHour=6
        preset=server
        forceScreen=banner
        allowPlayerScreenSwitch=true
        classicView=overview
        dateFormat=iso
        allowPlayerCommand=false
        showUnclaimedRewardsOnPlayerJoin=false
        showRewardMenuOnPlayerJoin=true
        joinReminder=once_per_week
        showReceivedRewardMessage=false
        showRewardClaimCommandMessage=false
        showRewardToast=false
        trackSource=config
        keepUnclaimedRewards=false
        fullInventory=drop
        """);

    DailyRewardsConfig.load();
    String firstWrite = this.readConfig();
    DailyRewardsConfig.load();

    assertEquals(firstWrite, this.readConfig(), "a second load changed the file");
    assertEquals(List.of(), DailyRewardsConfig.getProblems());
    assertEquals(45, DailyRewardsConfig.rewardTimePerDay);
    assertEquals(ZoneId.of("America/New_York"), DailyRewardsConfig.clock().getZoneId());
    assertEquals(6, DailyRewardsConfig.resetHour);
    assertEquals("server", DailyRewardsConfig.preset);
    assertEquals(ScreenStyle.BANNER, DailyRewardsConfig.getForcedScreen());
    assertTrue(DailyRewardsConfig.allowPlayerScreenSwitch);
    assertEquals(ClassicView.OVERVIEW, DailyRewardsConfig.getClassicView());
    assertEquals(DateFormat.ISO, DailyRewardsConfig.getDateFormat());
    assertFalse(DailyRewardsConfig.allowPlayerCommand);
    assertFalse(DailyRewardsConfig.showUnclaimedRewardsOnPlayerJoin);
    assertTrue(DailyRewardsConfig.showRewardMenuOnPlayerJoin);
    assertEquals(JoinReminder.ONCE_PER_WEEK, DailyRewardsConfig.getJoinReminder());
    assertFalse(DailyRewardsConfig.showReceivedRewardMessage);
    assertFalse(DailyRewardsConfig.showRewardClaimCommandMessage);
    assertFalse(DailyRewardsConfig.showRewardToast);
    assertEquals(TrackSourceMode.CONFIG, DailyRewardsConfig.getTrackSource());
    assertFalse(DailyRewardsConfig.keepUnclaimedRewards);
    assertTrue(DailyRewardsConfig.dropOnFullInventory());
  }

  @Test
  @DisplayName("Invalid values use the default, are reported and stay in the file")
  void invalidValuesUseDefaultAndAreReported() throws IOException {
    this.writeConfig(
        """
        rewardTimePerDay=lots
        timeZone=Mars/Olympus
        resetHour=six
        joinReminder=hourly
        showRewardToast=maybe
        fullInventory=trash
        """);

    DailyRewardsConfig.load();

    assertEquals(30, DailyRewardsConfig.rewardTimePerDay);
    assertEquals(ZoneId.systemDefault(), DailyRewardsConfig.clock().getZoneId());
    assertEquals(0, DailyRewardsConfig.resetHour);
    assertEquals(JoinReminder.ONCE_PER_DAY, DailyRewardsConfig.getJoinReminder());
    assertTrue(DailyRewardsConfig.showRewardToast);
    assertFalse(DailyRewardsConfig.dropOnFullInventory());
    List<String> problems = DailyRewardsConfig.getProblems();
    assertEquals(6, problems.size(), problems::toString);
    for (String key :
        List.of(
            "rewardTimePerDay",
            "timeZone",
            "resetHour",
            "joinReminder",
            "showRewardToast",
            "fullInventory")) {
      assertProblemMentions(key);
    }
    Properties written = parse(this.readConfig());
    assertEquals("six", written.getProperty("resetHour"), "the mod rewrote the admin's value");
    assertEquals("lots", written.getProperty("rewardTimePerDay"));
    assertEquals("maybe", written.getProperty("showRewardToast"));
  }

  @Test
  @DisplayName("An invalid value after a reload uses the default, not the previous value")
  void invalidValueAfterReloadUsesDefault() throws IOException {
    this.writeConfig("resetHour=5\nshowRewardToast=false\n");
    DailyRewardsConfig.load();

    this.writeConfig("resetHour=six\nshowRewardToast=maybe\n");
    DailyRewardsConfig.load();

    assertEquals(0, DailyRewardsConfig.resetHour);
    assertTrue(DailyRewardsConfig.showRewardToast);
  }

  @Test
  @DisplayName("An out of range resetHour is reported and uses the default")
  void outOfRangeResetHourIsReported() throws IOException {
    this.writeConfig("resetHour=30\n");

    DailyRewardsConfig.load();

    assertEquals(0, DailyRewardsConfig.resetHour);
    assertProblemMentions("resetHour");
  }

  @Test
  @DisplayName("Invalid choice values are reported")
  void invalidChoiceValuesAreReported() throws IOException {
    this.writeConfig("classicView=fancy\ndateFormat=roman\ntrackSource=git\nforceScreen=sideways\n");

    DailyRewardsConfig.load();

    assertProblemMentions("classicView");
    assertProblemMentions("dateFormat");
    assertProblemMentions("trackSource");
    assertProblemMentions("forceScreen");
  }

  @Test
  @DisplayName("Unknown keys, own values and the section headers survive a write")
  void unknownKeysAndSectionsSurviveWrite() throws IOException {
    this.writeConfig("futureOption=42\nresetHour=3\ntimeZone=Europe/Berlin\n");

    DailyRewardsConfig.load();

    String written = this.readConfig();
    Properties properties = parse(written);
    assertEquals("42", properties.getProperty("futureOption"));
    assertEquals("3", properties.getProperty("resetHour"));
    assertEquals("Europe/Berlin", properties.getProperty("timeZone"));
    for (String section : List.of("Basics", "Screens and messages", "Advanced")) {
      assertTrue(written.contains("# ---- " + section), "section " + section + " is missing");
    }
    assertEquals(List.of(), DailyRewardsConfig.getProblems());
  }
}
