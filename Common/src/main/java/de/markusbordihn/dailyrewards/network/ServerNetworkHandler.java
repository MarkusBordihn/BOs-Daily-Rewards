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

package de.markusbordihn.dailyrewards.network;

import de.markusbordihn.dailyrewards.config.DailyRewardsConfig;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.core.TrackLogic;
import de.markusbordihn.dailyrewards.data.config.ClassicView;
import de.markusbordihn.dailyrewards.data.player.PlayerProfile;
import de.markusbordihn.dailyrewards.data.rewards.PendingReward;
import de.markusbordihn.dailyrewards.data.track.DayState;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import de.markusbordihn.dailyrewards.data.track.TrackType;
import de.markusbordihn.dailyrewards.network.message.client.RewardDataMessage;
import de.markusbordihn.dailyrewards.network.message.client.RewardToastMessage;
import de.markusbordihn.dailyrewards.rewards.Messages;
import de.markusbordihn.dailyrewards.rewards.RewardItems;
import de.markusbordihn.dailyrewards.rewards.RewardManager.GrantedReward;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import de.markusbordihn.dailyrewards.rewards.TrackRegistry;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public class ServerNetworkHandler {

  private ServerNetworkHandler() {}

  public static void sendRewardData(
      ServerPlayer serverPlayer, PlayerProfile profile, boolean open, String selectedTrack) {
    sendRewardData(serverPlayer, profile, open, selectedTrack, null);
  }

  public static void sendRewardData(
      ServerPlayer serverPlayer,
      PlayerProfile profile,
      boolean open,
      String selectedTrack,
      ScreenStyle testStyle) {
    sendRewardData(serverPlayer, profile, open, selectedTrack, testStyle, null);
  }

  public static void sendRewardData(
      ServerPlayer serverPlayer,
      PlayerProfile profile,
      boolean open,
      String selectedTrack,
      ScreenStyle testStyle,
      ClassicView testView) {
    NetworkHandlerManager.sendMessageToPlayer(
        new RewardDataMessage(
            createRewardData(serverPlayer, profile, open, selectedTrack, testStyle, testView)),
        serverPlayer);
  }

  public static CompoundTag createRewardData(
      ServerPlayer serverPlayer,
      PlayerProfile profile,
      boolean open,
      String selectedTrack,
      ScreenStyle testStyle,
      ClassicView testView) {
    CompoundTag payload = new CompoundTag();
    payload.putBoolean(NetworkMessages.KEY_OPEN, open);
    payload.putString(NetworkMessages.KEY_TRACK, selectedTrack == null ? "" : selectedTrack);
    payload.putBoolean(
        NetworkMessages.KEY_ALLOW_SWITCH, DailyRewardsConfig.allowPlayerScreenSwitch);
    ScreenStyle forcedStyle = DailyRewardsConfig.getForcedScreen();
    payload.putString(
        NetworkMessages.KEY_FORCED_STYLE, forcedStyle == null ? "" : forcedStyle.id());
    payload.putString(NetworkMessages.KEY_TEST_STYLE, testStyle == null ? "" : testStyle.id());
    payload.putString(
        NetworkMessages.KEY_CLASSIC_VIEW,
        (testView != null ? testView : DailyRewardsConfig.getClassicView()).id());
    payload.putString(NetworkMessages.KEY_DATE_FORMAT, DailyRewardsConfig.getDateFormat().id());
    ScreenStyle overrideStyle = testStyle != null ? testStyle : forcedStyle;
    HolderLookup.Provider registries = serverPlayer.registryAccess();

    LocalDate today = RewardManager.today();
    ListTag tracks = new ListTag();
    ListTag older = new ListTag();
    for (TrackDefinition track : TrackRegistry.getTracks()) {
      TrackState state = TrackLogic.rollover(track, profile.trackState(track.id()), today);
      List<RewardDay> plan =
          TrackLogic.plan(
              track,
              today,
              RewardManager.getSeed(),
              TrackLogic.unlockedDays(track, state, today));
      List<DayState> dayStates = TrackLogic.dayStates(track, state, today, plan);
      if (track.enabled()
          && RewardManager.isEligible(serverPlayer, track, today)
          && !TrackLogic.isHiddenAsCompleted(track, state, today)) {
        tracks.add(
            buildTrack(track, state, plan, dayStates, profile, today, overrideStyle, registries));
      }

      addOlderRewards(older, track, state, dayStates, today, registries);
    }
    addRewardsOfRemovedTracks(older, profile, registries);
    payload.put(NetworkMessages.KEY_TRACKS, tracks);
    payload.put(NetworkMessages.KEY_OLDER, older);
    return payload;
  }

  private static void addOlderRewards(
      ListTag older,
      TrackDefinition track,
      TrackState state,
      List<DayState> dayStates,
      LocalDate today,
      HolderLookup.Provider registries) {
    Set<PendingReward> milestonesInGrid =
        IntStream.range(0, dayStates.size())
            .filter(index -> dayStates.get(index) == DayState.CLAIMABLE)
            .mapToObj(index -> TrackLogic.findMilestonePending(track, state, index, today))
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
    for (PendingReward pendingReward : state.pending()) {
      boolean visibleInGrid =
          milestonesInGrid.contains(pendingReward)
              || (pendingReward.period().equals(state.periodKey())
                  && pendingReward.day() >= 0
                  && pendingReward.day() < dayStates.size()
                  && dayStates.get(pendingReward.day()) == DayState.CLAIMABLE);
      if (!visibleInGrid) {
        older.add(createOlderRewardTag(track.id(), pendingReward, registries));
      }
    }
  }

  // Rewards of tracks which do not exist anymore (removed track, 5.x import into a track which
  // is not installed) stay claimable with "claim all".
  private static void addRewardsOfRemovedTracks(
      ListTag older, PlayerProfile profile, HolderLookup.Provider registries) {
    for (Map.Entry<String, TrackState> entry : profile.tracks().entrySet()) {
      if (TrackRegistry.contains(entry.getKey())) {
        continue;
      }
      for (PendingReward pendingReward : entry.getValue().pending()) {
        older.add(createOlderRewardTag(entry.getKey(), pendingReward, registries));
      }
    }
  }

  private static CompoundTag createOlderRewardTag(
      String trackId, PendingReward pendingReward, HolderLookup.Provider registries) {
    RewardDay pendingDay = new RewardDay(pendingReward.entries());
    CompoundTag compoundTag = new CompoundTag();
    compoundTag.putString("Track", trackId);
    compoundTag.putString("Period", pendingReward.period());
    compoundTag.putInt("Day", pendingReward.day());
    compoundTag.put(
        "Item",
        NetworkMessages.saveItemStack(
            RewardItems.toDisplayStack(pendingDay.displayEntry(), registries), registries));
    compoundTag.put("Lines", describe(pendingReward.entries(), registries));
    return compoundTag;
  }

  private static CompoundTag buildTrack(
      TrackDefinition track,
      TrackState state,
      List<RewardDay> plan,
      List<DayState> dayStates,
      PlayerProfile profile,
      LocalDate today,
      ScreenStyle overrideStyle,
      HolderLookup.Provider registries) {

    CompoundTag tag = new CompoundTag();
    tag.putString("Id", track.id());
    tag.putString("Title", NetworkMessages.componentToJson(Messages.trackTitle(track), registries));
    tag.put("Icon", NetworkMessages.saveItemStack(trackIcon(track, registries), registries));
    tag.putString("Type", track.type().id());
    tag.putString("Style", track.display().screen().id());
    if (track.display().banner() != null) {
      tag.putString("Banner", track.display().banner());
    }
    if (track.display().theme() != null) {
      tag.putString("Theme", track.display().theme());
    }
    tag.putBoolean("ShuffleDoors", track.display().shuffleDoors());
    tag.putString("Missed", track.missedDays().id());
    tag.putInt("Progress", TrackLogic.progress(track, state, today));
    tag.putInt("Length", plan.size());
    tag.putInt("Streak", TrackLogic.isStreakBroken(track, state, today) ? 0 : state.streak());
    tag.putInt("Best", state.bestStreak());
    tag.putInt("Total", state.totalDays());
    tag.putInt("Cycles", state.cycles());
    tag.putInt("Today", TrackLogic.calendarIndex(track, today));
    tag.putInt("Year", today.getYear());
    tag.putInt("Month", today.getMonthValue());
    tag.putInt("DayOfMonth", today.getDayOfMonth());
    tag.putInt("FirstWeekday", today.withDayOfMonth(1).getDayOfWeek().getValue());
    tag.putLong(
        "SecondsNext", RewardManager.getSecondsUntilNextReward(track, state, profile, today));
    tag.putInt("OnlineMinutes", RewardManager.getOnlineMinutes(track));
    if (track.eventWindow() != null && track.eventWindow().contains(today)) {
      tag.putString("EventStart", track.eventWindow().getStartDate(today).toString());
      tag.putString("EventEnd", track.eventWindow().getEndDate(today).toString());
    }
    tag.put("Days", buildDays(track, state, plan, dayStates, today, overrideStyle, registries));
    return tag;
  }

  private static ListTag buildDays(
      TrackDefinition track,
      TrackState state,
      List<RewardDay> plan,
      List<DayState> dayStates,
      LocalDate today,
      ScreenStyle overrideStyle,
      HolderLookup.Provider registries) {
    boolean showsAdventDoors =
        track.display().screen() == ScreenStyle.ADVENT || overrideStyle == ScreenStyle.ADVENT;
    boolean hidesUngrantedRewards = showsAdventDoors || !track.preview();
    ListTag days = new ListTag();
    for (int index = 0; index < plan.size(); index++) {
      DayState dayState = dayStates.get(index);
      CompoundTag dayTag = new CompoundTag();
      dayTag.putString("State", dayState.id());
      PendingReward pendingReward =
          dayState == DayState.CLAIMABLE
              ? TrackLogic.findPending(state, state.periodKey(), index)
              : null;
      List<RewardEntry> entries =
          pendingReward != null ? pendingReward.entries() : plan.get(index).entries();
      RewardEntry displayEntry = new RewardDay(entries).displayEntry();
      boolean granted = dayState.isPast();
      if (granted || !hidesUngrantedRewards) {
        dayTag.put(
            "Item",
            NetworkMessages.saveItemStack(
                RewardItems.toDisplayStack(displayEntry, registries), registries));
        dayTag.putString("Rarity", displayEntry.rarity().id());
        dayTag.put("Lines", describe(entries, registries));
      } else if (showsAdventDoors && displayEntry.rarity().compareTo(RewardRarity.RARE) >= 0) {
        dayTag.putBoolean("Special", true);
      }
      Integer milestone = TrackLogic.milestoneAtDay(track, state, index, today);
      if (milestone != null) {
        dayTag.putInt("Milestone", milestone);
        if (dayState == DayState.CLAIMABLE
            && TrackLogic.findMilestonePending(track, state, index, today) != null) {
          dayTag.putBoolean("MilestoneReady", true);
        }
      }
      days.add(dayTag);
    }
    return days;
  }

  public static ItemStack trackIcon(TrackDefinition track, HolderLookup.Provider registries) {
    String icon =
        track.display().icon() != null ? track.display().icon() : defaultIcon(track.type());
    return RewardItems.toDisplayStack(RewardEntry.item(icon, 1), registries);
  }

  private static String defaultIcon(TrackType type) {
    return switch (type) {
      case MONTHLY -> "minecraft:chest";
      case WEEKLY -> "minecraft:clock";
      case STREAK -> "minecraft:blaze_powder";
      case EVENT -> "minecraft:cake";
      case ONCE -> "minecraft:barrel";
    };
  }

  public static ListTag describe(List<RewardEntry> entries, HolderLookup.Provider registries) {
    ListTag lines = new ListTag();
    for (Component line : RewardItems.describe(entries, registries)) {
      lines.add(StringTag.valueOf(NetworkMessages.componentToJson(line, registries)));
    }
    return lines;
  }

  public static void sendToasts(ServerPlayer serverPlayer, List<GrantedReward> grantedRewards) {
    List<GrantedReward> dailyRewards = new ArrayList<>();
    for (GrantedReward grantedReward : grantedRewards) {
      if (grantedReward.result().milestone() != null) {
        sendToast(serverPlayer, List.of(grantedReward));
      } else {
        dailyRewards.add(grantedReward);
      }
    }
    if (!dailyRewards.isEmpty()) {
      sendToast(serverPlayer, dailyRewards);
    }
  }

  private static void sendToast(ServerPlayer serverPlayer, List<GrantedReward> grantedRewards) {
    TrackLogic.GrantResult highlight =
        grantedRewards.stream()
            .map(GrantedReward::result)
            .reduce(
                BinaryOperator.maxBy(
                    Comparator.comparing(result -> result.day().displayEntry().rarity())))
            .orElseThrow();
    HolderLookup.Provider registries = serverPlayer.registryAccess();
    NetworkHandlerManager.sendMessageToPlayer(
        new RewardToastMessage(
            grantedRewards.stream()
                .map(grantedReward -> Messages.trackTitle(grantedReward.track()))
                .map(title -> NetworkMessages.componentToJson(title, registries))
                .toList(),
            highlight.dayIndex(),
            RewardItems.toDisplayStack(highlight.day().displayEntry(), registries),
            highlight.day().displayEntry().rarity(),
            highlight.milestone() != null),
        serverPlayer);
  }
}
