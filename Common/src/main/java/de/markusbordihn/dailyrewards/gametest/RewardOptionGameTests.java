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
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.createMockPlayer;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.createRewardData;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.findItem;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.parseTrack;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.runCommand;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.runCommandForResult;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.syncedTrack;
import static de.markusbordihn.dailyrewards.gametest.RewardGameTests.trackState;

import de.markusbordihn.dailyrewards.data.player.PlayerProfile;
import de.markusbordihn.dailyrewards.data.rewards.PendingReward;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import de.markusbordihn.dailyrewards.rewards.TrackRegistry;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Items;

public class RewardOptionGameTests {

  private RewardOptionGameTests() {}

  public static void newPlayersOnlyTrackSkipsReturningPlayers(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_new_players",
            "{\"type\":\"once\",\"order\":999,\"new_players_only\":true,"
                + "\"notify_reward\":false,\"days\":[\"bread\"]}");
    ServerPlayer newPlayer = createMockPlayer(helper);
    ServerPlayer returningPlayer = createMockPlayer(helper);
    returningPlayer.awardStat(Stats.LEAVE_GAME);
    String today = RewardManager.today().toString();
    try {
      registerWorldTracks(server, track);
      onlinePlayers(server).add(newPlayer);
      onlinePlayers(server).add(returningPlayer);
      RewardManager.handlePlayerLoginEvent(newPlayer);
      RewardManager.handlePlayerLoginEvent(returningPlayer);
      helper.assertTrue(
          firstJoinDate(newPlayer).equals(today),
          "The first visit was not stored: " + firstJoinDate(newPlayer));
      helper.assertTrue(
          firstJoinDate(returningPlayer).isEmpty(),
          "A returning player was stored as new: " + firstJoinDate(returningPlayer));
      helper.assertTrue(
          isEligible(newPlayer, track), "The new player does not get the new players track");
      helper.assertFalse(
          isEligible(returningPlayer, track), "The returning player gets the new players track");

      RewardManager.handlePlayerLogoutEvent(newPlayer);
      newPlayer.awardStat(Stats.LEAVE_GAME);
      RewardManager.handlePlayerLoginEvent(newPlayer);
      helper.assertTrue(
          firstJoinDate(newPlayer).equals(today) && isEligible(newPlayer, track),
          "The new player lost the track on the second login: " + firstJoinDate(newPlayer));
    } finally {
      onlinePlayers(server).remove(newPlayer);
      onlinePlayers(server).remove(returningPlayer);
      RewardManager.handlePlayerLogoutEvent(newPlayer);
      RewardManager.handlePlayerLogoutEvent(returningPlayer);
      removeWorldTracks(server, track);
    }
    helper.succeed();
  }

  public static void debugReadyMakesTheDayClaimable(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_ready",
            "{\"type\":\"streak\",\"order\":999,\"notify_reward\":false,"
                + "\"days\":[\"bread*1\",\"bread*2\",\"bread*3\",\"bread*4\",\"bread*5\","
                + "\"bread*6\",\"bread*7\"]}");
    TrackDefinition calendarTrack =
        parseTrack(
            helper,
            "gametest_ready_calendar",
            "{\"type\":\"monthly\",\"order\":999,\"missed_days\":\"calendar\","
                + "\"days\":[\"bread\"]}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    CommandSourceStack adminSource = server.createCommandSourceStack().withEntity(serverPlayer);
    try {
      registerWorldTracks(server, track, calendarTrack);
      onlinePlayers(server).add(serverPlayer);
      runCommand(helper, adminSource, "debug ready @s " + track.id() + " 4");
      TrackState dayFour = trackState(serverPlayer, track);
      helper.assertTrue(
          dayFour.rewardedDays().equals(List.of(0, 1, 2, 3)) && dayFour.streak() == 4,
          "debug ready did not put the player on day 4: " + dayFour);
      helper.assertTrue(
          pendingDays(dayFour).equals(List.of(3)),
          "Day 4 is not the only claimable day: " + dayFour.pending());

      runCommand(helper, adminSource, "debug ready @s " + track.id() + " 2");
      TrackState dayTwo = trackState(serverPlayer, track);
      helper.assertTrue(
          dayTwo.rewardedDays().equals(List.of(0, 1)) && pendingDays(dayTwo).equals(List.of(1)),
          "debug ready did not replace day 4 with day 2: " + dayTwo);
      RewardManager.claimAll(serverPlayer, track.id(), false);
      helper.assertTrue(
          findItem(serverPlayer, Items.BREAD).getCount() == 2,
          "Claiming day 2 did not give its reward: " + findItem(serverPlayer, Items.BREAD));

      helper.assertTrue(
          runCommandForResult(helper, adminSource, "debug ready @s " + track.id() + " 8") == 0,
          "debug ready accepted a day after the end of the track");
      helper.assertTrue(
          runCommandForResult(helper, adminSource, "debug ready @s " + calendarTrack.id() + " 3")
              == 0,
          "debug ready changed a track whose day follows the date");
    } finally {
      onlinePlayers(server).remove(serverPlayer);
      removeWorldTracks(server, track, calendarTrack);
    }
    helper.succeed();
  }

  public static void debugToastGrantsNothing(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition track =
        parseTrack(
            helper, "gametest_toast", "{\"type\":\"streak\",\"order\":999,\"days\":[\"bread\"]}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    CommandSourceStack adminSource = server.createCommandSourceStack().withEntity(serverPlayer);
    try {
      registerWorldTracks(server, track);
      onlinePlayers(server).add(serverPlayer);
      PlayerProfile before = RewardManager.getData().profile(serverPlayer.getUUID());
      runCommand(helper, adminSource, "debug toast @s " + track.id());
      runCommand(helper, adminSource, "debug toast @s");
      helper.assertTrue(
          RewardManager.getData().profile(serverPlayer.getUUID()).equals(before),
          "debug toast changed the player data: "
              + RewardManager.getData().profile(serverPlayer.getUUID()));
    } finally {
      onlinePlayers(server).remove(serverPlayer);
      removeWorldTracks(server, track);
    }
    helper.succeed();
  }

  public static void turningTheTimeBackUnlocksTheTrack(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_time_back",
            "{\"type\":\"streak\",\"order\":999,\"notify_reward\":false,"
                + "\"days\":[\"bread\",\"bread\",\"bread\"]}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    CommandSourceStack adminSource = server.createCommandSourceStack().withEntity(serverPlayer);
    try {
      registerWorldTracks(server, track);
      onlinePlayers(server).add(serverPlayer);
      runCommand(helper, adminSource, "debug time add 30 days");
      helper.assertTrue(
          RewardManager.grant(serverPlayer, track, RewardManager.today(), false),
          "The shifted day was not granted");

      runCommand(helper, adminSource, "debug time reset");
      LocalDate today = RewardManager.today();
      TrackState afterReset = trackState(serverPlayer, track);
      helper.assertTrue(
          afterReset.lastRewardDate().equals(today.toString()),
          "The reward date stayed in the future: " + afterReset.lastRewardDate());
      helper.assertTrue(
          afterReset.rewardedDays().equals(List.of(0)) && afterReset.streak() == 1,
          "Turning the time back changed the progress: " + afterReset);

      runCommand(helper, adminSource, "debug time add 1 days");
      helper.assertTrue(
          RewardManager.grant(serverPlayer, track, RewardManager.today(), false),
          "The track stayed locked after turning the time back");
      helper.assertTrue(
          trackState(serverPlayer, track).streak() == 2,
          "The streak did not continue: " + trackState(serverPlayer, track));
    } finally {
      RewardManager.setTimeOffset(Duration.ZERO);
      onlinePlayers(server).remove(serverPlayer);
      removeWorldTracks(server, track);
    }
    helper.succeed();
  }

  public static void themeAndDoorOrderAreSentToTheClient(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_theme",
            "{\"type\":\"streak\",\"order\":999,\"theme\":\"christmas\",\"shuffle_doors\":false,"
                + "\"days\":[\"bread\"]}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    try {
      registerWorldTracks(server, track);
      CompoundTag sentTrack = syncedTrack(createRewardData(serverPlayer), track);
      String theme = sentTrack.getStringOr("Theme", "");
      helper.assertTrue(theme.equals("christmas"), "The theme was not sent: \"" + theme + "\"");
      helper.assertFalse(
          sentTrack.getBooleanOr("ShuffleDoors", true), "The door order was not sent");
    } finally {
      removeWorldTracks(server, track);
    }
    helper.succeed();
  }

  private static String firstJoinDate(ServerPlayer serverPlayer) {
    return RewardManager.getData().profile(serverPlayer.getUUID()).firstJoinDate();
  }

  private static boolean isEligible(ServerPlayer serverPlayer, TrackDefinition track) {
    return RewardManager.isEligible(
        serverPlayer, TrackRegistry.get(track.id()), RewardManager.today());
  }

  private static List<Integer> pendingDays(TrackState state) {
    return state.pending().stream()
        .filter(pendingReward -> pendingReward.period().equals(state.periodKey()))
        .map(PendingReward::day)
        .toList();
  }
}
