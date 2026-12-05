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

package de.markusbordihn.dailyrewards.network;

import de.markusbordihn.dailyrewards.network.message.NetworkMessageRecord;
import de.markusbordihn.dailyrewards.network.message.client.RewardDataMessage;
import de.markusbordihn.dailyrewards.network.message.client.RewardToastMessage;
import de.markusbordihn.dailyrewards.network.message.client.TrackEditorDataMessage;
import de.markusbordihn.dailyrewards.network.message.server.ClaimRewardMessage;
import de.markusbordihn.dailyrewards.network.message.server.ClientHelloMessage;
import de.markusbordihn.dailyrewards.network.message.server.CloseRewardScreenMessage;
import de.markusbordihn.dailyrewards.network.message.server.CloseTrackEditorMessage;
import de.markusbordihn.dailyrewards.network.message.server.EditTrackDayMessage;
import de.markusbordihn.dailyrewards.network.message.server.OpenRewardScreenMessage;
import de.markusbordihn.dailyrewards.network.message.server.OpenTrackEditorMessage;
import de.markusbordihn.dailyrewards.network.message.server.SetTrackEnabledMessage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public class NetworkHandler implements NetworkHandlerInterface {

  public static void registerServerNetworkMessageHandler() {
    ServerPlayNetworking.registerGlobalReceiver(
        ClientHelloMessage.MESSAGE_ID,
        (server, serverPlayer, handler, buffer, responseSender) -> {
          ClientHelloMessage message = ClientHelloMessage.create(buffer);
          server.execute(() -> message.handleServer(serverPlayer));
        });

    ServerPlayNetworking.registerGlobalReceiver(
        CloseRewardScreenMessage.MESSAGE_ID,
        (server, serverPlayer, handler, buffer, responseSender) -> {
          CloseRewardScreenMessage message = CloseRewardScreenMessage.create(buffer);
          server.execute(() -> message.handleServer(serverPlayer));
        });

    ServerPlayNetworking.registerGlobalReceiver(
        ClaimRewardMessage.MESSAGE_ID,
        (server, serverPlayer, handler, buffer, responseSender) -> {
          ClaimRewardMessage message = ClaimRewardMessage.create(buffer);
          server.execute(() -> message.handleServer(serverPlayer));
        });

    ServerPlayNetworking.registerGlobalReceiver(
        OpenRewardScreenMessage.MESSAGE_ID,
        (server, serverPlayer, handler, buffer, responseSender) -> {
          OpenRewardScreenMessage message = OpenRewardScreenMessage.create(buffer);
          server.execute(() -> message.handleServer(serverPlayer));
        });

    ServerPlayNetworking.registerGlobalReceiver(
        OpenTrackEditorMessage.MESSAGE_ID,
        (server, serverPlayer, handler, buffer, responseSender) -> {
          OpenTrackEditorMessage message = OpenTrackEditorMessage.create(buffer);
          server.execute(() -> message.handleServer(serverPlayer));
        });

    ServerPlayNetworking.registerGlobalReceiver(
        EditTrackDayMessage.MESSAGE_ID,
        (server, serverPlayer, handler, buffer, responseSender) -> {
          EditTrackDayMessage message = EditTrackDayMessage.create(buffer);
          server.execute(() -> message.handleServer(serverPlayer));
        });

    ServerPlayNetworking.registerGlobalReceiver(
        SetTrackEnabledMessage.MESSAGE_ID,
        (server, serverPlayer, handler, buffer, responseSender) -> {
          SetTrackEnabledMessage message = SetTrackEnabledMessage.create(buffer);
          server.execute(() -> message.handleServer(serverPlayer));
        });

    ServerPlayNetworking.registerGlobalReceiver(
        CloseTrackEditorMessage.MESSAGE_ID,
        (server, serverPlayer, handler, buffer, responseSender) -> {
          CloseTrackEditorMessage message = CloseTrackEditorMessage.create(buffer);
          server.execute(() -> message.handleServer(serverPlayer));
        });
  }

  @Environment(EnvType.CLIENT)
  public static void registerClientNetworkMessageHandler() {
    ClientPlayNetworking.registerGlobalReceiver(
        RewardDataMessage.MESSAGE_ID,
        (client, handler, buffer, responseSender) -> {
          RewardDataMessage message = RewardDataMessage.create(buffer);
          client.execute(message::handleClient);
        });

    ClientPlayNetworking.registerGlobalReceiver(
        RewardToastMessage.MESSAGE_ID,
        (client, handler, buffer, responseSender) -> {
          RewardToastMessage message = RewardToastMessage.create(buffer);
          client.execute(message::handleClient);
        });

    ClientPlayNetworking.registerGlobalReceiver(
        TrackEditorDataMessage.MESSAGE_ID,
        (client, handler, buffer, responseSender) -> {
          TrackEditorDataMessage message = TrackEditorDataMessage.create(buffer);
          client.execute(message::handleClient);
        });
  }

  @Override
  public void sendToPlayer(NetworkMessageRecord message, ServerPlayer serverPlayer) {
    // Players without the mod (e.g. vanilla clients) do not know the channel.
    if (ServerPlayNetworking.canSend(serverPlayer, message.id())) {
      ServerPlayNetworking.send(serverPlayer, message.id(), message.payload());
    }
  }

  @Override
  public void sendToServer(NetworkMessageRecord message) {
    if (this.canSendToServer(message.id())) {
      ClientPlayNetworking.send(message.id(), message.payload());
    }
  }

  @Override
  public boolean canSendToServer(ResourceLocation messageId) {
    return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT
        && ClientPlayNetworking.canSend(messageId);
  }
}
