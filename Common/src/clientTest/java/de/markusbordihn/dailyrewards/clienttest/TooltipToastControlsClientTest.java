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
import static org.junit.jupiter.api.Assertions.fail;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameLog;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.Parameters;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.ScreenshotOptions;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.GuiBounds;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.GuiWidget;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Optional;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TooltipToastControlsClientTest extends ClientTestBase {

  private static final String TRACK_ID = "display_feedback";
  private static final String TRACK_JSON =
      "{\"title\":\"Feedback Test\",\"type\":\"streak\",\"screen\":\"calendar\","
          + "\"online_minutes\":30,\"notify_reward\":true,\"days\":["
          + String.join(",", Collections.nCopies(7, "\"minecraft:diamond*3\""))
          + "]}";
  private static final String CALENDAR_SCREEN_ID = REWARD_SCREEN_PACKAGE + "calendarrewardscreen";
  private static final int CALENDAR_PANEL_WIDTH = 232;
  private static final int EDITOR_BUTTON_GAP = 4;
  private static final int FIRST_CELL_CENTER_X = 5 + 15;
  private static final int FIRST_CELL_CENTER_Y = 44 + 13;
  private static final long TOAST_SLIDE_IN_TICKS = 30;
  private static final String KEY_CATEGORY_KEY = "key.category.daily_rewards.general";
  private static final double SCROLL_STEP_DELTA = -3.0d;
  private static final int MAX_SCROLL_STEPS = 150;

  @BeforeEach
  void startWithFeedbackTrackOnly() throws IOException {
    client.closeAllScreens();
    client.runCommand("dailyrewards config clear");
    for (String trackId : MODERN_TRACK_IDS) {
      client.runCommand("dailyrewards disable " + trackId);
    }
    Path file = trackFile(TRACK_ID);
    Files.createDirectories(file.getParent());
    Files.writeString(file, TRACK_JSON, StandardCharsets.UTF_8);
    client.runCommand("dailyrewards import " + TRACK_ID);
  }

  @AfterEach
  void restoreTracksAndRewardTime() throws IOException {
    client.closeAllScreens();
    client.runCommand("dailyrewards debug time reset");
    if (Files.deleteIfExists(trackFile(TRACK_ID))) {
      client.runCommand("dailyrewards remove " + TRACK_ID);
    }
    client.runCommand("dailyrewards config clear");
    for (String trackId : MODERN_TRACK_IDS) {
      client.runCommand("dailyrewards enable " + trackId);
    }
  }

  private static void openCalendar() {
    client.runCommand("dailyrewards test calendar " + TRACK_ID);
    assertEquals(CALENDAR_SCREEN_ID, awaitRewardScreen());
  }

  private static void hoverFirstRewardDay() {
    GuiBounds editorButton =
        GuiWidget.from(client.widget(By.tooltipTranslationKey(EDITOR_TOOLTIP_KEY))).bounds();
    long panelLeft = editorButton.x() - EDITOR_BUTTON_GAP - CALENDAR_PANEL_WIDTH;
    long panelTop = editorButton.y();
    client
        .input()
        .mouseMove(
            Parameters.of()
                .with("mode", "absolute")
                .with("x", panelLeft + FIRST_CELL_CENTER_X)
                .with("y", panelTop + FIRST_CELL_CENTER_Y));
    client.await(Until.settled(5));
  }

  private static GuiWidget scrollToUnclippedWidget(By locator) {
    for (int step = 0; step < MAX_SCROLL_STEPS; step++) {
      Optional<GuiWidget> widget =
          client.findWidget(locator).map(GuiWidget::from).filter(found -> !found.clipped());
      if (widget.isPresent()) {
        return widget.get();
      }

      scrollOneStep();
    }
    return fail("No unclipped widget " + locator + " after scrolling: " + client.widgets());
  }

  private static void scrollOneStep() {
    client.input().mouseScroll(Parameters.of().with("delta", SCROLL_STEP_DELTA));
    client.await(Until.settled(2));
  }

  @Test
  @DisplayName("Hovering a reward day shows its tooltip above the screen")
  void rewardDayTooltip() {
    openCalendar();

    hoverFirstRewardDay();
    client.saveScreenshot("feedback/reward_tooltip", ScreenshotOptions.DEFAULT);
  }

  @Test
  @DisplayName("A granted reward shows a toast above the open reward screen")
  void rewardToast() {
    client.renderSettings(Parameters.of().with("toasts", true));
    openCalendar();
    client.runCommand("dailyrewards debug time add 1 days");

    GameLog.Mark beforeGrant = client.gameLog().mark();
    client.runCommand("dailyrewards debug online @s 30");
    client.awaitLogLine(beforeGrant, Pattern.compile("Granted " + TRACK_ID + " day"));
    client.await(Until.ticksElapsed(TOAST_SLIDE_IN_TICKS));
    client.saveScreenshot("feedback/reward_toast");
  }

  @Test
  @DisplayName("The key binds screen lists the Daily Rewards category")
  void keyMappingCategory() {
    client.pressKey("escape");
    client.await(Until.screen("minecraft:pause"));
    client.clickAndAwaitScreen(By.translationKey("menu.options"));
    client.clickAndAwaitScreen(By.translationKey("options.controls"));
    client.clickAndAwaitScreen(By.translationKey("controls.keybinds"));

    client.hover(By.role("list"));
    scrollToUnclippedWidget(By.translationKey(KEY_CATEGORY_KEY));
    scrollOneStep();
    GuiWidget category = scrollToUnclippedWidget(By.translationKey(KEY_CATEGORY_KEY));
    assertEquals(Optional.of("Daily Rewards"), category.text(), category::toString);
    client.saveScreenshot("feedback/key_binds_category");
  }
}
