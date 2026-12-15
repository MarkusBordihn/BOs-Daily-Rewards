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
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import de.markusbordihn.dailyrewards.rewards.TrackRegistry;
import java.io.IOException;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;

public class TrackCommand extends Command {

  private TrackCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> registerEnable() {
    return Commands.literal("enable")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
        .then(
            Commands.argument(TRACK_ARGUMENT, StringArgument.word())
                .suggests(TRACK_SUGGESTIONS)
                .executes(
                    context ->
                        setEnabled(
                            context.getSource(),
                            StringArgument.getString(context, TRACK_ARGUMENT),
                            true)));
  }

  public static ArgumentBuilder<CommandSourceStack, ?> registerDisable() {
    return Commands.literal("disable")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
        .then(
            Commands.argument(TRACK_ARGUMENT, StringArgument.word())
                .suggests(TRACK_SUGGESTIONS)
                .executes(
                    context ->
                        setEnabled(
                            context.getSource(),
                            StringArgument.getString(context, TRACK_ARGUMENT),
                            false)));
  }

  public static ArgumentBuilder<CommandSourceStack, ?> registerRemove() {
    return Commands.literal("remove")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
        .then(
            Commands.argument(TRACK_ARGUMENT, StringArgument.word())
                .suggests(TRACK_SUGGESTIONS)
                .executes(
                    context ->
                        removeTrack(
                            context.getSource(),
                            StringArgument.getString(context, TRACK_ARGUMENT))));
  }

  public static ArgumentBuilder<CommandSourceStack, ?> registerImport() {
    return Commands.literal("import")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
        .executes(context -> importTracks(context.getSource(), null))
        .then(
            Commands.argument(TRACK_ARGUMENT, StringArgument.word())
                .suggests(TRACK_SUGGESTIONS)
                .executes(
                    context ->
                        importTracks(
                            context.getSource(),
                            StringArgument.getString(context, TRACK_ARGUMENT))));
  }

  public static ArgumentBuilder<CommandSourceStack, ?> registerExport() {
    return Commands.literal("export")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
        .executes(context -> exportTracks(context.getSource(), null))
        .then(
            Commands.argument(TRACK_ARGUMENT, StringArgument.word())
                .suggests(TRACK_SUGGESTIONS)
                .executes(
                    context ->
                        exportTracks(
                            context.getSource(),
                            StringArgument.getString(context, TRACK_ARGUMENT))));
  }

  public static int setEnabled(CommandSourceStack context, String trackId, boolean enabled) {
    Component error =
        TrackRegistry.editTrack(
            context.getServer(), trackId, track -> track.withEnabled(enabled));
    if (error != null) {
      return sendFailureMessage(context, error);
    }
    RewardManager.syncAllOpenScreens();
    return sendSuccessMessage(
        context, "Track " + trackId + " is now " + (enabled ? "enabled." : "disabled."));
  }

  public static int removeTrack(CommandSourceStack context, String trackId) {
    if (!BackupCommand.createBackupBefore(context, "track_remove")) {
      return FAILURE;
    }

    Component error = TrackRegistry.removeTrack(context.getServer(), trackId);
    if (error != null) {
      return sendFailureMessage(context, error);
    }
    RewardManager.syncAllOpenScreens();
    return sendSuccessMessage(
        context,
        "Removed track "
            + trackId
            + " from the world. Unclaimed rewards of players stay claimable with 'claim all'.");
  }

  public static int importTracks(CommandSourceStack context, String trackId) {
    if (!BackupCommand.createBackupBefore(context, "track_import")) {
      return FAILURE;
    }

    int imported = TrackRegistry.importTemplates(context.getServer(), trackId);
    RewardManager.syncAllOpenScreens();
    if (imported == 0) {
      sendFailureMessage(
          context,
          "No readable track file found for " + (trackId == null ? "any track" : trackId) + ".");
      reportProblems(context, TrackRegistry.getLastProblems());
      return FAILURE;
    }
    sendSuccessMessage(context, "Imported " + imported + " track file(s) into the world.");
    reportProblems(context, TrackRegistry.getLastProblems());
    return SINGLE_SUCCESS;
  }

  public static int exportTracks(CommandSourceStack context, String trackId) {
    try {
      int exported = TrackRegistry.exportTracks(context.getServer(), trackId);
      if (exported == 0) {
        return sendFailureMessage(
            context, "Nothing to export, enforced tracks are always read from their file.");
      }
      return sendSuccessMessage(
          context, "Exported " + exported + " track(s) to config/daily_rewards/tracks/.");
    } catch (IOException exception) {
      log.error("Unable to export tracks: {}", exception.getMessage());
      return sendFailureMessage(context, "Export failed: " + exception.getMessage());
    }
  }
}
