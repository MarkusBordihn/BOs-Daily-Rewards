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

package de.markusbordihn.dailyrewards.network.message.server;

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.commands.Command;
import de.markusbordihn.dailyrewards.network.message.NetworkMessageRecord;
import de.markusbordihn.dailyrewards.rewards.Messages;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record OpenRewardScreenMessage() implements NetworkMessageRecord {

  public static final ResourceLocation MESSAGE_ID =
      ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "open_screen");
  public static final CustomPacketPayload.Type<OpenRewardScreenMessage> PAYLOAD_TYPE =
      new Type<>(MESSAGE_ID);
  public static final StreamCodec<RegistryFriendlyByteBuf, OpenRewardScreenMessage> STREAM_CODEC =
      StreamCodec.of((buffer, message) -> message.write(buffer), OpenRewardScreenMessage::create);

  public static OpenRewardScreenMessage create(RegistryFriendlyByteBuf buffer) {
    return new OpenRewardScreenMessage();
  }

  @Override
  public void write(RegistryFriendlyByteBuf buffer) {}

  @Override
  public ResourceLocation id() {
    return MESSAGE_ID;
  }

  @Override
  public Type<OpenRewardScreenMessage> type() {
    return PAYLOAD_TYPE;
  }

  @Override
  public void handleServer(ServerPlayer serverPlayer) {
    if (!Command.canUsePlayerCommands(serverPlayer.createCommandSourceStack())) {
      serverPlayer.sendSystemMessage(
          Messages.translate("command_disabled", "The reward command is disabled on this server."));
      return;
    }

    RewardManager.openScreen(serverPlayer, null);
  }
}
