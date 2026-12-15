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
import de.markusbordihn.dailyrewards.config.ConfigBackups;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public class BackupCommand extends Command {

  private static final String MANUAL_REASON = "manual";

  private BackupCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("backup")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
        .then(Commands.literal("list").executes(context -> listBackups(context.getSource())))
        .then(Commands.literal("create").executes(context -> createBackup(context.getSource())));
  }

  public static boolean createBackupBefore(CommandSourceStack context, String reason) {
    if (ConfigBackups.create(context.getServer(), reason).isPresent()) {
      return true;
    }

    sendFailureMessage(context, "Unable to create a backup, nothing was changed. See the log.");
    return false;
  }

  public static int createBackup(CommandSourceStack context) {
    Optional<Path> backup = ConfigBackups.create(context.getServer(), MANUAL_REASON);
    if (backup.isEmpty()) {
      return sendFailureMessage(context, "Unable to create a backup, see the log.");
    }

    return sendSuccessMessage(
        context,
        "Created backup config/daily_rewards/backups/" + backup.get().getFileName() + "/");
  }

  public static int listBackups(CommandSourceStack context) {
    List<Path> backups;
    try {
      backups = ConfigBackups.list(ConfigBackups.getBackupsDirectory());
    } catch (IOException exception) {
      log.error("Unable to list backups: {}", exception.getMessage());
      return sendFailureMessage(context, "Unable to list backups: " + exception.getMessage());
    }
    if (backups.isEmpty()) {
      return sendFailureMessage(context, "No backups found in config/daily_rewards/backups/.");
    }

    sendInfoMessage(
        context,
        Component.literal("Backups in config/daily_rewards/backups/ (newest first):")
            .withStyle(ChatFormatting.GOLD));
    for (Path backup : backups) {
      sendInfoMessage(context, Component.literal(" - " + backup.getFileName()));
    }
    return SINGLE_SUCCESS;
  }
}
