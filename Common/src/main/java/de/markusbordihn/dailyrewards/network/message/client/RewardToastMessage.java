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
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public record RewardToastMessage(
    List<String> trackTitles,
    int day,
    ItemStack itemStack,
    RewardRarity rarity,
    boolean milestone)
    implements NetworkMessageRecord {

  public static final ResourceLocation MESSAGE_ID =
      new ResourceLocation(Constants.MOD_ID, "reward_toast");

  public static RewardToastMessage create(FriendlyByteBuf buffer) {
    return new RewardToastMessage(
        buffer.readList(FriendlyByteBuf::readUtf),
        buffer.readVarInt(),
        buffer.readItem(),
        buffer.readEnum(RewardRarity.class),
        buffer.readBoolean());
  }

  @Override
  public void write(FriendlyByteBuf buffer) {
    buffer.writeCollection(this.trackTitles, FriendlyByteBuf::writeUtf);
    buffer.writeVarInt(this.day);
    buffer.writeItem(this.itemStack);
    buffer.writeEnum(this.rarity);
    buffer.writeBoolean(this.milestone);
  }

  @Override
  public ResourceLocation id() {
    return MESSAGE_ID;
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
