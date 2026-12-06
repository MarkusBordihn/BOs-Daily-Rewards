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
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.network.message.NetworkMessageRecord;
import de.markusbordihn.dailyrewards.rewards.TrackEditorService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record EditTrackDayMessage(
    String trackId,
    int month,
    int dayIndex,
    Operation operation,
    int entryIndex,
    int inventorySlot,
    int count,
    RewardRarity rarity,
    String revision)
    implements NetworkMessageRecord {

  public static final ResourceLocation MESSAGE_ID =
      ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "edit_day");
  public static final CustomPacketPayload.Type<EditTrackDayMessage> PAYLOAD_TYPE =
      new Type<>(MESSAGE_ID);
  public static final StreamCodec<RegistryFriendlyByteBuf, EditTrackDayMessage> STREAM_CODEC =
      StreamCodec.of((buffer, message) -> message.write(buffer), EditTrackDayMessage::create);

  public static EditTrackDayMessage addFromInventory(
      String trackId, int month, int dayIndex, int inventorySlot, String revision) {
    return new EditTrackDayMessage(
        trackId,
        month,
        dayIndex,
        Operation.ADD_FROM_INVENTORY,
        0,
        inventorySlot,
        0,
        RewardRarity.COMMON,
        revision);
  }

  public static EditTrackDayMessage setCount(
      String trackId, int month, int dayIndex, int entryIndex, int count, String revision) {
    return new EditTrackDayMessage(
        trackId,
        month,
        dayIndex,
        Operation.SET_COUNT,
        entryIndex,
        0,
        count,
        RewardRarity.COMMON,
        revision);
  }

  public static EditTrackDayMessage setRarity(
      String trackId,
      int month,
      int dayIndex,
      int entryIndex,
      RewardRarity rarity,
      String revision) {
    return new EditTrackDayMessage(
        trackId, month, dayIndex, Operation.SET_RARITY, entryIndex, 0, 0, rarity, revision);
  }

  public static EditTrackDayMessage removeEntry(
      String trackId, int month, int dayIndex, int entryIndex, String revision) {
    return new EditTrackDayMessage(
        trackId,
        month,
        dayIndex,
        Operation.REMOVE_ENTRY,
        entryIndex,
        0,
        0,
        RewardRarity.COMMON,
        revision);
  }

  public static EditTrackDayMessage clearDay(
      String trackId, int month, int dayIndex, String revision) {
    return new EditTrackDayMessage(
        trackId,
        month,
        dayIndex,
        Operation.CLEAR_DAY,
        0,
        0,
        0,
        RewardRarity.COMMON,
        revision);
  }

  public static EditTrackDayMessage create(RegistryFriendlyByteBuf buffer) {
    return new EditTrackDayMessage(
        buffer.readUtf(),
        buffer.readVarInt(),
        buffer.readVarInt(),
        buffer.readEnum(Operation.class),
        buffer.readVarInt(),
        buffer.readVarInt(),
        buffer.readVarInt(),
        buffer.readEnum(RewardRarity.class),
        buffer.readUtf());
  }

  @Override
  public void write(RegistryFriendlyByteBuf buffer) {
    buffer.writeUtf(this.trackId);
    buffer.writeVarInt(this.month);
    buffer.writeVarInt(this.dayIndex);
    buffer.writeEnum(this.operation);
    buffer.writeVarInt(this.entryIndex);
    buffer.writeVarInt(this.inventorySlot);
    buffer.writeVarInt(this.count);
    buffer.writeEnum(this.rarity);
    buffer.writeUtf(this.revision);
  }

  @Override
  public ResourceLocation id() {
    return MESSAGE_ID;
  }

  @Override
  public Type<EditTrackDayMessage> type() {
    return PAYLOAD_TYPE;
  }

  @Override
  public void handleServer(ServerPlayer serverPlayer) {
    TrackEditorService.handleEdit(serverPlayer, this);
  }

  public enum Operation {
    ADD_FROM_INVENTORY,
    SET_COUNT,
    SET_RARITY,
    REMOVE_ENTRY,
    CLEAR_DAY
  }
}
