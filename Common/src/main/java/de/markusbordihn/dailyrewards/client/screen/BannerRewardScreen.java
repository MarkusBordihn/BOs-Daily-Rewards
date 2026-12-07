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
import de.markusbordihn.dailyrewards.data.track.TrackType;
import java.time.LocalDate;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class BannerRewardScreen extends RewardScreen {

  private static final int WIDTH = 240;
  private static final int HEIGHT = 226;
  private static final int TEXTURE_WIDTH = 512;
  private static final int TEXTURE_HEIGHT = 256;
  private static final int BANNER_X = 5;
  private static final int BANNER_Y = 5;
  private static final int BANNER_WIDTH = 230;
  private static final int BANNER_HEIGHT = 86;
  private static final int TITLE_SHADE_HEIGHT = 20;
  private static final int INFO_Y = 95;
  private static final int GRID_Y = 116;
  private static final int COLUMNS = 7;
  private static final int PAGE_SIZE = COLUMNS * 2;
  private static final int TILE_WIDTH = 30;
  private static final int TILE_HEIGHT = 36;
  private static final int TILE_GAP = 3;
  private static final int ROW_HEIGHT = TILE_HEIGHT + TILE_GAP;
  private static final int TILE_U = 256;
  private static final int TILE_NORMAL = 0;
  private static final int TILE_TODAY = 1;
  private static final int TILE_CLAIMABLE = 2;
  private static final int TILE_CLAIMED = 3;
  private static final int TILE_MISSED = 4;
  private static final int TILE_EMPTY = 5;
  private static final int MILESTONE_FRAME_V = TILE_HEIGHT;
  private static final int FOOTER_HEIGHT = 33;
  private static final int PAGE_BUTTON_WIDTH = 14;
  private static final int PAGE_BUTTON_HEIGHT = 20;

  private Identifier banner;
  private int pageStart = -1;
  private boolean pagedManually = false;
  private Button previousPageButton;
  private Button nextPageButton;

  public BannerRewardScreen(ClientRewardData data, Track track) {
    super(ScreenStyle.BANNER, data, track);
  }

  @Override
  protected int panelWidth() {
    return WIDTH;
  }

  @Override
  protected int panelHeight() {
    return this.rows() > 1 ? HEIGHT : HEIGHT - ROW_HEIGHT;
  }

  @Override
  protected int centeredPanelHeight() {
    return HEIGHT;
  }

  @Override
  protected int titleY() {
    return BANNER_Y + BANNER_HEIGHT - 14;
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

  @Override
  protected void onTrackChanged() {
    this.pageStart = -1;
    this.pagedManually = false;
    this.banner = BannerTextures.findOrFallback(this.track);
  }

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
    this.banner = BannerTextures.findOrFallback(this.track);
    int pageButtonY =
        this.topPos + GRID_Y + (this.rows() * ROW_HEIGHT - TILE_GAP - PAGE_BUTTON_HEIGHT) / 2;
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
    return Math.max(0, Math.min(PAGE_SIZE, this.track.days().size() - this.getPageStart()));
  }

  private int rows() {
    return this.track.days().size() > COLUMNS ? 2 : 1;
  }

  private int tileX(int slot) {
    int row = slot / COLUMNS;
    int tilesInRow = Math.min(COLUMNS, this.visibleCount() - row * COLUMNS);
    int rowWidth = tilesInRow * TILE_WIDTH + (tilesInRow - 1) * TILE_GAP;
    return this.leftPos + (WIDTH - rowWidth) / 2 + (slot % COLUMNS) * (TILE_WIDTH + TILE_GAP);
  }

  private int tileY(int slot) {
    return this.topPos + GRID_Y + (slot / COLUMNS) * ROW_HEIGHT;
  }

  private boolean isMilestone(Day day) {
    return day.hasMilestone()
        || day.index() == this.track.days().size() - 1
        || (day.index() + 1) % COLUMNS == 0;
  }

  @Override
  protected void renderPanel(GuiGraphicsExtractor guiGraphics) {
    int footerTop = this.panelHeight() - FOOTER_HEIGHT;
    this.blitPanel(guiGraphics, 0, 0, footerTop);
    this.blitPanel(guiGraphics, footerTop, HEIGHT - FOOTER_HEIGHT, FOOTER_HEIGHT);
    int bannerLeft = this.leftPos + BANNER_X;
    int bannerTop = this.topPos + BANNER_Y;
    int bannerRight = bannerLeft + BANNER_WIDTH;
    int bannerBottom = bannerTop + BANNER_HEIGHT;
    BannerTextures.renderCentered(
        guiGraphics, this.banner, bannerLeft, bannerTop, BANNER_WIDTH, BANNER_HEIGHT);
    int shadeTop = bannerBottom - TITLE_SHADE_HEIGHT;
    guiGraphics.fill(bannerLeft, shadeTop, bannerRight, shadeTop + 4, 0x50000000);
    guiGraphics.fill(bannerLeft, shadeTop + 4, bannerRight, bannerBottom, 0xA0000000);
  }

  private void blitPanel(GuiGraphicsExtractor guiGraphics, int y, int v, int height) {
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.BANNER,
        this.leftPos,
        this.topPos + y,
        0,
        v,
        WIDTH,
        height,
        TEXTURE_WIDTH,
        TEXTURE_HEIGHT);
  }

  @Override
  protected void renderDays(
      GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
    this.renderInfoBar(guiGraphics);
    List<Day> days = this.track.days();
    int start = this.getPageStart();
    for (int slot = 0; slot < this.visibleCount(); slot++) {
      Day day = days.get(start + slot);
      int x = this.tileX(slot);
      int y = this.tileY(slot);
      int tile =
          switch (day.state()) {
            case TODAY -> TILE_TODAY;
            case CLAIMABLE -> TILE_CLAIMABLE;
            case CLAIMED, SKIPPED, UNLOCKED -> TILE_CLAIMED;
            case MISSED -> TILE_MISSED;
            case EMPTY -> TILE_EMPTY;
            default -> TILE_NORMAL;
          };
      this.blitTile(guiGraphics, x, y, tile * TILE_WIDTH, 0);
      if (this.isMilestone(day)) {
        this.blitTile(guiGraphics, x, y, 0, MILESTONE_FRAME_V);
      }
      int number = day.index() + 1;
      GuiSprites.number(
          guiGraphics, x + (TILE_WIDTH - GuiSprites.numberWidth(number)) / 2, y + 2, number, true);
      this.renderDayIcon(guiGraphics, day, x + 7, y + 14);
      this.renderRarityGem(guiGraphics, day, x + 3, y + 3);
      if (day.state() == DayState.CLAIMABLE) {
        this.renderSparkle(guiGraphics, x + 21, y + 10, slot * 3);
      }
      if (ScreenInput.isInside(mouseX, mouseY, x, y, TILE_WIDTH, TILE_HEIGHT)) {
        guiGraphics.fill(x + 1, y + 1, x + TILE_WIDTH - 1, y + TILE_HEIGHT - 1, 0x30FFFFFF);
      }
    }
  }

  private void blitTile(GuiGraphicsExtractor guiGraphics, int x, int y, int u, int v) {
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.BANNER,
        x,
        y,
        TILE_U + u,
        v,
        TILE_WIDTH,
        TILE_HEIGHT,
        TEXTURE_WIDTH,
        TEXTURE_HEIGHT);
  }

  private void renderInfoBar(GuiGraphicsExtractor guiGraphics) {
    int iconY = this.topPos + INFO_Y + 1;
    int textY = this.topPos + INFO_Y + 5;
    GuiSprites.icon(guiGraphics, this.leftPos + 7, iconY, GuiSprites.ICON_STAR);
    Component progress =
        Component.translatable(
            Constants.TEXT_PREFIX + "progress", this.track.progress(), this.track.days().size());
    guiGraphics.text(this.font, progress, this.leftPos + 25, textY, TEXT_LIGHT, false);
    Component period = this.getEventPeriod();
    Component status = period != null ? period : this.getStreakText();
    int statusX = this.leftPos + WIDTH - 8 - this.font.width(status);
    guiGraphics.text(this.font, status, statusX, textY, TEXT_LIGHT, false);
    GuiSprites.icon(
        guiGraphics,
        statusX - 18,
        iconY,
        period != null ? GuiSprites.ICON_CLOCK : GuiSprites.ICON_FLAME);
  }

  private Component getEventPeriod() {
    if (this.track.type() != TrackType.EVENT
        || this.track.eventStart().isEmpty()
        || this.track.eventEnd().isEmpty()) {
      return null;
    }

    try {
      LocalDate start = LocalDate.parse(this.track.eventStart());
      LocalDate end = LocalDate.parse(this.track.eventEnd());
      return Component.literal(
          start.getDayOfMonth()
              + ". "
              + monthName(start.getMonthValue())
              + " - "
              + end.getDayOfMonth()
              + ". "
              + monthName(end.getMonthValue()));
    } catch (RuntimeException exception) {
      return null;
    }
  }

  @Override
  protected Day getDayAt(double mouseX, double mouseY) {
    List<Day> days = this.track.days();
    int start = this.getPageStart();
    for (int slot = 0; slot < this.visibleCount(); slot++) {
      if (ScreenInput.isInside(
          mouseX, mouseY, this.tileX(slot), this.tileY(slot), TILE_WIDTH, TILE_HEIGHT)) {
        return days.get(start + slot);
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
