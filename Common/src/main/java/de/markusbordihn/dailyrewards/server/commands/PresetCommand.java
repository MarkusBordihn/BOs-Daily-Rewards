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
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;

public class PresetCommand extends Command {

  private static final String NAME_ARGUMENT = "name";

  private PresetCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("preset")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
        .then(
            Commands.argument(NAME_ARGUMENT, StringArgument.word())
                .suggests(
                    SuggestionProviders.serverOnly(
                        (server, context, builder) ->
                            SuggestionContext.suggest(TrackRegistry.PRESETS.keySet(), builder)))
                .executes(
                    context ->
                        installPreset(
                            context.getSource(),
                            StringArgument.getString(context, NAME_ARGUMENT),
                            false))
                .then(
                    Commands.literal("overwrite")
                        .executes(
                            context ->
                                installPreset(
                                    context.getSource(),
                                    StringArgument.getString(context, NAME_ARGUMENT),
                                    true))));
  }

  public static int installPreset(CommandSourceStack context, String name, boolean overwrite) {
    String preset = name.toLowerCase(Locale.ROOT);
    if (!TrackRegistry.PRESETS.containsKey(preset)) {
      return sendFailureMessage(context, "Unknown preset: " + name);
    }
    if (overwrite && !BackupCommand.createBackupBefore(context, "preset_" + preset)) {
      return FAILURE;
    }

    int written = TrackRegistry.installPreset(preset, overwrite);
    if (overwrite) {
      for (String trackId : TrackRegistry.PRESETS.get(preset)) {
        TrackRegistry.importTemplates(context.getServer(), trackId);
      }
    }
    List<String> problems = RewardManager.reload();
    sendSuccessMessage(
        context,
        "Installed preset "
            + preset
            + " ("
            + written
            + " new file(s)). Existing files are only replaced with 'overwrite'.");
    reportProblems(context, problems);
    return SINGLE_SUCCESS;
  }
}
