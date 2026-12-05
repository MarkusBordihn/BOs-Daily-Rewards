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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class MultiDayRewardClientTest extends ClientTestBase {

  private static final String STREAK_TRACK_ID = "display_streak";
  private static final String PILE_UP_TRACK_ID = "display_pile_up";
  private static final String WAITING_TRACK_ID = "display_waiting";
  private static final String COUNTDOWN_TRACK_ID = "display_countdown";
  private static final String ABSENCE_TRACK_PREFIX = "display_absence_";
  private static final String BANNER_TRACK_ID = "display_banner";
  private static final String SURPRISE_TRACK_ID = "display_surprise";
  private static final List<String> TEST_TRACK_IDS =
      List.of(
          STREAK_TRACK_ID,
          PILE_UP_TRACK_ID,
          WAITING_TRACK_ID,
          COUNTDOWN_TRACK_ID,
          ABSENCE_TRACK_PREFIX + "reset",
          ABSENCE_TRACK_PREFIX + "calendar",
          BANNER_TRACK_ID,
          SURPRISE_TRACK_ID);
  private static final List<String> DAY_ITEMS =
      List.of(
          "minecraft:bread",
          "minecraft:apple",
          "minecraft:carrot",
          "minecraft:cookie",
          "minecraft:potato",
          "minecraft:wheat",
          "minecraft:egg");
  private static final String STREAK_SCREEN_ID = REWARD_SCREEN_PACKAGE + "streakrewardscreen";
  private static final String ADVENT_SCREEN_ID = REWARD_SCREEN_PACKAGE + "adventrewardscreen";
  private static final String BANNER_SCREEN_ID = REWARD_SCREEN_PACKAGE + "bannerrewardscreen";
  private static final int STREAK_DAYS = 31;
  private static final int STREAK_PAGE_SIZE = 7;
  private static final int BANNER_DAYS = 20;
  private static final int BANNER_PAGE_SIZE = 14;
  private static final Set<Integer> MILESTONE_DAYS = Set.of(7, 14, 31);
  private static final Set<Integer> SHOWN_STREAK_DAYS = Set.of(1, 2, 7, 14, 15, 30, 31);
  private static final int TRACK_ONLINE_MINUTES = 30;
  private static final int UNREACHABLE_ONLINE_MINUTES = 600;
  private static final int PLAYED_DAYS_BEFORE_ABSENCE = 3;
  private static final int ABSENT_DAYS = 5;
  private static final int UNCLAIMED_DAYS = 4;

  @BeforeEach
  void startWithTestTracksOnly() {
    client.closeAllScreens();
    client.runCommand("dailyrewards config clear");
    for (String trackId : MODERN_TRACK_IDS) {
      client.runCommand("dailyrewards disable " + trackId);
    }
  }

  @AfterEach
  void restoreTracksAndRewardTime() throws IOException {
    client.closeAllScreens();
    client.runCommand("dailyrewards debug time reset");
    for (String trackId : TEST_TRACK_IDS) {
      if (Files.deleteIfExists(trackFile(trackId))) {
        client.runCommand("dailyrewards remove " + trackId);
      }
    }
    client.runCommand("dailyrewards config clear");
    for (String trackId : MODERN_TRACK_IDS) {
      client.runCommand("dailyrewards enable " + trackId);
    }
  }

  private static String dayRewards(int days) {
    return IntStream.range(0, days)
        .mapToObj(day -> "\"" + DAY_ITEMS.get(day % DAY_ITEMS.size()) + "\"")
        .collect(Collectors.joining(",", "\"days\":[", "]"));
  }

  private static String trackJson(
      String title, String type, String screen, int onlineMinutes, String options) {
    return "{\"title\":\""
        + title
        + "\",\"type\":\""
        + type
        + "\",\"screen\":\""
        + screen
        + "\",\"online_minutes\":"
        + onlineMinutes
        + ",\"notify_reward\":false,"
        + options
        + "}";
  }

  private static String streakTrackJson() {
    return trackJson(
        "Display Streak",
        "streak",
        "streak",
        TRACK_ONLINE_MINUTES,
        dayRewards(STREAK_DAYS)
            + ",\"milestones\":{\"7\":\"minecraft:diamond\",\"14\":\"minecraft:diamond*2\","
            + "\"31\":\"minecraft:nether_star\"}");
  }

  private static void installTrack(String trackId, String json) throws IOException {
    Path file = trackFile(trackId);
    Files.createDirectories(file.getParent());
    Files.writeString(file, json, StandardCharsets.UTF_8);
    client.runCommand("dailyrewards import " + trackId);
  }

  private static String openTrack(String trackId) {
    client.runCommand("dailyrewards open " + trackId);
    return awaitRewardScreen();
  }

  private static String reopenTrack(String trackId) {
    client.closeAllScreens();
    return openTrack(trackId);
  }

  private static String openTrackInStyle(String trackId, String style) {
    client.runCommand("dailyrewards test " + style + " " + trackId);
    return awaitRewardScreen();
  }

  private static void startNextRewardDay() {
    client.runCommand("dailyrewards debug time add 1 days");
  }

  private static void reachOnlineTime() {
    client.runCommand("dailyrewards debug online @s " + TRACK_ONLINE_MINUTES);
  }

  private static void awaitClaimAllCount(int count) {
    client.awaitWidget(
        By.translationKey(CLAIM_ALL_COUNT_KEY),
        widget ->
            widget.flag("enabled")
                && widget.optionalString("text").orElse("").contains("(" + count + ")"));
  }

  private static void claimAllOnScreen() {
    client.click(By.translationKey(CLAIM_ALL_COUNT_KEY));
    client.awaitWidget(By.translationKey(CLAIM_ALL_KEY), widget -> !widget.flag("enabled"));
  }

  private static String rewardList(String trackId) {
    return client.runCommandSilently("dailyrewards reward list @s " + trackId).feedback();
  }

  private static boolean isPageButtonVisible(String tooltipKey) {
    return client
        .findWidget(By.tooltipTranslationKey(tooltipKey))
        .map(widget -> widget.flag("visible"))
        .orElse(false);
  }

  private static void assertStreakPageShows(int day) {
    int pageStart = (day - 1) / STREAK_PAGE_SIZE * STREAK_PAGE_SIZE;
    assertEquals(
        pageStart > 0,
        isPageButtonVisible(PREVIOUS_PAGE_TOOLTIP_KEY),
        "Previous page button on the page of day " + day);
    assertEquals(
        pageStart + STREAK_PAGE_SIZE < STREAK_DAYS,
        isPageButtonVisible(NEXT_PAGE_TOOLTIP_KEY),
        "Next page button on the page of day " + day);
  }

  private static void turnStreakPage(String pageTooltipKey, String screenshotName) {
    client.click(By.tooltipTranslationKey(pageTooltipKey));
    client.await(Until.settled(5));
    client.assertLayoutClean();
    client.saveScreenshot(screenshotName);
  }

  private static void showStreakDay(int day) {
    assertEquals(STREAK_SCREEN_ID, reopenTrack(STREAK_TRACK_ID));
    assertStreakPageShows(day);
    String rewardList = rewardList(STREAK_TRACK_ID);
    assertTrue(
        rewardList.contains(
            ": " + day + " of " + STREAK_DAYS + " days, streak " + day + " (best " + day + ")"),
        rewardList);
    client.assertLayoutClean();
    client.saveScreenshot(String.format(Locale.ROOT, "streak_walk/day_%02d", day));
  }

  @Test
  @DisplayName("Streak screen follows a 31-day streak with its milestones and node pages")
  void streakWalkFromDayOneToThirtyOne() throws IOException {
    installTrack(STREAK_TRACK_ID, streakTrackJson());
    client.runCommand("dailyrewards debug time set 2030-01-01");
    assertEquals(STREAK_SCREEN_ID, openTrack(STREAK_TRACK_ID));

    for (int day = 1; day <= STREAK_DAYS; day++) {
      if (day > 1) {
        startNextRewardDay();
      }
      reachOnlineTime();
      awaitClaimAllCount(MILESTONE_DAYS.contains(day) ? 2 : 1);
      if (SHOWN_STREAK_DAYS.contains(day)) {
        showStreakDay(day);
      }
      if (day == 1) {
        turnStreakPage(NEXT_PAGE_TOOLTIP_KEY, "streak_walk/day_01_next_page");
        assertTrue(
            isPageButtonVisible(PREVIOUS_PAGE_TOOLTIP_KEY),
            "Previous page button is hidden on the second page");
      }
      if (day == STREAK_DAYS) {
        turnStreakPage(PREVIOUS_PAGE_TOOLTIP_KEY, "streak_walk/day_31_previous_page");
        assertTrue(
            isPageButtonVisible(NEXT_PAGE_TOOLTIP_KEY),
            "Next page button is hidden after turning back from the last page");
      }
      claimAllOnScreen();
    }
  }

  @Test
  @DisplayName("Open streak screen turns to the node of day 8 when the new reward day starts")
  void streakPageFollowsTheNewRewardDay() throws IOException {
    installTrack(STREAK_TRACK_ID, streakTrackJson());
    client.runCommand("dailyrewards debug time set 2030-01-01");
    client.runCommand("dailyrewards reward set @s " + STREAK_TRACK_ID + " 6");
    assertEquals(STREAK_SCREEN_ID, openTrack(STREAK_TRACK_ID));
    reachOnlineTime();
    awaitClaimAllCount(2);
    assertStreakPageShows(7);

    startNextRewardDay();
    client.awaitWidget(
        By.tooltipTranslationKey(PREVIOUS_PAGE_TOOLTIP_KEY), widget -> widget.flag("visible"));
    assertStreakPageShows(8);
    String rewardList = rewardList(STREAK_TRACK_ID);
    assertTrue(rewardList.contains(": 7 of " + STREAK_DAYS + " days"), rewardList);
    client.assertLayoutClean();
    client.saveScreenshot("streak_page/day_08_waiting");
  }

  @Test
  @DisplayName("Open banner screen turns to the tile of day 15 when the new reward day starts")
  void bannerPageFollowsTheNewRewardDay() throws IOException {
    installTrack(
        BANNER_TRACK_ID,
        trackJson(
            "Display Banner", "streak", "banner", TRACK_ONLINE_MINUTES, dayRewards(BANNER_DAYS)));
    client.runCommand("dailyrewards debug time set 2030-01-01");
    client.runCommand("dailyrewards reward set @s " + BANNER_TRACK_ID + " " + (BANNER_PAGE_SIZE - 1));
    assertEquals(BANNER_SCREEN_ID, openTrack(BANNER_TRACK_ID));
    reachOnlineTime();
    awaitClaimAllCount(1);
    assertFalse(
        isPageButtonVisible(PREVIOUS_PAGE_TOOLTIP_KEY), "Day 14 is not on the first page");

    startNextRewardDay();
    client.awaitWidget(
        By.tooltipTranslationKey(PREVIOUS_PAGE_TOOLTIP_KEY), widget -> widget.flag("visible"));
    assertFalse(
        isPageButtonVisible(NEXT_PAGE_TOOLTIP_KEY), "Day 15 is not on the last page");
    client.assertLayoutClean();
    client.saveScreenshot("banner_page/day_15_waiting");
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {"classic", "calendar", "streak", "advent", "banner"})
  @DisplayName("Hidden future rewards show as gifts or closed doors in every style")
  void hiddenRewardsShowWithoutItems(String style) throws IOException {
    installTrack(
        SURPRISE_TRACK_ID,
        trackJson(
            "Surprise",
            "streak",
            "streak",
            TRACK_ONLINE_MINUTES,
            "\"preview\":false,\"days\":[\"minecraft:bread\",\"minecraft:apple\","
                + "\"minecraft:carrot\",{\"item\":\"minecraft:diamond\",\"rarity\":\"rare\"},"
                + "\"minecraft:cookie\",\"minecraft:potato\",\"minecraft:egg\"]"));
    client.runCommand("dailyrewards debug time set 2030-06-01");
    reachOnlineTime();
    openTrackInStyle(SURPRISE_TRACK_ID, style);
    awaitClaimAllCount(1);
    client.assertLayoutClean();
    client.saveScreenshot("surprise/" + style + "_day_1");
  }

  @Test
  @DisplayName("Day 32 after a completed streak shows round 2 and keeps old rewards claimable")
  void streakDayThirtyTwoStartsNextRound() throws IOException {
    installTrack(STREAK_TRACK_ID, streakTrackJson());
    client.runCommand("dailyrewards debug time set 2030-01-01");
    client.runCommand("dailyrewards reward set @s " + STREAK_TRACK_ID + " " + (STREAK_DAYS - 1));
    openTrack(STREAK_TRACK_ID);
    reachOnlineTime();
    awaitClaimAllCount(2);
    reopenTrack(STREAK_TRACK_ID);
    assertStreakPageShows(STREAK_DAYS);
    client.assertLayoutClean();
    client.saveScreenshot("next_round/day_31_unclaimed");

    startNextRewardDay();
    reachOnlineTime();
    awaitClaimAllCount(3);
    reopenTrack(STREAK_TRACK_ID);
    assertStreakPageShows(1);
    String rewardList = rewardList(STREAK_TRACK_ID);
    assertTrue(
        rewardList.contains(": 1 of " + STREAK_DAYS + " days, streak 32 (best 32)"), rewardList);
    client.assertLayoutClean();
    client.saveScreenshot("next_round/day_32_round_two");

    claimAllOnScreen();
    client.assertLayoutClean();
    client.saveScreenshot("next_round/day_32_claimed");
  }

  @ParameterizedTest(name = "{0} track with missed_days={1}")
  @CsvSource({"streak, reset, streak, 1", "monthly, calendar, calendar, 4"})
  @DisplayName("A player back after 5 missed days sees exactly one new reward")
  void absentFiveDaysShowsOneNewReward(
      String type, String missedDays, String style, int expectedProgress) throws IOException {
    String trackId = ABSENCE_TRACK_PREFIX + missedDays;
    installTrack(
        trackId,
        trackJson(
            "Absence " + missedDays,
            type,
            style,
            TRACK_ONLINE_MINUTES,
            "\"missed_days\":\"" + missedDays + "\"," + dayRewards(10)));
    client.runCommand("dailyrewards debug time set 2030-03-01");
    assertEquals(REWARD_SCREEN_PACKAGE + style + "rewardscreen", openTrack(trackId));
    for (int day = 1; day <= PLAYED_DAYS_BEFORE_ABSENCE; day++) {
      if (day > 1) {
        startNextRewardDay();
      }
      reachOnlineTime();
      awaitClaimAllCount(1);
      claimAllOnScreen();
    }
    client.assertLayoutClean();
    client.saveScreenshot("absence/" + missedDays + "_before_absence");

    client.runCommand("dailyrewards debug time add " + (ABSENT_DAYS + 1) + " days");
    reachOnlineTime();
    awaitClaimAllCount(1);
    reopenTrack(trackId);
    String rewardList = rewardList(trackId);
    assertTrue(rewardList.contains(": " + expectedProgress + " of "), rewardList);
    assertTrue(
        rewardList.contains("streak 1 (best " + PLAYED_DAYS_BEFORE_ABSENCE + ")"), rewardList);
    client.assertLayoutClean();
    client.saveScreenshot("absence/" + missedDays + "_after_five_missed_days");
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {"streak", "calendar", "classic"})
  @DisplayName("Rewards of several unclaimed days add up in Claim all until it claims them all")
  void unclaimedDaysAddUpUntilClaimAll(String style) throws IOException {
    installTrack(
        PILE_UP_TRACK_ID,
        trackJson(
            "Pile Up",
            "monthly",
            "calendar",
            TRACK_ONLINE_MINUTES,
            "\"order\":0," + dayRewards(7) + ",\"fill\":{\"mode\":\"repeat\"}"));
    installTrack(
        WAITING_TRACK_ID,
        trackJson(
            "Waiting", "streak", "streak", UNREACHABLE_ONLINE_MINUTES, "\"order\":1," + dayRewards(7)));
    client.runCommand("dailyrewards debug time set 2030-04-01");
    openTrackInStyle(PILE_UP_TRACK_ID, style);

    for (int day = 1; day <= UNCLAIMED_DAYS; day++) {
      if (day > 1) {
        startNextRewardDay();
      }
      reachOnlineTime();
      awaitClaimAllCount(day);
    }
    client.assertLayoutClean();
    client.saveScreenshot("unclaimed/" + style + "_four_days");

    claimAllOnScreen();
    String rewardList = rewardList(PILE_UP_TRACK_ID);
    assertTrue(rewardList.contains(": " + UNCLAIMED_DAYS + " of "), rewardList);
    assertFalse(rewardList.contains("[2030-04 day "), rewardList);
    client.assertLayoutClean();
    client.saveScreenshot("unclaimed/" + style + "_claimed");
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {"streak", "calendar", "classic"})
  @DisplayName("A countdown shows until the online time is reached, then the reward is ready")
  void countdownUntilOnlineTimeIsReached(String style) throws IOException {
    installTrack(
        COUNTDOWN_TRACK_ID,
        trackJson("Countdown", "streak", "streak", TRACK_ONLINE_MINUTES, dayRewards(7)));
    client.runCommand("dailyrewards debug time set 2030-05-01");
    client.runCommand("dailyrewards debug online @s " + (TRACK_ONLINE_MINUTES - 2));
    openTrackInStyle(COUNTDOWN_TRACK_ID, style);

    client.assertNever(
        Duration.ofSeconds(2), Until.widgetPresent(By.translationKey(CLAIM_ALL_COUNT_KEY)));
    assertFalse(
        client.isEnabled(By.translationKey(CLAIM_ALL_KEY)),
        "Claim all is enabled before the online time is reached");
    client.assertLayoutClean();
    client.saveScreenshot("countdown/" + style + "_waiting");

    reachOnlineTime();
    awaitClaimAllCount(1);
    client.assertLayoutClean();
    client.saveScreenshot("countdown/" + style + "_ready");
  }

  @Test
  @DisplayName("Advent calendar opens only the door of December 10 after the missed days")
  void adventOpensTheDoorOfTheDate() {
    client.runCommand("dailyrewards enable advent");
    client.runCommand("dailyrewards debug time set 2030-12-10");
    reachOnlineTime();
    assertEquals(ADVENT_SCREEN_ID, openTrack("advent"));
    awaitClaimAllCount(1);
    client.assertLayoutClean();
    client.saveScreenshot("advent/december_10_ready");

    claimAllOnScreen();
    client.assertLayoutClean();
    client.saveScreenshot("advent/december_10_opened");
  }
}
