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
import static org.junit.jupiter.api.Assertions.fail;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameLog;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.Parameters;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.ScreenshotOptions;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.GuiBounds;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.GuiWidget;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.StateGuiGetResult;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
  private static final String LIST_ENTRY_ROLE = "listentry";
  private static final String UNBOUND_KEY = "key.keyboard.unknown";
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

  private static String idOf(GuiWidget widget) {
    return widget.id().orElse("");
  }

  private static boolean hasChildren(List<GuiWidget> widgets, String entryId) {
    return widgets.stream().anyMatch(widget -> idOf(widget).startsWith(entryId + "."));
  }

  private static boolean isUnboundKeyEntry(List<GuiWidget> widgets, String entryId) {
    return widgets.stream()
        .anyMatch(
            widget ->
                idOf(widget).equals(entryId + ".0")
                    && widget.translationKey().filter(UNBOUND_KEY::equals).isPresent());
  }

  // Minecraft 1.21.1 KeyBindsList.CategoryEntry draws its label without a widget, so the toolkit
  // cannot tell categories apart. Every category holding exactly one unbound key is a candidate,
  // JEI (Dev Tools) is one as well.
  private static List<String> findSingleUnboundKeyEntryIds() {
    StateGuiGetResult gui =
        client.state().guiGet(Parameters.of().with("includeInvisible", true));
    assertFalse(gui.truncated(), "The key binds list was cut off by the widget limit");
    List<GuiWidget> widgets = gui.widgets();
    List<String> entryIds =
        widgets.stream()
            .filter(widget -> LIST_ENTRY_ROLE.equals(widget.role()))
            .map(TooltipToastControlsClientTest::idOf)
            .toList();
    List<String> keyEntryIds = new ArrayList<>();
    for (int index = 0; index + 1 < entryIds.size(); index++) {
      boolean endsAfterOneKey =
          index + 2 == entryIds.size() || !hasChildren(widgets, entryIds.get(index + 2));
      if (!hasChildren(widgets, entryIds.get(index))
          && isUnboundKeyEntry(widgets, entryIds.get(index + 1))
          && endsAfterOneKey) {
        keyEntryIds.add(entryIds.get(index + 1));
      }
    }
    assertFalse(keyEntryIds.isEmpty(), () -> "No category with one unbound key: " + entryIds);
    return keyEntryIds;
  }

  private static void scrollUntilUnclipped(String widgetId) {
    client.hover(By.role("list"));
    for (int step = 0; step < MAX_SCROLL_STEPS; step++) {
      boolean unclipped =
          client
              .findWidget(By.id(widgetId))
              .map(GuiWidget::from)
              .filter(found -> !found.clipped())
              .isPresent();
      if (unclipped) {
        return;
      }

      client.input().mouseScroll(Parameters.of().with("delta", SCROLL_STEP_DELTA));
      client.await(Until.settled(2));
    }
    fail("Widget " + widgetId + " stayed hidden after scrolling: " + client.widgets());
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

    List<String> keyEntryIds = findSingleUnboundKeyEntryIds();
    for (int index = 0; index < keyEntryIds.size(); index++) {
      scrollUntilUnclipped(keyEntryIds.get(index));
      client.saveScreenshot("feedback/key_binds_category_" + index);
    }
  }
}
