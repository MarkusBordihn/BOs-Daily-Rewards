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

import com.mojang.blaze3d.platform.InputConstants;
import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.client.ClientNetworkHandler;
import de.markusbordihn.dailyrewards.client.ClientRewardData.Day;
import de.markusbordihn.dailyrewards.client.ClientRewardData.Track;
import de.markusbordihn.dailyrewards.client.ClientRewardData;
import de.markusbordihn.dailyrewards.core.LegacyConfigMigrator;
import de.markusbordihn.dailyrewards.data.config.ClassicView;
import de.markusbordihn.dailyrewards.data.track.DayState;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class ClassicRewardScreen extends RewardScreen {

  private static final int WIDTH = 176;
  private static final int HEIGHT = 174;
  private static final int TEXT_MAX_WIDTH = WIDTH - 12;
  private static final float SLOT_STEP = 22.5F;
  private static final int SLOT_START_X = 10;
  private static final int WINDOW = 7;
  private static final int DAYS_BEFORE_NEXT_DAY = 4;
  private static final int DAYS_AFTER_NEXT_DAY = 2;
  private static final int TITLE_BAR_OVERLAP = 8;
  private static final int NO_MARKER = -1;

  private static final int CLASSIC_TEXTURE_WIDTH = 256;
  private static final int CLASSIC_TEXTURE_HEIGHT = 64;
  private static final int HEADER_X = 4;
  private static final int HEADER_WIDTH = 168;
  private static final int HEADER_HEIGHT = 16;
  private static final int RIBBON_X = 7;
  private static final int RIBBON_ABOVE_TITLE = 8;
  private static final int RIBBON_V = 16;
  private static final int RIBBON_SECOND_V = 34;
  private static final int RIBBON_WIDTH = 163;
  private static final int RIBBON_HEIGHT = 18;
  private static final int ARROW_X = 12;
  private static final int ARROW_BELOW_TITLE = 18;
  private static final int ARROW_V = 52;
  private static final int ARROW_WIDTH = 159;
  private static final int ARROW_HEIGHT = 12;

  // classic_icons.png is 128x64 at double resolution, the sizes below are in GUI pixels.
  private static final int ICONS_TEXTURE_WIDTH = 64;
  private static final int ICONS_TEXTURE_HEIGHT = 32;
  private static final int STAR_U = 0;
  private static final int STAR_SIZE = 8;
  private static final int OVERVIEW_BOX_U = 12;
  private static final int OVERVIEW_BOX_WIDTH = 20;
  private static final int OVERVIEW_BOX_HEIGHT = 29;
  private static final int CHEST_U = 32;
  private static final int CHEST_SIZE = 32;

  private static final int SIDE_TAB_WIDTH = 32;
  private static final int SIDE_TAB_HEIGHT = 28;
  private static final int SIDE_TAB_TOP = 18;
  private static final int SIDE_TAB_PANEL_OVERLAP = 4;

  private static ClassicView playerChosenView = null;

  private ClassicView view;
  private Track hoveredTrack;

  public ClassicRewardScreen(ClientRewardData data, Track track) {
    super(ScreenStyle.CLASSIC, data, track);
    boolean openedByTestCommand = data.getTestStyle() != null;
    ClassicView initialView =
        !openedByTestCommand && playerChosenView != null
            ? playerChosenView
            : data.getClassicView();
    this.view = this.isAvailable(initialView) ? initialView : ClassicView.COMPACT;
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
  protected int titleY() {
    return 5;
  }

  @Override
  protected boolean hasTabs() {
    List<String> compactTrackIds = new ArrayList<>();
    for (Track compactTrack : this.getCompactTracks()) {
      compactTrackIds.add(compactTrack.id());
    }
    for (Track otherTrack : this.data.getTracks()) {
      if (!compactTrackIds.contains(otherTrack.id())) {
        return true;
      }
    }
    return false;
  }

  private Track getSecondTrack() {
    String otherId =
        LegacyConfigMigrator.SPECIAL_TRACK_ID.equals(this.track.id())
            ? LegacyConfigMigrator.DEFAULT_TRACK_ID
            : LegacyConfigMigrator.SPECIAL_TRACK_ID;
    Track other = this.data.getTrack(otherId);
    return other != null && !other.id().equals(this.track.id()) ? other : null;
  }

  private List<Track> getCompactTracks() {
    List<Track> tracks = new ArrayList<>();
    Track second = this.getSecondTrack();
    if (second != null && LegacyConfigMigrator.SPECIAL_TRACK_ID.equals(this.track.id())) {
      tracks.add(second);
      tracks.add(this.track);
    } else {
      tracks.add(this.track);
      if (second != null) {
        tracks.add(second);
      }
    }
    return tracks;
  }

  private Track getViewTrack() {
    List<Track> tracks = this.getCompactTracks();
    return this.view == ClassicView.SPECIAL_OVERVIEW && tracks.size() > 1
        ? tracks.get(1)
        : tracks.get(0);
  }

  private boolean isAvailable(ClassicView checkView) {
    return checkView != null
        && (checkView != ClassicView.SPECIAL_OVERVIEW || this.getCompactTracks().size() > 1);
  }

  private List<ClassicView> getViews() {
    List<ClassicView> views = new ArrayList<>();
    for (ClassicView classicView : ClassicView.values()) {
      if (this.isAvailable(classicView)) {
        views.add(classicView);
      }
    }
    return views;
  }

  @Override
  public void update(ClientRewardData newData, Track newTrack) {
    super.update(newData, newTrack);
    if (newData.getTestStyle() != null && this.isAvailable(newData.getClassicView())) {
      this.view = newData.getClassicView();
    }
  }

  @Override
  protected void onTrackChanged() {
    if (!this.isAvailable(this.view)) {
      this.view = ClassicView.COMPACT;
    }
  }

  @Override
  protected void renderPanel(GuiGraphicsExtractor guiGraphics) {
    this.renderSideTabs(guiGraphics, false);

    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.VANILLA_CHEST,
        this.leftPos,
        this.topPos + TITLE_BAR_OVERLAP,
        0,
        0,
        WIDTH,
        17,
        256,
        256);
    for (int y = 25; y < HEIGHT - 7; y += 8) {
      guiGraphics.blit(
          RenderPipelines.GUI_TEXTURED,
          GuiSprites.VANILLA_CHEST,
          this.leftPos,
          this.topPos + y,
          0,
          127,
          WIDTH,
          Math.min(8, HEIGHT - 7 - y),
          256,
          256);
    }
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.VANILLA_CHEST,
        this.leftPos,
        this.topPos + HEIGHT - 7,
        0,
        215,
        WIDTH,
        7,
        256,
        256);
    blitClassic(guiGraphics, this.leftPos + HEADER_X, this.topPos, 0, HEADER_WIDTH, HEADER_HEIGHT);
    if (this.view == ClassicView.COMPACT) {
      List<Track> tracks = this.getCompactTracks();
      for (int section = 0; section < tracks.size(); section++) {
        int titleY = this.topPos + sectionTitleY(section, tracks.size() > 1);
        blitClassic(
            guiGraphics,
            this.leftPos + RIBBON_X,
            titleY - RIBBON_ABOVE_TITLE,
            section == 0 ? RIBBON_V : RIBBON_SECOND_V,
            RIBBON_WIDTH,
            RIBBON_HEIGHT);
        blitClassic(
            guiGraphics,
            this.leftPos + ARROW_X,
            titleY + ARROW_BELOW_TITLE,
            ARROW_V,
            ARROW_WIDTH,
            ARROW_HEIGHT);
      }
    }

    this.renderSideTabs(guiGraphics, true);
  }

  private static Identifier sideTabSprite(int index, int tabCount, boolean selected) {
    String position = "middle";
    if (index == 0) {
      position = "top";
    } else if (index == tabCount - 1) {
      position = "bottom";
    }
    return Identifier.withDefaultNamespace(
        "advancements/tab_left_" + position + (selected ? "_selected" : ""));
  }

  private static int sectionTitleY(int section, boolean combined) {
    if (!combined) {
      return 59;
    }

    return section == 0 ? 29 : 94;
  }

  private static void blitClassic(
      GuiGraphicsExtractor guiGraphics, int x, int y, int v, int width, int height) {
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.CLASSIC,
        x,
        y,
        0,
        v,
        width,
        height,
        CLASSIC_TEXTURE_WIDTH,
        CLASSIC_TEXTURE_HEIGHT);
  }

  private static void blitIcon(
      GuiGraphicsExtractor guiGraphics, int x, int y, int u, int width, int height) {
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.CLASSIC_ICONS,
        x,
        y,
        u,
        0,
        width,
        height,
        ICONS_TEXTURE_WIDTH,
        ICONS_TEXTURE_HEIGHT);
  }

  private static void blitStar(GuiGraphicsExtractor guiGraphics, int x, int y) {
    blitIcon(guiGraphics, x, y, STAR_U, STAR_SIZE, STAR_SIZE);
  }

  private void renderSideTabs(GuiGraphicsExtractor guiGraphics, boolean selectedOnly) {
    List<ClassicView> views = this.getViews();
    if (views.size() < 2) {
      return;
    }
    for (int index = 0; index < views.size(); index++) {
      ClassicView tabView = views.get(index);
      boolean selected = tabView == this.view;
      if (selected != selectedOnly) {
        continue;
      }
      int x = this.sideTabX();
      int y = this.sideTabY(index);
      guiGraphics.blitSprite(
          RenderPipelines.GUI_TEXTURED,
          sideTabSprite(index, views.size(), selected),
          x,
          y,
          SIDE_TAB_WIDTH,
          SIDE_TAB_HEIGHT);
      switch (tabView) {
        case COMPACT -> guiGraphics.item(new ItemStack(Items.CLOCK), x + 10, y + 6);
        case OVERVIEW ->
            guiGraphics.item(this.getCompactTracks().get(0).icon(), x + 10, y + 6);
        case SPECIAL_OVERVIEW ->
            blitIcon(guiGraphics, x + 7, y + 2, CHEST_U, CHEST_SIZE, CHEST_SIZE);
      }
      Track tabTrack = this.getTrackOfView(tabView);
      if (tabTrack != null && tabTrack.countClaimable() > 0 && !selected) {
        blitStar(guiGraphics, x + 2, y + 2);
      }
    }
  }

  private Track getTrackOfView(ClassicView tabView) {
    List<Track> tracks = this.getCompactTracks();
    return switch (tabView) {
      case COMPACT -> null;
      case OVERVIEW -> tracks.get(0);
      case SPECIAL_OVERVIEW -> tracks.size() > 1 ? tracks.get(1) : null;
    };
  }

  private int sideTabX() {
    return this.leftPos - SIDE_TAB_WIDTH + SIDE_TAB_PANEL_OVERLAP;
  }

  private int sideTabY(int index) {
    return this.topPos + SIDE_TAB_TOP + index * SIDE_TAB_HEIGHT;
  }

  @Override
  protected void renderTitle(GuiGraphicsExtractor guiGraphics) {
    Track titleTrack = this.view == ClassicView.COMPACT ? this.track : this.getViewTrack();
    Component title =
        titleTrack.progress() > 0
            ? Component.translatable(Constants.TEXT_PREFIX + "reward_screen", titleTrack.progress())
            : Component.translatable(Constants.TEXT_PREFIX + "reward_screen_none");
    guiGraphics.text(
        this.font, title, this.leftPos + 10, this.topPos + this.titleY(), TEXT_LIGHT, true);
  }

  @Override
  protected void renderTimer(GuiGraphicsExtractor guiGraphics) {
    // Rendered per section.
  }

  @Override
  protected void renderDays(
      GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
    if (this.view != ClassicView.COMPACT) {
      this.renderOverview(guiGraphics, this.getViewTrack());
      return;
    }
    List<Track> tracks = this.getCompactTracks();
    for (int section = 0; section < tracks.size(); section++) {
      Track sectionTrack = tracks.get(section);
      int titleY = sectionTitleY(section, tracks.size() > 1);
      int slotY = titleY + 16;
      int timerY = titleY + (section == 0 ? 38 : 39);
      Component sectionTitle =
          Component.translatable(
              Constants.TEXT_PREFIX
                  + (section == 0 ? "daily_rewards.title" : "special_rewards.title"),
              sectionTrack.progress());
      if (!sectionTrack.id().equals(LegacyConfigMigrator.DEFAULT_TRACK_ID)
          && !sectionTrack.id().equals(LegacyConfigMigrator.SPECIAL_TRACK_ID)) {
        sectionTitle = sectionTrack.title().copy().append(" (" + sectionTrack.progress() + ")");
      }
      this.drawCentered(guiGraphics, sectionTitle, this.topPos + titleY, TEXT_COLOR);

      for (Slot slot : this.getSlots(sectionTrack, slotY)) {
        this.renderClassicSlot(guiGraphics, slot.day(), slot.x(), slot.y());
      }
      this.renderSectionTimer(guiGraphics, sectionTrack, this.topPos + timerY);
    }
  }

  private void renderSectionTimer(GuiGraphicsExtractor guiGraphics, Track sectionTrack, int y) {
    Component timer = this.withTrack(sectionTrack, this::getTimerText);
    if (timer == null) {
      return;
    }

    if (this.font.width(timer) > TEXT_MAX_WIDTH) {
      timer = this.withTrack(sectionTrack, this::getShortTimerText);
    }
    this.drawCentered(guiGraphics, timer, y, 0xFF666666);
  }

  private void drawCentered(GuiGraphicsExtractor guiGraphics, Component text, int y, int color) {
    String clipped = TextClipping.clip(this.font, text.getString(), TEXT_MAX_WIDTH);
    int x = this.leftPos + WIDTH / 2 - this.font.width(clipped) / 2;
    guiGraphics.text(this.font, clipped, x, y, color, false);
  }

  private <T> T withTrack(Track otherTrack, Supplier<T> supplier) {
    Track previous = this.track;
    this.track = otherTrack;
    try {
      return supplier.get();
    } finally {
      this.track = previous;
    }
  }

  private List<Slot> getSlots(Track sectionTrack, int slotY) {
    List<Slot> slots = new ArrayList<>();
    List<Day> days = sectionTrack.days();
    int nextDayIndex = sectionTrack.getNextDayIndex();
    int start = Math.max(0, nextDayIndex - DAYS_BEFORE_NEXT_DAY);
    int stop = Math.min(days.size() - 1, nextDayIndex + DAYS_AFTER_NEXT_DAY);
    int count = stop - start + 1;
    float x = SLOT_START_X + (WINDOW - count) * SLOT_STEP;
    for (int index = start; index <= stop; index++) {
      slots.add(new Slot(days.get(index), this.leftPos + (int) x, this.topPos + slotY));
      x += SLOT_STEP;
    }
    return slots;
  }

  private void renderClassicSlot(GuiGraphicsExtractor guiGraphics, Day day, int x, int y) {
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.VANILLA_CHEST,
        x - 1,
        y - 1,
        7,
        17,
        18,
        18,
        256,
        256);
    int markerX = classicMarkerX(day.state());
    if (markerX == NO_MARKER && day.isRewardHidden()) {
      markerX = GuiSprites.CLASSIC_MARKER_HIDDEN;
    }
    if (markerX == NO_MARKER) {
      GuiSprites.rarityFrame(guiGraphics, x - 1, y - 1, day.rarity());
      guiGraphics.item(day.item(), x, y);
      guiGraphics.itemDecorations(this.font, day.item(), x, y);
    } else {
      GuiSprites.classicMarker(guiGraphics, x, y, markerX);
    }
    if (day.state() == DayState.CLAIMABLE) {
      blitStar(guiGraphics, x + 12, y - 5);
    } else if (!day.state().isPast()) {
      guiGraphics.fill(x - 1, y - 1, x + 17, y + 17, 0x80AAAAAA);
    }
  }

  private static int classicMarkerX(DayState state) {
    return switch (state) {
      case CLAIMED -> GuiSprites.CLASSIC_MARKER_TAKEN;
      case HIDDEN -> GuiSprites.CLASSIC_MARKER_HIDDEN;
      case SKIP -> GuiSprites.CLASSIC_MARKER_SKIP;
      case SKIPPED -> GuiSprites.CLASSIC_MARKER_SKIPPED;
      case EMPTY, MISSED -> GuiSprites.CLASSIC_MARKER_EMPTY;
      default -> NO_MARKER;
    };
  }

  private void renderOverview(GuiGraphicsExtractor guiGraphics, Track viewTrack) {
    for (Day day : viewTrack.days()) {
      int boxX = this.overviewX(day.index());
      int boxY = this.overviewY(day.index());
      blitIcon(
          guiGraphics, boxX, boxY, OVERVIEW_BOX_U, OVERVIEW_BOX_WIDTH, OVERVIEW_BOX_HEIGHT);
      this.renderClassicSlot(guiGraphics, day, boxX + 2, boxY + 2);
      String number = Integer.toString(day.index() + 1);
      guiGraphics.text(
          this.font, number, boxX + 10 - this.font.width(number) / 2, boxY + 19, TEXT_COLOR, false);
    }
    this.renderSectionTimer(guiGraphics, viewTrack, this.topPos + 140);
  }

  private int overviewX(int index) {
    return this.leftPos + 6 + Math.round((index % 8) * 20.5F);
  }

  private int overviewY(int index) {
    return this.topPos + (index / 8) * 30 + 19;
  }

  @Override
  protected Day getDayAt(double mouseX, double mouseY) {
    if (this.view != ClassicView.COMPACT) {
      Track viewTrack = this.getViewTrack();
      for (Day day : viewTrack.days()) {
        if (ScreenInput.isInside(
            mouseX, mouseY, this.overviewX(day.index()), this.overviewY(day.index()), 20, 29)) {
          this.hoveredTrack = viewTrack;
          return day;
        }
      }
      return null;
    }
    List<Track> tracks = this.getCompactTracks();
    for (int section = 0; section < tracks.size(); section++) {
      int slotY = sectionTitleY(section, tracks.size() > 1) + 16;
      for (Slot slot : this.getSlots(tracks.get(section), slotY)) {
        if (ScreenInput.isInside(mouseX, mouseY, slot.x() - 1, slot.y() - 1, 18, 18)) {
          this.hoveredTrack = tracks.get(section);
          return slot.day();
        }
      }
    }
    return null;
  }

  @Override
  protected List<Component> getDayTooltip(Day day) {
    Track tooltipTrack = this.hoveredTrack != null ? this.hoveredTrack : this.track;
    return this.withTrack(tooltipTrack, () -> super.getDayTooltip(day));
  }

  private ClassicView getSideTabAt(double mouseX, double mouseY) {
    List<ClassicView> views = this.getViews();
    if (views.size() < 2) {
      return null;
    }

    for (int index = 0; index < views.size(); index++) {
      if (ScreenInput.isInside(
          mouseX,
          mouseY,
          this.sideTabX(),
          this.sideTabY(index),
          SIDE_TAB_WIDTH - SIDE_TAB_PANEL_OVERLAP,
          SIDE_TAB_HEIGHT)) {
        return views.get(index);
      }
    }
    return null;
  }

  @Override
  public void extractRenderState(
      GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
    super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
    ClassicView tabView = this.getSideTabAt(mouseX, mouseY);
    if (tabView != null) {
      guiGraphics.setTooltipForNextFrame(
          this.font, this.getSideTabTooltip(tabView), mouseX, mouseY);
    }
  }

  private Component getSideTabTooltip(ClassicView tabView) {
    return switch (tabView) {
      case COMPACT -> Component.translatable(Constants.TEXT_PREFIX + "classic.compact");
      case OVERVIEW ->
          Component.translatable(Constants.TEXT_PREFIX + "open_default_reward_screen.info");
      case SPECIAL_OVERVIEW ->
          Component.translatable(Constants.TEXT_PREFIX + "open_special_reward_screen.info");
    };
  }

  @Override
  public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
    double mouseX = event.x();
    double mouseY = event.y();
    int button = event.button();
    if (button == InputConstants.MOUSE_BUTTON_LEFT) {
      ClassicView tabView = this.getSideTabAt(mouseX, mouseY);
      if (tabView != null) {
        if (tabView != this.view) {
          this.view = tabView;
          playerChosenView = tabView;
          ScreenInput.playClick();
        }
        return true;
      }
      Day day = this.getDayAt(mouseX, mouseY);
      if (day != null && day.state() == DayState.CLAIMABLE && this.hoveredTrack != null) {
        ScreenInput.playClick();
        ClientNetworkHandler.claimDay(this.hoveredTrack.id(), day.index());
        return true;
      }
    }
    return super.mouseClicked(event, doubleClick);
  }

  private record Slot(Day day, int x, int y) {}
}
