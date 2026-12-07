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

import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.createMockPlayer;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.deleteFolderAfterPendingWork;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.findItem;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.parseTrack;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.runCommand;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.trackState;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.writeSavedData;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.config.DailyRewardsConfig;
import de.markusbordihn.dailyrewards.core.TrackLogic;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.track.StoredTrack;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import de.markusbordihn.dailyrewards.rewards.TrackRegistry;
import de.markusbordihn.dailyrewards.saveddata.ItemStorage;
import de.markusbordihn.dailyrewards.saveddata.LegacySavedDataFile;
import de.markusbordihn.dailyrewards.saveddata.RewardSavedData;
import de.markusbordihn.dailyrewards.saveddata.TrackSavedData;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.SavedDataStorage;

public class RewardFlowGameTests {

  private static final int TICKS_PER_SECOND = 20;
  private static final int MINECRAFT_1_21_11_DATA_VERSION = 4671;
  private static final int MINECRAFT_26_1_2_DATA_VERSION = 4790;
  private static final int MINECRAFT_26_2_DATA_VERSION = 4903;

  private RewardFlowGameTests() {}

  public static void onlineTimeGrantsTodaysRewardOnce(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition quickTrack =
        parseTrack(
            helper,
            "gametest_online_quick",
            "{\"type\":\"streak\",\"order\":999,\"notify_reward\":false,\"online_minutes\":10,"
                + "\"days\":[\"bread\",\"apple\"]}");
    TrackDefinition dailyTrack =
        parseTrack(
            helper,
            "gametest_online_daily",
            "{\"type\":\"streak\",\"order\":999,\"notify_reward\":false,"
                + "\"days\":[\"bread\",\"apple\"]}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    ServerPlayer returningPlayer = createMockPlayer(helper);
    LocalDate today = RewardManager.today();
    int rewardTimePerDay = DailyRewardsConfig.rewardTimePerDay;
    try {
      DailyRewardsConfig.rewardTimePerDay = 30;
      registerWorldTracks(server, quickTrack, dailyTrack);
      onlinePlayers(server).add(serverPlayer);
      onlinePlayers(server).add(returningPlayer);

      setOnlineSeconds(serverPlayer, today, 10 * 60 - 2);
      tickOneSecond(server);
      helper.assertTrue(
          trackState(serverPlayer, quickTrack).rewardedDays().isEmpty(),
          "Reward was granted below online_minutes");

      tickOneSecond(server);
      helper.assertTrue(
          trackState(serverPlayer, quickTrack).rewardedDays().equals(List.of(0))
              && trackState(serverPlayer, quickTrack).pending().size() == 1,
          "Reaching online_minutes did not grant day 1: " + trackState(serverPlayer, quickTrack));
      helper.assertTrue(
          trackState(serverPlayer, dailyTrack).rewardedDays().isEmpty(),
          "rewardTimePerDay was ignored for a track without online_minutes");

      setOnlineSeconds(serverPlayer, today, 30 * 60 - 1);
      tickOneSecond(server);
      helper.assertTrue(
          trackState(serverPlayer, dailyTrack).rewardedDays().equals(List.of(0)),
          "Reaching rewardTimePerDay did not grant day 1: " + trackState(serverPlayer, dailyTrack));

      tickOneSecond(server);
      tickOneSecond(server);
      for (TrackDefinition track : List.of(quickTrack, dailyTrack)) {
        TrackState state = trackState(serverPlayer, track);
        helper.assertTrue(
            state.rewardedDays().size() == 1 && state.pending().size() == 1,
            "More online time granted a second reward of " + track.id() + ": " + state);
      }

      RewardManager.getData()
          .update(
              returningPlayer.getUUID(),
              profile ->
                  profile.withOnlineDate(today.minusDays(1).toString()).withOnlineSeconds(3600));
      tickOneSecond(server);
      helper.assertTrue(
          RewardManager.getOnlineSeconds(
                  RewardManager.getData().profile(returningPlayer.getUUID()), today)
              == 1,
          "Online time of the previous reward day was counted");
      helper.assertTrue(
          trackState(returningPlayer, quickTrack).rewardedDays().isEmpty(),
          "Online time of the previous reward day granted today's reward");
    } finally {
      onlinePlayers(server).remove(serverPlayer);
      onlinePlayers(server).remove(returningPlayer);
      DailyRewardsConfig.rewardTimePerDay = rewardTimePerDay;
      removeWorldTracks(server, quickTrack, dailyTrack);
    }
    helper.succeed();
  }

  public static void absentPlayerGetsOneRewardOnReturn(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    String days =
        "\"days\":[\"bread*1\",\"bread*2\",\"bread*3\",\"bread*4\",\"bread*5\",\"bread*6\","
            + "\"bread*7\",\"bread*8\",\"bread*9\",\"bread*10\"]";
    String options = "\"order\":999,\"notify_reward\":false,\"online_minutes\":1,";
    TrackDefinition streakKeep =
        parseTrack(
            helper,
            "gametest_absent_streak_keep",
            "{\"type\":\"streak\"," + options + "\"missed_days\":\"keep\"," + days + "}");
    TrackDefinition streakReset =
        parseTrack(
            helper,
            "gametest_absent_streak_reset",
            "{\"type\":\"streak\"," + options + "\"missed_days\":\"reset\"," + days + "}");
    TrackDefinition monthlyKeep =
        parseTrack(
            helper,
            "gametest_absent_monthly_keep",
            "{\"type\":\"monthly\"," + options + "\"missed_days\":\"keep\"," + days + "}");
    TrackDefinition monthlyCalendar =
        parseTrack(
            helper,
            "gametest_absent_monthly_calendar",
            "{\"type\":\"monthly\"," + options + "\"missed_days\":\"calendar\"," + days + "}");
    Map<TrackDefinition, List<Integer>> expectedRewardedDays =
        Map.of(
            streakKeep, List.of(0, 1, 2, 3),
            streakReset, List.of(0),
            monthlyKeep, List.of(0, 1, 2, 3),
            monthlyCalendar, List.of(0, 1, 2, 8));
    ServerPlayer serverPlayer = createMockPlayer(helper);
    CommandSourceStack adminSource = server.createCommandSourceStack().withEntity(serverPlayer);
    try {
      registerWorldTracks(server, streakKeep, streakReset, monthlyKeep, monthlyCalendar);
      onlinePlayers(server).add(serverPlayer);

      runCommand(helper, adminSource, "debug time set 2030-03-01");
      for (int day = 1; day <= 3; day++) {
        if (day > 1) {
          runCommand(helper, adminSource, "debug time add 1 days");
        }
        runCommand(helper, adminSource, "debug online @s 1");
        tickOneSecond(server);
      }
      for (TrackDefinition track : expectedRewardedDays.keySet()) {
        helper.assertTrue(
            trackState(serverPlayer, track).rewardedDays().equals(List.of(0, 1, 2)),
            track.id() + " did not grant three played days: " + trackState(serverPlayer, track));
      }

      runCommand(helper, adminSource, "debug time add 6 days");
      helper.assertTrue(
          RewardManager.today().equals(LocalDate.of(2030, 3, 9)),
          "Reward day after the absence is " + RewardManager.today());
      runCommand(helper, adminSource, "debug online @s 1");
      tickOneSecond(server);
      tickOneSecond(server);

      for (Map.Entry<TrackDefinition, List<Integer>> entry : expectedRewardedDays.entrySet()) {
        TrackState state = trackState(serverPlayer, entry.getKey());
        helper.assertTrue(
            state.rewardedDays().equals(entry.getValue()),
            entry.getKey().id() + " has the wrong days after the absence: " + state);
        helper.assertTrue(
            state.pending().size() == 4,
            entry.getKey().id() + " paid out missed days or lost rewards: " + state.pending());
      }
    } finally {
      RewardManager.setTimeOffset(Duration.ZERO);
      onlinePlayers(server).remove(serverPlayer);
      removeWorldTracks(server, streakKeep, streakReset, monthlyKeep, monthlyCalendar);
    }
    helper.succeed();
  }

  public static void unclaimedRewardsAccumulateUntilClaimAll(GameTestHelper helper) {
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_unclaimed",
            "{\"type\":\"monthly\",\"notify_reward\":false,\"months\":{"
                + "\"january\":[\"bread*2\",\"apple*3\"],\"february\":[\"carrot*4\"]}}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    LocalDate january30 = LocalDate.of(2030, 1, 30);

    for (int day = 0; day < 3; day++) {
      helper.assertTrue(
          RewardManager.grant(serverPlayer, track, january30.plusDays(day), false),
          "Played day " + january30.plusDays(day) + " was not granted");
    }
    TrackState state = trackState(serverPlayer, track);
    helper.assertTrue(
        state.pending().size() == 3, "Unclaimed rewards were lost: " + state.pending());
    helper.assertTrue(
        TrackLogic.findPending(state, "2030-01", 1) != null,
        "January reward is no longer claimable in February: " + state.pending());

    runCommand(helper, serverPlayer.createCommandSourceStack(), "claim all");

    helper.assertTrue(
        trackState(serverPlayer, track).pending().isEmpty(), "claim all left rewards pending");
    helper.assertTrue(findItem(serverPlayer, Items.BREAD).getCount() == 2, "Bread is missing");
    helper.assertTrue(findItem(serverPlayer, Items.APPLE).getCount() == 3, "Apples are missing");
    helper.assertTrue(findItem(serverPlayer, Items.CARROT).getCount() == 4, "Carrots are missing");
    helper.succeed();
  }

  public static void worldDataSurvivesSaveAndLoad(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition track = parseSavedTrack(helper);
    TrackState progress = grantTwoDays(helper, track);
    UUID uuid = UUID.randomUUID();
    RewardSavedData rewardData = new RewardSavedData();
    rewardData.update(
        uuid,
        profile ->
            profile
                .withName("Kaworru")
                .withOnlineDate("2030-05-02")
                .withOnlineSeconds(1234)
                .withRemindedDate("2030-05-02")
                .withTrack(track.id(), progress));
    rewardData.setLegacyMigrated(true);
    TrackSavedData trackData = new TrackSavedData();
    trackData.put(track.id(), new StoredTrack(track, "template-hash"));

    Path dataFolder = null;
    SavedDataStorage reloaded = null;
    try {
      dataFolder = Files.createTempDirectory("daily_rewards_saved_data");
      writeSavedData(dataFolder, RewardSavedData.TYPE.id(), rewardData.save(new CompoundTag()));
      writeSavedData(dataFolder, TrackSavedData.TYPE.id(), trackData.save(new CompoundTag()));

      reloaded = new SavedDataStorage(dataFolder, server.getFixerUpper(), server.registryAccess());
      RewardSavedData loadedRewards =
          reloaded.computeIfAbsent(RewardSavedData.TYPE);
      TrackSavedData loadedTracks =
          reloaded.computeIfAbsent(TrackSavedData.TYPE);

      helper.assertTrue(loadedRewards != rewardData, "Player data was not read from disk");
      helper.assertTrue(
          loadedRewards.profiles().equals(rewardData.profiles()),
          "Player data changed: " + loadedRewards.profiles().get(uuid));
      helper.assertTrue(loadedRewards.isLegacyMigrated(), "5.x migration flag was lost");
      helper.assertTrue(
          loadedTracks.tracks().equals(trackData.tracks()),
          "Stored track changed: " + loadedTracks.tracks().get(track.id()));
    } catch (IOException exception) {
      throw new GameTestAssertException(
          Component.literal("Unable to prepare the data folder: " + exception), 0);
    } finally {
      deleteFolderAfterPendingWork(reloaded, dataFolder);
    }
    helper.succeed();
  }

  public static void worldDataOfMinecraft1201IsUpgraded(GameTestHelper helper) {
    TrackDefinition track = parseSavedTrack(helper);
    TrackState progress = grantTwoDays(helper, track);
    UUID uuid = UUID.randomUUID();
    RewardSavedData rewardData = new RewardSavedData();
    rewardData.update(
        uuid, profile -> profile.withName("Kaworru").withTrack(track.id(), progress));
    TrackSavedData trackData = new TrackSavedData();
    trackData.put(track.id(), new StoredTrack(track, "template-hash"));

    CompoundTag legacyRewards =
        toMinecraft1201Layout(rewardData.save(new CompoundTag()));
    CompoundTag legacyTracks = toMinecraft1201Layout(trackData.save(new CompoundTag()));
    helper.assertTrue(
        legacyRewards.toString().contains("tag:{Damage:7}")
            && legacyTracks.toString().contains("tag:{Damage:7}"),
        "The test data does not use the 1.20.1 item layout: " + legacyRewards);

    RewardSavedData loadedRewards = RewardSavedData.load(legacyRewards);
    TrackSavedData loadedTracks = TrackSavedData.load(legacyTracks);
    helper.assertTrue(
        loadedRewards.profiles().equals(rewardData.profiles()),
        "1.20.1 player data changed: " + loadedRewards.profiles().get(uuid));
    helper.assertTrue(
        loadedTracks.tracks().equals(trackData.tracks()),
        "1.20.1 track copy changed: " + loadedTracks.tracks().get(track.id()));
    helper.assertTrue(
        loadedRewards.isDirty() && loadedTracks.isDirty(),
        "Upgraded 1.20.1 data is not saved in the new layout");
    helper.succeed();
  }

  public static void worldDataOfMinecraft1211IsUpgraded(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_saved_1211",
            "{\"type\":\"streak\",\"title\":\"Saved 1.21.1\",\"days\":["
                + "\"diamond_sword[minecraft:enchantments={\\\"minecraft:sharpness\\\":2}]\","
                + "\"leather_boots[minecraft:dyed_color=11546150]\"]}");
    LocalDate firstDay = LocalDate.of(2030, 5, 1);
    List<RewardDay> plan = TrackLogic.plan(track, firstDay, 0L);
    TrackState firstState = TrackLogic.grant(track, TrackState.EMPTY, firstDay, plan).state();
    TrackState progress = TrackLogic.grant(track, firstState, firstDay.plusDays(1), plan).state();
    UUID uuid = UUID.randomUUID();
    RewardSavedData rewardData = new RewardSavedData();
    rewardData.update(
        uuid, profile -> profile.withName("Kaworru").withTrack(track.id(), progress));
    TrackSavedData trackData = new TrackSavedData();
    trackData.put(track.id(), new StoredTrack(track, "template-hash"));
    RewardSavedData expectedRewards = RewardSavedData.load(rewardData.save(new CompoundTag()));
    TrackSavedData expectedTracks = TrackSavedData.load(trackData.save(new CompoundTag()));

    CompoundTag oldRewards = toMinecraft1211Layout(rewardData.save(new CompoundTag()));
    CompoundTag oldTracks = toMinecraft1211Layout(trackData.save(new CompoundTag()));
    helper.assertTrue(
        oldTracks.toString().contains("levels:{\"minecraft:sharpness\":2}")
            && oldTracks.toString().contains("rgb:11546150")
            && oldRewards.toString().contains("levels:{\"minecraft:sharpness\":2}"),
        "The test data does not use the 1.21.1 component layout: " + oldTracks);

    Path dataFolder = null;
    SavedDataStorage reloaded = null;
    try {
      dataFolder = Files.createTempDirectory("daily_rewards_saved_data_1211");
      writeLegacySavedData(
          dataFolder,
          RewardSavedData.FILE_ID,
          oldRewards,
          ItemStorage.MINECRAFT_1_21_1_DATA_VERSION);
      writeLegacySavedData(
          dataFolder, TrackSavedData.FILE_ID, oldTracks, ItemStorage.MINECRAFT_1_21_1_DATA_VERSION);

      reloaded = new SavedDataStorage(dataFolder, server.getFixerUpper(), server.registryAccess());
      RewardSavedData loadedRewards =
          LegacySavedDataFile.computeIfAbsent(
              reloaded, dataFolder, RewardSavedData.TYPE, RewardSavedData.FILE_ID);
      TrackSavedData loadedTracks =
          LegacySavedDataFile.computeIfAbsent(
              reloaded, dataFolder, TrackSavedData.TYPE, TrackSavedData.FILE_ID);

      helper.assertTrue(
          loadedRewards.profiles().equals(expectedRewards.profiles()),
          "1.21.1 player data changed: " + loadedRewards.profiles().get(uuid));
      helper.assertTrue(
          loadedTracks.tracks().equals(expectedTracks.tracks()),
          "1.21.1 track copy changed: " + loadedTracks.tracks().get(track.id()));
      helper.assertTrue(
          loadedRewards.isDirty() && loadedTracks.isDirty(),
          "Upgraded 1.21.1 data is not saved in the new layout");
    } catch (IOException exception) {
      throw new GameTestAssertException(
          Component.literal("Unable to prepare the data folder: " + exception), 0);
    } finally {
      deleteFolderAfterPendingWork(reloaded, dataFolder);
    }
    helper.succeed();
  }

  public static void worldDataOfMinecraft12111IsUpgraded(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition track = parseSavedTrack(helper);
    TrackState progress = grantTwoDays(helper, track);
    UUID uuid = UUID.randomUUID();
    RewardSavedData rewardData = new RewardSavedData();
    rewardData.update(
        uuid, profile -> profile.withName("Kaworru").withTrack(track.id(), progress));
    TrackSavedData trackData = new TrackSavedData();
    trackData.put(track.id(), new StoredTrack(track, "template-hash"));
    CompoundTag oldRewards = rewardData.save(new CompoundTag());
    oldRewards.putInt(ItemStorage.ITEM_DATA_VERSION_TAG, MINECRAFT_1_21_11_DATA_VERSION);
    CompoundTag oldTracks = trackData.save(new CompoundTag());
    oldTracks.putInt(ItemStorage.ITEM_DATA_VERSION_TAG, MINECRAFT_1_21_11_DATA_VERSION);

    Path dataFolder = null;
    SavedDataStorage reloaded = null;
    try {
      dataFolder = Files.createTempDirectory("daily_rewards_saved_data_12111");
      writeLegacySavedData(
          dataFolder, RewardSavedData.FILE_ID, oldRewards, MINECRAFT_1_21_11_DATA_VERSION);
      writeLegacySavedData(
          dataFolder, TrackSavedData.FILE_ID, oldTracks, MINECRAFT_1_21_11_DATA_VERSION);

      reloaded = new SavedDataStorage(dataFolder, server.getFixerUpper(), server.registryAccess());
      RewardSavedData loadedRewards =
          LegacySavedDataFile.computeIfAbsent(
              reloaded, dataFolder, RewardSavedData.TYPE, RewardSavedData.FILE_ID);
      TrackSavedData loadedTracks =
          LegacySavedDataFile.computeIfAbsent(
              reloaded, dataFolder, TrackSavedData.TYPE, TrackSavedData.FILE_ID);

      helper.assertTrue(
          loadedRewards.profiles().equals(rewardData.profiles()),
          "1.21.11 player data changed: " + loadedRewards.profiles().get(uuid));
      helper.assertTrue(
          loadedTracks.tracks().equals(trackData.tracks()),
          "1.21.11 track copy changed: " + loadedTracks.tracks().get(track.id()));
      helper.assertTrue(
          loadedRewards.isDirty() && loadedTracks.isDirty(),
          "Upgraded 1.21.11 data is not saved with the current data version");
      Path rewardDataFile = RewardSavedData.TYPE.id().withSuffix(".dat").resolveAgainst(dataFolder);
      Path trackDataFile = TrackSavedData.TYPE.id().withSuffix(".dat").resolveAgainst(dataFolder);
      helper.assertTrue(
          Files.isRegularFile(rewardDataFile) && Files.isRegularFile(trackDataFile),
          "1.21.11 data files were not copied to the namespaced data folder");
      helper.assertTrue(
          Files.isRegularFile(dataFolder.resolve(RewardSavedData.FILE_ID + ".dat"))
              && Files.isRegularFile(dataFolder.resolve(TrackSavedData.FILE_ID + ".dat")),
          "1.21.11 data files were not kept as backup");
    } catch (IOException exception) {
      throw new GameTestAssertException(
          Component.literal("Unable to prepare the data folder: " + exception), 0);
    } finally {
      deleteFolderAfterPendingWork(reloaded, dataFolder);
    }
    helper.succeed();
  }

  public static void worldDataOfMinecraft2612IsUpgraded(GameTestHelper helper) {
    assertSavedWorldDataIsUpgraded(helper, "26.1.2", MINECRAFT_26_1_2_DATA_VERSION);
  }

  public static void worldDataOfMinecraft262IsUpgraded(GameTestHelper helper) {
    assertSavedWorldDataIsUpgraded(helper, "26.2", MINECRAFT_26_2_DATA_VERSION);
  }

  private static void assertSavedWorldDataIsUpgraded(
      GameTestHelper helper, String minecraftVersion, int dataVersion) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_saved_" + minecraftVersion.replace(".", ""),
            "{\"type\":\"streak\",\"title\":\"Saved " + minecraftVersion + "\",\"days\":["
                + "\"diamond_sword[minecraft:enchantments={\\\"minecraft:sharpness\\\":2},"
                + "minecraft:lore=[{text:\\\"Saved in " + minecraftVersion + "\\\"}]]\","
                + "\"leather_boots[minecraft:dyed_color=11546150]\"]}");
    LocalDate firstDay = LocalDate.of(2030, 5, 1);
    List<RewardDay> plan = TrackLogic.plan(track, firstDay, 0L);
    TrackState firstState = TrackLogic.grant(track, TrackState.EMPTY, firstDay, plan).state();
    TrackState progress = TrackLogic.grant(track, firstState, firstDay.plusDays(1), plan).state();
    UUID uuid = UUID.randomUUID();
    RewardSavedData rewardData = new RewardSavedData();
    rewardData.update(
        uuid, profile -> profile.withName("Kaworru").withTrack(track.id(), progress));
    TrackSavedData trackData = new TrackSavedData();
    trackData.put(track.id(), new StoredTrack(track, "template-hash"));
    CompoundTag oldRewards = rewardData.save(new CompoundTag());
    oldRewards.putInt(ItemStorage.ITEM_DATA_VERSION_TAG, dataVersion);
    CompoundTag oldTracks = trackData.save(new CompoundTag());
    oldTracks.putInt(ItemStorage.ITEM_DATA_VERSION_TAG, dataVersion);
    helper.assertTrue(
        oldTracks.toString().contains("\"minecraft:sharpness\":2")
            && oldTracks.toString().contains("minecraft:dyed_color")
            && oldRewards.toString().contains("Saved in " + minecraftVersion),
        "The test data has no item components: " + oldTracks);

    Path dataFolder = null;
    SavedDataStorage reloaded = null;
    try {
      dataFolder =
          Files.createTempDirectory("daily_rewards_saved_data_" + minecraftVersion.replace(".", ""));
      writeSavedData(dataFolder, RewardSavedData.TYPE.id(), oldRewards, dataVersion);
      writeSavedData(dataFolder, TrackSavedData.TYPE.id(), oldTracks, dataVersion);

      reloaded = new SavedDataStorage(dataFolder, server.getFixerUpper(), server.registryAccess());
      RewardSavedData loadedRewards =
          LegacySavedDataFile.computeIfAbsent(
              reloaded, dataFolder, RewardSavedData.TYPE, RewardSavedData.FILE_ID);
      TrackSavedData loadedTracks =
          LegacySavedDataFile.computeIfAbsent(
              reloaded, dataFolder, TrackSavedData.TYPE, TrackSavedData.FILE_ID);

      helper.assertTrue(
          loadedRewards != rewardData, minecraftVersion + " player data was not read from disk");
      helper.assertTrue(
          loadedRewards.profiles().equals(rewardData.profiles()),
          minecraftVersion + " player data changed: " + loadedRewards.profiles().get(uuid));
      helper.assertTrue(
          loadedTracks.tracks().equals(trackData.tracks()),
          minecraftVersion + " track copy changed: " + loadedTracks.tracks().get(track.id()));
      helper.assertTrue(
          loadedRewards.isDirty() && loadedTracks.isDirty(),
          "Upgraded " + minecraftVersion + " data is not saved with the current data version");
      helper.assertTrue(
          ItemStorage.readDataVersionOrCurrent(loadedRewards.save(new CompoundTag()))
                  == ItemStorage.currentDataVersion()
              && ItemStorage.readDataVersionOrCurrent(loadedTracks.save(new CompoundTag()))
                  == ItemStorage.currentDataVersion(),
          "Upgraded " + minecraftVersion + " data keeps the old item data version");
      helper.assertFalse(
          Files.exists(dataFolder.resolve(RewardSavedData.FILE_ID + ".dat"))
              || Files.exists(dataFolder.resolve(TrackSavedData.FILE_ID + ".dat")),
          minecraftVersion + " data created files in the old data folder");
    } catch (IOException exception) {
      throw new GameTestAssertException(
          Component.literal("Unable to prepare the data folder: " + exception), 0);
    } finally {
      deleteFolderAfterPendingWork(reloaded, dataFolder);
    }
    helper.succeed();
  }

  private static CompoundTag toMinecraft1211Layout(CompoundTag savedDataTag) {
    CompoundTag oldTag = (CompoundTag) toMinecraft1211ComponentLayout(savedDataTag.copy());
    oldTag.putInt(ItemStorage.ITEM_DATA_VERSION_TAG, ItemStorage.MINECRAFT_1_21_1_DATA_VERSION);
    return oldTag;
  }

  private static Tag toMinecraft1211ComponentLayout(Tag tag) {
    if (tag instanceof ListTag listTag) {
      for (int index = 0; index < listTag.size(); index++) {
        listTag.set(index, toMinecraft1211ComponentLayout(listTag.get(index)));
      }
      return listTag;
    }
    if (!(tag instanceof CompoundTag compoundTag)) {
      return tag;
    }

    for (String key : new ArrayList<>(compoundTag.keySet())) {
      if (key.equals("components") && compoundTag.get(key) instanceof CompoundTag components) {
        components
            .getCompound("minecraft:enchantments")
            .ifPresent(
                levels -> {
                  CompoundTag enchantments = new CompoundTag();
                  enchantments.put("levels", levels);
                  components.put("minecraft:enchantments", enchantments);
                });
        components
            .getInt("minecraft:dyed_color")
            .ifPresent(
                color -> {
                  CompoundTag dyedColor = new CompoundTag();
                  dyedColor.putInt("rgb", color);
                  components.put("minecraft:dyed_color", dyedColor);
                });
      } else {
        compoundTag.put(key, toMinecraft1211ComponentLayout(compoundTag.get(key)));
      }
    }
    return compoundTag;
  }

  private static void writeLegacySavedData(
      Path dataFolder, String fileId, CompoundTag savedDataTag, int dataVersion)
      throws IOException {
    CompoundTag fileTag = new CompoundTag();
    fileTag.put("data", savedDataTag);
    fileTag.putInt("DataVersion", dataVersion);
    NbtIo.writeCompressed(fileTag, dataFolder.resolve(fileId + ".dat"));
  }

  private static CompoundTag toMinecraft1201Layout(CompoundTag savedDataTag) {
    CompoundTag legacyTag = (CompoundTag) toMinecraft1201ItemLayout(savedDataTag.copy());
    legacyTag.putInt(ItemStorage.ITEM_DATA_VERSION_TAG, ItemStorage.MINECRAFT_1_20_1_DATA_VERSION);
    return legacyTag;
  }

  private static Tag toMinecraft1201ItemLayout(Tag tag) {
    if (tag instanceof ListTag listTag) {
      for (int index = 0; index < listTag.size(); index++) {
        listTag.set(index, toMinecraft1201ItemLayout(listTag.get(index)));
      }
      return listTag;
    }
    if (!(tag instanceof CompoundTag compoundTag)) {
      return tag;
    }

    if (compoundTag.getString("id").isPresent() && compoundTag.getInt("count").isPresent()) {
      CompoundTag legacyItem = new CompoundTag();
      legacyItem.putString("id", compoundTag.getStringOr("id", ""));
      legacyItem.putInt("Count", compoundTag.getIntOr("count", 0));
      CompoundTag components = compoundTag.getCompoundOrEmpty("components");
      if (components.getInt("minecraft:damage").isPresent()) {
        CompoundTag itemTag = new CompoundTag();
        itemTag.putInt("Damage", components.getIntOr("minecraft:damage", 0));
        legacyItem.put("tag", itemTag);
      }
      return legacyItem;
    }
    for (String key : new ArrayList<>(compoundTag.keySet())) {
      compoundTag.put(key, toMinecraft1201ItemLayout(compoundTag.get(key)));
    }
    return compoundTag;
  }

  private static TrackDefinition parseSavedTrack(GameTestHelper helper) {
    return parseTrack(
        helper,
        "gametest_saved",
        "{\"type\":\"streak\",\"title\":\"Saved\",\"online_minutes\":5,\"days\":["
            + "{\"item\":\"diamond_sword[minecraft:damage=7]\",\"name\":\"Old Sword\","
            + "\"rarity\":\"epic\"},"
            + "[\"bread*3\",{\"xp\":20},{\"command\":\"say hi\",\"icon\":\"emerald\"}],"
            + "\"skip_day\"],\"milestones\":{\"2\":[\"diamond*2\"]}}");
  }

  private static TrackState grantTwoDays(GameTestHelper helper, TrackDefinition track) {
    LocalDate firstDay = LocalDate.of(2030, 5, 1);
    List<RewardDay> plan = TrackLogic.plan(track, firstDay, 0L);
    TrackState firstState = TrackLogic.grant(track, TrackState.EMPTY, firstDay, plan).state();
    TrackState progress = TrackLogic.grant(track, firstState, firstDay.plusDays(1), plan).state();
    helper.assertTrue(progress.pending().size() == 3, "Test progress is incomplete: " + progress);
    return progress;
  }

  public static void exportImportRoundTripKeepsTrack(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition original =
        parseTrack(
            helper,
            "gametest_round_trip",
            "{\"type\":\"streak\",\"order\":999,\"title\":\"Round Trip\",\"online_minutes\":5,"
                + "\"days\":[\"bread*3\",{\"item\":\"diamond_sword[minecraft:damage=7]\","
                + "\"rarity\":\"epic\"},{\"xp\":20}]}");
    Path file = DailyRewardsConfig.getTracksDirectory().resolve(original.id() + ".json");
    CommandSourceStack adminSource = server.createCommandSourceStack();
    try {
      Files.deleteIfExists(file);
      registerWorldTracks(server, original);

      runCommand(helper, adminSource, "export " + original.id());
      helper.assertTrue(Files.isRegularFile(file), "export did not write " + file);

      runCommand(helper, adminSource, "set " + original.id() + " 1 clear");
      helper.assertFalse(
          original.equals(TrackRegistry.get(original.id())), "set did not change the world copy");

      runCommand(helper, adminSource, "import " + original.id());
      helper.assertTrue(
          original.equals(TrackRegistry.get(original.id())),
          "import did not restore the exported track: " + TrackRegistry.get(original.id()));

      Files.writeString(file, "{\"type\": \"streak\", \"days\": [", StandardCharsets.UTF_8);
      List<String> feedback = new ArrayList<>();
      executeCommand(helper, recordingFeedback(adminSource, feedback), "import " + original.id());
      helper.assertTrue(
          original.equals(TrackRegistry.get(original.id())),
          "A broken file replaced the world copy: " + TrackRegistry.get(original.id()));
      helper.assertTrue(
          TrackRegistry.getLastProblems().stream()
              .anyMatch(problem -> problem.contains(original.id() + ".json")),
          "The broken file was not reported: " + TrackRegistry.getLastProblems());
      helper.assertTrue(
          feedback.stream().anyMatch(message -> message.contains(original.id() + ".json"))
              && feedback.stream().noneMatch(message -> message.contains("No track file found")),
          "import did not name the parse problem of the existing file: " + feedback);
    } catch (IOException exception) {
      throw new GameTestAssertException(
          Component.literal("Unable to write " + file + ": " + exception), 0);
    } finally {
      try {
        Files.deleteIfExists(file);
      } catch (IOException exception) {
        file.toFile().deleteOnExit();
      }
      removeWorldTracks(server, original);
    }
    helper.succeed();
  }

  public static void setCommandChangesTheDay(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_set_day",
            "{\"type\":\"streak\",\"order\":999,\"notify_reward\":false,"
                + "\"days\":[\"bread\",\"apple\",\"carrot\"]}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    serverPlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD, 3));
    CommandSourceStack adminSource = server.createCommandSourceStack().withEntity(serverPlayer);
    try {
      registerWorldTracks(server, track);

      runCommand(helper, adminSource, "set " + track.id() + " 2 hand");
      serverPlayer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
      List<RewardDay> days = TrackRegistry.get(track.id()).rewards().days();
      RewardEntry dayTwo = days.get(1).displayEntry();
      helper.assertTrue(
          dayTwo.id().equals("minecraft:emerald") && dayTwo.count() == 3,
          "Day 2 is not the item in hand: " + days);
      helper.assertTrue(
          days.get(0).equals(track.rewards().days().get(0))
              && days.get(2).equals(track.rewards().days().get(2)),
          "set changed other days: " + days);

      TrackDefinition changed = TrackRegistry.get(track.id());
      LocalDate firstDay = LocalDate.of(2030, 6, 1);
      RewardManager.grant(serverPlayer, changed, firstDay, false);
      RewardManager.grant(serverPlayer, changed, firstDay.plusDays(1), false);
      RewardManager.claimAll(serverPlayer, changed.id(), false);
      helper.assertTrue(
          findItem(serverPlayer, Items.EMERALD).getCount() == 3,
          "Day 2 did not give the new reward");

      runCommand(helper, adminSource, "set " + track.id() + " 3 clear");
      List<RewardDay> clearedDays = TrackRegistry.get(track.id()).rewards().days();
      helper.assertTrue(
          clearedDays.size() < 3 || clearedDays.get(2).isEmpty(),
          "Day 3 still has a reward: " + clearedDays);
    } finally {
      removeWorldTracks(server, track);
    }
    helper.succeed();
  }

  public static void skipAndLockDaysKeepTheStreak(GameTestHelper helper) {
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_skip_lock",
            "{\"type\":\"streak\",\"notify_reward\":false,"
                + "\"days\":[\"bread\",\"skip_day\",\"lock_day\",\"diamond\"]}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    LocalDate firstDay = LocalDate.of(2030, 7, 1);

    for (int day = 0; day < 4; day++) {
      helper.assertTrue(
          RewardManager.grant(serverPlayer, track, firstDay.plusDays(day), false),
          "Day " + (day + 1) + " was not granted");
    }
    TrackState state = trackState(serverPlayer, track);
    helper.assertTrue(state.streak() == 4, "skip_day or lock_day broke the streak: " + state);
    helper.assertTrue(
        state.pending().size() == 2, "skip_day or lock_day created rewards: " + state.pending());

    helper.assertTrue(
        RewardManager.claimAll(serverPlayer, track.id(), false) == 2,
        "Not exactly bread and diamond were claimed");
    helper.assertTrue(findItem(serverPlayer, Items.BREAD).getCount() == 1, "Bread is missing");
    helper.assertTrue(findItem(serverPlayer, Items.DIAMOND).getCount() == 1, "Diamond is missing");
    helper.succeed();
  }

  static void registerWorldTracks(MinecraftServer server, TrackDefinition... tracks) {
    TrackSavedData trackData = TrackSavedData.get(server);
    for (TrackDefinition track : tracks) {
      trackData.put(track.id(), new StoredTrack(track, ""));
    }
    TrackRegistry.load(server);
  }

  static void removeWorldTracks(MinecraftServer server, TrackDefinition... tracks) {
    TrackSavedData trackData = TrackSavedData.get(server);
    for (TrackDefinition track : tracks) {
      trackData.remove(track.id());
    }
    TrackRegistry.load(server);
  }

  // Forge 47 patches PlayerList#getPlayers to return an unmodifiable view.
  @SuppressWarnings("unchecked")
  static List<ServerPlayer> onlinePlayers(MinecraftServer server) {
    try {
      Field players = PlayerList.class.getDeclaredField("players");
      players.setAccessible(true);
      return (List<ServerPlayer>) players.get(server.getPlayerList());
    } catch (ReflectiveOperationException exception) {
      throw new GameTestAssertException(
          Component.literal("Unable to access the player list: " + exception), 0);
    }
  }

  private static void setOnlineSeconds(ServerPlayer serverPlayer, LocalDate date, int seconds) {
    RewardManager.getData()
        .update(
            serverPlayer.getUUID(),
            profile -> profile.withOnlineDate(date.toString()).withOnlineSeconds(seconds));
  }

  static void tickOneSecond(MinecraftServer server) {
    for (int tick = 0; tick < TICKS_PER_SECOND; tick++) {
      RewardManager.handleServerTickEvent(server);
    }
  }

  private static CommandSourceStack recordingFeedback(
      CommandSourceStack source, List<String> feedback) {
    return source.withSource(
        new CommandSource() {
          @Override
          public void sendSystemMessage(Component message) {
            feedback.add(message.getString());
          }

          @Override
          public boolean acceptsSuccess() {
            return true;
          }

          @Override
          public boolean acceptsFailure() {
            return true;
          }

          @Override
          public boolean shouldInformAdmins() {
            return false;
          }
        });
  }

  private static int executeCommand(
      GameTestHelper helper, CommandSourceStack source, String command) {
    try {
      return helper
          .getLevel()
          .getServer()
          .getCommands()
          .getDispatcher()
          .execute(Constants.MOD_COMMAND + " " + command, source);
    } catch (CommandSyntaxException exception) {
      throw new GameTestAssertException(
          Component.literal("Command " + command + " was rejected: " + exception), 0);
    }
  }
}
