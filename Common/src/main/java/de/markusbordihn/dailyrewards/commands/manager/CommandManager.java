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

package de.markusbordihn.dailyrewards.commands.manager;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.core.LegacyConfigMigrator;
import de.markusbordihn.dailyrewards.server.commands.AccessCommand;
import de.markusbordihn.dailyrewards.server.commands.BackupCommand;
import de.markusbordihn.dailyrewards.server.commands.ClaimCommand;
import de.markusbordihn.dailyrewards.server.commands.ConfigCommand;
import de.markusbordihn.dailyrewards.server.commands.DebugCommand;
import de.markusbordihn.dailyrewards.server.commands.EditorCommand;
import de.markusbordihn.dailyrewards.server.commands.OpenCommand;
import de.markusbordihn.dailyrewards.server.commands.PresetCommand;
import de.markusbordihn.dailyrewards.server.commands.PreviewCommand;
import de.markusbordihn.dailyrewards.server.commands.ReloadCommand;
import de.markusbordihn.dailyrewards.server.commands.RewardCommand;
import de.markusbordihn.dailyrewards.server.commands.SetCommand;
import de.markusbordihn.dailyrewards.server.commands.ShowCommand;
import de.markusbordihn.dailyrewards.server.commands.TestCommand;
import de.markusbordihn.dailyrewards.server.commands.TrackCommand;
import de.markusbordihn.dailyrewards.server.commands.TracksCommand;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class CommandManager {

  protected static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private CommandManager() {}

  public static void registerCommands(CommandDispatcher<CommandSourceStack> commandDispatcher) {
    log.info(
        "{} /{} commands for {} ...",
        Constants.LOG_REGISTER_PREFIX,
        Constants.MOD_COMMAND,
        Constants.MOD_NAME);
    commandDispatcher.register(buildCommands());
  }

  private static LiteralArgumentBuilder<CommandSourceStack> buildCommands() {
    return Commands.literal(Constants.MOD_COMMAND)
        .executes(context -> OpenCommand.open(context.getSource(), null))
        .then(ClaimCommand.register())
        .then(OpenCommand.register())
        .then(ShowCommand.register())
        .then(ReloadCommand.register())
        .then(ConfigCommand.register())
        .then(PresetCommand.register())
        .then(BackupCommand.register())
        .then(SetCommand.register())
        .then(TrackCommand.registerEnable())
        .then(TrackCommand.registerDisable())
        .then(TrackCommand.registerRemove())
        .then(TrackCommand.registerImport())
        .then(TrackCommand.registerExport())
        .then(AccessCommand.register())
        .then(TracksCommand.register())
        .then(PreviewCommand.register())
        .then(EditorCommand.register())
        .then(RewardCommand.register("reward", LegacyConfigMigrator.DEFAULT_TRACK_ID))
        .then(RewardCommand.register("special_reward", LegacyConfigMigrator.SPECIAL_TRACK_ID))
        .then(TestCommand.register())
        .then(DebugCommand.register());
  }
}
