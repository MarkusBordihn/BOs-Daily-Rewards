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

package de.markusbordihn.dailyrewards.network.message.client;

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.client.ClientRewardData;
import de.markusbordihn.dailyrewards.client.toast.RewardToast;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.network.message.NetworkMessageRecord;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public record RewardToastMessage(
    List<String> trackTitles,
    int day,
    ItemStack itemStack,
    RewardRarity rarity,
    boolean milestone)
    implements NetworkMessageRecord {

  public static final Identifier MESSAGE_ID =
      Identifier.fromNamespaceAndPath(Constants.MOD_ID, "reward_toast");
  public static final CustomPacketPayload.Type<RewardToastMessage> PAYLOAD_TYPE =
      new Type<>(MESSAGE_ID);
  private static final StreamCodec<ByteBuf, List<String>> TRACK_TITLES_CODEC =
      ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list());
  public static final StreamCodec<RegistryFriendlyByteBuf, RewardToastMessage> STREAM_CODEC =
      StreamCodec.of((buffer, message) -> message.write(buffer), RewardToastMessage::create);

  public static RewardToastMessage create(RegistryFriendlyByteBuf buffer) {
    return new RewardToastMessage(
        TRACK_TITLES_CODEC.decode(buffer),
        buffer.readVarInt(),
        ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer),
        buffer.readEnum(RewardRarity.class),
        buffer.readBoolean());
  }

  @Override
  public void write(RegistryFriendlyByteBuf buffer) {
    TRACK_TITLES_CODEC.encode(buffer, this.trackTitles);
    buffer.writeVarInt(this.day);
    ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, this.itemStack);
    buffer.writeEnum(this.rarity);
    buffer.writeBoolean(this.milestone);
  }

  @Override
  public Identifier id() {
    return MESSAGE_ID;
  }

  @Override
  public Type<RewardToastMessage> type() {
    return PAYLOAD_TYPE;
  }

  @Override
  public void handleClient() {
    RewardToast.show(
        this.trackTitles.stream().map(ClientRewardData::parseComponent).toList(),
        this.day + 1,
        this.itemStack,
        this.rarity,
        this.milestone);
  }
}
