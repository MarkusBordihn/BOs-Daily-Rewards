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
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class NetworkHandler implements NetworkHandlerInterface {

  public static final String PROTOCOL_VERSION = String.valueOf(NetworkMessages.PROTOCOL_VERSION);

  // The channel is optional on both sides, so vanilla clients and servers can still connect.
  public static final SimpleChannel INSTANCE =
      NetworkRegistry.newSimpleChannel(
          new ResourceLocation(Constants.MOD_ID, "network"),
          () -> PROTOCOL_VERSION,
          NetworkRegistry.acceptMissingOr(PROTOCOL_VERSION),
          NetworkRegistry.acceptMissingOr(PROTOCOL_VERSION));

  private static int packetId = 0;

  public static void registerNetworkMessageHandler() {
    registerServerMessage(ClientHelloMessage.class, ClientHelloMessage::create);
    registerServerMessage(CloseRewardScreenMessage.class, CloseRewardScreenMessage::create);
    registerServerMessage(ClaimRewardMessage.class, ClaimRewardMessage::create);
    registerServerMessage(OpenRewardScreenMessage.class, OpenRewardScreenMessage::create);
    registerServerMessage(OpenTrackEditorMessage.class, OpenTrackEditorMessage::create);
    registerServerMessage(EditTrackDayMessage.class, EditTrackDayMessage::create);
    registerServerMessage(SetTrackEnabledMessage.class, SetTrackEnabledMessage::create);
    registerServerMessage(CloseTrackEditorMessage.class, CloseTrackEditorMessage::create);
    registerClientMessage(RewardDataMessage.class, RewardDataMessage::create);
    registerClientMessage(RewardToastMessage.class, RewardToastMessage::create);
    registerClientMessage(TrackEditorDataMessage.class, TrackEditorDataMessage::create);
  }

  private static <T extends NetworkMessageRecord> void registerServerMessage(
      Class<T> messageClass, Function<FriendlyByteBuf, T> decoder) {
    INSTANCE.registerMessage(
        packetId++,
        messageClass,
        NetworkMessageRecord::write,
        decoder,
        (T message, Supplier<NetworkEvent.Context> contextSupplier) -> {
          NetworkEvent.Context context = contextSupplier.get();
          ServerPlayer serverPlayer = context.getSender();
          context.enqueueWork(() -> message.handleServer(serverPlayer));
          context.setPacketHandled(true);
        },
        Optional.of(NetworkDirection.PLAY_TO_SERVER));
  }

  private static <T extends NetworkMessageRecord> void registerClientMessage(
      Class<T> messageClass, Function<FriendlyByteBuf, T> decoder) {
    INSTANCE.registerMessage(
        packetId++,
        messageClass,
        NetworkMessageRecord::write,
        decoder,
        (T message, Supplier<NetworkEvent.Context> contextSupplier) -> {
          NetworkEvent.Context context = contextSupplier.get();
          context.enqueueWork(
              () -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> message::handleClient));
          context.setPacketHandled(true);
        },
        Optional.of(NetworkDirection.PLAY_TO_CLIENT));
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
    if (isRemotePresent(serverPlayer.connection.connection)) {
      INSTANCE.send(PacketDistributor.PLAYER.with(() -> serverPlayer), message);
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
