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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PlayerJoinClientTest extends ClientTestBase {

  private static final Duration AFTER_JOIN_ACTIONS = Duration.ofSeconds(JOIN_ACTION_SECONDS + 1);
  private static final Duration JOIN_CHAT_TIMEOUT = Duration.ofSeconds(JOIN_ACTION_SECONDS + 10);
  private static final String UNCLAIMED_REWARD_TEXT = "unclaimed reward";
  private static final String NEXT_REWARD_TEXT = "to get today's reward";

  @AfterEach
  void restoreServerConfig() throws IOException {
    client.runCommand("dailyrewards debug time reset");
    writeServerConfig(DEFAULT_SERVER_CONFIG);
    client.runCommand("dailyrewards reload");
  }

  private static void awaitJoinActionsWithoutScreen() {
    client.assertNever(AFTER_JOIN_ACTIONS, Until.screenNot(Until.NO_SCREEN_ID));
  }

  private static void replayJoinInSameWorld() {
    client.runCommand("dailyrewards debug join @s");
  }

  private static boolean replayedJoinPostsUnclaimedRewards() {
    return postsChatMessage(
        PlayerJoinClientTest::replayJoinInSameWorld, UNCLAIMED_REWARD_TEXT, JOIN_CHAT_TIMEOUT);
  }

  @Test
  @DisplayName("Joining with pending rewards opens the reward screen when configured")
  void joinOpensRewardScreenWhenConfigured() throws IOException {
    writeServerConfig(Map.of("rewardTimePerDay", "0", "showRewardMenuOnPlayerJoin", "true"));

    client.recreateWorld();

    awaitRewardScreen();
    client.assertLayoutClean();
    client.saveScreenshot("join/reward_screen_on_join");
  }

  @Test
  @DisplayName("The reward screen opens only on the first join of the day")
  void rewardScreenOpensOncePerDay() throws IOException {
    writeServerConfig(
        Map.of(
            "rewardTimePerDay", "0",
            "showRewardMenuOnPlayerJoin", "true",
            "joinReminder", "once_per_day"));
    client.recreateWorld();
    awaitRewardScreen();
    client.closeAllScreens();

    replayJoinInSameWorld();
    client.assertNever(AFTER_JOIN_ACTIONS, Until.screenNot(Until.NO_SCREEN_ID));

    client.runCommand("dailyrewards debug time add 1 days");
    replayJoinInSameWorld();
    awaitRewardScreen();
  }

  @Test
  @DisplayName("The reward screen opens on every join with joinReminder=every_login")
  void rewardScreenOpensOnEveryLoginWhenConfigured() throws IOException {
    writeServerConfig(
        Map.of(
            "rewardTimePerDay", "0",
            "showRewardMenuOnPlayerJoin", "true",
            "joinReminder", "every_login"));
    client.recreateWorld();
    awaitRewardScreen();
    client.closeAllScreens();

    replayJoinInSameWorld();

    awaitRewardScreen();
  }

  @Test
  @DisplayName("Joining with pending rewards keeps the game open and posts the unclaimed rewards")
  void joinWithoutRewardScreenPostsChatMessage() throws IOException {
    writeServerConfig(
        Map.of(
            "rewardTimePerDay", "0",
            "showRewardMenuOnPlayerJoin", "false",
            "joinReminder", "every_login"));
    client.recreateWorld();
    awaitJoinActionsWithoutScreen();

    assertTrue(replayedJoinPostsUnclaimedRewards(), "No unclaimed reward message on join");
    client.assertNever(AFTER_JOIN_ACTIONS, Until.screenNot(Until.NO_SCREEN_ID));
  }

  @Test
  @DisplayName("The unclaimed rewards message is posted only once per day")
  void unclaimedRewardsMessageOncePerDay() throws IOException {
    writeServerConfig(
        Map.of(
            "rewardTimePerDay", "0",
            "showRewardMenuOnPlayerJoin", "false",
            "joinReminder", "once_per_day"));
    client.recreateWorld();
    awaitJoinActionsWithoutScreen();

    assertFalse(
        replayedJoinPostsUnclaimedRewards(),
        "Unclaimed reward message was posted twice on the same day");

    client.runCommand("dailyrewards debug time add 1 days");
    assertTrue(replayedJoinPostsUnclaimedRewards(), "No unclaimed reward message on the next day");
  }

  @Test
  @DisplayName("Joining before the online time is reached posts the minutes left in the chat")
  void joinBeforeOnlineTimePostsNextRewardHint() throws IOException {
    writeServerConfig(
        Map.of(
            "rewardTimePerDay", "30",
            "showRewardMenuOnPlayerJoin", "false",
            "joinReminder", "every_login"));

    assertTrue(
        postsChatMessage(client::recreateWorld, NEXT_REWARD_TEXT, JOIN_CHAT_TIMEOUT),
        "No next reward hint on join");
    client.assertNever(AFTER_JOIN_ACTIONS, Until.screenNot(Until.NO_SCREEN_ID));
  }

  @Test
  @DisplayName("No join message when showUnclaimedRewardsOnPlayerJoin is off")
  void joinMessageCanBeDisabled() throws IOException {
    writeServerConfig(
        Map.of(
            "rewardTimePerDay", "30",
            "showRewardMenuOnPlayerJoin", "false",
            "showUnclaimedRewardsOnPlayerJoin", "false",
            "joinReminder", "every_login"));

    assertFalse(
        postsChatMessage(client::recreateWorld, NEXT_REWARD_TEXT, JOIN_CHAT_TIMEOUT),
        "Join message was posted although it is disabled");
  }

  @Test
  @DisplayName("Leaving and joining a new world opens the reward screen with fresh data")
  void rewardScreenOpensAfterRejoin() {
    client.recreateWorld();

    openRewardScreen();
    client.assertLayoutClean();
    client.saveScreenshot("join/reward_screen_after_rejoin");
  }
}
