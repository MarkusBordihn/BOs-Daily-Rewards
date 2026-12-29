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

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.ScreenshotOptions;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TrackStatusClientTest extends ClientTestBase {

  private static final String MILESTONE_TRACK_ID = "status_milestone";
  private static final String EVENT_TRACK_ID = "status_patch_day";
  private static final String ONCE_TRACK_ID = "status_thank_you";
  private static final String WAITING_TRACK_ID = "status_waiting";
  private static final List<String> MANY_TRACK_IDS =
      IntStream.rangeClosed(1, 9).mapToObj(number -> "status_tab_" + number).toList();
  private static final List<String> TEST_TRACK_IDS =
      Stream.concat(
              Stream.of(
                  MILESTONE_TRACK_ID,
                  EVENT_TRACK_ID,
                  ONCE_TRACK_ID,
                  WAITING_TRACK_ID),
              MANY_TRACK_IDS.stream())
          .toList();

  @BeforeEach
  void startWithTestTracksOnly() {
    startWithoutModernTracks();
  }

  @AfterEach
  void restoreTracksAndRewardTime() throws IOException {
    restoreModernTracks(TEST_TRACK_IDS);
  }

  @Test
  @DisplayName("Clicking the milestone day claims the day reward and the milestone together")
  void clickOnMilestoneDayClaimsBoth() throws IOException {
    installTrack(
        MILESTONE_TRACK_ID,
        trackJson(
            "Milestone Click",
            "streak",
            "calendar",
            TRACK_ONLINE_MINUTES,
            dayRewards(7) + ",\"milestones\":{\"2\":\"minecraft:diamond*2\"}"));
    client.runCommand("dailyrewards debug time set 2030-02-01");
    client.runCommand("dailyrewards reward set @s " + MILESTONE_TRACK_ID + " 1");
    assertEquals(CALENDAR_SCREEN_ID, openTrack(MILESTONE_TRACK_ID));
    reachOnlineTime();
    awaitClaimAllCount(2);
    client.assertLayoutClean();
    client.saveScreenshot("status/milestone_day_ready");

    client
        .input()
        .mouseButton(calendarDayCenter(1).with("button", "left").with("action", "click"));
    awaitAllClaimed();
    String rewardList = rewardList(MILESTONE_TRACK_ID);
    assertFalse(rewardList.contains("[milestone:"), rewardList);
    client.assertLayoutClean();
    client.saveScreenshot("status/milestone_day_claimed_by_click");
  }

  @Test
  @DisplayName("Banner info line of an event over two months fits next to the progress")
  void eventBannerOverTwoMonthsFits() throws IOException {
    installTrack(
        EVENT_TRACK_ID,
        trackJson(
            "Patch Day Celebration Week With A Very Long Title",
            "event",
            "banner",
            TRACK_ONLINE_MINUTES,
            "\"start\":\"09-28\",\"end\":\"10-04\",\"banner\":\"launch_week\"," + dayRewards(7)));
    client.runCommand("dailyrewards debug time set 2030-09-28");
    assertEquals(BANNER_SCREEN_ID, openTrack(EVENT_TRACK_ID));
    client.assertLayoutClean();
    client.saveScreenshot("status/event_banner_first_day_waiting");

    reachOnlineTime();
    awaitClaimAllCount(1);
    client.assertLayoutClean();
    client.saveScreenshot("status/event_banner_first_day_ready");
  }

  @Test
  @DisplayName("An event is not shown as over after the claim on its last day")
  void claimedLastEventDayIsNotShownAsOver() throws IOException {
    installTrack(
        EVENT_TRACK_ID,
        trackJson(
            "Launch Week",
            "event",
            "banner",
            TRACK_ONLINE_MINUTES,
            "\"start\":\"09-28\",\"end\":\"10-04\",\"banner\":\"launch_week\"," + dayRewards(7)));
    client.runCommand("dailyrewards debug time set 2030-10-04");
    assertEquals(BANNER_SCREEN_ID, openTrack(EVENT_TRACK_ID));
    reachOnlineTime();
    awaitClaimAllCount(1);
    claimAllOnScreen();
    client.assertLayoutClean();
    client.saveScreenshot("status/event_last_day_claimed");
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {"day_first", "month_first", "iso"})
  @DisplayName("Event period and day tooltip follow the date format of the server")
  void eventDatesFollowTheServerDateFormat(String dateFormat) throws IOException {
    writeServerConfig(Map.of("dateFormat", dateFormat));
    client.runCommand("dailyrewards reload");
    try {
      installTrack(
          EVENT_TRACK_ID,
          trackJson(
              "Launch Week",
              "event",
              "banner",
              TRACK_ONLINE_MINUTES,
              "\"start\":\"09-28\",\"end\":\"10-11\",\"banner\":\"launch_week\","
                  + dayRewards(14)));
      client.runCommand("dailyrewards debug time set 2030-09-28");
      assertEquals(BANNER_SCREEN_ID, openTrack(EVENT_TRACK_ID));
      client.assertLayoutClean();
      client.saveScreenshot("date_format/" + dateFormat + "_period");

      openTrackInStyle(EVENT_TRACK_ID, "calendar");
      client.input().mouseMove(calendarDayCenter(0).with("mode", "absolute"));
      client.await(Until.settled(5));
      client.saveScreenshot("date_format/" + dateFormat + "_tooltip", ScreenshotOptions.DEFAULT);
    } finally {
      writeServerConfig(Map.of("dateFormat", "day_first"));
      client.runCommand("dailyrewards reload");
    }
  }

  @Test
  @DisplayName("A finished once track stays open after its last claim and is gone the next day")
  void finishedOnceTrackStaysOpenUntilTheNextDay() throws IOException {
    installTrack(
        ONCE_TRACK_ID,
        trackJson(
            "Thank You",
            "once",
            "banner",
            TRACK_ONLINE_MINUTES,
            "\"order\":0,\"days\":[\"minecraft:cake\"]"));
    installTrack(
        WAITING_TRACK_ID,
        trackJson(
            "Monthly",
            "monthly",
            "calendar",
            UNREACHABLE_ONLINE_MINUTES,
            "\"order\":1," + dayRewards(7)));
    client.runCommand("dailyrewards debug time set 2030-04-01");
    reachOnlineTime();
    assertEquals(BANNER_SCREEN_ID, openTrack(ONCE_TRACK_ID));
    awaitClaimAllCount(1);

    claimAllOnScreen();
    client.assertNever(Duration.ofSeconds(2), Until.screen(CALENDAR_SCREEN_ID));
    assertEquals(BANNER_SCREEN_ID, client.screenId());
    client.assertLayoutClean();
    client.saveScreenshot("status/once_track_after_last_claim");

    startNextRewardDay();
    client.closeAllScreens();
    assertEquals(CALENDAR_SCREEN_ID, openRewardScreen());
    client.assertLayoutClean();
    client.saveScreenshot("status/once_track_hidden_next_day");
  }

  @Test
  @DisplayName("With nine tracks the tab of the ninth track is shown when it is open")
  void ninthTrackHasAVisibleTab() throws IOException {
    for (String trackId : MANY_TRACK_IDS) {
      installTrack(
          trackId,
          trackJson(
              trackId,
              "streak",
              "calendar",
              TRACK_ONLINE_MINUTES,
              "\"days\":[\"minecraft:bread\"]"));
    }
    assertEquals(CALENDAR_SCREEN_ID, openTrack(MANY_TRACK_IDS.get(0)));
    client.assertLayoutClean();
    client.saveScreenshot("status/nine_tracks_first_open");

    assertEquals(CALENDAR_SCREEN_ID, openTrack(MANY_TRACK_IDS.get(MANY_TRACK_IDS.size() - 1)));
    client.assertLayoutClean();
    client.saveScreenshot("status/nine_tracks_last_open");
  }
}
