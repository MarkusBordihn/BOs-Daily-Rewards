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
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import java.util.Collection;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.server.level.ServerPlayer;

public class ShowCommand extends Command {

  private ShowCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("show")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
        .then(
            Commands.argument(PLAYER_ARGUMENT, EntityArgument.players())
                .executes(context -> show(context, null))
                .then(
                    Commands.argument(TRACK_ARGUMENT, StringArgument.word())
                        .suggests(TRACK_SUGGESTIONS)
                        .executes(
                            context ->
                                show(
                                    context,
                                    StringArgument.getString(context, TRACK_ARGUMENT)))));
  }

  public static int show(CommandContext<CommandSourceStack> context, String trackId)
      throws CommandSyntaxException {
    if (trackId != null && getTrackOrSendFailure(context.getSource(), trackId) == null) {
      return FAILURE;
    }
    Collection<ServerPlayer> serverPlayers = EntityArgument.getPlayers(context, PLAYER_ARGUMENT);
    for (ServerPlayer serverPlayer : serverPlayers) {
      RewardManager.openScreen(serverPlayer, trackId);
    }
    return serverPlayers.size();
  }
}
