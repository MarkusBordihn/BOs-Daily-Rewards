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

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.item.ItemStack;

public class NetworkMessages {

  public static final int PROTOCOL_VERSION = 1;

  public static final String KEY_OPEN = "Open";
  public static final String KEY_TRACK = "Track";
  public static final String KEY_TRACKS = "Tracks";
  public static final String KEY_ALLOW_SWITCH = "AllowSwitch";
  public static final String KEY_FORCED_STYLE = "ForcedStyle";
  public static final String KEY_OLDER = "Older";
  public static final String KEY_TEST_STYLE = "TestStyle";
  public static final String KEY_CLASSIC_VIEW = "ClassicView";
  public static final String KEY_DATE_FORMAT = "DateFormat";

  private NetworkMessages() {}

  public static Tag saveItemStack(ItemStack itemStack, HolderLookup.Provider registries) {
    return ItemStack.OPTIONAL_CODEC
        .encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), itemStack)
        .getOrThrow();
  }

  public static ItemStack parseItemStack(CompoundTag tag, HolderLookup.Provider registries) {
    return ItemStack.OPTIONAL_CODEC
        .parse(registries.createSerializationContext(NbtOps.INSTANCE), tag)
        .result()
        .orElse(ItemStack.EMPTY);
  }

  public static String componentToJson(Component component, HolderLookup.Provider registries) {
    return ComponentSerialization.CODEC
        .encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), component)
        .getOrThrow()
        .toString();
  }

  public static Component componentFromJson(String json, HolderLookup.Provider registries) {
    return ComponentSerialization.CODEC
        .parse(
            registries.createSerializationContext(JsonOps.INSTANCE), JsonParser.parseString(json))
        .getOrThrow();
  }
}
