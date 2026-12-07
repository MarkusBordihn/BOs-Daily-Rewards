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
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.ScreenshotOptions;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.extension.RegisterExtension;

abstract class ClientTestBase {

  static final String TEXT_PREFIX = "text.daily_rewards.";
  static final String REWARD_SCREEN_PACKAGE = "de.markusbordihn.dailyrewards.client.screen.";
  static final String TRACK_EDITOR_SCREEN_ID =
      REWARD_SCREEN_PACKAGE + "editor.trackeditorscreen";
  static final List<String> REWARD_SCREEN_IDS =
      Stream.of("classic", "calendar", "streak", "advent", "banner")
          .map(style -> REWARD_SCREEN_PACKAGE + style + "rewardscreen")
          .toList();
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

  static void awaitClaimableReward() {
    client.await(Until.widgetEnabled(By.translationKey(CLAIM_ALL_COUNT_KEY)));
  }

  static void grantOnlineTimeRewards(String awaitedTrackId) {
    GameLog.Mark beforeGrant = client.gameLog().mark();
    client.runCommand("dailyrewards debug online @s 30");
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

  static String openRewardScreen() {
    client.runCommand("dailyrewards");
    return awaitRewardScreen();
  }
}
