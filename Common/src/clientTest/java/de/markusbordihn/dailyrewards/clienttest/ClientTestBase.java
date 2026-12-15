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

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.EventRecorder;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameClientBuilder;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameClientExtension;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameLog;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.Parameters;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.ScreenshotOptions;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.GuiBounds;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.GuiWidget;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.extension.RegisterExtension;

abstract class ClientTestBase {

  static final String TEXT_PREFIX = "text.daily_rewards.";
  static final String REWARD_SCREEN_PACKAGE = "de.markusbordihn.dailyrewards.client.screen.";
  static final String TRACK_EDITOR_SCREEN_ID =
      REWARD_SCREEN_PACKAGE + "editor.trackeditorscreen";
  static final String CLASSIC_SCREEN_ID = REWARD_SCREEN_PACKAGE + "classicrewardscreen";
  static final String CALENDAR_SCREEN_ID = REWARD_SCREEN_PACKAGE + "calendarrewardscreen";
  static final String STREAK_SCREEN_ID = REWARD_SCREEN_PACKAGE + "streakrewardscreen";
  static final String ADVENT_SCREEN_ID = REWARD_SCREEN_PACKAGE + "adventrewardscreen";
  static final String BANNER_SCREEN_ID = REWARD_SCREEN_PACKAGE + "bannerrewardscreen";
  static final List<String> REWARD_SCREEN_IDS =
      List.of(
          CLASSIC_SCREEN_ID,
          CALENDAR_SCREEN_ID,
          STREAK_SCREEN_ID,
          ADVENT_SCREEN_ID,
          BANNER_SCREEN_ID);
  static final String CLAIM_ALL_KEY = TEXT_PREFIX + "claim_all";
  static final String CLAIM_ALL_COUNT_KEY = TEXT_PREFIX + "claim_all.count";
  static final String SWITCH_STYLE_TOOLTIP_KEY = TEXT_PREFIX + "switch_style";
  static final String EDITOR_TOOLTIP_KEY = TEXT_PREFIX + "editor.button";
  static final String PREVIOUS_PAGE_TOOLTIP_KEY = TEXT_PREFIX + "page.previous";
  static final String NEXT_PAGE_TOOLTIP_KEY = TEXT_PREFIX + "page.next";
  static final Map<String, String> DEFAULT_SERVER_CONFIG =
      Map.of(
          "rewardTimePerDay",
          "30",
          "showRewardMenuOnPlayerJoin",
          "false",
          "allowPlayerScreenSwitch",
          "false",
          "showUnclaimedRewardsOnPlayerJoin",
          "true",
          "joinReminder",
          "once_per_day");
  static final List<String> MODERN_TRACK_IDS =
      List.of("welcome_package", "monthly", "login_streak", "advent", "christmas");
  static final int JOIN_ACTION_SECONDS = 3;
  static final int TRACK_ONLINE_MINUTES = 30;
  static final int UNREACHABLE_ONLINE_MINUTES = 600;
  static final long TOAST_SLIDE_IN_TICKS = 30;
  private static final List<String> DAY_ITEMS =
      List.of(
          "minecraft:bread",
          "minecraft:apple",
          "minecraft:carrot",
          "minecraft:cookie",
          "minecraft:potato",
          "minecraft:wheat",
          "minecraft:egg");
  private static final int CALENDAR_PANEL_WIDTH = 232;
  private static final int EDITOR_BUTTON_GAP = 4;
  private static final int CALENDAR_GRID_X = 5;
  private static final int CALENDAR_GRID_Y = 44;
  private static final int CALENDAR_CELL_SPACING = 32;
  private static final int CALENDAR_CELL_CENTER_X = 15;
  private static final int CALENDAR_CELL_CENTER_Y = 13;
  static final String CHAT_MESSAGE_EVENT = "chat.message.received";

  @RegisterExtension
  static final GameClientExtension client =
      GameClientExtension.shared(ClientTestBase::configureLaunch);

  private static GameClientBuilder configureLaunch(GameClientBuilder builder) {
    return builder
        .withWindowSize(1280, 720)
        .withGuiScale(2)
        .withAllowedCommands("dailyrewards")
        .withScreenshotOptions(ScreenshotOptions.DEFAULT.withParkedCursor(true));
  }

  @BeforeAll
  static void loadWorld() throws IOException {
    writeServerConfig(DEFAULT_SERVER_CONFIG);
    client.ensureWorld();
  }

  static Path dailyRewardsConfigDirectory() {
    return client.configDirectory().resolve("daily_rewards");
  }

  static Path trackFile(String trackId) {
    return dailyRewardsConfigDirectory().resolve("tracks").resolve(trackId + ".json");
  }

  static void writeServerConfig(Map<String, String> settings) throws IOException {
    Path configFile = dailyRewardsConfigDirectory().resolve("daily_rewards.cfg");
    Properties properties = new Properties();
    if (Files.exists(configFile)) {
      try (Reader reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
        properties.load(reader);
      }
    }
    settings.forEach(properties::setProperty);
    Files.createDirectories(configFile.getParent());
    try (Writer writer = Files.newBufferedWriter(configFile, StandardCharsets.UTF_8)) {
      properties.store(writer, null);
    }
  }

  static String awaitRewardScreen() {
    return awaitRewardScreenOtherThan(Until.NO_SCREEN_ID);
  }

  static String awaitRewardScreenOtherThan(String previousScreenId) {
    Until[] otherRewardScreens =
        REWARD_SCREEN_IDS.stream()
            .filter(screenId -> !screenId.equals(previousScreenId))
            .map(Until::screen)
            .toArray(Until[]::new);
    client.awaitAny(otherRewardScreens);
    client.await(Until.settled(5));
    return client.screenId();
  }

  static void installTrack(String trackId, String json) throws IOException {
    Path file = trackFile(trackId);
    Files.createDirectories(file.getParent());
    Files.writeString(file, json, StandardCharsets.UTF_8);
    client.runCommand("dailyrewards import " + trackId);
  }

  static void removeTrack(String trackId) throws IOException {
    if (Files.deleteIfExists(trackFile(trackId))) {
      client.runCommand("dailyrewards remove " + trackId);
    }
  }

  static void disableTracks(Collection<String> trackIds) {
    for (String trackId : trackIds) {
      client.runCommand("dailyrewards disable " + trackId);
    }
  }

  static void disableModernTracks() {
    disableTracks(MODERN_TRACK_IDS);
  }

  static void awaitClaimableReward() {
    client.await(Until.widgetEnabled(By.translationKey(CLAIM_ALL_COUNT_KEY)));
  }

  static void awaitClaimAllCount(int count) {
    client.awaitWidget(
        By.translationKey(CLAIM_ALL_COUNT_KEY),
        widget ->
            widget.flag("enabled")
                && widget.optionalString("text").orElse("").contains("(" + count + ")"));
  }

  static void grantOnlineTimeRewards(String awaitedTrackId) {
    GameLog.Mark beforeGrant = client.gameLog().mark();
    reachOnlineTime();
    client.awaitLogLine(
        beforeGrant, Pattern.compile("Granted " + Pattern.quote(awaitedTrackId) + " day"));
    client.await(Until.settled(5));
  }

  static boolean postsChatMessage(Runnable action, String text, Duration timeout) {
    try (EventRecorder events = client.record()) {
      client.subscribe(CHAT_MESSAGE_EVENT);
      try {
        action.run();
        return events
            .poll(
                event ->
                    CHAT_MESSAGE_EVENT.equals(event.name())
                        && event.data().optionalString("text").orElse("").contains(text),
                timeout)
            .isPresent();
      } finally {
        client.unsubscribe(CHAT_MESSAGE_EVENT);
      }
    }
  }

  static String openTrack(String trackId) {
    client.runCommand("dailyrewards open " + trackId);
    return awaitRewardScreen();
  }

  static void claimAllOnScreen() {
    client.click(By.translationKey(CLAIM_ALL_COUNT_KEY));
    awaitAllClaimed();
  }

  static void awaitAllClaimed() {
    client.awaitWidget(By.translationKey(CLAIM_ALL_KEY), widget -> !widget.flag("enabled"));
  }

  static String openRewardScreen() {
    client.runCommand("dailyrewards");
    return awaitRewardScreen();
  }

  static String openTrackInStyle(String trackId, String style) {
    client.runCommand("dailyrewards test " + style + " " + trackId);
    return awaitRewardScreen();
  }

  static String reopenTrack(String trackId) {
    client.closeAllScreens();
    return openTrack(trackId);
  }

  static void startWithoutModernTracks() {
    client.closeAllScreens();
    client.runCommand("dailyrewards config clear");
    disableModernTracks();
  }

  static void restoreModernTracks(Collection<String> testTrackIds) throws IOException {
    client.closeAllScreens();
    client.runCommand("dailyrewards debug time reset");
    for (String trackId : testTrackIds) {
      removeTrack(trackId);
    }
    client.runCommand("dailyrewards config clear");
    for (String trackId : MODERN_TRACK_IDS) {
      client.runCommand("dailyrewards enable " + trackId);
    }
  }

  static String trackJson(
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

  static String dayRewards(int days) {
    return IntStream.range(0, days)
        .mapToObj(day -> "\"" + DAY_ITEMS.get(day % DAY_ITEMS.size()) + "\"")
        .collect(Collectors.joining(",", "\"days\":[", "]"));
  }

  static void reachOnlineTime() {
    client.runCommand("dailyrewards debug online @s " + TRACK_ONLINE_MINUTES);
  }

  static void startNextRewardDay() {
    client.runCommand("dailyrewards debug time add 1 days");
  }

  static String rewardList(String trackId) {
    return client.runCommandSilently("dailyrewards reward list @s " + trackId).feedback();
  }

  static Parameters calendarDayCenter(int dayIndex) {
    GuiBounds editorButton =
        GuiWidget.from(client.widget(By.tooltipTranslationKey(EDITOR_TOOLTIP_KEY))).bounds();
    long panelLeft = editorButton.x() - EDITOR_BUTTON_GAP - CALENDAR_PANEL_WIDTH;
    return Parameters.of()
        .with(
            "x",
            panelLeft
                + CALENDAR_GRID_X
                + dayIndex * CALENDAR_CELL_SPACING
                + CALENDAR_CELL_CENTER_X)
        .with("y", editorButton.y() + CALENDAR_GRID_Y + CALENDAR_CELL_CENTER_Y);
  }
}
