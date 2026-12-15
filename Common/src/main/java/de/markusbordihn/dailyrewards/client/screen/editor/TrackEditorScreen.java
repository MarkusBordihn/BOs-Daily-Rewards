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

package de.markusbordihn.dailyrewards.client.screen.editor;

import com.mojang.blaze3d.platform.InputConstants;
import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.client.ClientNetworkHandler;
import de.markusbordihn.dailyrewards.client.TrackEditorData.EditorDay;
import de.markusbordihn.dailyrewards.client.TrackEditorData.EditorEntry;
import de.markusbordihn.dailyrewards.client.TrackEditorData.TrackInfo;
import de.markusbordihn.dailyrewards.client.TrackEditorData;
import de.markusbordihn.dailyrewards.client.screen.GuiSprites;
import de.markusbordihn.dailyrewards.client.screen.RewardScreen;
import de.markusbordihn.dailyrewards.client.screen.ScreenInput;
import de.markusbordihn.dailyrewards.client.screen.TextClipping;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.data.rewards.RewardType;
import de.markusbordihn.dailyrewards.data.track.TrackType;
import de.markusbordihn.dailyrewards.network.message.server.EditTrackDayMessage;
import de.markusbordihn.dailyrewards.rewards.RewardItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class TrackEditorScreen extends Screen {

  private static final String EDITOR_PREFIX = Constants.TEXT_PREFIX + "editor.";
  private static final int PANEL_WIDTH = 362;
  private static final int PANEL_HEIGHT = 226;
  private static final int SLOT_SIZE = 18;
  private static final int TRACK_LIST_X = 6;
  private static final int TRACK_LIST_Y = 22;
  private static final int TRACK_LIST_WIDTH = 106;
  private static final int TRACK_ROW_HEIGHT = 20;
  private static final int VISIBLE_TRACK_ROWS = 5;
  private static final int GRID_X = 120;
  private static final int GRID_Y = 22;
  private static final int GRID_COLUMNS = 7;
  private static final int GRID_ROWS = 5;
  private static final int CELL_SIZE = 20;
  private static final int DETAIL_X = 268;
  private static final int DETAIL_WIDTH = 86;
  private static final int ENTRY_X = 275;
  private static final int ENTRY_Y = 22;
  private static final int ENTRY_COLUMNS = 4;
  private static final int ENTRY_ROWS = 3;
  private static final int INFO_Y = 128;
  private static final int INFO_MAX_WIDTH = PANEL_WIDTH - 12;
  private static final int INVENTORY_X = 100;
  private static final int INVENTORY_Y = 142;
  private static final int HOTBAR_Y = 200;
  private static final int SHIFT_COUNT_STEP = 10;

  private static final int COLOR_PANEL = 0xFFC6C6C6;
  private static final int COLOR_PANEL_LIGHT = 0xFFFFFFFF;
  private static final int COLOR_PANEL_DARK = 0xFF555555;
  private static final int COLOR_SLOT = 0xFF8B8B8B;
  private static final int COLOR_SLOT_SHADOW = 0xFF373737;
  private static final int COLOR_DAY_REPEAT = 0xFF7C8CA8;
  private static final int COLOR_DAY_FILL = 0xFFA8977A;
  private static final int COLOR_DAY_EMPTY = 0xFF5A5A5A;
  private static final int COLOR_SELECTED = 0xFFFFFFFF;
  private static final int COLOR_HOVER = 0x80FFFFFF;
  private static final int COLOR_DIMMED = 0x88606060;
  private static final int COLOR_TRACK_SELECTED = 0xFF9FB4D0;

  private TrackEditorData data;
  private int leftPos;
  private int topPos;
  private int trackScroll;
  private int selectedDay;
  private int selectedEntry;
  private Button enabledButton;
  private Button previousButton;
  private Button nextButton;
  private Button decreaseButton;
  private Button increaseButton;
  private Button rarityButton;
  private Button removeButton;
  private Button clearButton;

  private TrackEditorScreen(TrackEditorData data) {
    super(Component.translatable(EDITOR_PREFIX + "title"));
    this.data = data;
    this.selectedDay = data.firstDay();
    this.selectedEntry = this.firstEntryIndex();
    this.scrollToSelectedTrack();
  }

  public static void handleData(TrackEditorData data, boolean open) {
    Minecraft minecraft = Minecraft.getInstance();
    if (minecraft.gui.screen() instanceof TrackEditorScreen editorScreen) {
      editorScreen.update(data);
    } else if (open) {
      minecraft.gui.setScreen(new TrackEditorScreen(data));
    }
  }

  private void update(TrackEditorData newData) {
    boolean trackChanged = !newData.trackId().equals(this.data.trackId());
    this.data = newData;
    if (trackChanged || newData.day(this.selectedDay) == null) {
      this.selectedDay = newData.firstDay();
      this.selectedEntry = this.firstEntryIndex();
    } else {
      this.selectedEntry = Math.min(this.selectedEntry, this.selectedEntries().size() - 1);
      if (this.selectedEntry < 0) {
        this.selectedEntry = this.firstEntryIndex();
      }
    }
    if (trackChanged) {
      this.scrollToSelectedTrack();
    }
    this.updateButtons();
  }

  private int firstEntryIndex() {
    return this.selectedEntries().isEmpty() ? -1 : 0;
  }

  private void scrollToSelectedTrack() {
    int index = this.data.tracks().indexOf(this.data.selectedTrack());
    if (index < this.trackScroll) {
      this.trackScroll = Math.max(0, index);
    } else if (index >= this.trackScroll + VISIBLE_TRACK_ROWS) {
      this.trackScroll = index - VISIBLE_TRACK_ROWS + 1;
    }
  }

  @Override
  protected void init() {
    super.init();
    this.leftPos = (this.width - PANEL_WIDTH) / 2;
    this.topPos = Math.max(0, (this.height - PANEL_HEIGHT) / 2);

    this.enabledButton =
        this.addRenderableWidget(
            Button.builder(Component.empty(), button -> this.toggleEnabled())
                .bounds(this.leftPos + TRACK_LIST_X, this.topPos + 4, TRACK_LIST_WIDTH, 14)
                .tooltip(Tooltip.create(Component.translatable(EDITOR_PREFIX + "enabled.tooltip")))
                .build());
    this.previousButton =
        this.addRenderableWidget(
            Button.builder(Component.literal("<"), button -> this.changePage(-1))
                .bounds(this.leftPos + GRID_X, this.topPos + 4, 14, 14)
                .build());
    this.nextButton =
        this.addRenderableWidget(
            Button.builder(Component.literal(">"), button -> this.changePage(1))
                .bounds(
                    this.leftPos + GRID_X + GRID_COLUMNS * CELL_SIZE - 14, this.topPos + 4, 14, 14)
                .build());

    int detailX = this.leftPos + DETAIL_X;
    int countY = this.topPos + ENTRY_Y + ENTRY_ROWS * SLOT_SIZE + 2;
    Tooltip countTooltip = Tooltip.create(Component.translatable(EDITOR_PREFIX + "count.tooltip"));
    this.decreaseButton =
        this.addRenderableWidget(
            Button.builder(Component.literal("-"), button -> this.changeCount(-1))
                .bounds(detailX, countY, 14, 14)
                .tooltip(countTooltip)
                .build());
    this.increaseButton =
        this.addRenderableWidget(
            Button.builder(Component.literal("+"), button -> this.changeCount(1))
                .bounds(detailX + DETAIL_WIDTH - 14, countY, 14, 14)
                .tooltip(countTooltip)
                .build());
    this.rarityButton =
        this.addRenderableWidget(
            Button.builder(Component.empty(), button -> this.cycleRarity())
                .bounds(detailX, countY + 16, DETAIL_WIDTH, 14)
                .tooltip(Tooltip.create(Component.translatable(EDITOR_PREFIX + "rarity.tooltip")))
                .build());
    int halfWidth = (DETAIL_WIDTH - 2) / 2;
    this.removeButton =
        this.addRenderableWidget(
            Button.builder(
                    Component.translatable(EDITOR_PREFIX + "remove"), button -> this.removeEntry())
                .bounds(detailX, countY + 32, halfWidth, 14)
                .tooltip(Tooltip.create(Component.translatable(EDITOR_PREFIX + "remove.tooltip")))
                .build());
    this.clearButton =
        this.addRenderableWidget(
            Button.builder(
                    Component.translatable(EDITOR_PREFIX + "clear_day"), button -> this.clearDay())
                .bounds(detailX + DETAIL_WIDTH - halfWidth, countY + 32, halfWidth, 14)
                .tooltip(
                    Tooltip.create(Component.translatable(EDITOR_PREFIX + "clear_day.tooltip")))
                .build());
    this.updateButtons();
  }

  private void updateButtons() {
    if (this.enabledButton == null) {
      return;
    }

    TrackInfo track = this.data.selectedTrack();
    boolean enabled = track != null && track.enabled();
    this.enabledButton.active = track != null && !this.data.enforced();
    Component status =
        enabled
            ? Component.translatable(EDITOR_PREFIX + "enabled").withStyle(ChatFormatting.GREEN)
            : Component.translatable(EDITOR_PREFIX + "disabled").withStyle(ChatFormatting.RED);
    this.enabledButton.setMessage(
        Component.translatable(EDITOR_PREFIX + "track_status", status));

    boolean monthly = this.data.type() == TrackType.MONTHLY;
    this.previousButton.active = monthly || this.data.page() > 0;
    this.nextButton.active = monthly || this.data.page() < this.data.pages() - 1;
    this.previousButton.setTooltip(
        Tooltip.create(
            Component.translatable(EDITOR_PREFIX + (monthly ? "previous_month" : "previous_page"))));
    this.nextButton.setTooltip(
        Tooltip.create(
            Component.translatable(EDITOR_PREFIX + (monthly ? "next_month" : "next_page"))));

    EditorDay day = this.data.day(this.selectedDay);
    EditorEntry entry = this.selectedEntryOrNull();
    boolean dayEditable = !this.data.enforced() && day != null && day.isEditable();
    boolean itemEditable = dayEditable && entry != null && entry.type() == RewardType.ITEM;
    this.decreaseButton.active = itemEditable && entry.count() > 1;
    this.increaseButton.active = itemEditable;
    this.rarityButton.active = itemEditable;
    this.rarityButton.visible = entry != null;
    if (entry != null) {
      Component rarityName = rarityName(entry.rarity());
      Component rarityLabel = Component.translatable(EDITOR_PREFIX + "rarity", rarityName);
      this.rarityButton.setMessage(
          this.font.width(rarityLabel) <= DETAIL_WIDTH - 8 ? rarityLabel : rarityName);
    }
    this.removeButton.active = dayEditable && entry != null;
    this.clearButton.active = dayEditable && !day.entries().isEmpty();
  }

  private static Component rarityName(RewardRarity rarity) {
    return Component.translatable(Constants.TEXT_PREFIX + "rarity." + rarity.id())
        .withStyle(RewardItems.getRarityColor(rarity));
  }

  private List<EditorEntry> selectedEntries() {
    EditorDay day = this.data.day(this.selectedDay);
    return day == null ? List.of() : day.entries();
  }

  private EditorEntry selectedEntryOrNull() {
    List<EditorEntry> entries = this.selectedEntries();
    return this.selectedEntry >= 0 && this.selectedEntry < entries.size()
        ? entries.get(this.selectedEntry)
        : null;
  }

  private void toggleEnabled() {
    TrackInfo track = this.data.selectedTrack();
    if (track != null) {
      ClientNetworkHandler.setTrackEnabled(track.id(), !track.enabled(), this.data.revision());
    }
  }

  private void changePage(int direction) {
    if (this.data.type() == TrackType.MONTHLY) {
      int month = Math.floorMod(this.data.month() - 1 + direction, 12) + 1;
      ClientNetworkHandler.openTrackEditor(this.data.trackId(), month, 0);
      return;
    }

    int page = Math.max(0, Math.min(this.data.pages() - 1, this.data.page() + direction));
    ClientNetworkHandler.openTrackEditor(this.data.trackId(), this.data.month(), page);
  }

  private void changeCount(int direction) {
    EditorEntry entry = this.selectedEntryOrNull();
    if (entry == null) {
      return;
    }

    int step = Minecraft.getInstance().hasShiftDown() ? SHIFT_COUNT_STEP : 1;
    ClientNetworkHandler.editTrackDay(
        EditTrackDayMessage.setCount(
            this.data.trackId(),
            this.data.month(),
            this.selectedDay,
            this.selectedEntry,
            Math.max(1, entry.count() + direction * step),
            this.data.revision()));
  }

  private void cycleRarity() {
    EditorEntry entry = this.selectedEntryOrNull();
    if (entry == null) {
      return;
    }

    RewardRarity[] rarities = RewardRarity.values();
    ClientNetworkHandler.editTrackDay(
        EditTrackDayMessage.setRarity(
            this.data.trackId(),
            this.data.month(),
            this.selectedDay,
            this.selectedEntry,
            rarities[(entry.rarity().ordinal() + 1) % rarities.length],
            this.data.revision()));
  }

  private void removeEntry() {
    if (this.selectedEntryOrNull() == null) {
      return;
    }

    ClientNetworkHandler.editTrackDay(
        EditTrackDayMessage.removeEntry(
            this.data.trackId(),
            this.data.month(),
            this.selectedDay,
            this.selectedEntry,
            this.data.revision()));
  }

  private void clearDay() {
    ClientNetworkHandler.editTrackDay(
        EditTrackDayMessage.clearDay(
            this.data.trackId(), this.data.month(), this.selectedDay, this.data.revision()));
  }

  private void addFromInventory(int inventorySlot) {
    ClientNetworkHandler.editTrackDay(
        EditTrackDayMessage.addFromInventory(
            this.data.trackId(),
            this.data.month(),
            this.selectedDay,
            inventorySlot,
            this.data.revision()));
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }

  @Override
  public void removed() {
    super.removed();
    ClientNetworkHandler.closeTrackEditor();
  }

  @Override
  public void extractBackground(
      GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
    super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
    this.renderPanel(guiGraphics);
    this.renderHeader(guiGraphics);
    this.renderTrackList(guiGraphics, mouseX, mouseY);
    this.renderDayGrid(guiGraphics, mouseX, mouseY);
    this.renderEntries(guiGraphics, mouseX, mouseY);
    this.renderInfoLine(guiGraphics);
    this.renderInventory(guiGraphics, mouseX, mouseY);
  }

  @Override
  public void extractRenderState(
      GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
    super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
    this.renderTooltips(guiGraphics, mouseX, mouseY);
  }

  private void renderPanel(GuiGraphicsExtractor guiGraphics) {
    int right = this.leftPos + PANEL_WIDTH;
    int bottom = this.topPos + PANEL_HEIGHT;
    guiGraphics.fill(this.leftPos, this.topPos, right, bottom, COLOR_PANEL_DARK);
    guiGraphics.fill(this.leftPos, this.topPos, right - 1, bottom - 1, COLOR_PANEL_LIGHT);
    guiGraphics.fill(this.leftPos + 1, this.topPos + 1, right - 1, bottom - 1, COLOR_PANEL);
  }

  private void renderHeader(GuiGraphicsExtractor guiGraphics) {
    Component label =
        this.data.type() == TrackType.MONTHLY
            ? Component.literal(RewardScreen.monthName(this.data.month()))
            : Component.translatable(
                EDITOR_PREFIX + "page", this.data.page() + 1, this.data.pages());
    guiGraphics.text(
        this.font,
        label,
        this.leftPos + GRID_X + (GRID_COLUMNS * CELL_SIZE - this.font.width(label)) / 2,
        this.topPos + 7,
        Constants.FONT_COLOR_DARK_GRAY,
        false);
    if (this.data.day(this.selectedDay) != null) {
      guiGraphics.text(
          this.font,
          Component.translatable(EDITOR_PREFIX + "day", this.selectedDay + 1),
          this.leftPos + DETAIL_X,
          this.topPos + 7,
          Constants.FONT_COLOR_DARK_GRAY,
          false);
    }
  }

  private void renderTrackList(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
    List<TrackInfo> tracks = this.data.tracks();
    int x = this.leftPos + TRACK_LIST_X;
    int y = this.topPos + TRACK_LIST_Y;
    guiGraphics.fill(
        x, y, x + TRACK_LIST_WIDTH, y + VISIBLE_TRACK_ROWS * TRACK_ROW_HEIGHT, COLOR_SLOT);
    for (int row = 0; row < VISIBLE_TRACK_ROWS; row++) {
      int index = this.trackScroll + row;
      if (index >= tracks.size()) {
        break;
      }
      TrackInfo track = tracks.get(index);
      int rowY = y + row * TRACK_ROW_HEIGHT;
      if (track.id().equals(this.data.trackId())) {
        guiGraphics.fill(
            x, rowY, x + TRACK_LIST_WIDTH, rowY + TRACK_ROW_HEIGHT, COLOR_TRACK_SELECTED);
      } else if (ScreenInput.isInside(
          mouseX, mouseY, x, rowY, TRACK_LIST_WIDTH, TRACK_ROW_HEIGHT)) {
        guiGraphics.fill(x, rowY, x + TRACK_LIST_WIDTH, rowY + TRACK_ROW_HEIGHT, COLOR_HOVER);
      }
      guiGraphics.item(track.icon(), x + 2, rowY + 2);
      guiGraphics.text(
          this.font,
          TextClipping.clip(this.font, track.title().getString(), TRACK_LIST_WIDTH - 22),
          x + 20,
          rowY + 6,
          track.enabled() ? Constants.FONT_COLOR_WHITE : Constants.FONT_COLOR_GRAY,
          track.enabled());
    }
  }

  private void renderDayGrid(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
    for (int cell = 0; cell < GRID_COLUMNS * GRID_ROWS; cell++) {
      int x = this.leftPos + GRID_X + (cell % GRID_COLUMNS) * CELL_SIZE;
      int y = this.topPos + GRID_Y + (cell / GRID_COLUMNS) * CELL_SIZE;
      EditorDay day = this.data.day(this.data.firstDay() + cell);
      if (day == null) {
        continue;
      }
      if (day.index() == this.selectedDay) {
        guiGraphics.fill(x, y, x + CELL_SIZE, y + CELL_SIZE, COLOR_SELECTED);
      }
      guiGraphics.fill(x + 1, y + 1, x + CELL_SIZE - 1, y + CELL_SIZE - 1, dayColor(day));
      if (!day.entries().isEmpty()) {
        this.renderEntry(
            guiGraphics,
            day.entries().get(0),
            x + 2,
            y + 2,
            day.source() == TrackEditorData.Source.FILL);
      }
      GuiSprites.number(guiGraphics, x + 2, y + 2, day.index() + 1, true);
      if (ScreenInput.isInside(mouseX, mouseY, x, y, CELL_SIZE, CELL_SIZE)) {
        guiGraphics.fill(x + 1, y + 1, x + CELL_SIZE - 1, y + CELL_SIZE - 1, COLOR_HOVER);
      }
    }
  }

  private static int dayColor(EditorDay day) {
    return switch (day.source()) {
      case SET -> COLOR_SLOT;
      case REPEAT -> COLOR_DAY_REPEAT;
      case FILL -> COLOR_DAY_FILL;
      case EMPTY -> COLOR_DAY_EMPTY;
    };
  }

  private void renderEntries(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
    if (this.data.day(this.selectedDay) == null) {
      return;
    }

    List<EditorEntry> entries = this.selectedEntries();
    for (int slot = 0; slot < ENTRY_COLUMNS * ENTRY_ROWS; slot++) {
      int x = this.leftPos + ENTRY_X + (slot % ENTRY_COLUMNS) * SLOT_SIZE;
      int y = this.topPos + ENTRY_Y + (slot / ENTRY_COLUMNS) * SLOT_SIZE;
      renderSlot(guiGraphics, x, y);
      if (slot == this.selectedEntry) {
        guiGraphics.fill(x + 1, y + 1, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, COLOR_TRACK_SELECTED);
      }
      if (slot < entries.size()) {
        EditorEntry entry = entries.get(slot);
        GuiSprites.rarityFrame(guiGraphics, x, y, entry.rarity());
        this.renderEntry(guiGraphics, entry, x + 1, y + 1, false);
      }
      this.renderHover(guiGraphics, mouseX, mouseY, x + 1, y + 1);
    }

    EditorEntry entry = this.selectedEntryOrNull();
    if (entry != null) {
      String count = String.valueOf(entry.count());
      guiGraphics.text(
          this.font,
          count,
          this.leftPos + DETAIL_X + (DETAIL_WIDTH - this.font.width(count)) / 2,
          this.decreaseButton.getY() + 3,
          Constants.FONT_COLOR_DARK_GRAY,
          false);
    }
  }

  private Component getInfoLine() {
    if (this.data.enforced()) {
      return Component.translatable(EDITOR_PREFIX + "enforced", this.data.source())
          .withStyle(ChatFormatting.DARK_RED);
    }
    if (this.data.shuffle()) {
      return Component.translatable(EDITOR_PREFIX + "shuffle");
    }
    return Component.translatable(EDITOR_PREFIX + "hint");
  }

  private boolean isInfoLineClipped() {
    return this.font.width(this.getInfoLine()) > INFO_MAX_WIDTH;
  }

  private void renderInfoLine(GuiGraphicsExtractor guiGraphics) {
    Component info = this.getInfoLine();
    String text = TextClipping.clip(this.font, info.getString(), INFO_MAX_WIDTH);
    guiGraphics.text(
        this.font,
        Component.literal(text).withStyle(info.getStyle()),
        this.leftPos + (PANEL_WIDTH - this.font.width(text)) / 2,
        this.topPos + INFO_Y,
        Constants.FONT_COLOR_DARK_GRAY,
        false);
  }

  private void renderInventory(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
    if (this.minecraft == null || this.minecraft.player == null) {
      return;
    }

    Inventory inventory = this.minecraft.player.getInventory();
    for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
      int x = this.leftPos + INVENTORY_X + inventorySlotX(slot);
      int y = this.topPos + inventorySlotY(slot);
      renderSlot(guiGraphics, x, y);
      ItemStack itemStack = inventory.getItem(slot);
      guiGraphics.item(itemStack, x + 1, y + 1);
      guiGraphics.itemDecorations(this.font, itemStack, x + 1, y + 1);
      this.renderHover(guiGraphics, mouseX, mouseY, x + 1, y + 1);
    }
  }

  private static int inventorySlotX(int slot) {
    return (slot % Inventory.getSelectionSize()) * SLOT_SIZE;
  }

  private static int inventorySlotY(int slot) {
    int row = slot / Inventory.getSelectionSize();
    return row == 0 ? HOTBAR_Y : INVENTORY_Y + (row - 1) * SLOT_SIZE;
  }

  private void renderEntry(
      GuiGraphicsExtractor guiGraphics, EditorEntry entry, int x, int y, boolean dimmed) {
    if (entry.item().isEmpty()) {
      GuiSprites.icon(guiGraphics, x, y, GuiSprites.ICON_NONE);
      return;
    }

    guiGraphics.item(entry.item(), x, y);
    guiGraphics.itemDecorations(
        this.font, entry.item(), x, y, entry.count() > 1 ? String.valueOf(entry.count()) : "");
    if (dimmed) {
      guiGraphics.fill(x, y, x + 16, y + 16, COLOR_DIMMED);
    }
  }

  private void renderHover(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, int x, int y) {
    if (!ScreenInput.isInside(mouseX, mouseY, x, y, 16, 16)) {
      return;
    }

    guiGraphics.fill(x, y, x + 16, y + 16, COLOR_HOVER);
  }

  private static void renderSlot(GuiGraphicsExtractor guiGraphics, int x, int y) {
    guiGraphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, COLOR_SLOT_SHADOW);
    guiGraphics.fill(x + 1, y + 1, x + SLOT_SIZE, y + SLOT_SIZE, COLOR_PANEL_LIGHT);
    guiGraphics.fill(x + 1, y + 1, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, COLOR_SLOT);
  }

  private void renderTooltips(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
    if (this.isOverClippedInfoLine(mouseX, mouseY)) {
      guiGraphics.setTooltipForNextFrame(
          this.font, this.font.split(this.getInfoLine(), INFO_MAX_WIDTH), mouseX, mouseY);
      return;
    }

    List<Component> lines = this.getHoveredTooltip(mouseX, mouseY);
    if (!lines.isEmpty()) {
      guiGraphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
      return;
    }

    this.renderInventoryTooltip(guiGraphics, mouseX, mouseY);
  }

  private boolean isOverClippedInfoLine(int mouseX, int mouseY) {
    return this.isInfoLineClipped()
        && ScreenInput.isInside(
            mouseX,
            mouseY,
            this.leftPos + 6,
            this.topPos + INFO_Y,
            INFO_MAX_WIDTH,
            this.font.lineHeight);
  }

  private List<Component> getHoveredTooltip(int mouseX, int mouseY) {
    int trackIndex = this.getTrackIndexAt(mouseX, mouseY);
    if (trackIndex >= 0) {
      return getTrackTooltip(this.data.tracks().get(trackIndex));
    }

    EditorDay day = this.getDayAt(mouseX, mouseY);
    if (day != null) {
      return getDayTooltip(day);
    }

    int entryIndex = this.getEntryIndexAt(mouseX, mouseY);
    List<EditorEntry> entries = this.selectedEntries();
    if (entryIndex >= 0 && entryIndex < entries.size()) {
      return getEntryTooltip(entries.get(entryIndex));
    }
    return List.of();
  }

  private static List<Component> getTrackTooltip(TrackInfo track) {
    List<Component> lines = new ArrayList<>();
    lines.add(track.title());
    lines.add(
        Component.translatable(EDITOR_PREFIX + (track.enabled() ? "enabled" : "disabled"))
            .withStyle(ChatFormatting.GRAY));
    if (track.enforced()) {
      lines.add(
          Component.translatable(EDITOR_PREFIX + "read_only").withStyle(ChatFormatting.DARK_RED));
    }
    return lines;
  }

  private static List<Component> getDayTooltip(EditorDay day) {
    List<Component> lines = new ArrayList<>();
    lines.add(Component.translatable(EDITOR_PREFIX + "day", day.index() + 1));
    lines.add(
        Component.translatable(EDITOR_PREFIX + "source." + day.source().id())
            .withStyle(ChatFormatting.GRAY));
    for (EditorEntry entry : day.entries()) {
      lines.addAll(entry.lines());
    }
    return lines;
  }

  private static List<Component> getEntryTooltip(EditorEntry entry) {
    List<Component> lines = new ArrayList<>(entry.lines());
    if (entry.type() != RewardType.ITEM) {
      lines.add(Component.translatable(EDITOR_PREFIX + "read_only").withStyle(ChatFormatting.GRAY));
    }
    return lines;
  }

  private void renderInventoryTooltip(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
    int inventorySlot = this.getInventorySlotAt(mouseX, mouseY);
    if (inventorySlot < 0 || this.minecraft == null || this.minecraft.player == null) {
      return;
    }

    ItemStack itemStack = this.minecraft.player.getInventory().getItem(inventorySlot);
    if (!itemStack.isEmpty()) {
      guiGraphics.setTooltipForNextFrame(this.font, itemStack, mouseX, mouseY);
    }
  }

  @Override
  public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
    double mouseX = event.x();
    double mouseY = event.y();
    int button = event.button();
    if (button != InputConstants.MOUSE_BUTTON_LEFT) {
      return super.mouseClicked(event, doubleClick);
    }

    int trackIndex = this.getTrackIndexAt(mouseX, mouseY);
    if (trackIndex >= 0) {
      TrackInfo track = this.data.tracks().get(trackIndex);
      if (!track.id().equals(this.data.trackId())) {
        ScreenInput.playClick();
        ClientNetworkHandler.openTrackEditor(track.id(), this.data.month(), 0);
      }
      return true;
    }

    EditorDay day = this.getDayAt(mouseX, mouseY);
    if (day != null) {
      ScreenInput.playClick();
      this.selectedDay = day.index();
      this.selectedEntry = this.firstEntryIndex();
      this.updateButtons();
      return true;
    }

    int entryIndex = this.getEntryIndexAt(mouseX, mouseY);
    if (entryIndex >= 0 && entryIndex < this.selectedEntries().size()) {
      ScreenInput.playClick();
      this.selectedEntry = entryIndex;
      this.updateButtons();
      return true;
    }

    int inventorySlot = this.getInventorySlotAt(mouseX, mouseY);
    if (inventorySlot >= 0) {
      if (this.canAddFromInventory(inventorySlot)) {
        ScreenInput.playClick();
        this.addFromInventory(inventorySlot);
      }
      return true;
    }
    return super.mouseClicked(event, doubleClick);
  }

  private boolean canAddFromInventory(int inventorySlot) {
    return !this.data.enforced()
        && this.data.day(this.selectedDay) != null
        && this.minecraft != null
        && this.minecraft.player != null
        && !this.minecraft.player.getInventory().getItem(inventorySlot).isEmpty();
  }

  @Override
  public boolean mouseScrolled(
      double mouseX, double mouseY, double scrollX, double scrollY) {
    if (this.isOverTrackList(mouseX, mouseY)) {
      int maxScroll = Math.max(0, this.data.tracks().size() - VISIBLE_TRACK_ROWS);
      this.trackScroll =
          Math.max(0, Math.min(maxScroll, this.trackScroll - (int) Math.signum(scrollY)));
      return true;
    }
    return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
  }

  private boolean isOverTrackList(double mouseX, double mouseY) {
    return ScreenInput.isInside(
        mouseX,
        mouseY,
        this.leftPos + TRACK_LIST_X,
        this.topPos + TRACK_LIST_Y,
        TRACK_LIST_WIDTH,
        VISIBLE_TRACK_ROWS * TRACK_ROW_HEIGHT);
  }

  private int getTrackIndexAt(double mouseX, double mouseY) {
    if (!this.isOverTrackList(mouseX, mouseY)) {
      return -1;
    }

    int index = this.trackScroll + ((int) mouseY - this.topPos - TRACK_LIST_Y) / TRACK_ROW_HEIGHT;
    return index < this.data.tracks().size() ? index : -1;
  }

  private EditorDay getDayAt(double mouseX, double mouseY) {
    int x = this.leftPos + GRID_X;
    int y = this.topPos + GRID_Y;
    if (!ScreenInput.isInside(
        mouseX, mouseY, x, y, GRID_COLUMNS * CELL_SIZE, GRID_ROWS * CELL_SIZE)) {
      return null;
    }

    int column = ((int) mouseX - x) / CELL_SIZE;
    int row = ((int) mouseY - y) / CELL_SIZE;
    return this.data.day(this.data.firstDay() + row * GRID_COLUMNS + column);
  }

  private int getEntryIndexAt(double mouseX, double mouseY) {
    int x = this.leftPos + ENTRY_X;
    int y = this.topPos + ENTRY_Y;
    if (this.data.day(this.selectedDay) == null
        || !ScreenInput.isInside(
            mouseX, mouseY, x, y, ENTRY_COLUMNS * SLOT_SIZE, ENTRY_ROWS * SLOT_SIZE)) {
      return -1;
    }

    return (((int) mouseY - y) / SLOT_SIZE) * ENTRY_COLUMNS + ((int) mouseX - x) / SLOT_SIZE;
  }

  private int getInventorySlotAt(double mouseX, double mouseY) {
    for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
      int x = this.leftPos + INVENTORY_X + inventorySlotX(slot);
      int y = this.topPos + inventorySlotY(slot);
      if (ScreenInput.isInside(mouseX, mouseY, x, y, SLOT_SIZE, SLOT_SIZE)) {
        return slot;
      }
    }
    return -1;
  }
}
