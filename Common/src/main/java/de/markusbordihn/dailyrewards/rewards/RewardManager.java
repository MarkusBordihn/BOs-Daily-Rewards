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
import de.markusbordihn.dailyrewards.commands.Command;
import de.markusbordihn.dailyrewards.config.DailyRewardsConfig;
import de.markusbordihn.dailyrewards.core.JoinReminderSchedule;
import de.markusbordihn.dailyrewards.core.TrackLogic;
import de.markusbordihn.dailyrewards.core.storage.RewardSyntax;
import de.markusbordihn.dailyrewards.data.player.PlayerProfile;
import de.markusbordihn.dailyrewards.data.rewards.PendingReward;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import de.markusbordihn.dailyrewards.network.ServerNetworkHandler;
import de.markusbordihn.dailyrewards.saveddata.ItemStorage;
import de.markusbordihn.dailyrewards.saveddata.LegacyDataMigrator;
import de.markusbordihn.dailyrewards.saveddata.RewardSavedData;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class RewardManager {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final int TICKS_PER_SECOND = 20;
  private static final int JOIN_ACTION_DELAY_TICKS = 60;

  private static final Map<UUID, Integer> pendingJoinActions = new ConcurrentHashMap<>();
  private static MinecraftServer server;
  private static RewardSavedData data;
  private static int ticker = 0;
  private static Duration timeOffset = Duration.ZERO;

  private RewardManager() {}

  public record GrantedReward(TrackDefinition track, TrackLogic.GrantResult result) {}

  public static void handleServerStartedEvent(MinecraftServer minecraftServer) {
    log.info("{} Starting daily rewards on {} ...", Constants.LOG_ICON_NAME, minecraftServer);
    server = minecraftServer;
    RewardSyntax.setLegacyNbtConverter(ItemStorage::convertLegacyNbt);
    RewardSyntax.setMinecraft1211ComponentsConverter(
        (id, components) ->
            ItemStorage.convertMinecraft1211Components(
                id, components, minecraftServer.registryAccess()));
    DailyRewardsConfig.load();
    TrackRegistry.prepareConfig();
    TrackRegistry.load(minecraftServer);
    data = RewardSavedData.get(minecraftServer);
    LegacyDataMigrator.migrateIfNeeded(minecraftServer, data);
    ticker = 0;
  }

  public static void handleServerStoppedEvent(MinecraftServer minecraftServer) {
    server = null;
    data = null;
    pendingJoinActions.clear();
    PlayerSessions.clear();
    timeOffset = Duration.ZERO;
  }

  public static List<String> reload() {
    DailyRewardsConfig.load();
    List<String> problems = TrackRegistry.load(server);
    syncAllOpenScreens();
    return problems;
  }

  public static void syncAllOpenScreens() {
    if (server != null) {
      for (ServerPlayer serverPlayer : server.getPlayerList().getPlayers()) {
        syncIfScreenOpen(serverPlayer);
      }
      TrackEditorService.syncOpenEditors(server);
    }
  }

  public static void handleDataPackReloadEvent() {
    if (server != null) {
      TrackRegistry.load(server);
      syncAllOpenScreens();
    }
  }

  public static boolean isRunning() {
    return server != null && data != null;
  }

  public static RewardSavedData getData() {
    return data;
  }

  public static long getSeed() {
    return server == null ? 0L : server.overworld().getSeed();
  }

  public static Instant now() {
    return Instant.now().plus(timeOffset);
  }

  public static LocalDate today() {
    return DailyRewardsConfig.clock().today(now());
  }

  public static long secondsUntilNextDay() {
    return DailyRewardsConfig.clock().secondsUntilNextDay(now());
  }

  public static Duration getTimeOffset() {
    return timeOffset;
  }

  public static void setTimeOffset(Duration offset) {
    timeOffset = offset;
    moveFutureRewardDatesToToday();
    if (offset.isZero()) {
      log.info("{} Reward time uses the real time again.", Constants.LOG_ICON_NAME);
    } else {
      log.warn(
          "{} Reward time shifted by {}, the reward day is now {}. The shift ends with the server.",
          Constants.LOG_ICON_NAME,
          offset,
          today());
    }
    syncAllOpenScreens();
  }

  private static void moveFutureRewardDatesToToday() {
    if (!isRunning()) {
      return;
    }

    LocalDate today = today();
    data.profiles()
        .forEach(
            (playerId, profile) -> {
              for (String trackId : profile.tracks().keySet()) {
                data.updateTrack(
                    playerId,
                    trackId,
                    state -> TrackLogic.withLastRewardDateCappedAt(state, today));
              }
            });
  }

  public static void handlePlayerLoginEvent(ServerPlayer serverPlayer) {
    if (!isRunning()) {
      return;
    }

    PlayerSessions.remove(serverPlayer.getUUID());
    if (isFirstVisitToWorld(serverPlayer)) {
      data.update(
          serverPlayer.getUUID(),
          profile -> {
            if (!profile.firstJoinDate().isEmpty()) {
              return profile;
            }

            return profile.withFirstJoinDate(today().toString());
          });
    }
    scheduleJoinActions(serverPlayer);
  }

  private static boolean isFirstVisitToWorld(ServerPlayer serverPlayer) {
    return serverPlayer.getStats().getValue(Stats.CUSTOM.get(Stats.LEAVE_GAME)) == 0;
  }

  public static void scheduleJoinActions(ServerPlayer serverPlayer) {
    String name = serverPlayer.getGameProfile().name();
    LocalDate today = today();
    data.update(
        serverPlayer.getUUID(), profile -> rolloverTracks(profile.withName(name), today));
    // The client needs a moment to announce that it has the mod installed.
    pendingJoinActions.put(serverPlayer.getUUID(), JOIN_ACTION_DELAY_TICKS);
  }

  private static PlayerProfile rolloverTracks(PlayerProfile profile, LocalDate today) {
    PlayerProfile updated = profile;
    for (TrackDefinition track : TrackRegistry.getTracks()) {
      TrackState state = profile.tracks().get(track.id());
      if (state == null) {
        continue;
      }

      TrackState rolledOver = TrackLogic.rollover(track, state, today);
      if (!DailyRewardsConfig.keepUnclaimedRewards) {
        rolledOver = TrackLogic.expireOldPending(rolledOver);
      }
      updated = updated.withTrack(track.id(), rolledOver);
    }
    return updated;
  }

  public static void handlePlayerLogoutEvent(ServerPlayer serverPlayer) {
    pendingJoinActions.remove(serverPlayer.getUUID());
    PlayerSessions.remove(serverPlayer.getUUID());
  }

  public static void handleClientHello(ServerPlayer serverPlayer) {
    if (isRunning()) {
      PlayerSessions.setClientMod(serverPlayer.getUUID(), true);
    }
  }

  private static void runJoinActions(ServerPlayer serverPlayer) {
    if (CommandPermissionLevels.LEVEL_ADMINS.check(serverPlayer.permissions())) {
      sendAdminNotices(serverPlayer);
    }
    int announcedRewards = checkRewards(serverPlayer);

    LocalDate today = today();
    if (!JoinReminderSchedule.isDue(
        DailyRewardsConfig.getJoinReminder(),
        data.profile(serverPlayer.getUUID()).remindedDate(),
        today)) {
      return;
    }

    boolean reminded = sendJoinReminder(serverPlayer, announcedRewards) || announcedRewards > 0;
    if (reminded) {
      data.update(serverPlayer.getUUID(), profile -> profile.withRemindedDate(today.toString()));
    }
  }

  private static void sendAdminNotices(ServerPlayer serverPlayer) {
    for (String notice : TrackRegistry.getLastNotices()) {
      serverPlayer.sendSystemMessage(
          Messages.prefix().append(Component.literal(notice).withStyle(ChatFormatting.YELLOW)));
    }
    int problems = TrackRegistry.getLastProblems().size() + DailyRewardsConfig.getProblems().size();
    if (problems > 0) {
      serverPlayer.sendSystemMessage(Messages.prefix().append(Messages.configProblems(problems)));
    }
  }

  private static boolean sendJoinReminder(ServerPlayer serverPlayer, int announcedRewards) {
    int unclaimed = countPendingForJoinMessage(data.profile(serverPlayer.getUUID()));
    if (unclaimed > 0
        && DailyRewardsConfig.showRewardMenuOnPlayerJoin
        && PlayerSessions.hasClientMod(serverPlayer.getUUID())) {
      openScreen(serverPlayer, null);
      return true;
    }

    boolean reminded = false;
    if (unclaimed > announcedRewards && DailyRewardsConfig.showUnclaimedRewardsOnPlayerJoin) {
      MutableComponent message =
          Messages.prefix().append(Messages.unclaimedRewards(serverPlayer.getName(), unclaimed));
      if (DailyRewardsConfig.showRewardClaimCommandMessage
          && DailyRewardsConfig.allowPlayerCommand) {
        message.append(" ").append(Messages.claimCommand());
      }
      serverPlayer.sendSystemMessage(message);
      reminded = true;
    }
    return sendNextRewardHint(serverPlayer) || reminded;
  }

  private static boolean sendNextRewardHint(ServerPlayer serverPlayer) {
    if (!DailyRewardsConfig.showUnclaimedRewardsOnPlayerJoin) {
      return false;
    }

    LocalDate today = today();
    PlayerProfile profile = data.profile(serverPlayer.getUUID());
    long secondsUntilReward = Long.MAX_VALUE;
    for (TrackDefinition track : TrackRegistry.getTracks()) {
      TrackState state = profile.trackState(track.id());
      if (track.autoReward()
          && track.notifyJoin()
          && isEligible(serverPlayer, track, today)
          && TrackLogic.nextIndex(track, state, today) >= 0) {
        secondsUntilReward =
            Math.min(secondsUntilReward, getSecondsUntilNextReward(track, state, profile, today));
      }
    }
    if (secondsUntilReward <= 0 || secondsUntilReward == Long.MAX_VALUE) {
      return false;
    }

    long minutes = (secondsUntilReward + 59) / 60;
    serverPlayer.sendSystemMessage(Messages.prefix().append(Messages.nextRewardOnJoin(minutes)));
    return true;
  }

  public static void handleServerTickEvent(MinecraftServer minecraftServer) {
    if (!isRunning() || ++ticker < TICKS_PER_SECOND) {
      return;
    }

    ticker = 0;
    if (!pendingJoinActions.isEmpty()) {
      Iterator<Map.Entry<UUID, Integer>> iterator = pendingJoinActions.entrySet().iterator();
      while (iterator.hasNext()) {
        Map.Entry<UUID, Integer> entry = iterator.next();
        int remaining = entry.getValue() - TICKS_PER_SECOND;
        if (remaining > 0) {
          entry.setValue(remaining);
          continue;
        }
        iterator.remove();
        ServerPlayer serverPlayer = minecraftServer.getPlayerList().getPlayer(entry.getKey());
        if (serverPlayer != null) {
          runJoinActions(serverPlayer);
        }
      }
    }

    String today = today().toString();
    for (ServerPlayer serverPlayer : minecraftServer.getPlayerList().getPlayers()) {
      data.update(serverPlayer.getUUID(), profile -> addOnlineSeconds(profile, today, 1));
      if (!pendingJoinActions.containsKey(serverPlayer.getUUID())) {
        checkRewards(serverPlayer);
      }
    }
  }

  private static PlayerProfile addOnlineSeconds(PlayerProfile profile, String date, int seconds) {
    if (!date.equals(profile.onlineDate())) {
      return profile.withOnlineDate(date).withOnlineSeconds(seconds);
    }

    return profile.withOnlineSeconds(profile.onlineSeconds() + seconds);
  }

  public static int getOnlineSeconds(PlayerProfile profile, LocalDate date) {
    if (!date.toString().equals(profile.onlineDate())) {
      return 0;
    }

    return profile.onlineSeconds();
  }

  private static int checkRewards(ServerPlayer serverPlayer) {
    LocalDate today = today();
    PlayerProfile profile = data.profile(serverPlayer.getUUID());
    int onlineSeconds = getOnlineSeconds(profile, today);
    boolean changed = false;
    List<GrantedReward> grantedRewards = new ArrayList<>();
    for (TrackDefinition track : TrackRegistry.getTracks()) {
      if (!track.autoReward()
          || !isEligible(serverPlayer, track, today)
          || onlineSeconds < getOnlineMinutes(track) * 60) {
        continue;
      }
      if (TrackLogic.nextIndex(track, profile.trackState(track.id()), today) < 0) {
        continue;
      }

      changed |= grant(serverPlayer, track, today, false, grantedRewards);
    }
    int announcedRewards = announceRewards(serverPlayer, grantedRewards);
    if (changed) {
      syncIfScreenOpen(serverPlayer);
    }
    return announcedRewards;
  }

  public static int getOnlineMinutes(TrackDefinition track) {
    return track.onlineMinutes() != null
        ? track.onlineMinutes()
        : DailyRewardsConfig.rewardTimePerDay;
  }

  public static boolean isEligible(
      ServerPlayer serverPlayer, TrackDefinition track, LocalDate date) {
    if (!TrackLogic.isActive(track, date)) {
      return false;
    }

    if (track.permissionLevel() > 0
        && !Command.hasPermissionLevel(serverPlayer.permissions(), track.permissionLevel())) {
      return false;
    }

    if (track.newPlayersOnly()
        && data.profile(serverPlayer.getUUID()).firstJoinDate().isEmpty()) {
      return false;
    }

    List<String> players = TrackLogic.playersFor(track, date.getMonthValue());
    if (players.isEmpty()) {
      return true;
    }

    String name = serverPlayer.getGameProfile().name();
    String uuid = serverPlayer.getUUID().toString();
    for (String entry : players) {
      if (entry.equalsIgnoreCase(name) || entry.equalsIgnoreCase(uuid)) {
        return true;
      }
    }
    return false;
  }

  public static boolean grant(
      ServerPlayer serverPlayer, TrackDefinition track, LocalDate today, boolean force) {
    List<GrantedReward> grantedRewards = new ArrayList<>();
    boolean granted = grant(serverPlayer, track, today, force, grantedRewards);
    announceRewards(serverPlayer, grantedRewards);
    return granted;
  }

  public static boolean announceNextRewardWithoutGranting(
      ServerPlayer serverPlayer, TrackDefinition track, LocalDate today) {
    TrackLogic.GrantResult result = nextGrant(serverPlayer, track, today, true);
    if (result == null) {
      return false;
    }

    announceRewards(serverPlayer, List.of(new GrantedReward(track, result)));
    return true;
  }

  private static TrackLogic.GrantResult nextGrant(
      ServerPlayer serverPlayer, TrackDefinition track, LocalDate today, boolean force) {
    TrackState state = data.profile(serverPlayer.getUUID()).trackState(track.id());
    if (force && TrackLogic.wasRewardedOn(state, today)) {
      state = state.withLastRewardDate(today.minusDays(1).toString());
    }
    List<RewardDay> plan =
        TrackLogic.plan(track, today, getSeed(), TrackLogic.unlockedDays(track, state, today));
    return TrackLogic.grant(track, state, today, plan);
  }

  private static boolean grant(
      ServerPlayer serverPlayer,
      TrackDefinition track,
      LocalDate today,
      boolean force,
      List<GrantedReward> grantedRewards) {
    TrackLogic.GrantResult result = nextGrant(serverPlayer, track, today, force);
    if (result == null) {
      return false;
    }

    data.updateTrack(serverPlayer.getUUID(), track.id(), current -> result.state());
    log.info(
        "Granted {} day {} ({}) to {}",
        track.id(),
        result.dayIndex() + 1,
        result.day(),
        serverPlayer.getGameProfile().name());

    if (track.autoClaim()) {
      claimAll(serverPlayer, track.id(), false);
    } else if (track.notifyReward()
        && (result.day().hasClaimableEntries() || result.milestone() != null)) {
      grantedRewards.add(new GrantedReward(track, result));
    }
    return true;
  }

  private static int announceRewards(
      ServerPlayer serverPlayer, List<GrantedReward> grantedRewards) {
    if (grantedRewards.isEmpty()) {
      return 0;
    }

    if (DailyRewardsConfig.showRewardToast
        && PlayerSessions.hasClientMod(serverPlayer.getUUID())) {
      ServerNetworkHandler.sendToasts(serverPlayer, grantedRewards);
    }
    if (!DailyRewardsConfig.showReceivedRewardMessage) {
      return 0;
    }

    List<GrantedReward> itemRewards =
        grantedRewards.stream()
            .filter(grantedReward -> grantedReward.result().day().hasClaimableEntries())
            .toList();
    if (!itemRewards.isEmpty()) {
      sendRewardReadyMessage(serverPlayer, itemRewards);
    }
    for (GrantedReward grantedReward : grantedRewards) {
      if (grantedReward.result().milestone() != null) {
        serverPlayer.sendSystemMessage(
            Messages.prefix()
                .append(Messages.milestoneReached(grantedReward.result().state().streak())));
      }
    }
    return itemRewards.size();
  }

  private static void sendRewardReadyMessage(
      ServerPlayer serverPlayer, List<GrantedReward> itemRewards) {
    MutableComponent message =
        Messages.prefix()
            .append(
                itemRewards.size() == 1
                    ? Messages.rewardReady(
                        serverPlayer.getName(), itemRewards.get(0), serverPlayer.registryAccess())
                    : Messages.rewardsReadySummary(
                        serverPlayer.getName(), itemRewards, serverPlayer.registryAccess()));
    if (DailyRewardsConfig.showRewardClaimCommandMessage && DailyRewardsConfig.allowPlayerCommand) {
      message.append(" ").append(Messages.claimCommand());
    }
    serverPlayer.sendSystemMessage(message);
  }

  public static boolean claimDay(ServerPlayer serverPlayer, String trackId, int day) {
    if (!isRunning()) {
      return false;
    }

    TrackDefinition track = TrackRegistry.get(trackId);
    TrackState state = data.profile(serverPlayer.getUUID()).tracks().get(trackId);
    if (track == null || state == null) {
      return false;
    }

    PendingReward pendingReward = TrackLogic.findPending(state, state.periodKey(), day);
    if (pendingReward == null) {
      return false;
    }

    LocalDate today = today();
    PendingReward milestoneReward =
        TrackLogic.findMilestonePending(
            track, TrackLogic.rollover(track, state, today), day, today);
    int given = claimPending(serverPlayer, trackId, pendingReward);
    if (milestoneReward != null) {
      given += claimPending(serverPlayer, trackId, milestoneReward);
    }
    finishClaim(serverPlayer, given);
    return given > 0;
  }

  public static int claimAll(ServerPlayer serverPlayer, String trackId, boolean feedback) {
    if (!isRunning()) {
      return 0;
    }

    int given = 0;
    for (Map.Entry<String, TrackState> entry :
        data.profile(serverPlayer.getUUID()).tracks().entrySet()) {
      if (trackId != null && !trackId.equals(entry.getKey())) {
        continue;
      }

      for (PendingReward pendingReward : entry.getValue().pending()) {
        given += claimPending(serverPlayer, entry.getKey(), pendingReward);
      }
    }
    if (feedback) {
      finishClaim(serverPlayer, given);
    } else if (given > 0) {
      syncIfScreenOpen(serverPlayer);
    }
    return given;
  }

  private static int claimPending(
      ServerPlayer serverPlayer, String trackId, PendingReward pendingReward) {
    List<RewardEntry> remaining = new ArrayList<>();
    int given = 0;
    boolean inventoryFull = false;
    TrackState claimState = data.profile(serverPlayer.getUUID()).trackState(trackId);
    RewardDelivery.ClaimContext claimContext =
        new RewardDelivery.ClaimContext(
            trackId,
            TrackLogic.dayNumber(pendingReward),
            claimState.streak(),
            claimState.totalDays());
    for (RewardEntry entry : pendingReward.entries()) {
      RewardEntry rest = RewardDelivery.give(serverPlayer, entry, claimContext);
      if (rest != null) {
        remaining.add(rest);
      }
      // The same instance is returned for rewards which are not available at all.
      if (rest != entry && rest != null) {
        inventoryFull = true;
      }
      if (rest == null || (rest != entry && rest.count() < entry.count())) {
        given++;
      }
    }
    data.updateTrack(
        serverPlayer.getUUID(),
        trackId,
        state -> replacePending(state, pendingReward, remaining));
    if (!remaining.isEmpty() && inventoryFull) {
      serverPlayer.sendSystemMessage(Messages.prefix().append(Messages.inventoryFull()));
    }
    return given;
  }

  private static TrackState replacePending(
      TrackState state, PendingReward pendingReward, List<RewardEntry> remaining) {
    List<PendingReward> pending = new ArrayList<>(state.pending());
    int index = pending.indexOf(pendingReward);
    if (index < 0) {
      return state;
    }

    if (remaining.isEmpty()) {
      pending.remove(index);
    } else {
      pending.set(index, pendingReward.withEntries(remaining));
    }
    return state.withPending(pending);
  }

  private static void finishClaim(ServerPlayer serverPlayer, int given) {
    if (given > 0) {
      serverPlayer.connection.send(
          new ClientboundSoundPacket(
              BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.PLAYER_LEVELUP),
              SoundSource.PLAYERS,
              serverPlayer.getX(),
              serverPlayer.getY(),
              serverPlayer.getZ(),
              0.4F,
              1.4F,
              serverPlayer.getRandom().nextLong()));
    }
    syncIfScreenOpen(serverPlayer);
  }

  public static void openScreen(ServerPlayer serverPlayer, String trackId) {
    if (!isRunning()) {
      return;
    }

    boolean hasTracks = firstEligibleTrack(serverPlayer, today()) != null;
    if (PlayerSessions.hasClientMod(serverPlayer.getUUID())) {
      PlayerSessions.setScreenOpen(serverPlayer.getUUID(), hasTracks);
      ServerNetworkHandler.sendRewardData(
          serverPlayer, data.profile(serverPlayer.getUUID()), true, trackId);
      return;
    }

    int claimed = claimAll(serverPlayer, trackId, true);
    if (claimed > 0) {
      serverPlayer.sendSystemMessage(Messages.prefix().append(Messages.claimedRewards(claimed)));
    } else {
      serverPlayer.sendSystemMessage(Messages.prefix().append(Messages.noRewards()));
    }
    sendChatOverview(serverPlayer, data.profile(serverPlayer.getUUID()));
  }

  public static void handleScreenClosed(ServerPlayer serverPlayer) {
    PlayerSessions.setScreenOpen(serverPlayer.getUUID(), false);
  }

  public static void syncIfScreenOpen(ServerPlayer serverPlayer) {
    if (!isRunning()) {
      return;
    }

    UUID uuid = serverPlayer.getUUID();
    if (PlayerSessions.hasClientMod(uuid) && PlayerSessions.isScreenOpen(uuid)) {
      ServerNetworkHandler.sendRewardData(serverPlayer, data.profile(uuid), false, null);
    }
  }

  public static TrackDefinition firstEligibleTrack(ServerPlayer serverPlayer, LocalDate today) {
    return TrackRegistry.getTracks().stream()
        .filter(track -> track.enabled() && isEligible(serverPlayer, track, today))
        .findFirst()
        .orElse(null);
  }

  private static void sendChatOverview(ServerPlayer serverPlayer, PlayerProfile profile) {
    LocalDate today = today();
    for (TrackDefinition track : TrackRegistry.getTracks()) {
      TrackState state = profile.trackState(track.id());
      if (!isEligible(serverPlayer, track, today)
          || TrackLogic.isHiddenAsCompleted(track, state, today)) {
        continue;
      }

      serverPlayer.sendSystemMessage(
          Messages.trackOverviewLine(
              track,
              TrackLogic.progress(track, state, today),
              TrackLogic.periodLength(track, today),
              getSecondsUntilNextReward(track, state, profile, today)));
    }
  }

  private static int countPendingForJoinMessage(PlayerProfile profile) {
    int count = 0;
    for (Map.Entry<String, TrackState> entry : profile.tracks().entrySet()) {
      TrackDefinition track = TrackRegistry.get(entry.getKey());
      if (track == null || track.notifyJoin()) {
        count += entry.getValue().pending().size();
      }
    }
    return count;
  }

  public static int resetCurrentPeriod() {
    if (!isRunning()) {
      return 0;
    }

    LocalDate today = today();
    int changed = 0;
    for (Map.Entry<UUID, PlayerProfile> entry : data.profiles().entrySet()) {
      for (TrackDefinition track : TrackRegistry.getTracks()) {
        if (!entry.getValue().tracks().containsKey(track.id())) {
          continue;
        }

        String periodKey = TrackLogic.periodKey(track, today);
        data.updateTrack(
            entry.getKey(), track.id(), state -> resetPeriod(state, periodKey));
        changed++;
      }
    }
    return changed;
  }

  private static TrackState resetPeriod(TrackState state, String periodKey) {
    TrackState updated = TrackLogic.withoutPendingOfPeriod(state, periodKey);
    if (!periodKey.equals(state.periodKey())) {
      return updated;
    }

    return updated.withRewardedDays(List.of()).withLastRewardDate("");
  }

  public static int clearAllData() {
    if (!isRunning()) {
      return 0;
    }

    int players = data.profiles().size();
    data.clearProfiles();
    return players;
  }

  public static long getSecondsUntilNextReward(
      TrackDefinition track, TrackState state, PlayerProfile profile, LocalDate today) {
    long onlineSeconds = getOnlineMinutes(track) * 60L;
    if (TrackLogic.nextIndex(track, state, today) >= 0) {
      return Math.max(0, onlineSeconds - getOnlineSeconds(profile, today));
    }

    LocalDate tomorrow = today.plusDays(1);
    TrackState tomorrowState = TrackLogic.rollover(track, state, tomorrow);
    if (TrackLogic.nextIndex(track, tomorrowState, tomorrow) >= 0) {
      return secondsUntilNextDay() + onlineSeconds;
    }
    return -1;
  }
}
