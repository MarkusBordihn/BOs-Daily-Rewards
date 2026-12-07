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
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

public class StreakRewardScreen extends RewardScreen {

  private static final int WIDTH = 232;
  private static final int HEIGHT = 160;
  private static final int PAGE_SIZE = 7;
  private static final int BAND_X = 6;
  private static final int BAND_WIDTH = 220;
  private static final int GROUND_Y = 80;
  private static final int BAR_Y = 108;
  private static final int PAGE_BUTTON_WIDTH = 14;
  private static final int PAGE_BUTTON_HEIGHT = 20;

  private int pageStart = -1;
  private boolean pagedManually = false;
  private Button previousPageButton;
  private Button nextPageButton;

  public StreakRewardScreen(ClientRewardData data, Track track) {
    super(ScreenStyle.STREAK, data, track);
  }

  @Override
  protected int panelWidth() {
    return WIDTH;
  }

  @Override
  protected int panelHeight() {
    return HEIGHT;
  }

  @Override
  protected boolean showsHeaderBanner() {
    return true;
  }

  @Override
  protected void onTrackChanged() {
    this.pageStart = -1;
    this.pagedManually = false;
  }

  // A new reward day or a granted reward moves the page to today's node, a page the player turned
  // to stays.
  @Override
  public void update(ClientRewardData newData, Track newTrack) {
    if (!this.pagedManually) {
      this.pageStart = -1;
    }
    super.update(newData, newTrack);
  }

  @Override
  protected void init() {
    super.init();
    int pageButtonY = this.topPos + GROUND_Y - 2 - PAGE_BUTTON_HEIGHT / 2;
    this.previousPageButton =
        this.addRenderableWidget(
            Button.builder(Component.empty(), button -> this.showPage(-PAGE_SIZE))
                .bounds(
                    Math.max(0, this.leftPos - SIDE_BUTTON_GAP - PAGE_BUTTON_WIDTH),
                    pageButtonY,
                    PAGE_BUTTON_WIDTH,
                    PAGE_BUTTON_HEIGHT)
                .tooltip(
                    Tooltip.create(
                        Component.translatable(Constants.TEXT_PREFIX + "page.previous")))
                .build());
    this.nextPageButton =
        this.addRenderableWidget(
            Button.builder(Component.empty(), button -> this.showPage(PAGE_SIZE))
                .bounds(
                    Math.min(
                        this.leftPos + WIDTH + SIDE_BUTTON_GAP, this.width - PAGE_BUTTON_WIDTH),
                    pageButtonY,
                    PAGE_BUTTON_WIDTH,
                    PAGE_BUTTON_HEIGHT)
                .tooltip(
                    Tooltip.create(Component.translatable(Constants.TEXT_PREFIX + "page.next")))
                .build());
    this.updatePageButtons();
  }

  @Override
  protected void updateButtons() {
    super.updateButtons();
    this.updatePageButtons();
  }

  private void updatePageButtons() {
    if (this.previousPageButton == null || this.nextPageButton == null) {
      return;
    }

    int start = this.getPageStart();
    this.previousPageButton.visible = start > 0;
    this.nextPageButton.visible = start + PAGE_SIZE < this.track.days().size();
  }

  private void showPage(int offset) {
    this.pageStart = Math.max(0, this.getPageStart() + offset);
    this.pagedManually = true;
    this.updatePageButtons();
  }

  private int getPageStart() {
    int length = this.track.days().size();
    if (this.pageStart < 0) {
      int focus = this.track.getTodayDayIndex();
      if (focus < 0) {
        focus = Math.max(0, this.track.progress() - 1);
      }
      this.pageStart = (focus / PAGE_SIZE) * PAGE_SIZE;
    }
    return Math.max(0, Math.min(this.pageStart, Math.max(0, length - 1)));
  }

  private int visibleCount() {
    return Math.min(PAGE_SIZE, this.track.days().size() - this.getPageStart());
  }

  private boolean isMilestone(Day day) {
    int length = this.track.days().size();
    return day.hasMilestone() || day.index() == length - 1 || (day.index() + 1) % PAGE_SIZE == 0;
  }

  private int nodeCenterX(int slot) {
    int count = Math.max(1, this.visibleCount());
    int slotWidth = BAND_WIDTH / PAGE_SIZE;
    int used = slotWidth * count;
    int start = this.leftPos + BAND_X + (BAND_WIDTH - used) / 2;
    return start + slot * slotWidth + slotWidth / 2;
  }

  private int nodeSize(Day day) {
    return this.isMilestone(day) ? GuiSprites.MILESTONE_SIZE : GuiSprites.NODE_SIZE;
  }

  private int nodeX(Day day) {
    return this.nodeCenterX(day.index() - this.getPageStart()) - this.nodeSize(day) / 2;
  }

  private int nodeY(Day day) {
    return this.topPos + GROUND_Y - this.nodeSize(day) / 2 - 2;
  }

  @Override
  protected void renderPanel(GuiGraphicsExtractor guiGraphics) {
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.STREAK,
        this.leftPos,
        this.topPos,
        0,
        0,
        WIDTH,
        HEIGHT,
        256,
        256);
  }

  @Override
  protected void renderDays(
      GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
    GuiSprites.icon(guiGraphics, this.leftPos + 7, this.topPos + 24, GuiSprites.ICON_FLAME);
    guiGraphics.text(
        this.font,
        this.getStreakText(),
        this.leftPos + 26,
        this.topPos + 28,
        TEXT_COLOR,
        false);
    Component best =
        Component.translatable(Constants.TEXT_PREFIX + "best_streak", this.track.bestStreak());
    int bestWidth = this.font.width(best);
    guiGraphics.text(
        this.font, best, this.leftPos + WIDTH - 8 - bestWidth, this.topPos + 28, TEXT_COLOR, false);
    GuiSprites.icon(
        guiGraphics, this.leftPos + WIDTH - 26 - bestWidth, this.topPos + 24, GuiSprites.ICON_STAR);

    List<Day> days = this.track.days();
    int start = this.getPageStart();
    int count = this.visibleCount();
    if (count <= 0) {
      return;
    }

    int pathY = this.topPos + GROUND_Y - 5;
    int firstX = this.nodeCenterX(0);
    int lastX = this.nodeCenterX(count - 1);
    for (int x = firstX; x < lastX; x += GuiSprites.PATH_WIDTH) {
      int slot = Math.min(count - 1, (x - firstX) * count / Math.max(1, lastX - firstX + 1));
      Day day = days.get(start + slot);
      boolean lit =
          day.state().isPast()
              && start + slot + 1 < days.size()
              && days.get(start + slot + 1).state().isPast();
      int width = Math.min(GuiSprites.PATH_WIDTH, lastX - x);
      guiGraphics.blit(
          RenderPipelines.GUI_TEXTURED,
          GuiSprites.WIDGETS,
          x,
          pathY,
          GuiSprites.PATH_X,
          lit ? GuiSprites.PATH_LIT_Y : GuiSprites.PATH_Y,
          width,
          GuiSprites.PATH_HEIGHT,
          256,
          256);
    }

    for (int slot = 0; slot < count; slot++) {
      Day day = days.get(start + slot);
      boolean milestone = this.isMilestone(day);
      int size = this.nodeSize(day);
      int x = this.nodeX(day);
      int y = this.nodeY(day);
      int bob = day.state() == DayState.CLAIMABLE && (this.ticks / 10) % 2 == 0 ? -1 : 0;
      if (milestone) {
        int u =
            switch (day.state()) {
              case CLAIMED, SKIPPED, UNLOCKED -> GuiSprites.MILESTONE_CLAIMED;
              case CLAIMABLE, TODAY -> GuiSprites.MILESTONE_ACTIVE;
              default -> GuiSprites.MILESTONE_FUTURE;
            };
        guiGraphics.blit(
            RenderPipelines.GUI_TEXTURED,
            GuiSprites.WIDGETS,
            x,
            y + bob,
            u,
            GuiSprites.NODE_Y,
            size,
            size,
            256,
            256);
      } else {
        int u =
            switch (day.state()) {
              case TODAY -> GuiSprites.NODE_TODAY;
              case CLAIMABLE -> GuiSprites.NODE_CLAIMABLE;
              case CLAIMED, SKIPPED, UNLOCKED -> GuiSprites.NODE_CLAIMED;
              case MISSED -> GuiSprites.NODE_MISSED;
              default -> GuiSprites.NODE_FUTURE;
            };
        guiGraphics.blit(
            RenderPipelines.GUI_TEXTURED,
            GuiSprites.WIDGETS,
            x,
            y + bob,
            u,
            GuiSprites.NODE_Y,
            size,
            size,
            256,
            256);
      }
      int iconOffset = (size - 16) / 2;
      this.renderDayIcon(guiGraphics, day, x + iconOffset, y + iconOffset + bob);
      this.renderRarityGem(guiGraphics, day, x, y + size - GuiSprites.RARITY_GEM_SIZE + bob);
      if (day.state() == DayState.CLAIMABLE) {
        this.renderSparkle(guiGraphics, x + size - 7, y - 2 + bob, slot * 5);
      }
      int number = day.index() + 1;
      int numberWidth = GuiSprites.numberWidth(number);
      GuiSprites.number(
          guiGraphics, x + size / 2 - numberWidth / 2, this.topPos + GROUND_Y + 13, number, true);
    }

    int barX = this.leftPos + (WIDTH - GuiSprites.BAR_WIDTH) / 2;
    int barY = this.topPos + BAR_Y;
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.WIDGETS,
        barX,
        barY,
        0,
        GuiSprites.BAR_Y,
        GuiSprites.BAR_WIDTH,
        GuiSprites.BAR_HEIGHT,
        256,
        256);
    int length = Math.max(1, days.size());
    int fill =
        Math.min(
            GuiSprites.BAR_FILL_WIDTH, this.track.progress() * GuiSprites.BAR_FILL_WIDTH / length);
    if (fill > 0) {
      guiGraphics.blit(
          RenderPipelines.GUI_TEXTURED,
          GuiSprites.WIDGETS,
          barX + 1,
          barY + 1,
          0,
          GuiSprites.BAR_FILL_Y,
          fill,
          GuiSprites.BAR_FILL_HEIGHT,
          256,
          256);
    }
    Component progress =
        this.track.cycles() > 0
            ? Component.translatable(
                Constants.TEXT_PREFIX + "progress.cycle",
                this.track.progress(),
                length,
                this.track.cycles() + 1)
            : Component.translatable(
                Constants.TEXT_PREFIX + "progress", this.track.progress(), length);
    guiGraphics.text(
        this.font,
        progress,
        this.leftPos + WIDTH / 2 - this.font.width(progress) / 2,
        barY + 10,
        TEXT_COLOR,
        false);
  }

  @Override
  protected Day getDayAt(double mouseX, double mouseY) {
    List<Day> days = this.track.days();
    int start = this.getPageStart();
    for (int slot = 0; slot < this.visibleCount(); slot++) {
      Day day = days.get(start + slot);
      int size = this.nodeSize(day);
      if (ScreenInput.isInside(mouseX, mouseY, this.nodeX(day), this.nodeY(day), size, size)) {
        return day;
      }
    }
    return null;
  }

  @Override
  public void extractRenderState(
      GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
    super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
    this.renderPageChevron(guiGraphics, this.previousPageButton, false);
    this.renderPageChevron(guiGraphics, this.nextPageButton, true);
  }

  private void renderPageChevron(GuiGraphicsExtractor guiGraphics, Button button, boolean forward) {
    if (button == null || !button.visible) {
      return;
    }

    GuiSprites.pageChevron(
        guiGraphics,
        button.getX() + (PAGE_BUTTON_WIDTH - GuiSprites.PAGE_CHEVRON_WIDTH) / 2,
        button.getY() + (PAGE_BUTTON_HEIGHT - GuiSprites.PAGE_CHEVRON_HEIGHT) / 2,
        forward,
        button.isHoveredOrFocused());
  }
}
