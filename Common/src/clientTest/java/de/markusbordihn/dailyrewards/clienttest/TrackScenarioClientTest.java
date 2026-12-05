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

package de.markusbordihn.dailyrewards.clienttest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class TrackScenarioClientTest extends ClientTestBase {

  private static final List<String> SEASONAL_TRACK_IDS = List.of("advent", "christmas");
  private static final List<String> PRESET_ONLY_TRACK_IDS =
      List.of("default", "special", "monthly_commands");
  private static final List<String> SCREEN_STYLES =
      List.of("classic", "calendar", "streak", "advent", "banner");
  private static final String CLASSIC_SCREEN_ID = REWARD_SCREEN_PACKAGE + "classicrewardscreen";

  private static void disableTracks(String... trackIds) {
    for (String trackId : trackIds) {
      client.runCommand("dailyrewards disable " + trackId);
    }
  }

  private static void installPreset(String preset) {
    client.runCommand("dailyrewards preset " + preset);
  }

  static Stream<String> screenStyles() {
    return SCREEN_STYLES.stream();
  }

  static Stream<Arguments> trackStyleCombinations() {
    return MODERN_TRACK_IDS.stream()
        .filter(trackId -> !SEASONAL_TRACK_IDS.contains(trackId))
        .flatMap(trackId -> SCREEN_STYLES.stream().map(style -> Arguments.of(trackId, style)));
  }

  @BeforeAll
  static void installSeasonalTracks() {
    installPreset("modern");
  }

  @AfterEach
  void restoreModernTracks() throws IOException {
    client.runCommand("dailyrewards debug time reset");
    client.runCommand("dailyrewards config clear");
    for (String trackId : PRESET_ONLY_TRACK_IDS) {
      if (Files.deleteIfExists(trackFile(trackId))) {
        client.runCommand("dailyrewards remove " + trackId);
      }
    }
    for (String trackId : MODERN_TRACK_IDS) {
      client.runCommand("dailyrewards enable " + trackId);
    }
  }

  @Test
  @DisplayName("A single track opens without tabs")
  void singleTrack() {
    disableTracks("welcome_package", "login_streak", "advent", "christmas");

    openRewardScreen();
    client.assertLayoutClean();
    client.saveScreenshot("scenarios/single_track");
  }

  @Test
  @DisplayName("Two tracks show two tabs and both can be opened")
  void twoTracks() {
    disableTracks("welcome_package", "advent", "christmas");

    client.runCommand("dailyrewards open monthly");
    awaitRewardScreen();
    client.assertLayoutClean();
    client.saveScreenshot("scenarios/two_tracks_monthly");

    client.runCommand("dailyrewards open login_streak");
    awaitRewardScreen();
    client.assertLayoutClean();
    client.saveScreenshot("scenarios/two_tracks_login_streak");
  }

  @Test
  @DisplayName("No enabled track keeps the game open instead of an empty screen")
  void noTracks() {
    disableTracks(MODERN_TRACK_IDS.toArray(String[]::new));

    client.runCommand("dailyrewards");
    client.assertNever(Duration.ofSeconds(1), Until.screenNot(Until.NO_SCREEN_ID));
    client.saveScreenshot("scenarios/no_tracks");
  }

  @Test
  @DisplayName("Classic preset alone shows the combined classic views")
  void classicPresetOnly() {
    installPreset("classic");
    disableTracks(MODERN_TRACK_IDS.toArray(String[]::new));

    assertEquals(CLASSIC_SCREEN_ID, openRewardScreen());
    client.assertLayoutClean();
    client.saveScreenshot("scenarios/classic_only_compact");

    for (String view : List.of("overview", "special_overview")) {
      client.runCommand("dailyrewards test " + view);
      awaitRewardScreen();
      client.assertLayoutClean();
      client.saveScreenshot("scenarios/classic_only_" + view);
    }
  }

  @Test
  @DisplayName("Classic preset next to modern tracks adds tabs for the modern tracks")
  void classicPresetWithModernTracks() {
    installPreset("classic");

    client.runCommand("dailyrewards open default");
    assertEquals(CLASSIC_SCREEN_ID, awaitRewardScreen());
    client.assertLayoutClean();
    client.saveScreenshot("scenarios/classic_with_modern");
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("screenStyles")
  @DisplayName("Many tracks fit into the tab row of every style")
  void manyTracks(String style) {
    installPreset("classic");
    installPreset("server");

    client.runCommand("dailyrewards test " + style + " monthly");
    awaitRewardScreen();
    client.assertLayoutClean();
    client.saveScreenshot("scenarios/many_tracks_" + style);
  }

  @ParameterizedTest(name = "{0} as {1}")
  @MethodSource("trackStyleCombinations")
  @DisplayName("Every modern track renders in every style")
  void trackInStyle(String trackId, String style) {
    client.runCommand("dailyrewards test " + style + " " + trackId);
    awaitRewardScreen();
    client.assertLayoutClean();
    client.saveScreenshot("tracks/" + trackId + "_" + style);
  }

  @Test
  @DisplayName("Streak view pages through a long track with the side buttons")
  void streakPaging() {
    client.runCommand("dailyrewards debug time set " + LocalDate.now().getYear() + "-01-02");
    client.runCommand("dailyrewards test streak monthly");
    awaitRewardScreen();
    client.saveScreenshot("scenarios/streak_page_first");

    client.click(By.tooltipTranslationKey(NEXT_PAGE_TOOLTIP_KEY));
    client.await(Until.settled(5));
    assertTrue(
        client
            .findWidget(By.tooltipTranslationKey(PREVIOUS_PAGE_TOOLTIP_KEY))
            .map(widget -> widget.flag("visible"))
            .orElse(false),
        "Previous page button is hidden on the second page");
    client.assertLayoutClean();
    client.saveScreenshot("scenarios/streak_page_second");
  }

  @Test
  @DisplayName("Advent calendar appears in December with a claimable day")
  void adventInSeason() {
    client.runCommand("dailyrewards debug time set " + LocalDate.now().getYear() + "-12-02");
    client.runCommand("dailyrewards debug online @s 30");

    client.runCommand("dailyrewards open advent");
    awaitRewardScreen();
    awaitClaimableReward();
    client.assertLayoutClean();
    client.saveScreenshot("scenarios/advent_in_season");
  }

  @Test
  @DisplayName("Advent calendar opens St. Nicholas on December 6 and hands over to Christmas")
  void adventStNicholasAndChristmas() {
    client.runCommand("dailyrewards preset modern overwrite");
    int year = LocalDate.now().getYear();

    client.runCommand("dailyrewards debug time set " + year + "-12-06");
    client.runCommand("dailyrewards debug online @s 30");
    client.runCommand("dailyrewards open advent");
    awaitRewardScreen();
    awaitClaimableReward();
    client.assertLayoutClean();
    client.saveScreenshot("scenarios/advent_st_nicholas");

    client.closeAllScreens();
    client.runCommand("dailyrewards debug time set " + year + "-12-25");
    client.runCommand("dailyrewards debug online @s 30");
    client.runCommand("dailyrewards open christmas");
    awaitRewardScreen();
    awaitClaimableReward();
    client.assertLayoutClean();
    client.saveScreenshot("scenarios/christmas_day");
  }
}
