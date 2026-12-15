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

public record DoorGrid(int doorCount, int panelWidth) {

  private static final int WEEK_COLUMNS = 7;
  private static final int ADVENT_COLUMNS = 6;
  private static final int MAX_DOORS_IN_ADVENT_COLUMNS = 24;
  private static final int MAX_ROWS_WITH_WIDE_GAP = 4;
  private static final int WIDE_GAP = 4;
  private static final int NARROW_GAP = 3;

  public int columns() {
    if (this.doorCount <= WEEK_COLUMNS || this.doorCount > MAX_DOORS_IN_ADVENT_COLUMNS) {
      return WEEK_COLUMNS;
    }

    return ADVENT_COLUMNS;
  }

  public int rows() {
    return Math.max(1, (this.doorCount + this.columns() - 1) / this.columns());
  }

  public int gap() {
    if (this.rows() > MAX_ROWS_WITH_WIDE_GAP) {
      return NARROW_GAP;
    }

    return WIDE_GAP;
  }

  public int height() {
    return this.rows() * (GuiSprites.DOOR_SIZE + this.gap()) - this.gap();
  }

  public int offsetX(int position) {
    int columns = this.columns();
    int firstPositionInRow = position / columns * columns;
    int doorsInRow = Math.min(columns, this.doorCount - firstPositionInRow);
    int rowWidth = doorsInRow * GuiSprites.DOOR_SIZE + (doorsInRow - 1) * this.gap();
    return (this.panelWidth - rowWidth) / 2
        + (position % columns) * (GuiSprites.DOOR_SIZE + this.gap());
  }

  public int offsetY(int position) {
    return (position / this.columns()) * (GuiSprites.DOOR_SIZE + this.gap());
  }
}
