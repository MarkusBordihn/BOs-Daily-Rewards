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

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.client.ForgeClientNetwork;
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
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

public class NetworkHandler implements NetworkHandlerInterface {

  // The channel is optional on both sides, so vanilla clients and servers can still connect.
  public static final SimpleChannel INSTANCE =
      ChannelBuilder.named(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "network"))
          .networkProtocolVersion(NetworkMessages.PROTOCOL_VERSION)
          .optional()
          .simpleChannel();

  public static void registerNetworkMessageHandler() {
    registerServerMessage(ClientHelloMessage.class, ClientHelloMessage.STREAM_CODEC);
    registerServerMessage(CloseRewardScreenMessage.class, CloseRewardScreenMessage.STREAM_CODEC);
    registerServerMessage(ClaimRewardMessage.class, ClaimRewardMessage.STREAM_CODEC);
    registerServerMessage(OpenRewardScreenMessage.class, OpenRewardScreenMessage.STREAM_CODEC);
    registerServerMessage(OpenTrackEditorMessage.class, OpenTrackEditorMessage.STREAM_CODEC);
    registerServerMessage(EditTrackDayMessage.class, EditTrackDayMessage.STREAM_CODEC);
    registerServerMessage(SetTrackEnabledMessage.class, SetTrackEnabledMessage.STREAM_CODEC);
    registerServerMessage(CloseTrackEditorMessage.class, CloseTrackEditorMessage.STREAM_CODEC);
    registerClientMessage(RewardDataMessage.class, RewardDataMessage.STREAM_CODEC);
    registerClientMessage(RewardToastMessage.class, RewardToastMessage.STREAM_CODEC);
    registerClientMessage(TrackEditorDataMessage.class, TrackEditorDataMessage.STREAM_CODEC);
  }

  private static <T extends NetworkMessageRecord> void registerServerMessage(
      Class<T> messageClass, StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) {
    INSTANCE
        .messageBuilder(messageClass, NetworkDirection.PLAY_TO_SERVER)
        .codec(streamCodec)
        .consumerMainThread((message, context) -> message.handleServer(context.getSender()))
        .add();
  }

  private static <T extends NetworkMessageRecord> void registerClientMessage(
      Class<T> messageClass, StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) {
    INSTANCE
        .messageBuilder(messageClass, NetworkDirection.PLAY_TO_CLIENT)
        .codec(streamCodec)
        .consumerMainThread(
            (message, context) ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> message::handleClient))
        .add();
  }

  public static boolean isRemotePresent(Connection connection) {
    // net.minecraftforge.common.util.FakePlayer and GameTest mock players have no channel.
    return connection != null
        && connection.channel() != null
        && INSTANCE.isRemotePresent(connection);
  }

  @Override
  public void sendToPlayer(NetworkMessageRecord message, ServerPlayer serverPlayer) {
    // Players without the mod (e.g. vanilla clients) do not know the channel.
    if (isRemotePresent(serverPlayer.connection.getConnection())) {
      INSTANCE.send(message, PacketDistributor.PLAYER.with(serverPlayer));
    }
  }

  @Override
  public void sendToServer(NetworkMessageRecord message) {
    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ForgeClientNetwork.sendToServer(message));
  }

  @Override
  public boolean canSendToServer(ResourceLocation messageId) {
    return Boolean.TRUE.equals(
        DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> ForgeClientNetwork::isServerPresent));
  }
}
