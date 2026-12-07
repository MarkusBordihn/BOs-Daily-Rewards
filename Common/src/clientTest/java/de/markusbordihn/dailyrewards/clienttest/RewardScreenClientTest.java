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
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.JsonValue;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RewardScreenClientTest extends ClientTestBase {

  private static final int SCREEN_STYLE_COUNT = 5;
  private static final List<String> CLASSIC_VIEWS =
      List.of("compact", "overview", "special_overview");

  private static void claimRewardsGrantedBeforeTest() {
    client.runCommand("dailyrewards claim all");
  }

  private static void grantTodaysReward() {
    grantOnlineTimeRewards("monthly");
    awaitClaimableReward();
  }

  @AfterEach
  void resetRewardTimeAndServerConfig() throws IOException {
    client.runCommand("dailyrewards debug time reset");
    client.runCommand("dailyrewards config clear");
    writeServerConfig(DEFAULT_SERVER_CONFIG);
    client.runCommand("dailyrewards reload");
  }

  @Test
  @DisplayName("Reward screen shows claim and editor buttons but no style switch by default")
  void rewardScreenShowsAllControls() {
    openRewardScreen();

    JsonValue claimAllButton =
        client
            .findWidget(By.translationKey(CLAIM_ALL_KEY))
            .or(() -> client.findWidget(By.translationKey(CLAIM_ALL_COUNT_KEY)))
            .orElseThrow(() -> new AssertionError("No claim all button on " + client.screen()));
    assertTrue(claimAllButton.flag("visible"), "Claim all button is hidden");
    assertFalse(
        client
            .findWidget(By.tooltipTranslationKey(SWITCH_STYLE_TOOLTIP_KEY))
            .map(widget -> widget.flag("visible"))
            .orElse(false),
        "Style switch button is visible although the server did not allow it");
    assertTrue(
        client.findWidget(By.tooltipTranslationKey(EDITOR_TOOLTIP_KEY)).isPresent(),
        "No editor button");
    client.assertLayoutClean();
    client.saveScreenshot("reward_screen/default");
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(
      strings = {
        "classic",
        "calendar",
        "streak",
        "advent",
        "banner",
        "compact",
        "overview",
        "special_overview"
      })
  @DisplayName("Every screen style renders without layout issues")
  void screenStyleRenders(String style) {
    String screenStyle = CLASSIC_VIEWS.contains(style) ? "classic" : style;
    String expectedScreenId = REWARD_SCREEN_PACKAGE + screenStyle + "rewardscreen";
    client.runCommand("dailyrewards test " + style);
    client.await(Until.screen(expectedScreenId), Until.settled(5));

    client.assertNever(Duration.ofSeconds(JOIN_ACTION_SECONDS), Until.screenNot(expectedScreenId));
    client.assertLayoutClean();
    client.saveScreenshot("styles/" + style);
  }

  @Test
  @DisplayName("Style button cycles through every style and back when the server allows it")
  void styleButtonCyclesThroughStyles() throws IOException {
    writeServerConfig(Map.of("allowPlayerScreenSwitch", "true"));
    client.runCommand("dailyrewards reload");
    String firstScreenId = openRewardScreen();
    List<String> visitedScreenIds = new ArrayList<>(List.of(firstScreenId));

    for (int i = 0; i < SCREEN_STYLE_COUNT; i++) {
      String previousScreenId = visitedScreenIds.get(visitedScreenIds.size() - 1);
      client.click(By.tooltipTranslationKey(SWITCH_STYLE_TOOLTIP_KEY));
      visitedScreenIds.add(awaitRewardScreenOtherThan(previousScreenId));
      client.assertLayoutClean();
      client.saveScreenshot("style_switch/" + i + "_" + simpleScreenName(visitedScreenIds.get(i + 1)));
    }

    assertEquals(
        SCREEN_STYLE_COUNT, new HashSet<>(visitedScreenIds).size(), visitedScreenIds::toString);
    assertEquals(firstScreenId, visitedScreenIds.get(SCREEN_STYLE_COUNT));
  }

  @Test
  @DisplayName("Claim all claims today's reward and the next day's reward")
  void claimAllClaimsRewardsOverTwoDays() {
    claimRewardsGrantedBeforeTest();
    client.runCommand("dailyrewards open monthly");
    awaitRewardScreen();
    client.saveScreenshot("claim/day_1_waiting");

    grantTodaysReward();
    client.saveScreenshot("claim/day_1_claimable");

    client.click(By.translationKey(CLAIM_ALL_COUNT_KEY));
    assertFalse(client.isEnabled(By.translationKey(CLAIM_ALL_KEY)), "Claim all stays enabled");
    client.saveScreenshot("claim/day_1_claimed");

    client.runCommand("dailyrewards debug time add 1 days");
    grantTodaysReward();
    client.saveScreenshot("claim/day_2_claimable");

    client.click(By.translationKey(CLAIM_ALL_COUNT_KEY));
    client.widget(By.translationKey(CLAIM_ALL_KEY));
    client.assertLayoutClean();
    client.saveScreenshot("claim/day_2_claimed");
  }

  @Test
  @DisplayName("Rewards of several tracks granted together are announced in one message")
  void rewardsGrantedTogetherShareOneMessage() {
    claimRewardsGrantedBeforeTest();
    client.runCommand("dailyrewards debug time add 1 days");

    assertTrue(
        postsChatMessage(
            () -> client.runCommand("dailyrewards debug online @s 30"),
            "new rewards are ready to claim",
            Duration.ofSeconds(5)),
        "Rewards granted together were not announced in one summary");
  }

  private static String simpleScreenName(String screenId) {
    return screenId.substring(screenId.lastIndexOf('.') + 1);
  }
}
