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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DoorGridTest {

  private static final int PANEL_WIDTH = 232;

  @ParameterizedTest(name = "{0} doors")
  @ValueSource(ints = {1, 5, 7, 10, 12, 24, 25, 31})
  @DisplayName("Every door row is centred in the panel, also an incomplete last row")
  void rowsAreCentred(int doorCount) {
    DoorGrid doorGrid = new DoorGrid(doorCount, PANEL_WIDTH);
    for (int firstInRow = 0; firstInRow < doorCount; firstInRow += doorGrid.columns()) {
      int lastInRow = Math.min(doorCount, firstInRow + doorGrid.columns()) - 1;
      int leftMargin = doorGrid.offsetX(firstInRow);
      int rightMargin = PANEL_WIDTH - doorGrid.offsetX(lastInRow) - GuiSprites.DOOR_SIZE;
      assertEquals(
          leftMargin, rightMargin, 1, "row starting with door " + (firstInRow + 1) + " is off");
      assertEquals(doorGrid.offsetY(firstInRow), doorGrid.offsetY(lastInRow));
    }
  }

  @Test
  @DisplayName("The incomplete last row of 10 doors keeps the gap of the full row")
  void incompleteRowKeepsGap() {
    DoorGrid doorGrid = new DoorGrid(10, PANEL_WIDTH);
    assertEquals(GuiSprites.DOOR_SIZE + doorGrid.gap(), doorGrid.offsetX(9) - doorGrid.offsetX(8));
  }
}
