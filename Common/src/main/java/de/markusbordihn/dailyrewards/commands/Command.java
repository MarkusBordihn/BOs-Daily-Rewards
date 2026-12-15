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

package de.markusbordihn.dailyrewards.commands;

import com.mojang.brigadier.suggestion.SuggestionProvider;
import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.config.DailyRewardsConfig;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.rewards.Messages;
import de.markusbordihn.dailyrewards.rewards.TrackRegistry;
import java.time.Month;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.permissions.PermissionSet;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class Command {

  public static final int FAILURE = 0;
  public static final int SINGLE_SUCCESS = 1;
  public static final String PLAYER_ARGUMENT = "player";
  public static final String TRACK_ARGUMENT = "track";
  public static final String MONTH_ARGUMENT = "month";
  public static final String DAY_ARGUMENT = "day";
  private static final int MAX_REPORTED_PROBLEMS = 10;
  protected static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  public static final SuggestionProvider<CommandSourceStack> TRACK_SUGGESTIONS =
      SuggestionProviders.serverOnly(
          (server, context, builder) ->
              SuggestionContext.suggest(TrackRegistry.getTrackIds(), builder));

  public static final SuggestionProvider<CommandSourceStack> MONTH_SUGGESTIONS =
      SuggestionProviders.serverOnly(
          (server, context, builder) -> {
            List<String> months = new ArrayList<>();
            for (Month month : Month.values()) {
              months.add(month.name().toLowerCase(Locale.ROOT));
            }
            return SuggestionContext.suggest(months, builder);
          });

  protected Command() {}

  public static int sendFailureMessage(CommandSourceStack context, Component message) {
    context.sendFailure(message);
    return FAILURE;
  }

  public static int sendFailureMessage(CommandSourceStack context, String message) {
    return sendFailureMessage(context, Component.literal(message));
  }

  public static int sendSuccessMessage(CommandSourceStack context, Component message) {
    context.sendSuccess(() -> message, true);
    return SINGLE_SUCCESS;
  }

  public static int sendSuccessMessage(CommandSourceStack context, String message) {
    return sendSuccessMessage(context, Component.literal(message));
  }

  public static int sendSuccessMessage(
      CommandSourceStack context, String message, ChatFormatting formatting) {
    return sendSuccessMessage(context, Component.literal(message).withStyle(formatting));
  }

  public static void sendInfoMessage(CommandSourceStack context, Component message) {
    context.sendSuccess(() -> message, false);
  }

  public static boolean canUsePlayerCommands(CommandSourceStack context) {
    return DailyRewardsConfig.allowPlayerCommand || canUseGameMasterCommands(context);
  }

  public static boolean canUseGameMasterCommands(CommandSourceStack source) {
    return CommandPermissionLevels.LEVEL_GAMEMASTERS.check(source.permissions());
  }

  public static int sendPlayerCommandDisabledFailure(CommandSourceStack context) {
    return sendFailureMessage(
        context,
        Messages.translate("command_disabled", "The reward command is disabled on this server."));
  }

  public static boolean hasPermissionLevel(PermissionSet permissions, int permissionLevel) {
    return permissions.hasPermission(
        new Permission.HasCommandLevel(PermissionLevel.byId(permissionLevel)));
  }

  public static TrackDefinition getTrackOrSendFailure(CommandSourceStack source, String trackId) {
    TrackDefinition track = TrackRegistry.get(trackId);
    if (track == null) {
      sendFailureMessage(source, Messages.unknownTrack(trackId));
    }
    return track;
  }

  public static void reportProblems(CommandSourceStack context, List<String> problems) {
    if (problems.isEmpty()) {
      return;
    }
    context.sendFailure(
        Component.literal(
            problems.size() + " problem(s) found in the Daily Rewards config / track files:"));
    for (int index = 0; index < problems.size() && index < MAX_REPORTED_PROBLEMS; index++) {
      context.sendFailure(Component.literal(" - " + problems.get(index)));
    }
    if (problems.size() > MAX_REPORTED_PROBLEMS) {
      context.sendFailure(Component.literal(" ... see the server log for all problems."));
    }
  }

  public static void reportNotices(CommandSourceStack context) {
    for (String notice : TrackRegistry.getLastNotices()) {
      sendInfoMessage(context, Component.literal(notice).withStyle(ChatFormatting.YELLOW));
    }
  }
}
