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

import de.markusbordihn.dailyrewards.client.ClientRewardData.Day;
import de.markusbordihn.dailyrewards.client.ClientRewardData.Track;
import de.markusbordihn.dailyrewards.client.ClientRewardData;
import de.markusbordihn.dailyrewards.data.track.DayState;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

public class AdventRewardScreen extends RewardScreen {

  private static final int WIDTH = 232;
  private static final int HEIGHT = 216;
  private static final int GRID_Y = 34;
  private static final int FOOTER_HEIGHT = 32;
  private static final int BRICK_PERIOD = 16;
  private static final int BRASS_PLATE_CENTER_X = 14;
  private static final int BRASS_PLATE_TEXT_Y = 7;
  private static final int BOARDED_PLATE_COLOR = 0xC0281A10;

  private final List<Integer> doorOrder = new ArrayList<>();

  public AdventRewardScreen(ClientRewardData data, Track track) {
    super(ScreenStyle.ADVENT, data, track);
    this.shuffleDoors();
  }

  @Override
  protected void onTrackChanged() {
    this.shuffleDoors();
  }

  private void shuffleDoors() {
    this.doorOrder.clear();
    for (int index = 0; index < this.track.days().size(); index++) {
      this.doorOrder.add(index);
    }
    Collections.shuffle(
        this.doorOrder, new Random(this.track.id().hashCode() * 31L + this.track.year()));
  }

  @Override
  protected int panelWidth() {
    return WIDTH;
  }

  @Override
  protected int panelHeight() {
    int gridBottom = GRID_Y + this.rows() * (GuiSprites.DOOR_SIZE + this.gap()) - this.gap();
    int unusedHeight = Math.max(0, HEIGHT - gridBottom - FOOTER_HEIGHT);
    // Cutting whole brick periods of advent.png hides the seam between the brick rows.
    return HEIGHT - unusedHeight / BRICK_PERIOD * BRICK_PERIOD;
  }

  @Override
  protected int centeredPanelHeight() {
    return HEIGHT;
  }

  @Override
  protected int titleY() {
    return 13;
  }

  @Override
  protected int titleColor() {
    return TEXT_GOLD;
  }

  @Override
  protected int timerColor() {
    return TEXT_LIGHT;
  }

  @Override
  protected boolean timerShadow() {
    return true;
  }

  private int columns() {
    int dayCount = this.track.days().size();
    return dayCount <= 7 || dayCount > 24 ? 7 : 6;
  }

  private int rows() {
    return Math.max(1, (this.track.days().size() + this.columns() - 1) / this.columns());
  }

  private int gap() {
    return this.rows() > 4 ? 3 : 4;
  }

  private int doorX(int position) {
    int columns = this.columns();
    int gridWidth = columns * GuiSprites.DOOR_SIZE + (columns - 1) * this.gap();
    return this.leftPos
        + (WIDTH - gridWidth) / 2
        + (position % columns) * (GuiSprites.DOOR_SIZE + this.gap());
  }

  private int doorY(int position) {
    return this.topPos + GRID_Y + (position / this.columns()) * (GuiSprites.DOOR_SIZE + this.gap());
  }

  @Override
  protected void renderPanel(GuiGraphicsExtractor guiGraphics) {
    int footerTop = this.panelHeight() - FOOTER_HEIGHT;
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.ADVENT,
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
        GuiSprites.ADVENT,
        this.leftPos,
        this.topPos + footerTop,
        0,
        HEIGHT - FOOTER_HEIGHT,
        WIDTH,
        FOOTER_HEIGHT,
        256,
        256);
  }

  @Override
  protected void renderDays(
      GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
    List<Day> days = this.track.days();
    if (this.doorOrder.size() != days.size()) {
      this.shuffleDoors();
    }
    for (int position = 0; position < days.size(); position++) {
      Day day = days.get(this.doorOrder.get(position));
      int x = this.doorX(position);
      int y = this.doorY(position);
      switch (day.state()) {
        case CLAIMABLE -> {
          guiGraphics.blit(
              RenderPipelines.GUI_TEXTURED,
              GuiSprites.WIDGETS,
              x,
              y,
              GuiSprites.DOOR_OPEN_CLAIMABLE,
              GuiSprites.DOOR_Y,
              28,
              28,
              256,
              256);
          this.renderDayIcon(guiGraphics, day, x + 8, y + 6);
          this.renderRarityGem(guiGraphics, day, x + 2, y + 19);
          this.renderSparkle(guiGraphics, x + 20, y + 2, position * 7);
        }
        case CLAIMED, SKIPPED, UNLOCKED -> {
          guiGraphics.blit(
              RenderPipelines.GUI_TEXTURED,
              GuiSprites.WIDGETS,
              x,
              y,
              GuiSprites.DOOR_OPEN,
              GuiSprites.DOOR_Y,
              28,
              28,
              256,
              256);
          this.renderDayIcon(guiGraphics, day, x + 8, y + 6);
          this.renderRarityGem(guiGraphics, day, x + 2, y + 19);
        }
        case EMPTY ->
            guiGraphics.blit(
                RenderPipelines.GUI_TEXTURED,
                GuiSprites.WIDGETS,
                x,
                y,
                GuiSprites.DOOR_OPEN,
                GuiSprites.DOOR_Y,
                28,
                28,
                256,
                256);
        case MISSED -> {
          guiGraphics.blit(
              RenderPipelines.GUI_TEXTURED,
              GuiSprites.WIDGETS,
              x,
              y,
              GuiSprites.DOOR_BOARDED,
              GuiSprites.DOOR_Y,
              28,
              28,
              256,
              256);
          this.renderBoardedDoorNumber(guiGraphics, day, x, y);
        }
        case TODAY -> {
          guiGraphics.blit(
              RenderPipelines.GUI_TEXTURED,
              GuiSprites.WIDGETS,
              x,
              y,
              GuiSprites.DOOR_TODAY,
              GuiSprites.DOOR_Y,
              28,
              28,
              256,
              256);
          this.renderDoorNumber(guiGraphics, day, x, y);
          this.renderSpecialDoorStar(guiGraphics, day, x, y);
        }
        default -> {
          guiGraphics.blit(
              RenderPipelines.GUI_TEXTURED,
              GuiSprites.WIDGETS,
              x,
              y,
              GuiSprites.DOOR_CLOSED,
              GuiSprites.DOOR_Y,
              28,
              28,
              256,
              256);
          this.renderDoorNumber(guiGraphics, day, x, y);
          this.renderSpecialDoorStar(guiGraphics, day, x, y);
        }
      }
      if (ScreenInput.isInside(mouseX, mouseY, x, y, 28, 28)) {
        guiGraphics.fill(x + 2, y + 2, x + 26, y + 26, 0x28FFFFFF);
      }
    }
  }

  private void renderDoorNumber(GuiGraphicsExtractor guiGraphics, Day day, int x, int y) {
    int number = day.index() + 1;
    int width = GuiSprites.numberWidth(number);
    GuiSprites.brownNumber(
        guiGraphics, x + BRASS_PLATE_CENTER_X - (width + 1) / 2, y + BRASS_PLATE_TEXT_Y, number);
  }

  private void renderSpecialDoorStar(GuiGraphicsExtractor guiGraphics, Day day, int x, int y) {
    if (!day.isSpecial()) {
      return;
    }

    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.WIDGETS,
        x + 2,
        y + 18,
        GuiSprites.DOOR_STAR_X,
        GuiSprites.CLASSIC_MARKER_Y,
        GuiSprites.DOOR_STAR_SIZE,
        GuiSprites.DOOR_STAR_SIZE,
        256,
        256);
  }

  private void renderBoardedDoorNumber(GuiGraphicsExtractor guiGraphics, Day day, int x, int y) {
    int number = day.index() + 1;
    int width = GuiSprites.numberWidth(number);
    int numberX = x + 14 - (width + 1) / 2;
    int numberY = y + 12;
    guiGraphics.fill(
        numberX - 2, numberY - 2, numberX + width + 2, numberY + 7, BOARDED_PLATE_COLOR);
    GuiSprites.number(guiGraphics, numberX, numberY, number, true);
  }

  @Override
  protected Day getDayAt(double mouseX, double mouseY) {
    List<Day> days = this.track.days();
    for (int position = 0; position < days.size() && position < this.doorOrder.size(); position++) {
      if (ScreenInput.isInside(
          mouseX, mouseY, this.doorX(position), this.doorY(position), 28, 28)) {
        return days.get(this.doorOrder.get(position));
      }
    }
    return null;
  }

  @Override
  protected List<Component> getDayTooltip(Day day) {
    // Closed doors do not reveal their content, like a real advent calendar.
    if (day.state() == DayState.UPCOMING
        || day.state() == DayState.HIDDEN
        || day.state() == DayState.TODAY) {
      List<Component> lines = new ArrayList<>();
      lines.add(this.getDayLabel(day).copy().withStyle(ChatFormatting.GOLD));
      lines.add(this.getStateLine(day));
      return lines;
    }
    return super.getDayTooltip(day);
  }
}
