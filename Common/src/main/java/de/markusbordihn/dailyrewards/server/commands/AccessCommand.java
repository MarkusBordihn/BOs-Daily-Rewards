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
import de.markusbordihn.dailyrewards.core.TrackEditor;
import de.markusbordihn.dailyrewards.data.player.PlayerProfile;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import de.markusbordihn.dailyrewards.rewards.TrackRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public class AccessCommand extends Command {

  private AccessCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("access")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
        .then(
            Commands.argument(TRACK_ARGUMENT, StringArgument.word())
                .suggests(TRACK_SUGGESTIONS)
                .then(Commands.literal("list").executes(AccessCommand::listPlayers))
                .then(Commands.literal("all").executes(AccessCommand::allowAllPlayers))
                .then(
                    Commands.literal("add")
                        .then(
                            Commands.argument(PLAYER_ARGUMENT, EntityArgument.player())
                                .executes(context -> changePlayer(context, true))))
                .then(
                    Commands.literal("remove")
                        .then(
                            Commands.argument(PLAYER_ARGUMENT, EntityArgument.player())
                                .executes(context -> changePlayer(context, false)))));
  }

  public static int listPlayers(CommandContext<CommandSourceStack> context) {
    CommandSourceStack source = context.getSource();
    String trackId = StringArgument.getString(context, TRACK_ARGUMENT);
    TrackDefinition track = getTrackOrSendFailure(source, trackId);
    if (track == null) {
      return FAILURE;
    }
    if (track.players().isEmpty()) {
      sendInfoMessage(
          source, Component.literal("Track " + trackId + " is available for all players."));
    } else {
      sendInfoMessage(
          source,
          Component.literal(
              "Track "
                  + trackId
                  + " is only available for: "
                  + String.join(", ", getPlayerNames(source, track.players()))));
    }
    if (!track.rewards().monthPlayers().isEmpty()) {
      sendInfoMessage(
          source,
          Component.literal(
              "Some months have their own player list: " + track.rewards().monthPlayers().keySet()));
    }
    return SINGLE_SUCCESS;
  }

  public static int allowAllPlayers(CommandContext<CommandSourceStack> context) {
    CommandSourceStack source = context.getSource();
    String trackId = StringArgument.getString(context, TRACK_ARGUMENT);
    Component error =
        TrackRegistry.editTrack(source.getServer(), trackId, TrackEditor::clearPlayers);
    if (error != null) {
      return sendFailureMessage(source, error);
    }
    RewardManager.syncAllOpenScreens();
    return sendSuccessMessage(source, "Track " + trackId + " is now available for all players.");
  }

  public static int changePlayer(CommandContext<CommandSourceStack> context, boolean add)
      throws CommandSyntaxException {
    CommandSourceStack source = context.getSource();
    String trackId = StringArgument.getString(context, TRACK_ARGUMENT);
    ServerPlayer serverPlayer = EntityArgument.getPlayer(context, PLAYER_ARGUMENT);
    String playerName = serverPlayer.getGameProfile().name();
    String uuid = serverPlayer.getUUID().toString();
    Component error =
        TrackRegistry.editTrack(
            source.getServer(),
            trackId,
            track ->
                add ? TrackEditor.addPlayer(track, uuid) : TrackEditor.removePlayer(track, uuid));
    if (error != null) {
      return sendFailureMessage(source, error);
    }
    RewardManager.syncAllOpenScreens();
    if (add) {
      return sendSuccessMessage(
          source,
          playerName
              + " can now use track "
              + trackId
              + " (only players in the list get this track).");
    }
    sendSuccessMessage(source, playerName + " was removed from track " + trackId + ".");
    TrackDefinition track = TrackRegistry.get(trackId);
    if (track != null && track.players().isEmpty()) {
      sendInfoMessage(
          source,
          Component.literal(
              "► The player list is empty, so the track is available for all players again. Use /"
                  + "dailyrewards disable "
                  + trackId
                  + " to turn it off."));
    }
    return SINGLE_SUCCESS;
  }

  private static List<String> getPlayerNames(CommandSourceStack source, List<String> players) {
    List<String> result = new ArrayList<>();
    for (String entry : players) {
      String name = entry;
      try {
        UUID uuid = UUID.fromString(entry);
        ServerPlayer serverPlayer = source.getServer().getPlayerList().getPlayer(uuid);
        String storedName =
            RewardManager.isRunning()
                ? RewardManager.getData().findProfile(uuid).map(PlayerProfile::name).orElse("")
                : "";
        if (serverPlayer != null) {
          name = serverPlayer.getGameProfile().name();
        } else if (!storedName.isEmpty()) {
          name = storedName;
        }
      } catch (IllegalArgumentException exception) {
        // Player names are allowed as well.
      }
      result.add(name);
    }
    return result;
  }
}
