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

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.config.DailyRewardsConfig;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class RewardDelivery {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private RewardDelivery() {}

  public static RewardEntry give(
      ServerPlayer serverPlayer, RewardEntry entry, ClaimContext claimContext) {
    return switch (entry.type()) {
      case ITEM -> giveItemReward(serverPlayer, entry);
      case XP -> {
        serverPlayer.giveExperiencePoints(entry.count());
        yield null;
      }
      case COMMAND -> {
        runRewardCommands(serverPlayer, entry, claimContext);
        yield null;
      }
      case LOOT_TABLE -> giveLootTableReward(serverPlayer, entry);
      default -> null;
    };
  }

  private static RewardEntry giveItemReward(ServerPlayer serverPlayer, RewardEntry entry) {
    ItemStack itemStack = RewardItems.toItemStack(entry, serverPlayer.registryAccess());
    if (itemStack.isEmpty()) {
      sendRewardNotAvailableMessage(serverPlayer, entry);
      // Keep the reward, it can be claimed when the item exists again.
      return entry;
    }

    serverPlayer.getInventory().add(itemStack);
    if (itemStack.isEmpty()) {
      return null;
    }

    if (DailyRewardsConfig.dropOnFullInventory()) {
      serverPlayer.drop(itemStack, false, Prediction.SERVER_ONLY);
      return null;
    }

    return entry.withCount(itemStack.getCount());
  }

  private static RewardEntry giveLootTableReward(ServerPlayer serverPlayer, RewardEntry entry) {
    Identifier lootTableId = Identifier.tryParse(entry.id());
    LootTable lootTable =
        lootTableId == null
            ? LootTable.EMPTY
            : serverPlayer
                .level().getServer()
                .reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, lootTableId));
    if (lootTable == LootTable.EMPTY) {
      log.error("Unknown loot table {} for {}", entry.id(), serverPlayer.getGameProfile());
      sendRewardNotAvailableMessage(serverPlayer, entry);
      return entry;
    }

    LootParams lootParams =
        new LootParams.Builder(serverPlayer.level())
            .withParameter(LootContextParams.ORIGIN, serverPlayer.position())
            .withParameter(LootContextParams.THIS_ENTITY, serverPlayer)
            .withLuck(serverPlayer.getLuck())
            .create(LootContextParamSets.GIFT);
    for (ItemStack itemStack : lootTable.getRandomItems(lootParams)) {
      serverPlayer.getInventory().add(itemStack);
      if (!itemStack.isEmpty()) {
        serverPlayer.drop(itemStack, false, Prediction.SERVER_ONLY);
      }
    }
    return null;
  }

  private static void runRewardCommands(
      ServerPlayer serverPlayer, RewardEntry entry, ClaimContext claimContext) {
    // Commands run as the player (@s, ~ ~ ~) with the permission level of the server.
    CommandSourceStack commandSourceStack =
        serverPlayer
            .createCommandSourceStack()
            .withPermission(LevelBasedPermissionSet.OWNER)
            .withSuppressedOutput();
    for (String command : entry.commands()) {
      String resolvedCommand =
          command
              .replace("%player%", serverPlayer.getGameProfile().name())
              .replace("%uuid%", serverPlayer.getUUID().toString())
              .replace("%day%", Integer.toString(claimContext.dayNumber()))
              .replace("%track%", claimContext.trackId())
              .replace("%streak%", Integer.toString(claimContext.streak()))
              .replace("%total%", Integer.toString(claimContext.totalDays()));
      if (resolvedCommand.startsWith("/")) {
        resolvedCommand = resolvedCommand.substring(1);
      }
      try {
        serverPlayer
            .level().getServer()
            .getCommands()
            .performPrefixedCommand(commandSourceStack, resolvedCommand);
      } catch (Exception exception) {
        log.error("Reward command {} failed: {}", resolvedCommand, exception.getMessage());
      }
    }
  }

  private static void sendRewardNotAvailableMessage(ServerPlayer serverPlayer, RewardEntry entry) {
    serverPlayer.sendSystemMessage(
        Messages.prefix().append(Messages.rewardNotAvailable(entry.id())));
  }

  public record ClaimContext(String trackId, int dayNumber, int streak, int totalDays) {}
}
