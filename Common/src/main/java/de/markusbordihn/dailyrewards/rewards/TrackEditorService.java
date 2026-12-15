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

package de.markusbordihn.dailyrewards.rewards;

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.core.TrackEditor;
import de.markusbordihn.dailyrewards.core.TrackLogic;
import de.markusbordihn.dailyrewards.core.TrackSources;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.rewards.RewardType;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackType;
import de.markusbordihn.dailyrewards.network.NetworkHandlerManager;
import de.markusbordihn.dailyrewards.network.NetworkMessages;
import de.markusbordihn.dailyrewards.network.ServerNetworkHandler;
import de.markusbordihn.dailyrewards.network.message.client.TrackEditorDataMessage;
import de.markusbordihn.dailyrewards.network.message.server.EditTrackDayMessage;
import de.markusbordihn.dailyrewards.rewards.PlayerSessions.EditorView;
import java.time.LocalDate;
import java.time.Month;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class TrackEditorService {

  public static final int DAYS_PER_PAGE = 35;
  public static final int MAX_ENTRIES_PER_DAY = 12;
  public static final int MAX_COUNT = 9999;

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private TrackEditorService() {}

  public static boolean canEdit(ServerPlayer serverPlayer) {
    return RewardManager.isRunning() && CommandPermissionLevels.LEVEL_ADMINS.check(serverPlayer.permissions());
  }

  public static void open(ServerPlayer serverPlayer, String trackId, int month, int page) {
    if (!checkPermission(serverPlayer)) {
      return;
    }

    if (!PlayerSessions.hasClientMod(serverPlayer.getUUID())) {
      sendError(
          serverPlayer,
          Messages.translate(
              "editor.client_mod", "The track editor needs Daily Rewards on the client."));
      return;
    }

    EditorView view = resolveView(trackId, month, page);
    if (view == null) {
      sendError(
          serverPlayer, Messages.translate("editor.no_tracks", "There are no tracks to edit."));
      return;
    }

    PlayerSessions.setOpenEditor(serverPlayer.getUUID(), view);
    sendData(serverPlayer, view, true);
  }

  public static void close(ServerPlayer serverPlayer) {
    PlayerSessions.setOpenEditor(serverPlayer.getUUID(), null);
  }

  public static void handleEdit(ServerPlayer serverPlayer, EditTrackDayMessage message) {
    TrackDefinition track = checkTrack(serverPlayer, message.trackId(), message.revision());
    if (track == null) {
      return;
    }

    if (message.month() < 1
        || message.month() > 12
        || message.dayIndex() < 0
        || message.dayIndex() >= dayCount(track, message.month())) {
      sendError(serverPlayer, Messages.translate("editor.invalid_day", "This day does not exist."));
      return;
    }

    UnaryOperator<TrackDefinition> change = createChange(serverPlayer, track, message);
    if (change != null) {
      applyChange(serverPlayer, track.id(), change);
    }
  }

  public static void setEnabled(
      ServerPlayer serverPlayer, String trackId, boolean enabled, String revision) {
    TrackDefinition track = checkTrack(serverPlayer, trackId, revision);
    if (track != null) {
      applyChange(
          serverPlayer, track.id(), current -> current.withEnabled(enabled));
    }
  }

  public static void syncOpenEditors(MinecraftServer server) {
    for (Map.Entry<UUID, EditorView> openEditor : PlayerSessions.getOpenEditors().entrySet()) {
      ServerPlayer serverPlayer = server.getPlayerList().getPlayer(openEditor.getKey());
      EditorView openView = openEditor.getValue();
      EditorView view =
          serverPlayer != null && canEdit(serverPlayer)
              ? resolveView(openView.trackId(), openView.month(), openView.page())
              : null;
      PlayerSessions.setOpenEditor(openEditor.getKey(), view);
      if (view != null) {
        sendData(serverPlayer, view, false);
      }
    }
  }

  public static int dayCount(TrackDefinition track, int month) {
    int baseSize = TrackLogic.baseRewards(track, month).size();
    int dayCount =
        switch (track.type()) {
          case MONTHLY -> Month.of(month).maxLength();
          case WEEKLY -> 7;
          case EVENT ->
              track.eventWindow() == null
                  ? baseSize + 1
                  : Math.max(track.eventWindow().maxLength(), baseSize);
          case STREAK, ONCE -> Math.max(track.rewards().cycleLength(), baseSize) + 1;
        };
    return Math.min(dayCount, TrackDefinition.MAX_DAYS);
  }

  public static String revision(TrackDefinition track) {
    return TrackSources.hash(track.toJson());
  }

  private static UnaryOperator<TrackDefinition> createChange(
      ServerPlayer serverPlayer, TrackDefinition track, EditTrackDayMessage message) {
    int month = message.month();
    int dayIndex = message.dayIndex();
    int entryIndex = message.entryIndex();
    return switch (message.operation()) {
      case ADD_FROM_INVENTORY -> {
        RewardEntry entry = inventoryEntry(serverPlayer, message.inventorySlot());
        if (entry == null) {
          sendError(serverPlayer, Messages.translate("editor.no_item", "This slot is empty."));
          yield null;
        }
        TrackDefinition changed = TrackEditor.addOrMergeEntry(track, month, dayIndex, entry);
        if (TrackEditor.baseDay(changed, month, dayIndex).entries().size()
            > MAX_ENTRIES_PER_DAY) {
          sendError(
              serverPlayer,
              Messages.translate(
                  "editor.day_full",
                  "A day can hold at most %1$s rewards.",
                  MAX_ENTRIES_PER_DAY));
          yield null;
        }
        yield current -> TrackEditor.addOrMergeEntry(current, month, dayIndex, entry);
      }
      case SET_COUNT -> {
        RewardEntry entry = itemEntry(serverPlayer, track, month, dayIndex, entryIndex);
        int count = Math.clamp(message.count(), 1, MAX_COUNT);
        yield entry == null
            ? null
            : current ->
                TrackEditor.replaceEntry(
                    current, month, dayIndex, entryIndex, entry.withCount(count));
      }
      case SET_RARITY -> {
        RewardEntry entry = itemEntry(serverPlayer, track, month, dayIndex, entryIndex);
        yield entry == null
            ? null
            : current ->
                TrackEditor.replaceEntry(
                    current, month, dayIndex, entryIndex, entry.withRarity(message.rarity()));
      }
      case REMOVE_ENTRY -> current -> TrackEditor.removeEntry(current, month, dayIndex, entryIndex);
      case CLEAR_DAY -> current -> TrackEditor.setDay(current, month, dayIndex, RewardDay.EMPTY);
    };
  }

  private static RewardEntry inventoryEntry(ServerPlayer serverPlayer, int inventorySlot) {
    if (inventorySlot < 0 || inventorySlot >= Inventory.INVENTORY_SIZE) {
      return null;
    }
    return RewardItems.fromItemStack(
        serverPlayer.getInventory().getItem(inventorySlot), serverPlayer.registryAccess());
  }

  private static RewardEntry itemEntry(
      ServerPlayer serverPlayer, TrackDefinition track, int month, int dayIndex, int entryIndex) {
    List<RewardEntry> entries = TrackEditor.baseDay(track, month, dayIndex).entries();
    if (entryIndex < 0
        || entryIndex >= entries.size()
        || entries.get(entryIndex).type() != RewardType.ITEM) {
      sendError(
          serverPlayer,
          Messages.translate(
              "editor.not_editable", "Only item rewards can be changed in the editor."));
      return null;
    }
    return entries.get(entryIndex);
  }

  private static TrackDefinition checkTrack(
      ServerPlayer serverPlayer, String trackId, String revision) {
    if (!checkPermission(serverPlayer)) {
      return null;
    }

    TrackDefinition track = TrackRegistry.get(trackId);
    if (track == null) {
      sendError(serverPlayer, Messages.unknownTrack(trackId));
      refresh(serverPlayer);
      return null;
    }

    if (!revision(track).equals(revision)) {
      sendError(
          serverPlayer,
          Messages.translate(
              "editor.outdated", "The track was changed in the meantime, please try again."));
      refresh(serverPlayer);
      return null;
    }
    return track;
  }

  private static boolean checkPermission(ServerPlayer serverPlayer) {
    if (canEdit(serverPlayer)) {
      return true;
    }

    sendError(
        serverPlayer,
        Messages.translate("editor.no_permission", "You are not allowed to edit reward tracks."));
    return false;
  }

  private static void applyChange(
      ServerPlayer serverPlayer, String trackId, UnaryOperator<TrackDefinition> change) {
    Component error = TrackRegistry.editTrack(serverPlayer.level().getServer(), trackId, change);
    if (error != null) {
      sendError(serverPlayer, error);
      refresh(serverPlayer);
      return;
    }

    log.info(
        "{} {} changed track {} in the editor",
        Constants.LOG_ICON_NAME,
        serverPlayer.getGameProfile().name(),
        trackId);
    RewardManager.syncAllOpenScreens();
  }

  private static void refresh(ServerPlayer serverPlayer) {
    EditorView openView = PlayerSessions.getOpenEditor(serverPlayer.getUUID());
    if (openView == null) {
      return;
    }

    EditorView view = resolveView(openView.trackId(), openView.month(), openView.page());
    PlayerSessions.setOpenEditor(serverPlayer.getUUID(), view);
    if (view != null) {
      sendData(serverPlayer, view, false);
    }
  }

  private static EditorView resolveView(String trackId, int month, int page) {
    TrackDefinition track = TrackRegistry.get(trackId);
    if (track == null) {
      track = TrackRegistry.getFirst();
    }
    if (track == null) {
      return null;
    }

    int resolvedMonth = month >= 1 && month <= 12 ? month : RewardManager.today().getMonthValue();
    int pageCount = pageCount(dayCount(track, resolvedMonth));
    return new EditorView(track.id(), resolvedMonth, Math.clamp(page, 0, pageCount - 1));
  }

  private static int pageCount(int dayCount) {
    return Math.max(1, (dayCount + DAYS_PER_PAGE - 1) / DAYS_PER_PAGE);
  }

  private static void sendData(ServerPlayer serverPlayer, EditorView view, boolean open) {
    TrackDefinition track = TrackRegistry.get(view.trackId());
    int dayCount = dayCount(track, view.month());
    int firstDay = view.page() * DAYS_PER_PAGE;

    CompoundTag payload = new CompoundTag();
    payload.putBoolean(NetworkMessages.KEY_OPEN, open);
    payload.putString(NetworkMessages.KEY_TRACK, track.id());
    payload.putInt("Month", view.month());
    payload.putInt("Page", view.page());
    payload.putInt("Pages", pageCount(dayCount));
    payload.putInt("DayCount", dayCount);
    payload.putInt("FirstDay", firstDay);
    payload.putString("Type", track.type().id());
    payload.putBoolean("Shuffle", track.shuffle());
    payload.putBoolean("Enforced", TrackRegistry.isEnforced(track.id()));
    payload.putString("Source", TrackRegistry.getSource(track.id()));
    payload.putString("Revision", revision(track));
    HolderLookup.Provider registries = serverPlayer.registryAccess();
    payload.put(NetworkMessages.KEY_TRACKS, createTrackList(registries));
    payload.put(
        "Days",
        createDayList(
            track,
            view.month(),
            firstDay,
            Math.min(dayCount, firstDay + DAYS_PER_PAGE),
            registries));
    NetworkHandlerManager.sendMessageToPlayer(new TrackEditorDataMessage(payload), serverPlayer);
  }

  private static ListTag createTrackList(HolderLookup.Provider registries) {
    ListTag tracks = new ListTag();
    for (TrackDefinition track : TrackRegistry.getTracks()) {
      CompoundTag trackTag = new CompoundTag();
      trackTag.putString("Id", track.id());
      trackTag.putString(
          "Title", NetworkMessages.componentToJson(Messages.trackTitle(track), registries));
      trackTag.put(
          "Icon",
          NetworkMessages.saveItemStack(
              ServerNetworkHandler.trackIcon(track, registries), registries));
      trackTag.putBoolean("Enabled", track.enabled());
      trackTag.putBoolean("Enforced", TrackRegistry.isEnforced(track.id()));
      trackTag.putString("Type", track.type().id());
      tracks.add(trackTag);
    }
    return tracks;
  }

  private static ListTag createDayList(
      TrackDefinition track,
      int month,
      int firstDay,
      int endDay,
      HolderLookup.Provider registries) {
    List<RewardDay> base = TrackLogic.baseRewards(track, month);
    List<RewardDay> fillPreview =
        track.shuffle()
            ? List.of()
            : TrackLogic.plan(track, previewDate(track, month), RewardManager.getSeed());
    ListTag days = new ListTag();
    for (int dayIndex = firstDay; dayIndex < endDay; dayIndex++) {
      RewardDay baseDay = TrackEditor.baseDay(track, month, dayIndex);
      String source;
      List<RewardEntry> entries;
      if (!baseDay.isEmpty()) {
        source = dayIndex < base.size() ? "set" : "repeat";
        entries = baseDay.entries();
      } else if (dayIndex < fillPreview.size() && !fillPreview.get(dayIndex).isEmpty()) {
        source = "fill";
        entries = fillPreview.get(dayIndex).entries();
      } else {
        source = "empty";
        entries = List.of();
      }

      CompoundTag dayTag = new CompoundTag();
      dayTag.putString("Source", source);
      ListTag entryList = new ListTag();
      for (RewardEntry entry : entries) {
        entryList.add(createEntryTag(entry, registries));
      }
      dayTag.put("Entries", entryList);
      days.add(dayTag);
    }
    return days;
  }

  private static CompoundTag createEntryTag(RewardEntry entry, HolderLookup.Provider registries) {
    CompoundTag entryTag = new CompoundTag();
    entryTag.put(
        "Item",
        NetworkMessages.saveItemStack(RewardItems.toDisplayStack(entry, registries), registries));
    entryTag.putString("Type", entry.type().id());
    entryTag.putInt("Count", entry.count());
    entryTag.putString("Rarity", entry.rarity().id());
    entryTag.put("Lines", ServerNetworkHandler.describe(List.of(entry), registries));
    return entryTag;
  }

  private static LocalDate previewDate(TrackDefinition track, int month) {
    LocalDate today = RewardManager.today();
    return track.type() == TrackType.MONTHLY ? LocalDate.of(today.getYear(), month, 1) : today;
  }

  private static void sendError(ServerPlayer serverPlayer, Component message) {
    serverPlayer.sendSystemMessage(
        Messages.prefix().append(message.copy().withStyle(ChatFormatting.RED)));
  }
}
