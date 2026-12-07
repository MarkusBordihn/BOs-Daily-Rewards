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
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

public class NetworkHandler implements NetworkHandlerInterface {

  public static void registerNetworkPayloads() {
    PayloadTypeRegistry.serverboundPlay()
        .register(ClientHelloMessage.PAYLOAD_TYPE, ClientHelloMessage.STREAM_CODEC);
    PayloadTypeRegistry.serverboundPlay()
        .register(CloseRewardScreenMessage.PAYLOAD_TYPE, CloseRewardScreenMessage.STREAM_CODEC);
    PayloadTypeRegistry.serverboundPlay()
        .register(ClaimRewardMessage.PAYLOAD_TYPE, ClaimRewardMessage.STREAM_CODEC);
    PayloadTypeRegistry.serverboundPlay()
        .register(OpenRewardScreenMessage.PAYLOAD_TYPE, OpenRewardScreenMessage.STREAM_CODEC);
    PayloadTypeRegistry.serverboundPlay()
        .register(OpenTrackEditorMessage.PAYLOAD_TYPE, OpenTrackEditorMessage.STREAM_CODEC);
    PayloadTypeRegistry.serverboundPlay()
        .register(EditTrackDayMessage.PAYLOAD_TYPE, EditTrackDayMessage.STREAM_CODEC);
    PayloadTypeRegistry.serverboundPlay()
        .register(SetTrackEnabledMessage.PAYLOAD_TYPE, SetTrackEnabledMessage.STREAM_CODEC);
    PayloadTypeRegistry.serverboundPlay()
        .register(CloseTrackEditorMessage.PAYLOAD_TYPE, CloseTrackEditorMessage.STREAM_CODEC);
    PayloadTypeRegistry.clientboundPlay()
        .register(RewardDataMessage.PAYLOAD_TYPE, RewardDataMessage.STREAM_CODEC);
    PayloadTypeRegistry.clientboundPlay()
        .register(RewardToastMessage.PAYLOAD_TYPE, RewardToastMessage.STREAM_CODEC);
    PayloadTypeRegistry.clientboundPlay()
        .register(TrackEditorDataMessage.PAYLOAD_TYPE, TrackEditorDataMessage.STREAM_CODEC);
  }

  public static void registerServerNetworkMessageHandler() {
    ServerPlayNetworking.registerGlobalReceiver(
        ClientHelloMessage.PAYLOAD_TYPE,
        (message, context) -> message.handleServer(context.player()));

    ServerPlayNetworking.registerGlobalReceiver(
        CloseRewardScreenMessage.PAYLOAD_TYPE,
        (message, context) -> message.handleServer(context.player()));

    ServerPlayNetworking.registerGlobalReceiver(
        ClaimRewardMessage.PAYLOAD_TYPE,
        (message, context) -> message.handleServer(context.player()));

    ServerPlayNetworking.registerGlobalReceiver(
        OpenRewardScreenMessage.PAYLOAD_TYPE,
        (message, context) -> message.handleServer(context.player()));

    ServerPlayNetworking.registerGlobalReceiver(
        OpenTrackEditorMessage.PAYLOAD_TYPE,
        (message, context) -> message.handleServer(context.player()));

    ServerPlayNetworking.registerGlobalReceiver(
        EditTrackDayMessage.PAYLOAD_TYPE,
        (message, context) -> message.handleServer(context.player()));

    ServerPlayNetworking.registerGlobalReceiver(
        SetTrackEnabledMessage.PAYLOAD_TYPE,
        (message, context) -> message.handleServer(context.player()));

    ServerPlayNetworking.registerGlobalReceiver(
        CloseTrackEditorMessage.PAYLOAD_TYPE,
        (message, context) -> message.handleServer(context.player()));
  }

  @Environment(EnvType.CLIENT)
  public static void registerClientNetworkMessageHandler() {
    ClientPlayNetworking.registerGlobalReceiver(
        RewardDataMessage.PAYLOAD_TYPE, (message, context) -> message.handleClient());

    ClientPlayNetworking.registerGlobalReceiver(
        RewardToastMessage.PAYLOAD_TYPE, (message, context) -> message.handleClient());

    ClientPlayNetworking.registerGlobalReceiver(
        TrackEditorDataMessage.PAYLOAD_TYPE, (message, context) -> message.handleClient());
  }

  @Override
  public void sendToPlayer(NetworkMessageRecord message, ServerPlayer serverPlayer) {
    // Players without the mod (e.g. vanilla clients) do not know the channel.
    if (ServerPlayNetworking.canSend(serverPlayer, message.type())) {
      ServerPlayNetworking.send(serverPlayer, message);
    }
  }

  @Override
  public void sendToServer(NetworkMessageRecord message) {
    if (this.canSendToServer(message.id())) {
      ClientPlayNetworking.send(message);
    }
  }

  @Override
  public boolean canSendToServer(Identifier messageId) {
    return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT
        && ClientPlayNetworking.canSend(messageId);
  }
}
