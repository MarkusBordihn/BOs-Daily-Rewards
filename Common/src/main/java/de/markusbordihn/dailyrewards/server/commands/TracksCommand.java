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
import de.markusbordihn.dailyrewards.core.TrackLogic;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import de.markusbordihn.dailyrewards.rewards.Messages;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import de.markusbordihn.dailyrewards.rewards.TrackRegistry;
import java.time.LocalDate;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

public class TracksCommand extends Command {

  private TracksCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("tracks")
        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
        .executes(context -> listTracks(context.getSource()));
  }

  public static int listTracks(CommandSourceStack context) {
    LocalDate today = RewardManager.today();
    ServerPlayer serverPlayer = RewardManager.isRunning() ? context.getPlayer() : null;
    sendInfoMessage(context, Component.literal("Reward tracks:").withStyle(ChatFormatting.GOLD));
    for (TrackDefinition track : TrackRegistry.getTracks()) {
      boolean active = TrackLogic.isActive(track, today);
      String source =
          TrackRegistry.isEnforced(track.id())
              ? "enforced by " + TrackRegistry.getSource(track.id())
              : "world copy, editable";
      MutableComponent line =
          Component.literal(" - " + track.id() + " ")
              .append(Messages.trackTitle(track).copy().withStyle(ChatFormatting.WHITE))
              .append(
                  Component.literal(
                          " ["
                              + track.type().id()
                              + ", "
                              + track.display().screen().id()
                              + ", missed: "
                              + track.missedDays().id()
                              + ", "
                              + RewardManager.getOnlineMinutes(track)
                              + " min]")
                      .withStyle(ChatFormatting.GRAY))
              .append(
                  Component.literal(active ? " active" : " inactive")
                      .withStyle(active ? ChatFormatting.GREEN : ChatFormatting.RED))
              .append(Component.literal(" (" + source + ")").withStyle(ChatFormatting.DARK_GRAY));
      if (!track.enabled()) {
        line.append(Component.literal(" disabled").withStyle(ChatFormatting.RED));
      }
      if (serverPlayer != null && isCompletedBy(serverPlayer, track, today)) {
        line.append(Component.literal(" (completed)").withStyle(ChatFormatting.AQUA));
      }
      sendInfoMessage(context, line);
    }
    reportProblems(context, TrackRegistry.getLastProblems());
    reportNotices(context);
    return SINGLE_SUCCESS;
  }

  private static boolean isCompletedBy(
      ServerPlayer serverPlayer, TrackDefinition track, LocalDate today) {
    TrackState state =
        TrackLogic.rollover(
            track,
            RewardManager.getData().profile(serverPlayer.getUUID()).trackState(track.id()),
            today);
    return TrackLogic.isComplete(track, state, today);
  }
}
