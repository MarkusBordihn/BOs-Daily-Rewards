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
import de.markusbordihn.dailyrewards.network.message.NetworkMessageRecord;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

// With claimAll an empty trackId claims the rewards of all tracks.
public record ClaimRewardMessage(String trackId, int day, boolean claimAll)
    implements NetworkMessageRecord {

  public static final ResourceLocation MESSAGE_ID =
      ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "claim");
  public static final CustomPacketPayload.Type<ClaimRewardMessage> PAYLOAD_TYPE =
      new Type<>(MESSAGE_ID);
  public static final StreamCodec<RegistryFriendlyByteBuf, ClaimRewardMessage> STREAM_CODEC =
      StreamCodec.of((buffer, message) -> message.write(buffer), ClaimRewardMessage::create);

  public static ClaimRewardMessage create(RegistryFriendlyByteBuf buffer) {
    return new ClaimRewardMessage(buffer.readUtf(), buffer.readVarInt(), buffer.readBoolean());
  }

  @Override
  public void write(RegistryFriendlyByteBuf buffer) {
    buffer.writeUtf(this.trackId == null ? "" : this.trackId);
    buffer.writeVarInt(this.day);
    buffer.writeBoolean(this.claimAll);
  }

  @Override
  public ResourceLocation id() {
    return MESSAGE_ID;
  }

  @Override
  public Type<ClaimRewardMessage> type() {
    return PAYLOAD_TYPE;
  }

  @Override
  public void handleServer(ServerPlayer serverPlayer) {
    String track = this.trackId == null || this.trackId.isEmpty() ? null : this.trackId;
    if (this.claimAll) {
      RewardManager.claimAll(serverPlayer, track, true);
    } else if (track != null) {
      RewardManager.claimDay(serverPlayer, track, this.day);
    }
  }
}
