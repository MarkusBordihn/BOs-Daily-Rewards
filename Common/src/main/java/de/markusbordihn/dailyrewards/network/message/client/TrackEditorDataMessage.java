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
import de.markusbordihn.dailyrewards.client.TrackEditorData;
import de.markusbordihn.dailyrewards.client.screen.editor.TrackEditorScreen;
import de.markusbordihn.dailyrewards.network.NetworkMessages;
import de.markusbordihn.dailyrewards.network.message.NetworkMessageRecord;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record TrackEditorDataMessage(CompoundTag data) implements NetworkMessageRecord {

  public static final ResourceLocation MESSAGE_ID =
      ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "editor_data");
  public static final CustomPacketPayload.Type<TrackEditorDataMessage> PAYLOAD_TYPE =
      new Type<>(MESSAGE_ID);
  public static final StreamCodec<RegistryFriendlyByteBuf, TrackEditorDataMessage> STREAM_CODEC =
      StreamCodec.of((buffer, message) -> message.write(buffer), TrackEditorDataMessage::create);

  public static TrackEditorDataMessage create(RegistryFriendlyByteBuf buffer) {
    return new TrackEditorDataMessage(buffer.readNbt());
  }

  @Override
  public void write(RegistryFriendlyByteBuf buffer) {
    buffer.writeNbt(this.data);
  }

  @Override
  public ResourceLocation id() {
    return MESSAGE_ID;
  }

  @Override
  public Type<TrackEditorDataMessage> type() {
    return PAYLOAD_TYPE;
  }

  @Override
  public void handleClient() {
    if (this.data != null) {
      TrackEditorScreen.handleData(
          TrackEditorData.parse(this.data), this.data.getBoolean(NetworkMessages.KEY_OPEN));
    }
  }
}
