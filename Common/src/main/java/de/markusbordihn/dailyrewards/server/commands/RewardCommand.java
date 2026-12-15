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

package de.markusbordihn.dailyrewards.server.commands;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.markusbordihn.dailyrewards.commands.Command;
import de.markusbordihn.dailyrewards.core.LegacyConfigMigrator;
import de.markusbordihn.dailyrewards.core.TrackLogic;
import de.markusbordihn.dailyrewards.data.rewards.PendingReward;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import de.markusbordihn.dailyrewards.rewards.Messages;
import de.markusbordihn.dailyrewards.rewards.RewardItems;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import de.markusbordihn.dailyrewards.rewards.TrackRegistry;
import de.markusbordihn.dailyrewards.saveddata.RewardSavedData;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

public class RewardCommand extends Command {

  private static final String DAYS_ARGUMENT = "days";

  private RewardCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register(String name, String defaultTrack) {
    LiteralArgumentBuilder<CommandSourceStack> command =
        Commands.literal(name).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS));
    for (Action action : Action.values()) {
      command.then(
          Commands.literal(action.id)
              .then(
                  Commands.argument(PLAYER_ARGUMENT, EntityArgument.player())
                      .executes(context -> reward(context, action, defaultTrack))
                      .then(
                          Commands.argument(TRACK_ARGUMENT, StringArgument.word())
                              .suggests(TRACK_SUGGESTIONS)
                              .executes(
                                  context ->
                                      reward(
                                          context,
                                          action,
                                          StringArgument.getString(
                                              context, TRACK_ARGUMENT))))));
    }
    command.then(
        Commands.literal("set")
            .then(
                Commands.argument(PLAYER_ARGUMENT, EntityArgument.player())
                    .then(
                        Commands.argument(TRACK_ARGUMENT, StringArgument.word())
                            .suggests(TRACK_SUGGESTIONS)
                            .then(
                                Commands.argument(
                                        DAYS_ARGUMENT,
                                        IntegerArgument.integer(0, TrackDefinition.MAX_DAYS))
                                    .executes(RewardCommand::setDays)))));
    return command;
  }

  public static int reward(
      CommandContext<CommandSourceStack> context, Action action, String trackId)
      throws CommandSyntaxException {
    CommandSourceStack source = context.getSource();
    ServerPlayer serverPlayer = EntityArgument.getPlayer(context, PLAYER_ARGUMENT);
    if (!RewardManager.isRunning()) {
      return sendFailureMessage(source, "Daily Rewards is not running.");
    }

    TrackDefinition track = getTrackOrFirstForLegacyDefault(source, trackId);
    if (track == null) {
      return FAILURE;
    }
    RewardSavedData data = RewardManager.getData();
    UUID uuid = serverPlayer.getUUID();
    LocalDate today = RewardManager.today();
    TrackState state =
        data.updateTrack(uuid, track.id(), current -> TrackLogic.rollover(track, current, today));

    switch (action) {
      case TODAY, ADD -> {
        if (action == Action.TODAY && TrackLogic.wasRewardedOn(state, today)) {
          return sendFailureMessage(
              source,
              Messages.translate(
                  "player_already_rewarded_today",
                  "Player %1$s was already rewarded today!",
                  serverPlayer.getName()));
        }
        if (!RewardManager.grant(serverPlayer, track, today, true)) {
          return sendFailureMessage(
              source, "No further reward available in " + track.id() + " for this period.");
        }

        TrackState grantedState = data.profile(uuid).trackState(track.id());
        RewardManager.syncIfScreenOpen(serverPlayer);
        return sendSuccessMessage(
            source,
            Component.literal("Reward granted for ")
                .append(serverPlayer.getName())
                .append(
                    " ("
                        + TrackLogic.progress(track, grantedState, today)
                        + " / "
                        + grantedState.lastRewardDate()
                        + ")"));
      }
      case LIST -> {
        sendInfoMessage(
            source,
            Component.literal("Rewards of ")
                .append(serverPlayer.getName())
                .append(
                    " in "
                        + track.id()
                        + ": "
                        + TrackLogic.progress(track, state, today)
                        + " of "
                        + TrackLogic.periodLength(track, today)
                        + " days, streak "
                        + state.streak()
                        + " (best "
                        + state.bestStreak()
                        + "), last "
                        + state.lastRewardDate()));
        for (PendingReward pendingReward : state.pending()) {
          MutableComponent line =
              Component.literal(
                      " ["
                          + pendingReward.period()
                          + " day "
                          + TrackLogic.dayNumber(pendingReward)
                          + "] ")
                  .withStyle(ChatFormatting.GOLD);
          for (Component name :
              RewardItems.describe(pendingReward.entries(), source.getServer().registryAccess())) {
            line.append(name).append(" ");
          }
          sendInfoMessage(source, line);
        }
        return SINGLE_SUCCESS;
      }
      case REMOVE -> {
        if (state.rewardedDays().isEmpty()) {
          return sendFailureMessage(source, "Nothing to remove.");
        }

        int lastDay = state.rewardedDays().get(state.rewardedDays().size() - 1);
        data.updateTrack(uuid, track.id(), current -> removeDay(current, lastDay, today));
        RewardManager.syncIfScreenOpen(serverPlayer);
        return sendSuccessMessage(
            source,
            Component.literal("Removed reward of day " + (lastDay + 1) + " for ")
                .append(serverPlayer.getName()));
      }
      case CLEAR -> {
        data.update(uuid, profile -> profile.withoutTrack(track.id()));
        RewardManager.syncIfScreenOpen(serverPlayer);
        return sendSuccessMessage(
            source, Component.literal("Rewards cleared for ").append(serverPlayer.getName()));
      }
    }
    return FAILURE;
  }

  public static int setDays(CommandContext<CommandSourceStack> context)
      throws CommandSyntaxException {
    CommandSourceStack source = context.getSource();
    ServerPlayer serverPlayer = EntityArgument.getPlayer(context, PLAYER_ARGUMENT);
    int days = IntegerArgument.getInteger(context, DAYS_ARGUMENT);
    if (!RewardManager.isRunning()) {
      return sendFailureMessage(source, "Daily Rewards is not running.");
    }

    TrackDefinition track =
        getTrackOrSendFailure(source, StringArgument.getString(context, TRACK_ARGUMENT));
    if (track == null) {
      return FAILURE;
    }

    setProgress(serverPlayer, track, days);
    RewardManager.syncIfScreenOpen(serverPlayer);
    return sendSuccessMessage(
        source,
        Component.literal("Set " + track.id() + " progress and streak of ")
            .append(serverPlayer.getName())
            .append(" to " + days));
  }

  static void setProgress(ServerPlayer serverPlayer, TrackDefinition track, int days) {
    LocalDate today = RewardManager.today();
    List<Integer> rewardedDays =
        IntStream.range(0, Math.min(days, TrackLogic.periodLength(track, today))).boxed().toList();
    RewardManager.getData()
        .updateTrack(
            serverPlayer.getUUID(),
            track.id(),
            current ->
                TrackLogic.rollover(track, current, today)
                    .withRewardedDays(rewardedDays)
                    .withStreak(days)
                    .withLastRewardDate(days > 0 ? today.minusDays(1).toString() : ""));
  }

  private static TrackState removeDay(TrackState state, int day, LocalDate today) {
    List<Integer> rewardedDays =
        state.rewardedDays().stream().filter(rewardedDay -> rewardedDay != day).toList();
    List<PendingReward> pending =
        state.pending().stream()
            .filter(
                pendingReward ->
                    !pendingReward.period().equals(state.periodKey()) || pendingReward.day() != day)
            .toList();
    return state
        .withRewardedDays(rewardedDays)
        .withPending(pending)
        .withLastRewardDate(today.minusDays(1).toString());
  }

  private static TrackDefinition getTrackOrFirstForLegacyDefault(
      CommandSourceStack source, String trackId) {
    // Without the classic preset there is no "default" track, use the first one.
    TrackDefinition firstTrack = TrackRegistry.getFirst();
    if (LegacyConfigMigrator.DEFAULT_TRACK_ID.equals(trackId)
        && !TrackRegistry.contains(trackId)
        && firstTrack != null) {
      return firstTrack;
    }
    return getTrackOrSendFailure(source, trackId);
  }

  public enum Action {
    TODAY("today"),
    ADD("add"),
    LIST("list"),
    REMOVE("remove"),
    CLEAR("clear");

    private final String id;

    Action(String id) {
      this.id = id;
    }
  }
}
