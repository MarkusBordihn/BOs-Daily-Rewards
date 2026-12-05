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

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.markusbordihn.dailyrewards.commands.Command;
import de.markusbordihn.dailyrewards.config.DailyRewardsConfig;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.rewards.Messages;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public class DebugCommand extends Command {

  private static final String AMOUNT_ARGUMENT = "amount";
  private static final String DATE_ARGUMENT = "date";
  private static final String MINUTES_ARGUMENT = "minutes";
  private static final String DAYS_ARGUMENT = "days";
  private static final int MAX_TIME_SHIFT = 100_000;
  private static final int MINUTES_PER_DAY = 24 * 60;
  private static final int MAX_PLAYED_DAYS = 100_000;

  private DebugCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("debug")
        .requires(Command::canUseAdminCommands)
        .then(registerTime())
        .then(
            Commands.literal("join")
                .then(
                    Commands.argument(PLAYER_ARGUMENT, EntityArgument.player())
                        .executes(DebugCommand::replayJoin)))
        .then(
            Commands.literal("online")
                .then(
                    Commands.argument(PLAYER_ARGUMENT, EntityArgument.player())
                        .then(
                            Commands.argument(
                                    MINUTES_ARGUMENT,
                                    IntegerArgumentType.integer(0, MINUTES_PER_DAY))
                                .executes(DebugCommand::setOnlineMinutes))))
        .then(
            Commands.literal("played")
                .then(
                    Commands.argument(PLAYER_ARGUMENT, EntityArgument.player())
                        .then(
                            Commands.argument(TRACK_ARGUMENT, StringArgumentType.word())
                                .suggests(TRACK_SUGGESTIONS)
                                .then(
                                    Commands.argument(
                                            DAYS_ARGUMENT,
                                            IntegerArgumentType.integer(0, MAX_PLAYED_DAYS))
                                        .executes(DebugCommand::setPlayedDays)))));
  }

  private static ArgumentBuilder<CommandSourceStack, ?> registerTime() {
    RequiredArgumentBuilder<CommandSourceStack, Integer> amount =
        Commands.argument(
            AMOUNT_ARGUMENT, IntegerArgumentType.integer(-MAX_TIME_SHIFT, MAX_TIME_SHIFT));
    for (ChronoUnit unit : List.of(ChronoUnit.DAYS, ChronoUnit.HOURS, ChronoUnit.MINUTES)) {
      amount.then(
          Commands.literal(unit.name().toLowerCase(Locale.ROOT))
              .executes(
                  context ->
                      shiftTime(
                          context.getSource(),
                          toTimeShift(
                              IntegerArgumentType.getInteger(context, AMOUNT_ARGUMENT), unit))));
    }
    return Commands.literal("time")
        .executes(context -> showTime(context.getSource()))
        .then(Commands.literal("add").then(amount))
        .then(
            Commands.literal("set")
                .then(
                    Commands.argument(DATE_ARGUMENT, StringArgumentType.word())
                        .executes(
                            context ->
                                setDate(
                                    context.getSource(),
                                    StringArgumentType.getString(context, DATE_ARGUMENT)))))
        .then(
            Commands.literal("reset")
                .executes(context -> changeTimeOffset(context.getSource(), Duration.ZERO)));
  }

  public static int showTime(CommandSourceStack source) {
    sendInfoMessage(
        source,
        Component.literal(
            "Reward day "
                + RewardManager.today()
                + ", time shift "
                + formatOffset(RewardManager.getTimeOffset())
                + ", next day in "
                + Messages.formatDuration(RewardManager.secondsUntilNextDay())));
    return SINGLE_SUCCESS;
  }

  public static int shiftTime(CommandSourceStack source, Duration shift) {
    return changeTimeOffset(source, RewardManager.getTimeOffset().plus(shift));
  }

  public static int setDate(CommandSourceStack source, String dateText) {
    LocalDate date;
    try {
      date = LocalDate.parse(dateText);
    } catch (DateTimeParseException exception) {
      return sendFailureMessage(source, "Invalid date " + dateText + ", use yyyy-MM-dd.");
    }
    return shiftTime(
        source,
        toTimeShift(ChronoUnit.DAYS.between(RewardManager.today(), date), ChronoUnit.DAYS));
  }

  private static Duration toTimeShift(long amount, ChronoUnit unit) {
    if (unit != ChronoUnit.DAYS) {
      return Duration.of(amount, unit);
    }

    // Not Duration#ofDays: across a daylight saving change it lands on the wrong reward day.
    ZonedDateTime current = RewardManager.now().atZone(DailyRewardsConfig.clock().getZoneId());
    return Duration.between(current, current.plusDays(amount));
  }

  private static int changeTimeOffset(CommandSourceStack source, Duration offset) {
    if (!RewardManager.isRunning()) {
      return sendFailureMessage(source, "Daily Rewards is not running.");
    }

    RewardManager.setTimeOffset(offset);
    sendSuccessMessage(source, "Reward time shift set to " + formatOffset(offset));
    return showTime(source);
  }

  public static int setOnlineMinutes(CommandContext<CommandSourceStack> context)
      throws CommandSyntaxException {
    CommandSourceStack source = context.getSource();
    ServerPlayer serverPlayer = EntityArgument.getPlayer(context, PLAYER_ARGUMENT);
    int minutes = IntegerArgumentType.getInteger(context, MINUTES_ARGUMENT);
    if (!RewardManager.isRunning()) {
      return sendFailureMessage(source, "Daily Rewards is not running.");
    }

    String today = RewardManager.today().toString();
    RewardManager.getData()
        .update(
            serverPlayer.getUUID(),
            profile -> profile.withOnlineDate(today).withOnlineSeconds(minutes * 60));
    RewardManager.syncIfScreenOpen(serverPlayer);
    return sendSuccessMessage(
        source,
        Component.literal("Set online time of ")
            .append(serverPlayer.getName())
            .append(" on " + today + " to " + minutes + " minutes"));
  }

  public static int replayJoin(CommandContext<CommandSourceStack> context)
      throws CommandSyntaxException {
    CommandSourceStack source = context.getSource();
    ServerPlayer serverPlayer = EntityArgument.getPlayer(context, PLAYER_ARGUMENT);
    if (!RewardManager.isRunning()) {
      return sendFailureMessage(source, "Daily Rewards is not running.");
    }

    RewardManager.scheduleJoinActions(serverPlayer);
    return sendSuccessMessage(
        source,
        Component.literal("Running the join actions of ")
            .append(serverPlayer.getName())
            .append(" as on a new login"));
  }

  public static int setPlayedDays(CommandContext<CommandSourceStack> context)
      throws CommandSyntaxException {
    CommandSourceStack source = context.getSource();
    ServerPlayer serverPlayer = EntityArgument.getPlayer(context, PLAYER_ARGUMENT);
    int days = IntegerArgumentType.getInteger(context, DAYS_ARGUMENT);
    if (!RewardManager.isRunning()) {
      return sendFailureMessage(source, "Daily Rewards is not running.");
    }

    TrackDefinition track =
        getTrackOrSendFailure(source, StringArgumentType.getString(context, TRACK_ARGUMENT));
    if (track == null) {
      return FAILURE;
    }

    RewardManager.getData()
        .updateTrack(serverPlayer.getUUID(), track.id(), state -> state.withTotalDays(days));
    RewardManager.syncIfScreenOpen(serverPlayer);
    return sendSuccessMessage(
        source,
        Component.literal("Set played days of ")
            .append(serverPlayer.getName())
            .append(" in " + track.id() + " to " + days));
  }

  private static String formatOffset(Duration offset) {
    Duration absolute = offset.abs();
    return (offset.isNegative() ? "-" : "+")
        + absolute.toDays()
        + "d "
        + absolute.toHoursPart()
        + "h "
        + absolute.toMinutesPart()
        + "m";
  }
}
