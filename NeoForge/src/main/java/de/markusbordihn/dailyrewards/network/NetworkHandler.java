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

import de.markusbordihn.dailyrewards.client.NeoForgeClientNetwork;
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
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(bus = EventBusSubscriber.Bus.MOD)
public class NetworkHandler implements NetworkHandlerInterface {

  @SubscribeEvent
  public static void handleRegisterPayloadHandlersEvent(RegisterPayloadHandlersEvent event) {
    // The channel is optional on both sides, so vanilla clients and servers can still connect.
    PayloadRegistrar registrar =
        event.registrar(String.valueOf(NetworkMessages.PROTOCOL_VERSION)).optional();
    registerServerMessage(
        registrar, ClientHelloMessage.PAYLOAD_TYPE, ClientHelloMessage.STREAM_CODEC);
    registerServerMessage(
        registrar, CloseRewardScreenMessage.PAYLOAD_TYPE, CloseRewardScreenMessage.STREAM_CODEC);
    registerServerMessage(
        registrar, ClaimRewardMessage.PAYLOAD_TYPE, ClaimRewardMessage.STREAM_CODEC);
    registerServerMessage(
        registrar, OpenRewardScreenMessage.PAYLOAD_TYPE, OpenRewardScreenMessage.STREAM_CODEC);
    registerServerMessage(
        registrar, OpenTrackEditorMessage.PAYLOAD_TYPE, OpenTrackEditorMessage.STREAM_CODEC);
    registerServerMessage(
        registrar, EditTrackDayMessage.PAYLOAD_TYPE, EditTrackDayMessage.STREAM_CODEC);
    registerServerMessage(
        registrar, SetTrackEnabledMessage.PAYLOAD_TYPE, SetTrackEnabledMessage.STREAM_CODEC);
    registerServerMessage(
        registrar, CloseTrackEditorMessage.PAYLOAD_TYPE, CloseTrackEditorMessage.STREAM_CODEC);
    registerClientMessage(
        registrar, RewardDataMessage.PAYLOAD_TYPE, RewardDataMessage.STREAM_CODEC);
    registerClientMessage(
        registrar, RewardToastMessage.PAYLOAD_TYPE, RewardToastMessage.STREAM_CODEC);
    registerClientMessage(
        registrar, TrackEditorDataMessage.PAYLOAD_TYPE, TrackEditorDataMessage.STREAM_CODEC);
  }

  private static <T extends NetworkMessageRecord> void registerServerMessage(
      PayloadRegistrar registrar,
      CustomPacketPayload.Type<T> payloadType,
      StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) {
    registrar.playToServer(
        payloadType,
        streamCodec,
        (message, context) -> message.handleServer((ServerPlayer) context.player()));
  }

  private static <T extends NetworkMessageRecord> void registerClientMessage(
      PayloadRegistrar registrar,
      CustomPacketPayload.Type<T> payloadType,
      StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) {
    registrar.playToClient(payloadType, streamCodec, (message, context) -> message.handleClient());
  }

  @Override
  public void sendToPlayer(NetworkMessageRecord message, ServerPlayer serverPlayer) {
    if (serverPlayer.connection != null
        && serverPlayer.connection.getConnection().channel() != null
        && serverPlayer.connection.hasChannel(message.type())) {
      PacketDistributor.sendToPlayer(serverPlayer, message);
    }
  }

  @Override
  public void sendToServer(NetworkMessageRecord message) {
    if (this.canSendToServer(message.id())) {
      PacketDistributor.sendToServer(message);
    }
  }

  @Override
  public boolean canSendToServer(ResourceLocation messageId) {
    return FMLEnvironment.dist.isClient() && NeoForgeClientNetwork.isServerPresent(messageId);
  }
}
