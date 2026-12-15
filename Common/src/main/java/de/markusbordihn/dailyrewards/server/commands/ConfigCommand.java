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
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

// Config sub commands of Daily Rewards 5.x.
public class ConfigCommand extends Command {

  private ConfigCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("config")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
        .then(
            Commands.literal("reload")
                .executes(context -> ReloadCommand.reload(context.getSource())))
        .then(Commands.literal("reset").executes(context -> reset(context.getSource())))
        .then(Commands.literal("clear").executes(context -> clear(context.getSource())));
  }

  public static int reset(CommandSourceStack context) {
    if (!BackupCommand.createBackupBefore(context, "config_reset")) {
      return FAILURE;
    }

    int changed = RewardManager.resetCurrentPeriod();
    return sendSuccessMessage(
        context, "Reset the current period of " + changed + " player track(s).");
  }

  public static int clear(CommandSourceStack context) {
    if (!BackupCommand.createBackupBefore(context, "config_clear")) {
      return FAILURE;
    }

    int players = RewardManager.clearAllData();
    return sendSuccessMessage(context, "Cleared all reward data of " + players + " player(s).");
  }
}
