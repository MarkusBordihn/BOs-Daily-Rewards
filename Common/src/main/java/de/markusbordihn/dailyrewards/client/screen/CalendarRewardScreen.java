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

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.client.ClientRewardData.Day;
import de.markusbordihn.dailyrewards.client.ClientRewardData.Track;
import de.markusbordihn.dailyrewards.client.ClientRewardData;
import de.markusbordihn.dailyrewards.data.track.DayState;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

public class CalendarRewardScreen extends RewardScreen {

  private static final int WIDTH = 232;
  private static final int HEIGHT = 215;
  private static final int COLUMNS = 7;
  private static final int GAP = 2;
  private static final int GRID_X = 5;
  private static final int GRID_Y = 44;
  private static final int FOOTER_HEIGHT = 33;

  public CalendarRewardScreen(ClientRewardData data, Track track) {
    super(ScreenStyle.CALENDAR, data, track);
  }

  @Override
  protected int panelWidth() {
    return WIDTH;
  }

  @Override
  protected int panelHeight() {
    int gridHeight = (this.rows() - 1) * this.rowHeight() + GuiSprites.CELL_HEIGHT;
    return Math.min(HEIGHT, GRID_Y + gridHeight + FOOTER_HEIGHT);
  }

  @Override
  protected int centeredPanelHeight() {
    return HEIGHT;
  }

  @Override
  protected boolean showsHeaderBanner() {
    return true;
  }

  @Override
  protected void renderPanel(GuiGraphicsExtractor guiGraphics) {
    int footerTop = this.panelHeight() - FOOTER_HEIGHT;
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.CALENDAR,
        this.leftPos,
        this.topPos,
        0,
        0,
        WIDTH,
        footerTop,
        256,
        256);
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.CALENDAR,
        this.leftPos,
        this.topPos + footerTop,
        0,
        HEIGHT - FOOTER_HEIGHT,
        WIDTH,
        FOOTER_HEIGHT,
        256,
        256);
  }

  private int rows() {
    return Math.max(1, (this.track.days().size() + COLUMNS - 1) / COLUMNS);
  }

  private int rowHeight() {
    return this.rows() > 5 ? GuiSprites.CELL_HEIGHT - 4 : GuiSprites.CELL_HEIGHT + GAP;
  }

  private int cellX(int index) {
    return this.leftPos + GRID_X + (index % COLUMNS) * (GuiSprites.CELL_WIDTH + GAP);
  }

  private int cellY(int index) {
    return this.topPos + GRID_Y + (index / COLUMNS) * this.rowHeight();
  }

  @Override
  protected void renderDays(
      GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
    GuiSprites.icon(guiGraphics, this.leftPos + 7, this.topPos + 25, GuiSprites.ICON_STAR);
    guiGraphics.text(
        this.font,
        Component.translatable(
            Constants.TEXT_PREFIX + "progress", this.track.progress(), this.track.length()),
        this.leftPos + 25,
        this.topPos + 29,
        TEXT_COLOR,
        false);
    Component streak = this.getStreakText();
    int streakWidth = this.font.width(streak);
    int streakX = this.leftPos + WIDTH - 8 - streakWidth;
    guiGraphics.text(this.font, streak, streakX, this.topPos + 29, TEXT_COLOR, false);
    GuiSprites.icon(guiGraphics, streakX - 18, this.topPos + 25, GuiSprites.ICON_FLAME);

    List<Day> days = this.track.days();
    for (Day day : days) {
      int x = this.cellX(day.index());
      int y = this.cellY(day.index());
      int cellU =
          switch (day.state()) {
            case TODAY -> GuiSprites.CELL_TODAY;
            case CLAIMABLE -> GuiSprites.CELL_CLAIMABLE;
            case CLAIMED, SKIPPED, UNLOCKED -> GuiSprites.CELL_CLAIMED;
            case MISSED -> GuiSprites.CELL_MISSED;
            case EMPTY -> GuiSprites.CELL_EMPTY;
            default -> GuiSprites.CELL_NORMAL;
          };
      guiGraphics.blit(
          RenderPipelines.GUI_TEXTURED,
          GuiSprites.WIDGETS,
          x,
          y,
          cellU,
          GuiSprites.CELL_Y,
          GuiSprites.CELL_WIDTH,
          GuiSprites.CELL_HEIGHT,
          256,
          256);
      boolean hovered =
          ScreenInput.isInside(mouseX, mouseY, x, y, GuiSprites.CELL_WIDTH, GuiSprites.CELL_HEIGHT);
      GuiSprites.number(guiGraphics, x + 3, y + 3, day.index() + 1, false);
      if (day.hasMilestone()) {
        guiGraphics.blit(
            RenderPipelines.GUI_TEXTURED,
            GuiSprites.WIDGETS,
            x + GuiSprites.CELL_WIDTH - 12,
            y + 2,
            GuiSprites.BADGE_X,
            GuiSprites.TAB_Y,
            GuiSprites.BADGE_SIZE,
            GuiSprites.BADGE_SIZE,
            256,
            256);
      }
      this.renderDayIcon(guiGraphics, day, x + 10, y + 8);
      this.renderRarityGem(guiGraphics, day, x + 2, y + GuiSprites.CELL_HEIGHT - 9);
      if (day.state() == DayState.CLAIMABLE) {
        this.renderSparkle(guiGraphics, x + 21, y + 1, day.index() * 3);
      }
      if (hovered) {
        guiGraphics.fill(
            x + 1,
            y + 1,
            x + GuiSprites.CELL_WIDTH - 1,
            y + GuiSprites.CELL_HEIGHT - 1,
            0x30FFFFFF);
      }
    }
  }

  @Override
  protected Day getDayAt(double mouseX, double mouseY) {
    for (Day day : this.track.days()) {
      if (ScreenInput.isInside(
          mouseX,
          mouseY,
          this.cellX(day.index()),
          this.cellY(day.index()),
          GuiSprites.CELL_WIDTH,
          GuiSprites.CELL_HEIGHT)) {
        return day;
      }
    }
    return null;
  }
}
