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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

public class AdventRewardScreen extends RewardScreen {

  private static final int WIDTH = 232;
  private static final int HEIGHT = 216;
  private static final int GRID_Y = 34;
  private static final int FOOTER_HEIGHT = 32;
  private static final int BRICK_PERIOD = 16;
  private static final int BRASS_PLATE_CENTER_X = 14;
  private static final int BRASS_PLATE_TEXT_Y = 7;
  private static final int BOARDED_PLATE_COLOR = 0xC0281A10;

  private static final int ICON_OFFSET_X = 8;
  private static final int ICON_OFFSET_Y = 6;
  private static final int ITEM_HALF_SIZE = 8;
  private static final int FLIGHT_ARC_HEIGHT = 10;
  private static final float FLIGHT_SHRINK = 0.4f;
  private static final long DOOR_SWING_MILLIS = 350;
  private static final long ITEM_FLIGHT_MILLIS = 650;

  private final List<Integer> doorOrder = new ArrayList<>();
  private final Map<Integer, Long> doorSwingStartMillisByDay = new HashMap<>();
  private final Map<Integer, Long> itemFlightStartMillisByDay = new HashMap<>();

  public AdventRewardScreen(ClientRewardData data, Track track) {
    super(ScreenStyle.ADVENT, data, track);
    this.arrangeDoors();
  }

  @Override
  protected void onTrackChanged() {
    this.arrangeDoors();
    this.doorSwingStartMillisByDay.clear();
    this.itemFlightStartMillisByDay.clear();
  }

  @Override
  public void update(ClientRewardData newData, Track newTrack) {
    Track previousTrack = this.track;
    super.update(newData, newTrack);
    if (!previousTrack.id().equals(newTrack.id())) {
      return;
    }

    long now = Util.getMillis();
    for (Day day : newTrack.days()) {
      if (day.index() >= previousTrack.days().size()) {
        continue;
      }

      DayState previousState = previousTrack.days().get(day.index()).state();
      if (previousState == DayState.CLAIMABLE && day.state() == DayState.CLAIMED) {
        this.itemFlightStartMillisByDay.put(day.index(), now);
      } else if ((previousState == DayState.TODAY || previousState == DayState.UPCOMING)
          && day.state() == DayState.CLAIMABLE) {
        this.doorSwingStartMillisByDay.put(day.index(), now);
      }
    }
  }

  private void arrangeDoors() {
    this.doorOrder.clear();
    for (int index = 0; index < this.track.days().size(); index++) {
      this.doorOrder.add(index);
    }
    if (!this.track.shuffleDoors()) {
      return;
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
    int gridBottom = GRID_Y + this.doorGrid().height();
    int unusedHeight = Math.max(0, HEIGHT - gridBottom - FOOTER_HEIGHT);
    // Cutting whole brick periods of advent.png hides the seam between the brick rows.
    return HEIGHT - unusedHeight / BRICK_PERIOD * BRICK_PERIOD;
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

  private DoorGrid doorGrid() {
    return new DoorGrid(this.track.days().size(), WIDTH);
  }

  private int doorX(int position) {
    return this.leftPos + this.doorGrid().offsetX(position);
  }

  private int doorY(int position) {
    return this.topPos + GRID_Y + this.doorGrid().offsetY(position);
  }

  @Override
  protected void renderPanel(GuiGraphicsExtractor guiGraphics) {
    int footerTop = this.panelHeight() - FOOTER_HEIGHT;
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        this.panelTexture,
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
        this.panelTexture,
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
      this.arrangeDoors();
    }
    long now = Util.getMillis();
    this.doorSwingStartMillisByDay
        .values()
        .removeIf(startMillis -> now - startMillis >= DOOR_SWING_MILLIS);
    this.itemFlightStartMillisByDay
        .values()
        .removeIf(startMillis -> now - startMillis >= ITEM_FLIGHT_MILLIS);
    for (int position = 0; position < days.size(); position++) {
      Day day = days.get(this.doorOrder.get(position));
      int x = this.doorX(position);
      int y = this.doorY(position);
      switch (day.state()) {
        case CLAIMABLE -> {
          renderDoorSprite(guiGraphics, x, y, GuiSprites.DOOR_OPEN_CLAIMABLE);
          this.renderDayIcon(guiGraphics, day, x + ICON_OFFSET_X, y + ICON_OFFSET_Y);
          this.renderRarityGem(guiGraphics, day, x + 2, y + 19);
          this.renderSparkle(guiGraphics, x + 20, y + 2, position * 7);
        }
        case CLAIMED, SKIPPED -> {
          renderDoorSprite(guiGraphics, x, y, GuiSprites.DOOR_OPEN);
          if (!this.itemFlightStartMillisByDay.containsKey(day.index())) {
            this.renderDayIcon(guiGraphics, day, x + ICON_OFFSET_X, y + ICON_OFFSET_Y);
            this.renderRarityGem(guiGraphics, day, x + 2, y + 19);
          }
        }
        case EMPTY -> renderDoorSprite(guiGraphics, x, y, GuiSprites.DOOR_OPEN);
        case MISSED -> {
          renderDoorSprite(guiGraphics, x, y, GuiSprites.DOOR_BOARDED);
          this.renderBoardedDoorNumber(guiGraphics, day, x, y);
        }
        case TODAY -> {
          renderDoorSprite(guiGraphics, x, y, GuiSprites.DOOR_TODAY);
          this.renderDoorNumber(guiGraphics, day, x, y);
          this.renderSpecialDoorStar(guiGraphics, day, x, y);
        }
        default -> {
          renderDoorSprite(guiGraphics, x, y, GuiSprites.DOOR_CLOSED);
          this.renderDoorNumber(guiGraphics, day, x, y);
          this.renderSpecialDoorStar(guiGraphics, day, x, y);
        }
      }
      Long swingStartMillis = this.doorSwingStartMillisByDay.get(day.index());
      if (swingStartMillis != null) {
        renderSwingingDoor(
            guiGraphics, x, y, (now - swingStartMillis) / (float) DOOR_SWING_MILLIS);
      }
      if (ScreenInput.isInside(mouseX, mouseY, x, y, GuiSprites.DOOR_SIZE, GuiSprites.DOOR_SIZE)) {
        guiGraphics.fill(
            x + 2, y + 2, x + GuiSprites.DOOR_SIZE - 2, y + GuiSprites.DOOR_SIZE - 2, 0x28FFFFFF);
      }
    }
    this.renderFlyingItems(guiGraphics, days, now);
  }

  private static void renderDoorSprite(
      GuiGraphicsExtractor guiGraphics, int x, int y, int spriteX) {
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.WIDGETS,
        x,
        y,
        spriteX,
        GuiSprites.DOOR_Y,
        GuiSprites.DOOR_SIZE,
        GuiSprites.DOOR_SIZE,
        256,
        256);
  }

  private static void renderSwingingDoor(GuiGraphicsExtractor guiGraphics, int x, int y, float progress) {
    guiGraphics.pose().pushMatrix();
    guiGraphics.pose().translate(x, y);
    guiGraphics.pose().scale(Math.max(0.0f, 1.0f - progress), 1.0f);
    renderDoorSprite(guiGraphics, 0, 0, GuiSprites.DOOR_CLOSED);
    guiGraphics.pose().popMatrix();
  }

  private void renderFlyingItems(GuiGraphicsExtractor guiGraphics, List<Day> days, long now) {
    for (Map.Entry<Integer, Long> flight : this.itemFlightStartMillisByDay.entrySet()) {
      int dayIndex = flight.getKey();
      int position = this.doorOrder.indexOf(dayIndex);
      if (position >= 0) {
        this.renderFlyingItem(
            guiGraphics,
            days.get(dayIndex),
            this.doorX(position) + ICON_OFFSET_X,
            this.doorY(position) + ICON_OFFSET_Y,
            (now - flight.getValue()) / (float) ITEM_FLIGHT_MILLIS);
      }
    }
  }

  private void renderFlyingItem(
      GuiGraphicsExtractor guiGraphics, Day day, int startX, int startY, float progress) {
    float targetX = this.width / 2f - ITEM_HALF_SIZE;
    float targetY = this.height;
    float eased = progress * progress;
    float x = startX + (targetX - startX) * eased;
    float y =
        startY
            - FLIGHT_ARC_HEIGHT * (float) Math.sin(progress * Math.PI)
            + (targetY - startY) * eased;
    float scale = 1.0f - FLIGHT_SHRINK * progress;
    guiGraphics.pose().pushMatrix();
    guiGraphics.pose().translate(x, y);
    guiGraphics.pose().scale(scale, scale);
    this.renderItem(guiGraphics, day.item(), 0, 0, false);
    guiGraphics.pose().popMatrix();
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
          mouseX,
          mouseY,
          this.doorX(position),
          this.doorY(position),
          GuiSprites.DOOR_SIZE,
          GuiSprites.DOOR_SIZE)) {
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
