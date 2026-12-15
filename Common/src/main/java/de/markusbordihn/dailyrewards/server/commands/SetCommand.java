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
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.markusbordihn.dailyrewards.commands.Command;
import de.markusbordihn.dailyrewards.core.FillSettings;
import de.markusbordihn.dailyrewards.core.TrackEditor;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackRewards;
import de.markusbordihn.dailyrewards.data.track.TrackType;
import de.markusbordihn.dailyrewards.rewards.RewardItems;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import de.markusbordihn.dailyrewards.rewards.TrackRegistry;
import java.time.Month;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

public class SetCommand extends Command {

  private SetCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("set")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
        .then(
            Commands.argument(TRACK_ARGUMENT, StringArgument.word())
                .suggests(TRACK_SUGGESTIONS)
                .then(
                    Commands.argument(
                            DAY_ARGUMENT, IntegerArgument.integer(1, TrackDefinition.MAX_DAYS))
                        .then(
                            Commands.literal("hand")
                                .executes(context -> setDay(context, true, null))
                                .then(
                                    Commands.argument(MONTH_ARGUMENT, StringArgument.word())
                                        .suggests(MONTH_SUGGESTIONS)
                                        .executes(
                                            context ->
                                                setDay(
                                                    context,
                                                    true,
                                                    StringArgument.getString(
                                                        context, MONTH_ARGUMENT)))))
                        .then(
                            Commands.literal("clear")
                                .executes(context -> setDay(context, false, null))
                                .then(
                                    Commands.argument(MONTH_ARGUMENT, StringArgument.word())
                                        .suggests(MONTH_SUGGESTIONS)
                                        .executes(
                                            context ->
                                                setDay(
                                                    context,
                                                    false,
                                                    StringArgument.getString(
                                                        context, MONTH_ARGUMENT)))))));
  }

  public static int setDay(
      CommandContext<CommandSourceStack> context, boolean fromHand, String monthName)
      throws CommandSyntaxException {
    CommandSourceStack source = context.getSource();
    String trackId = StringArgument.getString(context, TRACK_ARGUMENT);
    int day = IntegerArgument.getInteger(context, DAY_ARGUMENT);
    int month =
        monthName == null
            ? RewardManager.today().getMonthValue()
            : TrackRewards.parseMonth(monthName);
    if (month < 1) {
      return sendFailureMessage(source, "Unknown month: " + monthName);
    }

    RewardDay rewardDay = null;
    MutableComponent rewardName = Component.literal("-");
    if (fromHand) {
      ItemStack itemStack = source.getPlayerOrException().getMainHandItem();
      RewardEntry rewardEntry = RewardItems.fromItemStack(itemStack, source.getServer().registryAccess());
      if (rewardEntry == null) {
        return sendFailureMessage(source, "Hold the reward item in your main hand.");
      }
      rewardDay = RewardDay.of(rewardEntry);
      rewardName = RewardItems.getDisplayName(rewardEntry, source.getServer().registryAccess());
    }

    RewardDay newRewardDay = rewardDay;
    Component error =
        TrackRegistry.editTrack(
            source.getServer(),
            trackId,
            track -> TrackEditor.setDay(track, month, day - 1, newRewardDay));
    if (error != null) {
      return sendFailureMessage(source, error);
    }
    RewardManager.syncAllOpenScreens();

    TrackDefinition track = TrackRegistry.get(trackId);
    if (track != null && track.shuffle()) {
      sendInfoMessage(
          source,
          Component.literal(
                  "► "
                      + trackId
                      + " is shuffled, the reward is given on a random day of the period.")
              .withStyle(ChatFormatting.YELLOW));
    }
    if (track != null && track.rewards().fill().mode() == FillSettings.Mode.REPEAT) {
      sendInfoMessage(
          source,
          Component.literal(
                  "► "
                      + trackId
                      + " repeats its rewards, the day list starts again after its last day.")
              .withStyle(ChatFormatting.YELLOW));
    }
    String monthInfo =
        track != null && track.type() == TrackType.MONTHLY
            ? " (" + Month.of(month).name().toLowerCase(Locale.ROOT) + ")"
            : "";
    sendSuccessMessage(
        source,
        Component.literal("Day " + day + monthInfo + " of " + trackId + " is now ")
            .append(rewardName));
    reportProblems(source, TrackRegistry.getLastProblems());
    return SINGLE_SUCCESS;
  }
}
