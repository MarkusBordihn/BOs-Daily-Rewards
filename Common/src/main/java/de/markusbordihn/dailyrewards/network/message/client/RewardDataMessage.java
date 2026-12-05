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
import de.markusbordihn.dailyrewards.client.screen.RewardScreens;
import de.markusbordihn.dailyrewards.network.NetworkMessages;
import de.markusbordihn.dailyrewards.network.message.NetworkMessageRecord;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record RewardDataMessage(CompoundTag data) implements NetworkMessageRecord {

  public static final ResourceLocation MESSAGE_ID =
      new ResourceLocation(Constants.MOD_ID, "reward_data");

  public static RewardDataMessage create(FriendlyByteBuf buffer) {
    return new RewardDataMessage(buffer.readNbt());
  }

  @Override
  public void write(FriendlyByteBuf buffer) {
    buffer.writeNbt(this.data);
  }

  @Override
  public ResourceLocation id() {
    return MESSAGE_ID;
  }

  @Override
  public void handleClient() {
    if (this.data != null) {
      RewardScreens.handleRewardData(
          ClientRewardData.parse(this.data), this.data.getBoolean(NetworkMessages.KEY_OPEN));
    }
  }
}
