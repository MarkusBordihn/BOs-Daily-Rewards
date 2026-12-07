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

package de.markusbordihn.dailyrewards.rewards;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.data.rewards.RewardType;
import de.markusbordihn.dailyrewards.saveddata.ItemStorage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class RewardItems {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private RewardItems() {}

  public static Optional<Item> getItem(String id) {
    Identifier location = Identifier.tryParse(id == null ? "" : id);
    if (location == null) {
      return Optional.empty();
    }
    return BuiltInRegistries.ITEM.getOptional(location).filter(item -> item != Items.AIR);
  }

  public static ItemStack toItemStack(RewardEntry entry, HolderLookup.Provider registries) {
    if (entry.type() != RewardType.ITEM) {
      return ItemStack.EMPTY;
    }
    Optional<Item> item = getItem(entry.id());
    if (item.isEmpty()) {
      log.error("Unknown reward item {}, please check your track configuration!", entry.id());
      return ItemStack.EMPTY;
    }
    ItemStack itemStack = new ItemStack(item.get(), entry.count());
    if (entry.components() != null) {
      try {
        itemStack.applyComponents(
            new ItemParser(registries)
                .parse(new StringReader(entry.id() + entry.components()))
                .components());
      } catch (CommandSyntaxException exception) {
        log.error(
            "Invalid components {} for reward item {}: {}",
            entry.components(),
            entry.id(),
            exception.getMessage());
      }
    }
    if (entry.name() != null && !itemStack.has(DataComponents.CUSTOM_NAME)) {
      itemStack.set(DataComponents.CUSTOM_NAME, Component.literal(entry.name()));
    }
    return itemStack;
  }

  public static ItemStack toDisplayStack(RewardEntry entry, HolderLookup.Provider registries) {
    if (entry.type() == RewardType.ITEM) {
      ItemStack itemStack = toItemStack(entry, registries);
      if (!itemStack.isEmpty()) {
        itemStack.setCount(
            Math.min(itemStack.getCount(), Math.min(64, itemStack.getMaxStackSize())));
        return itemStack;
      }
      return new ItemStack(Items.BARRIER);
    }
    ItemStack icon =
        getItem(entry.displayIcon()).map(ItemStack::new).orElse(new ItemStack(Items.PAPER));
    if (entry.type() == RewardType.XP && entry.icon() == null) {
      icon.setCount(Math.min(64, Math.max(1, entry.count() / 10)));
    }
    return icon;
  }

  public static RewardEntry fromItemStack(ItemStack itemStack, HolderLookup.Provider registries) {
    if (itemStack == null || itemStack.isEmpty()) {
      return null;
    }
    Tag componentsTag =
        DataComponentPatch.CODEC
            .encodeStart(
                registries.createSerializationContext(NbtOps.INSTANCE),
                itemStack.getComponentsPatch())
            .result()
            .orElse(null);
    return RewardEntry.item(
        BuiltInRegistries.ITEM.getKey(itemStack.getItem()).toString(),
        itemStack.getCount(),
        componentsTag instanceof CompoundTag compoundTag
            ? ItemStorage.componentsToText(compoundTag)
            : null);
  }

  public static MutableComponent getDisplayName(
      RewardEntry entry, HolderLookup.Provider registries) {
    if (entry.name() != null) {
      return Component.literal(entry.name());
    }
    return switch (entry.type()) {
      case ITEM -> {
        ItemStack itemStack = toItemStack(entry, registries);
        MutableComponent name =
            itemStack.isEmpty()
                ? Component.literal(entry.id())
                : itemStack.getHoverName().copy();
        yield entry.count() > 1 ? Component.literal(entry.count() + "x ").append(name) : name;
      }
      case XP -> Messages.translate("reward.xp", "%1$s experience", entry.count());
      case LOOT_TABLE -> Messages.translate("reward.loot_table", "Surprise loot");
      case COMMAND -> Messages.translate("reward.command", "Special reward");
      case SKIP_DAY -> Messages.translate("reward.skip_day", "Skip day");
      case LOCK_DAY -> Messages.translate("reward.lock_day", "Locked day");
      case EMPTY -> Messages.translate("reward.empty", "No reward");
    };
  }

  public static ChatFormatting getRarityColor(RewardRarity rarity) {
    return switch (rarity) {
      case COMMON -> ChatFormatting.WHITE;
      case UNCOMMON -> ChatFormatting.YELLOW;
      case RARE -> ChatFormatting.AQUA;
      case EPIC -> ChatFormatting.LIGHT_PURPLE;
      case LEGENDARY -> ChatFormatting.GOLD;
    };
  }

  public static List<Component> describe(
      List<RewardEntry> entries, HolderLookup.Provider registries) {
    List<Component> result = new ArrayList<>();
    for (RewardEntry entry : entries) {
      result.add(getDisplayName(entry, registries).withStyle(getRarityColor(entry.rarity())));
    }
    return result;
  }
}
