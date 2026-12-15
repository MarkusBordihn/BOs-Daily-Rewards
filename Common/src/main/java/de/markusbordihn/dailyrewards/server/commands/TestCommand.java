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
import de.markusbordihn.dailyrewards.data.config.ClassicView;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import de.markusbordihn.dailyrewards.network.ServerNetworkHandler;
import de.markusbordihn.dailyrewards.rewards.PlayerSessions;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.server.level.ServerPlayer;

public class TestCommand extends Command {

  private static final String STYLE_ARGUMENT = "style";

  private TestCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("test")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
        .then(
            Commands.argument(STYLE_ARGUMENT, StringArgument.word())
                .suggests(
                    SuggestionProviders.serverOnly(
                        (server, context, builder) ->
                            SuggestionContext.suggest(getStyleNames(), builder)))
                .executes(
                    context ->
                        test(
                            context.getSource(),
                            StringArgument.getString(context, STYLE_ARGUMENT),
                            null))
                .then(
                    Commands.argument(TRACK_ARGUMENT, StringArgument.word())
                        .suggests(TRACK_SUGGESTIONS)
                        .executes(
                            context ->
                                test(
                                    context.getSource(),
                                    StringArgument.getString(context, STYLE_ARGUMENT),
                                    StringArgument.getString(context, TRACK_ARGUMENT)))));
  }

  public static int test(CommandSourceStack context, String styleName, String trackId)
      throws CommandSyntaxException {
    ServerPlayer serverPlayer = context.getPlayerOrException();
    ScreenStyle style = ScreenStyle.parse(styleName, null);
    ClassicView view = ClassicView.parse(styleName, null);
    if (style == null) {
      return sendFailureMessage(
          context, "Unknown style, use: " + String.join(", ", getStyleNames()));
    }
    if (!RewardManager.isRunning()) {
      return FAILURE;
    }
    if (!PlayerSessions.hasClientMod(serverPlayer.getUUID())) {
      return sendFailureMessage(context, "The reward screens need Daily Rewards on the client.");
    }

    PlayerSessions.setScreenOpen(serverPlayer.getUUID(), true);
    ServerNetworkHandler.sendRewardData(
        serverPlayer,
        RewardManager.getData().profile(serverPlayer.getUUID()),
        true,
        trackId,
        style,
        view);
    return SINGLE_SUCCESS;
  }

  private static List<String> getStyleNames() {
    List<String> names = new ArrayList<>();
    for (ScreenStyle style : ScreenStyle.values()) {
      names.add(style.id());
    }
    for (ClassicView view : ClassicView.values()) {
      names.add(view.id());
    }
    return names;
  }
}
