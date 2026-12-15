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
import de.markusbordihn.dailyrewards.commands.Command;
import de.markusbordihn.dailyrewards.core.TrackLogic;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackRewards;
import de.markusbordihn.dailyrewards.rewards.RewardItems;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import de.markusbordihn.dailyrewards.rewards.TrackRegistry;
import java.time.LocalDate;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public class PreviewCommand extends Command {

  private PreviewCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("preview")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
        .executes(context -> preview(context.getSource(), null, null))
        .then(
            Commands.argument(TRACK_ARGUMENT, StringArgument.word())
                .suggests(TRACK_SUGGESTIONS)
                .executes(
                    context ->
                        preview(
                            context.getSource(),
                            StringArgument.getString(context, TRACK_ARGUMENT),
                            null))
                .then(
                    Commands.argument(MONTH_ARGUMENT, StringArgument.word())
                        .suggests(MONTH_SUGGESTIONS)
                        .executes(
                            context ->
                                preview(
                                    context.getSource(),
                                    StringArgument.getString(context, TRACK_ARGUMENT),
                                    StringArgument.getString(context, MONTH_ARGUMENT)))));
  }

  public static int preview(CommandSourceStack context, String trackId, String monthName) {
    // Daily Rewards 5.x syntax: /DailyRewards preview January
    if (trackId != null
        && monthName == null
        && !TrackRegistry.contains(trackId)
        && TrackRewards.parseMonth(trackId) > 0) {
      return preview(context, null, trackId);
    }
    if (trackId == null) {
      TrackDefinition firstTrack = TrackRegistry.getFirst();
      if (firstTrack == null) {
        return sendFailureMessage(context, "There are no reward tracks.");
      }

      return preview(context, firstTrack.id(), monthName);
    }

    TrackDefinition track = getTrackOrSendFailure(context, trackId);
    if (track == null) {
      return FAILURE;
    }
    LocalDate date = RewardManager.today();
    if (monthName != null) {
      int month = TrackRewards.parseMonth(monthName);
      if (month < 1) {
        return sendFailureMessage(context, "Unknown month: " + monthName);
      }
      date = date.withDayOfMonth(1).withMonth(month);
    }

    List<RewardDay> plan = TrackLogic.plan(track, date, RewardManager.getSeed());
    sendInfoMessage(
        context,
        Component.literal(
                "Preview of "
                    + track.id()
                    + " for "
                    + TrackLogic.periodKey(track, date)
                    + " ("
                    + plan.size()
                    + " days):")
            .withStyle(ChatFormatting.GOLD));
    for (int index = 0; index < plan.size(); index++) {
      RewardDay rewardDay = plan.get(index);
      MutableComponent line =
          Component.literal(String.format("Day %2d: ", index + 1)).withStyle(ChatFormatting.GRAY);
      if (rewardDay.isEmpty()) {
        line.append(Component.literal("-").withStyle(ChatFormatting.DARK_GRAY));
      } else {
        List<Component> names =
            RewardItems.describe(rewardDay.entries(), context.getServer().registryAccess());
        for (int nameIndex = 0; nameIndex < names.size(); nameIndex++) {
          if (nameIndex > 0) {
            line.append(", ");
          }
          line.append(names.get(nameIndex));
        }
      }
      sendInfoMessage(context, line);
    }
    return SINGLE_SUCCESS;
  }
}
