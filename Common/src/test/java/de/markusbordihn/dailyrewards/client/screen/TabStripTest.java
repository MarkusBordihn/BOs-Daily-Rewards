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

package de.markusbordihn.dailyrewards.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TabStripTest {

  private static final int MAX_TABS = 7;

  @Test
  @DisplayName("Up to seven tracks keep their tabs in place")
  void fewTracksStartAtTheFirstTab() {
    for (int activeIndex = 0; activeIndex < MAX_TABS; activeIndex++) {
      assertEquals(0, TabStrip.firstVisibleTab(activeIndex, MAX_TABS, MAX_TABS));
    }
  }

  @Test
  @DisplayName("Every track of ten can be reached and its tab is visible while it is open")
  void activeTabIsAlwaysVisible() {
    int trackCount = 10;
    for (int activeIndex = 0; activeIndex < trackCount; activeIndex++) {
      int firstTab = TabStrip.firstVisibleTab(activeIndex, trackCount, MAX_TABS);
      assertTrue(
          activeIndex >= firstTab && activeIndex < firstTab + MAX_TABS,
          "track " + activeIndex + " starts at " + firstTab);
      assertTrue(firstTab + MAX_TABS <= trackCount, "empty slots after " + firstTab);
    }
  }
}
