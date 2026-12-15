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

package de.markusbordihn.dailyrewards.gametest;

import static de.markusbordihn.dailyrewards.gametest.RewardFlowGameTests.onlinePlayers;
import static de.markusbordihn.dailyrewards.gametest.RewardFlowGameTests.registerWorldTracks;
import static de.markusbordihn.dailyrewards.gametest.RewardFlowGameTests.removeWorldTracks;
import static de.markusbordihn.dailyrewards.gametest.RewardFlowGameTests.tickOneSecond;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.createMockPlayer;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.createRewardData;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.deleteFolderAfterPendingWork;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.findItem;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.loadPresetTrack;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.parseTrack;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.runCommand;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.syncedTrack;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.trackState;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.writeSavedData;

import de.markusbordihn.dailyrewards.client.ClientRewardData;
import de.markusbordihn.dailyrewards.core.TrackLogic;
import de.markusbordihn.dailyrewards.data.player.PlayerProfile;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.track.StoredTrack;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import de.markusbordihn.dailyrewards.network.NetworkMessages;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import de.markusbordihn.dailyrewards.rewards.TrackRegistry;
import de.markusbordihn.dailyrewards.saveddata.RewardSavedData;
import de.markusbordihn.dailyrewards.saveddata.TrackSavedData;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.DimensionDataStorage;

public class RewardScenarioGameTests {

  private static final Map<String, List<String>> PRESET_TRACKS =
      Map.of(
          "classic", List.of("default", "special"),
          "modern", List.of("monthly", "login_streak", "advent", "christmas", "welcome_package"),
          "server",
          List.of("login_streak", "monthly_commands", "advent", "christmas", "welcome_package"));
  private static final int JOIN_SECONDS = 4;

  private RewardScenarioGameTests() {}

  public static void syncHidesRewardsOfUngrantedDays(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    LocalDate today = RewardManager.today();
    String days =
        "\"days\":[\"bread\",\"apple\",\"carrot\",\"cookie\",\"cake\","
            + "{\"item\":\"diamond\",\"rarity\":\"rare\"},\"emerald\"]";
    String options = "\"order\":999,\"notify_reward\":false,";
    TrackDefinition adventTrack =
        parseTrack(
            helper,
            "gametest_sync_advent",
            "{\"type\":\"event\",\"screen\":\"advent\","
                + options
                + "\"start\":\""
                + today.minusDays(1)
                + "\",\"end\":\""
                + today.plusDays(5)
                + "\","
                + days
                + "}");
    TrackDefinition hiddenTrack =
        parseTrack(
            helper,
            "gametest_sync_hidden",
            "{\"type\":\"streak\",\"screen\":\"streak\",\"preview\":false," + options + days + "}");
    TrackDefinition previewTrack =
        parseTrack(
            helper,
            "gametest_sync_preview",
            "{\"type\":\"streak\",\"screen\":\"streak\"," + options + days + "}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    try {
      registerWorldTracks(server, adventTrack, hiddenTrack, previewTrack);
      for (TrackDefinition track : List.of(adventTrack, hiddenTrack, previewTrack)) {
        helper.assertTrue(
            RewardManager.grant(serverPlayer, track, today, false),
            "Today of " + track.id() + " was not granted");
      }

      CompoundTag payload = createRewardData(serverPlayer);

      assertRewardsOnlyOnDay(helper, syncedDays(payload, adventTrack), adventTrack, 1);
      assertRewardsOnlyOnDay(helper, syncedDays(payload, hiddenTrack), hiddenTrack, 0);
      helper.assertTrue(
          syncedDays(payload, adventTrack).getCompoundOrEmpty(5).getBooleanOr(
              "Special", false),
          "The rare advent door lost its star");
      ListTag previewDays = syncedDays(payload, previewTrack);
      for (int index = 0; index < previewDays.size(); index++) {
        helper.assertTrue(
            previewDays.getCompoundOrEmpty(index).contains("Item"),
            "preview=true no longer shows day " + (index + 1));
      }
    } finally {
      removeWorldTracks(server, adventTrack, hiddenTrack, previewTrack);
    }
    helper.succeed();
  }

  public static void allPresetTracksGrantOncePerDayTogether(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    List<TrackDefinition> tracks = new ArrayList<>();
    for (Map.Entry<String, List<String>> preset : PRESET_TRACKS.entrySet()) {
      for (String file : preset.getValue()) {
        tracks.add(
            loadPresetTrack("gametest_" + preset.getKey() + "_" + file, preset.getKey(), file));
      }
    }
    TrackDefinition[] trackArray = tracks.toArray(TrackDefinition[]::new);
    ServerPlayer serverPlayer = createMockPlayer(helper);
    CommandSourceStack adminSource = server.createCommandSourceStack().withEntity(serverPlayer);
    Map<String, TrackState> trackAloneStates = new HashMap<>();
    try {
      registerWorldTracks(server, trackArray);
      onlinePlayers(server).add(serverPlayer);
      LocalDate firstDay = LocalDate.of(2030, 11, 20);
      for (int day = 0; day < 45; day++) {
        LocalDate date = firstDay.plusDays(day);
        runCommand(helper, adminSource, "debug time set " + date);
        runCommand(helper, adminSource, "debug online @s 60");
        tickOneSecond(server);
        tickOneSecond(server);

        for (TrackDefinition track : tracks) {
          TrackState trackAlone = trackAloneStates.getOrDefault(track.id(), TrackState.EMPTY);
          List<RewardDay> plan =
              TrackLogic.plan(
                  track,
                  date,
                  RewardManager.getSeed(),
                  TrackLogic.unlockedDays(track, trackAlone, date));
          TrackLogic.GrantResult result = TrackLogic.grant(track, trackAlone, date, plan);
          if (result != null) {
            trackAlone = result.state();
            trackAloneStates.put(track.id(), trackAlone);
          }
          TrackState together = trackState(serverPlayer, track);
          helper.assertTrue(
              together.equals(trackAlone),
              track.id()
                  + " on "
                  + date
                  + " differs from the track alone: "
                  + together
                  + " instead of "
                  + trackAlone);
        }
      }
    } finally {
      RewardManager.setTimeOffset(Duration.ZERO);
      onlinePlayers(server).remove(serverPlayer);
      removeWorldTracks(server, trackArray);
    }
    helper.succeed();
  }

  public static void welcomePackageIsGrantedOnlyOnce(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition welcome =
        loadPresetTrack("gametest_welcome_package", "modern", "welcome_package");
    int packageDays = welcome.rewards().days().size();
    ServerPlayer serverPlayer = createMockPlayer(helper);
    UUID uuid = serverPlayer.getUUID();
    CommandSourceStack adminSource = server.createCommandSourceStack().withEntity(serverPlayer);
    try {
      registerWorldTracks(server, welcome);
      onlinePlayers(server).add(serverPlayer);
      runCommand(helper, adminSource, "debug time set 2030-04-01");

      rejoin(server, serverPlayer);
      helper.assertTrue(
          trackState(serverPlayer, welcome).rewardedDays().equals(List.of(0)),
          "Joining did not grant the first welcome day: " + trackState(serverPlayer, welcome));

      rejoin(server, serverPlayer);
      PlayerProfile loaded = saveAndLoadProfile(server, uuid);
      helper.assertTrue(
          loaded.equals(RewardManager.getData().profile(uuid)),
          "Player data changed on save and load: " + loaded);
      RewardManager.getData().update(uuid, profile -> loaded);
      rejoin(server, serverPlayer);
      TrackState firstDay = trackState(serverPlayer, welcome);
      helper.assertTrue(
          firstDay.rewardedDays().equals(List.of(0)) && firstDay.pending().size() == 1,
          "Re-joining or loading granted the welcome package again: " + firstDay);

      for (int day = 1; day < packageDays + 3; day++) {
        runCommand(helper, adminSource, "debug time add 1 days");
        rejoin(server, serverPlayer);
      }
      TrackState completed = trackState(serverPlayer, welcome);
      helper.assertTrue(
          completed.totalDays() == packageDays && completed.pending().size() == packageDays,
          "The welcome package was not granted exactly once: " + completed);

      RewardManager.claimAll(serverPlayer, welcome.id(), false);
      RewardManager.getData().update(uuid, profile -> saveAndLoadProfile(server, uuid));
      runCommand(helper, adminSource, "debug time add 1 days");
      rejoin(server, serverPlayer);
      TrackState claimed = trackState(serverPlayer, welcome);
      helper.assertTrue(
          claimed.totalDays() == packageDays && claimed.pending().isEmpty(),
          "The claimed welcome package started again: " + claimed);
      helper.assertTrue(
          TrackLogic.isHiddenAsCompleted(welcome, claimed, RewardManager.today()),
          "The claimed welcome package is still shown");
    } finally {
      RewardManager.setTimeOffset(Duration.ZERO);
      onlinePlayers(server).remove(serverPlayer);
      RewardManager.handlePlayerLogoutEvent(serverPlayer);
      removeWorldTracks(server, welcome);
    }
    helper.succeed();
  }

  public static void disabledTrackKeepsProgressAndPendingRewards(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_disable",
            "{\"type\":\"streak\",\"missed_days\":\"reset\",\"order\":999,"
                + "\"notify_reward\":false,\"online_minutes\":1,"
                + "\"days\":[\"bread*1\",\"bread*2\",\"bread*3\",\"bread*4\",\"bread*5\","
                + "\"bread*6\",\"bread*7\"]}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    CommandSourceStack adminSource = server.createCommandSourceStack().withEntity(serverPlayer);
    try {
      registerWorldTracks(server, track);
      onlinePlayers(server).add(serverPlayer);
      runCommand(helper, adminSource, "debug time set 2030-03-01");
      for (int day = 0; day < 3; day++) {
        if (day > 0) {
          runCommand(helper, adminSource, "debug time add 1 days");
        }
        playOneDay(helper, server, adminSource);
      }
      TrackState beforeDisable = trackState(serverPlayer, track);
      helper.assertTrue(
          beforeDisable.rewardedDays().equals(List.of(0, 1, 2)),
          "Three played days were not granted: " + beforeDisable);

      runCommand(helper, adminSource, "disable " + track.id());
      for (int day = 0; day < 2; day++) {
        runCommand(helper, adminSource, "debug time add 1 days");
        rejoin(server, serverPlayer);
        playOneDay(helper, server, adminSource);
        helper.assertTrue(
            trackState(serverPlayer, track).equals(beforeDisable),
            "The disabled track changed: " + trackState(serverPlayer, track));
      }

      runCommand(helper, adminSource, "enable " + track.id());
      runCommand(helper, adminSource, "debug time add 1 days");
      playOneDay(helper, server, adminSource);
      TrackState afterEnable = trackState(serverPlayer, track);
      helper.assertTrue(
          afterEnable.rewardedDays().equals(List.of(0, 1, 2, 3)) && afterEnable.streak() == 4,
          "The enabled track did not continue with day 4: " + afterEnable);
      helper.assertTrue(
          afterEnable.pending().size() == 4
              && afterEnable.pending().subList(0, 3).equals(beforeDisable.pending()),
          "Pending rewards of the disabled time were lost: " + afterEnable.pending());
    } finally {
      RewardManager.setTimeOffset(Duration.ZERO);
      onlinePlayers(server).remove(serverPlayer);
      RewardManager.handlePlayerLogoutEvent(serverPlayer);
      removeWorldTracks(server, track);
    }
    helper.succeed();
  }

  public static void commandRewardsUsePlayerNameAndMilestoneDay(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition supporterTrack =
        parseTrack(
            helper,
            "gametest_supporter",
            "{\"type\":\"monthly\",\"order\":999,\"players\":[\"Steve\"],\"days\":[\"bread\"]}");
    TrackDefinition serverTrack =
        parseTrack(
            helper,
            "gametest_server_rewards",
            "{\"type\":\"streak\",\"order\":999,\"notify_reward\":false,"
                + "\"days\":[{\"commands\":[\"tag %player% add gametest_coins\","
                + "\"tag %player% add %track%_%streak%_%total%\"]}],"
                + "\"milestones\":{\"2\":[{\"commands\":[\"tag %player% add gametest_streak_%day%\","
                + "\"dailyrewards access gametest_supporter add %player%\"]}]}}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    LocalDate today = RewardManager.today();
    try {
      registerWorldTracks(server, supporterTrack, serverTrack);
      onlinePlayers(server).add(serverPlayer);
      helper.assertFalse(
          RewardManager.isEligible(serverPlayer, TrackRegistry.get(supporterTrack.id()), today),
          "The player is a supporter before the milestone");

      helper.assertTrue(
          RewardManager.grant(serverPlayer, serverTrack, today, false), "Day 1 was not granted");
      RewardManager.claimAll(serverPlayer, serverTrack.id(), false);
      helper.assertTrue(
          serverPlayer.getTags().contains("gametest_coins"),
          "%player% of the day reward was not replaced: " + serverPlayer.getTags());
      helper.assertTrue(
          serverPlayer.getTags().contains("gametest_server_rewards_1_1"),
          "%track%, %streak% or %total% was not replaced: " + serverPlayer.getTags());

      helper.assertTrue(
          RewardManager.grant(serverPlayer, serverTrack, today.plusDays(1), false),
          "Day 2 was not granted");
      RewardManager.claimAll(serverPlayer, serverTrack.id(), false);
      helper.assertTrue(
          serverPlayer.getTags().contains("gametest_streak_2"),
          "%day% of the 2 day milestone is not 2: " + serverPlayer.getTags());
      helper.assertTrue(
          RewardManager.isEligible(serverPlayer, TrackRegistry.get(supporterTrack.id()), today),
          "The milestone command did not add the player to the supporter track");
    } finally {
      onlinePlayers(server).remove(serverPlayer);
      removeWorldTracks(server, supporterTrack, serverTrack);
    }
    helper.succeed();
  }

  public static void clickOnMilestoneDayClaimsTheMilestone(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_milestone_click",
            "{\"type\":\"streak\",\"order\":999,\"notify_reward\":false,"
                + "\"days\":[\"bread\",\"apple\",\"carrot\"],"
                + "\"milestones\":{\"2\":[\"diamond*2\"]}}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    LocalDate today = RewardManager.today();
    try {
      registerWorldTracks(server, track);
      helper.assertTrue(
          RewardManager.grant(serverPlayer, track, today.minusDays(1), false),
          "Day 1 was not granted");
      helper.assertTrue(
          RewardManager.grant(serverPlayer, track, today, false), "Day 2 was not granted");

      CompoundTag payload = createRewardData(serverPlayer);
      CompoundTag dayTwo = syncedDays(payload, track).getCompoundOrEmpty(1);
      helper.assertTrue(
          dayTwo.getIntOr("Milestone", 0) == 2 && dayTwo.getBooleanOr("MilestoneReady", false),
          "Day 2 does not show the ready milestone: " + dayTwo);
      ListTag olderRewards = payload.getListOrEmpty(NetworkMessages.KEY_OLDER);
      helper.assertTrue(
          olderRewards.isEmpty(),
          "The milestone of day 2 is listed as older reward: " + olderRewards);
      helper.assertTrue(
          ClientRewardData.parse(payload, serverPlayer.registryAccess())
                  .getTrack(track.id())
                  .countClaimable()
              == 3,
          "Claim all does not count day 1, day 2 and the milestone");

      helper.assertTrue(
          RewardManager.claimDay(serverPlayer, track.id(), 1), "Clicking day 2 claimed nothing");
      helper.assertTrue(findItem(serverPlayer, Items.APPLE).getCount() == 1, "Apple is missing");
      helper.assertTrue(
          findItem(serverPlayer, Items.DIAMOND).getCount() == 2,
          "Clicking the milestone day did not claim the milestone: "
              + trackState(serverPlayer, track).pending());
      helper.assertTrue(
          trackState(serverPlayer, track).pending().size() == 1,
          "Only day 1 should stay claimable: " + trackState(serverPlayer, track).pending());
    } finally {
      removeWorldTracks(server, track);
    }
    helper.succeed();
  }

  public static void olderRewardsShowOnlyOnTheirOwnTrack(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition monthlyTrack =
        parseTrack(
            helper,
            "gametest_older_monthly",
            "{\"type\":\"monthly\",\"order\":998,\"notify_reward\":false,\"days\":[\"bread\"]}");
    TrackDefinition streakTrack =
        parseTrack(
            helper,
            "gametest_older_streak",
            "{\"type\":\"streak\",\"order\":999,\"notify_reward\":false,\"days\":[\"apple\"]}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    try {
      registerWorldTracks(server, monthlyTrack, streakTrack);
      helper.assertTrue(
          RewardManager.grant(serverPlayer, monthlyTrack, LocalDate.of(2020, 1, 1), false),
          "The old monthly reward was not granted");

      ClientRewardData data =
          ClientRewardData.parse(createRewardData(serverPlayer), serverPlayer.registryAccess());
      helper.assertTrue(
          data.getOlderRewardsShownOn(monthlyTrack.id()).size() == 1,
          "The monthly track does not show its own older reward");
      helper.assertTrue(
          data.getOlderRewardsShownOn(streakTrack.id()).isEmpty(),
          "The streak track shows the older reward of the monthly track");
    } finally {
      removeWorldTracks(server, monthlyTrack, streakTrack);
    }
    helper.succeed();
  }

  public static void editedRewardKeepsGrantedPendingReward(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_edit_granted",
            "{\"type\":\"streak\",\"order\":999,\"notify_reward\":false,"
                + "\"days\":[\"bread*2\",\"apple*3\"]}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    CommandSourceStack adminSource = server.createCommandSourceStack().withEntity(serverPlayer);
    try {
      registerWorldTracks(server, track);
      helper.assertTrue(
          RewardManager.grant(serverPlayer, track, RewardManager.today(), false),
          "Day 1 was not granted");
      TrackState granted = trackState(serverPlayer, track);

      serverPlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD, 5));
      runCommand(helper, adminSource, "set " + track.id() + " 1 hand");
      serverPlayer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
      helper.assertTrue(
          TrackRegistry.get(track.id())
              .rewards()
              .days()
              .get(0)
              .displayEntry()
              .id()
              .equals("minecraft:emerald"),
          "set did not change day 1");

      helper.assertTrue(
          trackState(serverPlayer, track).equals(granted),
          "Editing the track changed the granted reward: " + trackState(serverPlayer, track));
      CompoundTag dayOne =
          syncedDays(createRewardData(serverPlayer), track).getCompoundOrEmpty(0);
      helper.assertTrue(
          NetworkMessages.parseItemStack(dayOne.getCompoundOrEmpty("Item"), server.registryAccess())
              .is(Items.BREAD),
          "The screen shows the edited reward instead of the granted one: " + dayOne);
      RewardManager.claimAll(serverPlayer, track.id(), false);
      helper.assertTrue(
          findItem(serverPlayer, Items.BREAD).getCount() == 2, "The granted bread is missing");
      helper.assertTrue(
          findItem(serverPlayer, Items.EMERALD).isEmpty(), "The edited reward was given instead");
    } finally {
      removeWorldTracks(server, track);
    }
    helper.succeed();
  }

  public static void shuffledPlanStaysStableAfterSaveAndLoad(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    List<TrackDefinition> tracks =
        List.of(
            loadPresetTrack("gametest_shuffle_monthly", "modern", "monthly"),
            loadPresetTrack("gametest_shuffle_default", "classic", "default"));
    long seed = RewardManager.getSeed();
    LocalDate firstDay = LocalDate.of(2030, 5, 1);
    LocalDate date = firstDay.plusDays(9);
    UUID uuid = UUID.randomUUID();
    RewardSavedData rewardData = new RewardSavedData();
    TrackSavedData trackData = new TrackSavedData();
    for (TrackDefinition track : tracks) {
      helper.assertTrue(track.shuffle(), track.id() + " is not shuffled");
      TrackState state = TrackState.EMPTY;
      for (int day = 0; day < 9; day++) {
        LocalDate playedDay = firstDay.plusDays(day);
        state =
            TrackLogic.grant(
                    track,
                    state,
                    playedDay,
                    TrackLogic.plan(
                        track, playedDay, seed, TrackLogic.unlockedDays(track, state, playedDay)))
                .state();
      }
      TrackState playedState = state;
      rewardData.update(uuid, profile -> profile.withTrack(track.id(), playedState));
      trackData.put(track.id(), new StoredTrack(track, ""));
    }

    Path dataFolder = null;
    DimensionDataStorage reloaded = null;
    try {
      dataFolder = Files.createTempDirectory("daily_rewards_shuffle");
      writeSavedData(dataFolder, RewardSavedData.FILE_ID, rewardData.save(new CompoundTag()));
      writeSavedData(dataFolder, TrackSavedData.FILE_ID, trackData.save(new CompoundTag()));
      reloaded =
          new DimensionDataStorage(dataFolder, server.getFixerUpper(), server.registryAccess());
      RewardSavedData loadedRewards =
          reloaded.computeIfAbsent(RewardSavedData.TYPE);
      TrackSavedData loadedTracks =
          reloaded.computeIfAbsent(TrackSavedData.TYPE);

      for (TrackDefinition track : tracks) {
        TrackState state = rewardData.profile(uuid).trackState(track.id());
        TrackDefinition loadedTrack = loadedTracks.tracks().get(track.id()).definition();
        TrackState loadedState = loadedRewards.profile(uuid).trackState(track.id());
        List<RewardDay> plan =
            TrackLogic.plan(track, date, seed, TrackLogic.unlockedDays(track, state, date));
        List<RewardDay> loadedPlan =
            TrackLogic.plan(
                loadedTrack, date, seed, TrackLogic.unlockedDays(loadedTrack, loadedState, date));
        helper.assertTrue(
            loadedPlan.equals(plan), track.id() + " has another order after loading");
        TrackLogic.GrantResult result =
            TrackLogic.grant(loadedTrack, loadedState, date, loadedPlan);
        helper.assertTrue(
            result != null && result.dayIndex() == 9 && result.day().equals(plan.get(9)),
            track.id() + " did not continue with the shuffled day 10 after loading");
      }
    } catch (IOException exception) {
      throw new GameTestAssertException(
          Component.literal("Unable to prepare the data folder: " + exception), 0);
    } finally {
      deleteFolderAfterPendingWork(reloaded, dataFolder);
    }
    helper.succeed();
  }

  private static ListTag syncedDays(CompoundTag payload, TrackDefinition track) {
    return syncedTrack(payload, track).getListOrEmpty("Days");
  }

  private static void assertRewardsOnlyOnDay(
      GameTestHelper helper, ListTag days, TrackDefinition track, int grantedIndex) {
    helper.assertTrue(days.size() == 7, track.id() + " has " + days.size() + " days");
    for (int index = 0; index < days.size(); index++) {
      CompoundTag day = days.getCompoundOrEmpty(index);
      boolean sendsReward = day.contains("Item") || day.contains("Rarity") || day.contains("Lines");
      helper.assertTrue(
          sendsReward == (index == grantedIndex),
          track.id()
              + " day "
              + (index + 1)
              + " ("
              + day.getStringOr("State", "")
              + ") "
              + (sendsReward ? "reveals its reward: " : "lost its granted reward: ")
              + day);
    }
  }

  private static void rejoin(MinecraftServer server, ServerPlayer serverPlayer) {
    RewardManager.handlePlayerLogoutEvent(serverPlayer);
    RewardManager.handlePlayerLoginEvent(serverPlayer);
    for (int second = 0; second < JOIN_SECONDS; second++) {
      tickOneSecond(server);
    }
  }

  private static void playOneDay(
      GameTestHelper helper, MinecraftServer server, CommandSourceStack adminSource) {
    runCommand(helper, adminSource, "debug online @s 1");
    tickOneSecond(server);
    tickOneSecond(server);
  }

  private static PlayerProfile saveAndLoadProfile(MinecraftServer server, UUID uuid) {
    PlayerProfile profile = RewardManager.getData().profile(uuid);
    RewardSavedData rewardData = new RewardSavedData();
    rewardData.update(uuid, emptyProfile -> profile);
    Path dataFolder = null;
    DimensionDataStorage storage = null;
    try {
      dataFolder = Files.createTempDirectory("daily_rewards_profile");
      writeSavedData(dataFolder, RewardSavedData.FILE_ID, rewardData.save(new CompoundTag()));
      storage =
          new DimensionDataStorage(dataFolder, server.getFixerUpper(), server.registryAccess());
      return storage.computeIfAbsent(RewardSavedData.TYPE).profile(uuid);
    } catch (IOException exception) {
      throw new GameTestAssertException(
          Component.literal("Unable to prepare the data folder: " + exception), 0);
    } finally {
      deleteFolderAfterPendingWork(storage, dataFolder);
    }
  }
}
