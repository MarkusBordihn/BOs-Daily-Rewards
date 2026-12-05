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
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrackEditorClientTest extends ClientTestBase {

  private static void awaitTrackEditor() {
    client.await(Until.screen(TRACK_EDITOR_SCREEN_ID), Until.settled(10));
  }

  @Test
  @DisplayName("Editor command opens the track editor without layout issues")
  void editorCommandOpensTrackEditor() {
    client.runCommand("dailyrewards editor");
    awaitTrackEditor();

    client.assertLayoutClean();
    client.saveScreenshot("editor/track_editor");
  }

  @Test
  @DisplayName("Editor button of the reward screen opens the track editor")
  void editorButtonOpensTrackEditor() {
    openRewardScreen();

    client.click(By.tooltipTranslationKey(EDITOR_TOOLTIP_KEY));
    awaitTrackEditor();

    client.saveScreenshot("editor/track_editor_from_reward_screen");
  }
}
