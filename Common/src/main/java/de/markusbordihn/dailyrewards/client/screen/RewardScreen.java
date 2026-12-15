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
import de.markusbordihn.dailyrewards.client.ClientRewardData.OlderReward;
import de.markusbordihn.dailyrewards.client.ClientRewardData.Track;
import de.markusbordihn.dailyrewards.client.ClientRewardData;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.data.track.DayState;
import de.markusbordihn.dailyrewards.data.track.MissedDayPolicy;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import de.markusbordihn.dailyrewards.data.track.TrackType;
import de.markusbordihn.dailyrewards.rewards.Messages;
import de.markusbordihn.dailyrewards.rewards.RewardItems;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

public abstract class RewardScreen extends Screen {

  protected static final int TEXT_COLOR = Constants.FONT_COLOR_DARK_GRAY;
  private static final int MAX_OLDER_REWARDS_TOOLTIP = 8;
  private static final float UI_SOUND_VOLUME = 0.25F;
  protected static final int TEXT_LIGHT = Constants.FONT_COLOR_WHITE;
  protected static final int TEXT_GOLD = 0xFFFFD24A;
  private static final int TAB_SPACING = 30;
  private static final int INACTIVE_TAB_SHADE = 0x66000000;
  private static final int INFO_ICON_INSET = 7;
  private static final int INFO_ICON_RAISE = 4;
  private static final int INFO_TEXT_OFFSET = 18;
  private static final int INFO_MIN_GAP = 6;
  private static final int SIDE_BUTTON_SIZE = 20;
  protected static final int SIDE_BUTTON_GAP = 4;
  private static final int CLAIM_BUTTON_MIN_WIDTH = 84;
  private static final int HEADER_BANNER_HEIGHT = 62;
  private static final int HEADER_BANNER_MIN_MARGIN = 50;

  protected final ScreenStyle style;
  protected ClientRewardData data;
  protected Track track;
  protected int leftPos;
  protected int topPos;
  protected int ticks;
  protected Button claimAllButton;
  protected Button styleButton;
  protected Button editorButton;
  protected Identifier panelTexture;
  private Identifier headerBanner;

  protected RewardScreen(ScreenStyle style, ClientRewardData data, Track track) {
    super(track.title());
    this.style = style;
    this.data = data;
    this.track = track;
    this.panelTexture = ThemeTextures.findPanel(track, style);
  }

  protected abstract int panelWidth();

  protected abstract int panelHeight();

  protected int centeredPanelHeight() {
    return this.panelHeight();
  }

  protected abstract void renderPanel(GuiGraphicsExtractor guiGraphics);

  protected abstract void renderDays(
      GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick);

  protected abstract Day getDayAt(double mouseX, double mouseY);

  protected int footerY() {
    return this.panelHeight() - 26;
  }

  protected int timerColor() {
    return TEXT_COLOR;
  }

  protected boolean timerShadow() {
    return false;
  }

  protected int titleY() {
    return 10;
  }

  protected int titleColor() {
    return TEXT_LIGHT;
  }

  protected boolean showsHeaderBanner() {
    return false;
  }

  public ScreenStyle getStyle() {
    return this.style;
  }

  public String getTrackId() {
    return this.track.id();
  }

  public void update(ClientRewardData newData, Track newTrack) {
    boolean hadTabs = this.hasTabs();
    int previousPanelHeight = this.panelHeight();
    Identifier previousHeaderBanner = this.headerBanner;
    boolean trackChanged = !newTrack.id().equals(this.track.id());
    this.data = newData;
    this.track = newTrack;
    this.panelTexture = ThemeTextures.findPanel(newTrack, this.style);
    if (trackChanged) {
      this.onTrackChanged();
    }
    boolean layoutChanged =
        hadTabs != this.hasTabs()
            || previousPanelHeight != this.panelHeight()
            || !Objects.equals(previousHeaderBanner, this.findHeaderBanner());
    if (layoutChanged && this.minecraft != null) {
      this.init(this.width, this.height);
    } else {
      this.updateButtons();
    }
  }

  private boolean hasOlderRewardsOnly() {
    return this.track.countClaimable() == 0 && !this.getOlderRewardsOfTrack().isEmpty();
  }

  private List<OlderReward> getOlderRewardsOfTrack() {
    return this.data.getOlderRewardsShownOn(this.track.id());
  }

  private int maxTabs() {
    return Math.max(1, (this.panelWidth() - 6) / TAB_SPACING);
  }

  protected void onTrackChanged() {}

  protected boolean hasTabs() {
    return this.data.getTracks().size() > 1;
  }

  @Override
  protected void init() {
    super.init();
    this.headerBanner = this.findHeaderBanner();
    this.positionPanel();
    int buttonY = this.topPos + this.footerY();
    int right = this.footerRight();
    this.claimAllButton =
        this.addRenderableWidget(
            Button.builder(
                    Component.translatable(Constants.TEXT_PREFIX + "claim_all"),
                    button -> ClientNetworkHandler.claimAll(null))
                .bounds(right - CLAIM_BUTTON_MIN_WIDTH, buttonY, CLAIM_BUTTON_MIN_WIDTH, 20)
                .tooltip(
                    Tooltip.create(
                        Component.translatable(Constants.TEXT_PREFIX + "claim_all.tooltip")))
                .build());
    this.styleButton =
        this.addRenderableWidget(
            Button.builder(Component.empty(), button -> RewardScreens.switchStyle(this))
                .bounds(right - CLAIM_BUTTON_MIN_WIDTH - 24, buttonY, 20, 20)
                .build());
    this.editorButton =
        this.addRenderableWidget(
            Button.builder(
                    Component.empty(),
                    button -> ClientNetworkHandler.openTrackEditor(this.track.id(), 0, 0))
                .bounds(
                    Math.min(
                        this.leftPos + this.panelWidth() + SIDE_BUTTON_GAP,
                        this.width - SIDE_BUTTON_SIZE),
                    this.topPos,
                    SIDE_BUTTON_SIZE,
                    SIDE_BUTTON_SIZE)
                .tooltip(
                    Tooltip.create(
                        Component.translatable(Constants.TEXT_PREFIX + "editor.button")))
                .build());
    this.updateButtons();
  }

  private void positionPanel() {
    int tabSpace = this.hasTabs() ? 12 : 0;
    int headerHeight = this.headerBannerHeight();
    this.leftPos = (this.width - this.panelWidth()) / 2;
    this.topPos =
        Math.max(
                tabSpace + 2,
                (this.height - this.centeredPanelHeight() - headerHeight) / 2 + tabSpace / 2)
            + headerHeight;
  }

  protected void updateButtons() {
    if (this.claimAllButton != null) {
      int claimable = this.data.countClaimable();
      this.claimAllButton.active = claimable > 0;
      Component claimLabel =
          claimable > 0
              ? Component.translatable(Constants.TEXT_PREFIX + "claim_all.count", claimable)
              : Component.translatable(Constants.TEXT_PREFIX + "claim_all");
      int claimWidth = Math.max(CLAIM_BUTTON_MIN_WIDTH, this.font.width(claimLabel) + 12);
      this.claimAllButton.setMessage(claimLabel);
      this.claimAllButton.setWidth(claimWidth);
      this.claimAllButton.setX(this.footerRight() - claimWidth);
    }
    if (this.styleButton != null) {
      this.styleButton.setVisible(this.data.isAllowSwitch());
      if (this.claimAllButton != null) {
        this.styleButton.setX(this.claimAllButton.getX() - 24);
      }
      ScreenStyle nextStyle = RewardScreens.nextStyle(this.style, this.track);
      this.styleButton.setTooltip(
          Tooltip.create(
              Component.translatable(
                  Constants.TEXT_PREFIX + "switch_style",
                  Component.translatable(Constants.TEXT_PREFIX + "style." + nextStyle.id()))));
    }
    if (this.editorButton != null) {
      this.editorButton.setVisible(this.canOpenEditor());
    }
  }

  private Identifier findHeaderBanner() {
    if (!this.showsHeaderBanner()
        || this.height < this.centeredPanelHeight() + HEADER_BANNER_HEIGHT + HEADER_BANNER_MIN_MARGIN) {
      return null;
    }

    return BannerTextures.find(this.track);
  }

  private int headerBannerHeight() {
    return this.headerBanner != null ? HEADER_BANNER_HEIGHT : 0;
  }

  private int tabBaseY() {
    return this.topPos - this.headerBannerHeight();
  }

  private int footerRight() {
    return this.leftPos + this.panelWidth() - 6;
  }

  private boolean canOpenEditor() {
    Minecraft minecraft = Minecraft.getInstance();
    return minecraft.player != null
        && CommandPermissionLevels.LEVEL_ADMINS.check(minecraft.player.permissions())
        && ClientNetworkHandler.canOpenTrackEditor();
  }

  @Override
  public void tick() {
    super.tick();
    this.ticks++;
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }

  @Override
  public void removed() {
    super.removed();
    if (!RewardScreens.isSwitching()) {
      ClientNetworkHandler.sendClose();
    }
  }

  @Override
  public void extractBackground(GuiGraphicsExtractor guiGraphics) {
    super.extractBackground(guiGraphics);
    this.renderTabs(guiGraphics, false);
    this.renderHeaderBanner(guiGraphics);
    this.renderPanel(guiGraphics);
    this.renderTabs(guiGraphics, true);
    this.renderTitle(guiGraphics);
    this.renderDays(guiGraphics, guiGraphics.mouseX(), guiGraphics.mouseY(), guiGraphics.partialTicks());
    this.renderTimer(guiGraphics);
  }

  @Override
  public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
    super.extractRenderState(guiGraphics);
    if (this.styleButton != null && this.styleButton.isVisible()) {
      GuiSprites.switchIcon(
          guiGraphics, this.styleButton.getX() + 2, this.styleButton.getY() + 2);
    }
    if (this.editorButton != null && this.editorButton.isVisible()) {
      GuiSprites.icon(
          guiGraphics,
          this.editorButton.getX() + 2,
          this.editorButton.getY() + 2,
          GuiSprites.ICON_CHEST);
    }
    this.renderTooltips(guiGraphics, guiGraphics.mouseX(), guiGraphics.mouseY());
  }

  private void renderHeaderBanner(GuiGraphicsExtractor guiGraphics) {
    if (this.headerBanner == null) {
      return;
    }

    int top = this.tabBaseY();
    guiGraphics.fill(
        this.leftPos, top, this.leftPos + this.panelWidth(), this.topPos + 2, 0xFF000000);
    BannerTextures.renderCentered(
        guiGraphics,
        this.headerBanner,
        this.leftPos + 1,
        top + 1,
        this.panelWidth() - 2,
        HEADER_BANNER_HEIGHT);
  }

  protected void renderTitle(GuiGraphicsExtractor guiGraphics) {
    MutableComponent title = this.track.title().copy();
    if (this.track.type() == TrackType.MONTHLY && this.track.month() > 0) {
      title.append(" - ").append(Component.literal(monthName(this.track.month())));
    }
    guiGraphics.centeredText(
        this.font,
        this.fitWidth(title, this.panelWidth() - 16),
        this.leftPos + this.panelWidth() / 2,
        this.topPos + this.titleY(),
        this.titleColor());
  }

  protected static MutableComponent progressText(Track progressTrack) {
    return Messages.translatableCount(
        "progress", progressTrack.length(), progressTrack.progress(), progressTrack.length());
  }

  protected Component fitWidth(Component text, int maxWidth) {
    if (this.font.width(text) <= maxWidth) {
      return text;
    }

    return Component.literal(TextClipping.clip(this.font, text.getString(), maxWidth))
        .withStyle(text.getStyle());
  }

  protected void renderInfoLine(
      GuiGraphicsExtractor guiGraphics,
      int textY,
      int leftIcon,
      Component left,
      int rightIcon,
      Component right,
      int color) {
    int leftIconX = this.leftPos + INFO_ICON_INSET;
    int rightEdge = this.leftPos + this.panelWidth() - INFO_ICON_INSET - 1;
    int available = rightEdge - leftIconX - 2 * INFO_TEXT_OFFSET - INFO_MIN_GAP;
    int rightWidth =
        TextClipping.secondTextWidth(available, this.font.width(left), this.font.width(right));
    Component fittedLeft = this.fitWidth(left, available - rightWidth);
    Component fittedRight = this.fitWidth(right, rightWidth);
    int rightTextX = rightEdge - this.font.width(fittedRight);
    GuiSprites.icon(guiGraphics, leftIconX, textY - INFO_ICON_RAISE, leftIcon);
    guiGraphics.text(
        this.font, fittedLeft, leftIconX + INFO_TEXT_OFFSET, textY, color, false);
    GuiSprites.icon(
        guiGraphics, rightTextX - INFO_TEXT_OFFSET, textY - INFO_ICON_RAISE, rightIcon);
    guiGraphics.text(this.font, fittedRight, rightTextX, textY, color, false);
  }

  private void renderTabs(GuiGraphicsExtractor guiGraphics, boolean activeOnly) {
    if (!this.hasTabs()) {
      return;
    }

    List<Track> tracks = this.data.getTracks();
    int firstTab = this.firstVisibleTab();
    for (int slot = 0; firstTab + slot < tracks.size() && slot < this.maxTabs(); slot++) {
      Track tabTrack = tracks.get(firstTab + slot);
      boolean active = tabTrack.id().equals(this.track.id());
      if (active == activeOnly) {
        this.renderTab(guiGraphics, tabTrack, this.leftPos + 6 + slot * TAB_SPACING, active);
      }
    }
    int hiddenTabs = tracks.size() - this.maxTabs();
    if (!activeOnly && hiddenTabs > 0) {
      guiGraphics.text(
          this.font,
          "+" + hiddenTabs,
          this.leftPos + 6 + this.maxTabs() * TAB_SPACING,
          this.tabBaseY() - 16,
          TEXT_LIGHT,
          true);
    }
  }

  private int firstVisibleTab() {
    List<Track> tracks = this.data.getTracks();
    int activeIndex =
        IntStream.range(0, tracks.size())
            .filter(index -> tracks.get(index).id().equals(this.track.id()))
            .findFirst()
            .orElse(0);
    return TabStrip.firstVisibleTab(activeIndex, tracks.size(), this.maxTabs());
  }

  private void renderTab(GuiGraphicsExtractor guiGraphics, Track tabTrack, int x, boolean active) {
    if (active) {
      guiGraphics.blit(
          GuiPipeline.TEXTURED,
          GuiSprites.WIDGETS,
          x,
          this.tabBaseY() - 25,
          GuiSprites.TAB_ACTIVE_X,
          GuiSprites.TAB_Y,
          GuiSprites.TAB_WIDTH,
          GuiSprites.TAB_ACTIVE_HEIGHT,
          256,
          256);
    } else {
      guiGraphics.blit(
          GuiPipeline.TEXTURED,
          GuiSprites.WIDGETS,
          x,
          this.tabBaseY() - 24,
          GuiSprites.TAB_INACTIVE_X,
          GuiSprites.TAB_Y,
          GuiSprites.TAB_WIDTH,
          GuiSprites.TAB_INACTIVE_HEIGHT,
          256,
          256);
    }
    guiGraphics.item(tabTrack.icon(), x + 6, this.tabBaseY() - (active ? 19 : 17));
    if (!active) {
      this.shadeInactiveTab(guiGraphics, x);
    }
    if (tabTrack.countClaimable() > 0) {
      guiGraphics.blit(
          GuiPipeline.TEXTURED,
          GuiSprites.WIDGETS,
          x + 19,
          this.tabBaseY() - 27,
          GuiSprites.BADGE_X,
          GuiSprites.TAB_Y,
          GuiSprites.BADGE_SIZE,
          GuiSprites.BADGE_SIZE,
          256,
          256);
    }
  }

  private void shadeInactiveTab(GuiGraphicsExtractor guiGraphics, int x) {
    int tabTop = this.tabBaseY() - 24;
    guiGraphics.fill(
        x + 1,
        tabTop + 1,
        x + GuiSprites.TAB_WIDTH - 1,
        tabTop + GuiSprites.TAB_INACTIVE_HEIGHT - 1,
        INACTIVE_TAB_SHADE);
  }

  protected void renderTimer(GuiGraphicsExtractor guiGraphics) {
    Component text = this.getShortTimerText();
    if (text == null) {
      return;
    }
    int x = this.leftPos + 8;
    int y = this.topPos + this.footerY() + 6;
    GuiSprites.icon(
        guiGraphics,
        x,
        y - 4,
        this.track.countClaimable() > 0 || this.hasOlderRewardsOnly()
            ? GuiSprites.ICON_SACK
            : GuiSprites.ICON_CLOCK);
    String clipped = TextClipping.clip(this.font, text.getString(), this.getTimerMaxWidth());
    guiGraphics.text(this.font, clipped, x + 18, y, this.timerColor(), this.timerShadow());
  }

  private int getTimerMaxWidth() {
    int right;
    if (this.styleButton != null && this.styleButton.isVisible()) {
      right = this.styleButton.getX();
    } else if (this.claimAllButton != null) {
      right = this.claimAllButton.getX();
    } else {
      right = this.leftPos + this.panelWidth() - 8;
    }
    return Math.max(10, right - (this.leftPos + 26) - 4);
  }

  private boolean isOverTimer(int mouseX, int mouseY) {
    int y = this.topPos + this.footerY();
    return ScreenInput.isInside(
        mouseX, mouseY, this.leftPos + 6, y, this.getTimerMaxWidth() + 20, 20);
  }

  protected Component getShortTimerText() {
    String prefix = Constants.TEXT_PREFIX + "timer.";
    long seconds = this.track.getRemainingSeconds();
    if (this.track.countClaimable() > 0) {
      return Component.translatable(prefix + "ready");
    }
    if (this.hasOlderRewardsOnly()) {
      return Component.translatable(prefix + "older", this.getOlderRewardsOfTrack().size());
    }
    if (seconds < 0) {
      return Component.translatable(
          prefix + (this.track.type() == TrackType.EVENT ? "event_over" : "done"));
    }
    if (seconds == 0) {
      return Component.translatable(prefix + "soon");
    }
    return Component.translatable(prefix + "next", Messages.formatDuration(seconds));
  }

  protected Component getStreakText() {
    int streak = this.track.streak();
    boolean missedDayInPeriod = streak < this.track.progress();
    if (streak <= 0) {
      return Component.translatable(
          Constants.TEXT_PREFIX + (missedDayInPeriod ? "streak.lost" : "streak.none"));
    }

    if (missedDayInPeriod) {
      return Messages.translatableCount("streak.restarted", streak, streak);
    }

    return Messages.translatableCount("streak", streak, streak);
  }

  protected Component getTimerText() {
    long seconds = this.track.getRemainingSeconds();
    if (this.track.countClaimable() > 0) {
      return Component.translatable(Constants.TEXT_PREFIX + "reward_ready");
    }
    if (seconds < 0) {
      return this.track.type() == TrackType.EVENT
          ? Component.translatable(Constants.TEXT_PREFIX + "event_finished")
          : Component.translatable(Constants.TEXT_PREFIX + "all_rewards_received");
    }
    if (seconds == 0) {
      return Component.translatable(Constants.TEXT_PREFIX + "next_reward.soon");
    }
    return Component.translatable(
        Constants.TEXT_PREFIX + "next_reward.in", Messages.formatDuration(seconds));
  }

  private void renderTooltips(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
    List<Component> lines = this.getHoveredTooltip(mouseX, mouseY);
    if (!lines.isEmpty()) {
      guiGraphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
    }
  }

  private List<Component> getHoveredTooltip(int mouseX, int mouseY) {
    Track tabTrack = this.getTabAt(mouseX, mouseY);
    if (tabTrack != null) {
      return this.getTabTooltip(tabTrack);
    }
    if (this.isOverTimer(mouseX, mouseY)) {
      List<Component> timerLines = this.getTimerTooltip();
      if (!timerLines.isEmpty()) {
        return timerLines;
      }
    }
    Day day = this.getDayAt(mouseX, mouseY);
    return day != null ? this.getDayTooltip(day) : List.of();
  }

  private Track getTabAt(double mouseX, double mouseY) {
    if (!this.hasTabs() || mouseY < this.tabBaseY() - 25 || mouseY >= this.tabBaseY()) {
      return null;
    }

    int offset = (int) mouseX - this.leftPos - 6;
    int slot = offset / TAB_SPACING;
    int index = this.firstVisibleTab() + slot;
    List<Track> tracks = this.data.getTracks();
    if (offset < 0
        || index >= tracks.size()
        || slot >= this.maxTabs()
        || offset % TAB_SPACING >= GuiSprites.TAB_WIDTH) {
      return null;
    }

    return tracks.get(index);
  }

  private List<Component> getTabTooltip(Track tabTrack) {
    List<Component> lines = new ArrayList<>();
    lines.add(tabTrack.title());
    lines.add(progressText(tabTrack).withStyle(ChatFormatting.GRAY));
    if (tabTrack.countClaimable() > 0) {
      lines.add(
          Messages.translatableCount(
                  "claimable_count", tabTrack.countClaimable(), tabTrack.countClaimable())
              .withStyle(ChatFormatting.GREEN));
    }
    return lines;
  }

  private List<Component> getTimerTooltip() {
    List<Component> lines = new ArrayList<>();
    Component timerText = this.getTimerText();
    if (timerText != null) {
      lines.add(timerText);
    }
    List<OlderReward> olderRewards = this.getOlderRewardsOfTrack();
    if (!olderRewards.isEmpty()) {
      lines.add(
          Messages.translatableCount("older_rewards", olderRewards.size(), olderRewards.size())
              .withStyle(ChatFormatting.GOLD));
      for (int index = 0;
          index < olderRewards.size() && index < MAX_OLDER_REWARDS_TOOLTIP;
          index++) {
        lines.addAll(olderRewards.get(index).lines());
      }
      if (olderRewards.size() > MAX_OLDER_REWARDS_TOOLTIP) {
        lines.add(Component.literal("...").withStyle(ChatFormatting.GRAY));
      }
      lines.add(
          Component.translatable(Constants.TEXT_PREFIX + "older_rewards.claim")
              .withStyle(ChatFormatting.GREEN));
    }
    return lines;
  }

  protected List<Component> getDayTooltip(Day day) {
    List<Component> lines = new ArrayList<>();
    lines.add(this.getDayLabel(day).copy().withStyle(ChatFormatting.GOLD));
    if (day.isRewardHidden()) {
      lines.add(
          Component.translatable(Constants.TEXT_PREFIX + "reward.hidden")
              .withStyle(ChatFormatting.GRAY));
    } else {
      lines.addAll(day.lines());
      if (day.rarity() != RewardRarity.COMMON) {
        lines.add(
            Component.translatable(Constants.TEXT_PREFIX + "rarity." + day.rarity().id())
                .withStyle(RewardItems.getRarityColor(day.rarity())));
      }
    }
    if (day.hasMilestone()) {
      lines.add(
          Component.translatable(Constants.TEXT_PREFIX + "milestone", day.milestone())
              .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
    lines.add(this.getStateLine(day));
    return lines;
  }

  protected Component getDayLabel(Day day) {
    if (this.track.missedDays() == MissedDayPolicy.CALENDAR
        && this.track.type() == TrackType.MONTHLY) {
      return Component.literal((day.index() + 1) + ". " + monthName(this.track.month()));
    }
    if (this.track.type() == TrackType.EVENT && !this.track.eventStart().isEmpty()) {
      try {
        LocalDate date = LocalDate.parse(this.track.eventStart()).plusDays(day.index());
        return Component.literal(date.getDayOfMonth() + ". " + monthName(date.getMonthValue()));
      } catch (RuntimeException exception) {
        // Fall back to the day number.
      }
    }
    return Component.translatable(Constants.TEXT_PREFIX + "day", day.index() + 1);
  }

  protected Component getStateLine(Day day) {
    String prefix = Constants.TEXT_PREFIX + "state.";
    return switch (day.state()) {
      case CLAIMABLE ->
          Component.translatable(prefix + "claimable").withStyle(ChatFormatting.GREEN);
      case CLAIMED ->
          Component.translatable(prefix + "claimed").withStyle(ChatFormatting.DARK_GREEN);
      case TODAY -> {
        long seconds = this.track.getRemainingSeconds();
        yield seconds > 0
            ? Component.translatable(prefix + "today.in", Messages.formatDuration(seconds))
                .withStyle(ChatFormatting.YELLOW)
            : Component.translatable(prefix + "today").withStyle(ChatFormatting.YELLOW);
      }
      case UPCOMING, HIDDEN -> {
        int todayIndex = this.track.getTodayDayIndex();
        int reference = todayIndex >= 0 ? todayIndex : this.track.progress();
        int days = Math.max(1, day.index() - reference + (todayIndex >= 0 ? 0 : 1));
        String upcomingKey =
            this.track.missedDays() == MissedDayPolicy.KEEP
                ? "state.upcoming.played"
                : "state.upcoming";
        yield Messages.translatableCount(upcomingKey, days, days).withStyle(ChatFormatting.GRAY);
      }
      case MISSED -> Component.translatable(prefix + "missed").withStyle(ChatFormatting.RED);
      case SKIPPED ->
          Component.translatable(prefix + "skipped").withStyle(ChatFormatting.DARK_GREEN);
      case SKIP -> Component.translatable(prefix + "skip").withStyle(ChatFormatting.GRAY);
      case EMPTY -> Component.translatable(prefix + "empty").withStyle(ChatFormatting.DARK_GRAY);
    };
  }

  protected void renderDayIcon(GuiGraphicsExtractor guiGraphics, Day day, int x, int y) {
    switch (day.state()) {
      case HIDDEN -> GuiSprites.icon(guiGraphics, x, y, GuiSprites.ICON_GIFT);
      case SKIP, SKIPPED -> GuiSprites.icon(guiGraphics, x, y, GuiSprites.ICON_SKIP);
      case EMPTY -> GuiSprites.icon(guiGraphics, x, y, GuiSprites.ICON_NONE);
      default -> {
        if (day.isRewardHidden()) {
          GuiSprites.icon(guiGraphics, x, y, GuiSprites.ICON_GIFT);
        } else {
          this.renderItem(
              guiGraphics,
              day.item(),
              x,
              y,
              day.state() == DayState.CLAIMED || day.state() == DayState.MISSED);
        }
        if (day.state() == DayState.CLAIMED) {
          this.overlayIcon(guiGraphics, x, y, GuiSprites.ICON_CHECK);
        } else if (day.state() == DayState.MISSED) {
          this.overlayIcon(guiGraphics, x, y, GuiSprites.ICON_CROSS);
        }
      }
    }
  }

  protected void renderRarityGem(GuiGraphicsExtractor guiGraphics, Day day, int x, int y) {
    if (day.isRewardHidden()) {
      return;
    }

    switch (day.state()) {
      case HIDDEN, SKIP, SKIPPED, EMPTY -> {
        return;
      }
      default -> {
        GuiSprites.rarityGem(guiGraphics, x, y, day.rarity());
      }
    }
  }

  protected void renderItem(
      GuiGraphicsExtractor guiGraphics, ItemStack itemStack, int x, int y, boolean dimmed) {
    if (itemStack == null || itemStack.isEmpty()) {
      return;
    }
    guiGraphics.item(itemStack, x, y);
    guiGraphics.itemDecorations(this.font, itemStack, x, y);
    if (dimmed) {
      guiGraphics.fill(x, y, x + 16, y + 16, 0x88606060);
    }
  }

  protected void overlayIcon(GuiGraphicsExtractor guiGraphics, int x, int y, int iconX) {
    GuiSprites.icon(guiGraphics, x, y, iconX);
  }

  protected void renderSparkle(GuiGraphicsExtractor guiGraphics, int x, int y, int phase) {
    boolean frameA = ((this.ticks + phase) / 8) % 2 == 0;
    guiGraphics.blit(
        GuiPipeline.TEXTURED,
        GuiSprites.WIDGETS,
        x,
        y,
        frameA ? GuiSprites.SPARKLE_A : GuiSprites.SPARKLE_B,
        GuiSprites.ICON_Y,
        7,
        7,
        256,
        256);
  }

  protected void blit(
      GuiGraphicsExtractor guiGraphics,
      Identifier texture,
      int x,
      int y,
      int u,
      int v,
      int width,
      int height) {
    guiGraphics.blit(GuiPipeline.TEXTURED, texture, x, y, u, v, width, height, 256, 256);
  }

  public static String monthName(int month) {
    return monthName(month, TextStyle.FULL);
  }

  public static String monthName(int month, TextStyle textStyle) {
    if (month < 1 || month > 12) {
      return "";
    }
    Locale locale = Locale.getDefault();
    try {
      String languageCode = Minecraft.getInstance().getLanguageManager().getSelected();
      locale = Locale.forLanguageTag(languageCode.replace('_', '-'));
    } catch (RuntimeException exception) {
      // Keep the default locale.
    }
    return Month.of(month).getDisplayName(textStyle, locale);
  }

  @Override
  public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
    double mouseX = event.x();
    double mouseY = event.y();
    int button = event.button();
    if (button == InputConstants.MOUSE_BUTTON_LEFT) {
      Track selected = this.getTabAt(mouseX, mouseY);
      if (selected != null) {
        if (!selected.id().equals(this.track.id())) {
          ScreenInput.playClick();
          RewardScreens.show(this.data, selected.id());
        }
        return true;
      }
      Day day = this.getDayAt(mouseX, mouseY);
      if (day != null && day.state() == DayState.CLAIMABLE) {
        Minecraft.getInstance()
            .getSoundManager()
            .play(
                SimpleSoundInstance.forUI(
                    BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.AMETHYST_BLOCK_CHIME),
                    1.2F,
                    UI_SOUND_VOLUME));
        ClientNetworkHandler.claimDay(this.track.id(), day.index());
        return true;
      }
    }
    return super.mouseClicked(event, doubleClick);
  }
}
