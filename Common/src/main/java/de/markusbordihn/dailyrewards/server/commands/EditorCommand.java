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
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.markusbordihn.dailyrewards.commands.Command;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import de.markusbordihn.dailyrewards.rewards.TrackEditorService;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;

public class EditorCommand extends Command {

  private EditorCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("editor")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
        .executes(context -> open(context.getSource(), null))
        .then(
            Commands.argument(TRACK_ARGUMENT, StringArgument.word())
                .suggests(TRACK_SUGGESTIONS)
                .executes(
                    context ->
                        open(
                            context.getSource(),
                            StringArgument.getString(context, TRACK_ARGUMENT))));
  }

  public static int open(CommandSourceStack context, String trackId)
      throws CommandSyntaxException {
    if (trackId != null && getTrackOrSendFailure(context, trackId) == null) {
      return FAILURE;
    }

    TrackEditorService.open(
        context.getPlayerOrException(), trackId, RewardManager.today().getMonthValue(), 0);
    return SINGLE_SUCCESS;
  }
}
