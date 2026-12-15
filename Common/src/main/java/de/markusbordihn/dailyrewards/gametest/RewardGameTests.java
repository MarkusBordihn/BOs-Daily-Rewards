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

package de.markusbordihn.dailyrewards.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.commands.Command;
import de.markusbordihn.dailyrewards.config.DailyRewardsConfig;
import de.markusbordihn.dailyrewards.core.FillSettings;
import de.markusbordihn.dailyrewards.core.LegacyConfigMigrator;
import de.markusbordihn.dailyrewards.core.TrackLogic;
import de.markusbordihn.dailyrewards.data.rewards.PendingReward;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.data.rewards.RewardType;
import de.markusbordihn.dailyrewards.data.rewards.StoredItem;
import de.markusbordihn.dailyrewards.data.track.DayState;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackRewards;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import de.markusbordihn.dailyrewards.network.NetworkMessages;
import de.markusbordihn.dailyrewards.network.ServerNetworkHandler;
import de.markusbordihn.dailyrewards.rewards.PlayerSessions;
import de.markusbordihn.dailyrewards.rewards.RewardItems;
import de.markusbordihn.dailyrewards.rewards.RewardManager;
import de.markusbordihn.dailyrewards.rewards.TrackEditorService;
import de.markusbordihn.dailyrewards.rewards.TrackRegistry;
import de.markusbordihn.dailyrewards.saveddata.ItemStorage;
import de.markusbordihn.dailyrewards.saveddata.LegacyDataMigrator;
import de.markusbordihn.dailyrewards.saveddata.RewardSavedData;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseBox;
import net.minecraft.commands.ParseContext;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.ServerOpList;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.SavedDataStorage;
import org.apache.logging.log4j.LogManager;

public class RewardGameTests {

  private static final int MINECRAFT_1_16_5_DATA_VERSION = 2586;

  private RewardGameTests() {}

  public static void claimedItemKeepsComponentsAndOnceTrackCompletes(GameTestHelper helper) {
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_once",
            "{\"type\":\"once\",\"notify_reward\":false,\"days\":[{\"item\":"
                + "\"minecraft:diamond_sword[minecraft:damage=7,"
                + "minecraft:custom_data={DailyRewardsGift:1b}]\"}]}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    LocalDate today = RewardManager.today();

    helper.assertTrue(
        RewardManager.grant(serverPlayer, track, today, false), "Once track was not granted");
    helper.assertTrue(
        RewardManager.claimAll(serverPlayer, track.id(), false) == 1,
        "Granted reward was not claimed");

    ItemStack sword = findItem(serverPlayer, Items.DIAMOND_SWORD);
    helper.assertFalse(sword.isEmpty(), "Claimed sword is missing in the inventory");
    helper.assertTrue(sword.getDamageValue() == 7, "Damage of the claimed sword was lost");
    helper.assertTrue(
        sword
            .getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
            .copyTag()
            .getBooleanOr("DailyRewardsGift", false),
        "Custom data of the claimed sword was lost");

    TrackState state = trackState(serverPlayer, track);
    helper.assertTrue(TrackLogic.isComplete(track, state, today), "Once track is not complete");
    helper.assertFalse(
        RewardManager.grant(serverPlayer, track, today, true),
        "Completed once track was granted again");
    helper.succeed();
  }

  public static void storedItemsAreUpgradedByDataFixer(GameTestHelper helper) {
    StoredItem storedItem = new StoredItem("minecraft:diamond_sword", 1, "[minecraft:damage=3]");
    Tag encoded =
        ItemStorage.currentCodec().encodeStart(NbtOps.INSTANCE, storedItem).result().orElse(null);
    helper.assertTrue(encoded != null, "Stored item could not be encoded");
    StoredItem decoded =
        ItemStorage.currentCodec().parse(NbtOps.INSTANCE, encoded).result().orElse(null);
    helper.assertTrue(storedItem.equals(decoded), "Round trip changed the item: " + decoded);

    CompoundTag legacyItem = new CompoundTag();
    legacyItem.putString("id", "minecraft:grass_path");
    legacyItem.putInt("Count", 3);
    StoredItem upgraded =
        ItemStorage.codec(MINECRAFT_1_16_5_DATA_VERSION)
            .parse(NbtOps.INSTANCE, legacyItem)
            .result()
            .orElse(null);
    helper.assertTrue(
        upgraded != null && upgraded.id().equals("minecraft:dirt_path") && upgraded.count() == 3,
        "Data fixer did not upgrade grass_path: " + upgraded);
    helper.succeed();
  }

  public static void legacyItemNbtIsConvertedAndReported(GameTestHelper helper) {
    List<String> problems = new ArrayList<>();
    TrackDefinition track =
        TrackDefinition.parse(
            "gametest_legacy_nbt",
            JsonParser.parseString(
                    "{\"type\":\"once\",\"days\":["
                        + "{\"item\":\"minecraft:diamond_sword\",\"nbt\":\"{Damage:7}\"},"
                        + "\"minecraft:diamond_sword{Damage:5}\","
                        + "{\"item\":\"minecraft:stick\",\"nbt\":\"{broken\"}]}")
                .getAsJsonObject(),
            problems);
    List<RewardEntry> entries =
        track.rewards().days().stream().flatMap(day -> day.entries().stream()).toList();
    helper.assertTrue(
        entries.size() == 3
            && "[minecraft:damage=7]".equals(entries.get(0).components())
            && "[minecraft:damage=5]".equals(entries.get(1).components())
            && entries.get(2).id().equals("minecraft:stick")
            && entries.get(2).components() == null,
        "Items with 1.20.1 NBT were not kept: " + entries);
    String convertedSword = "converted to \"minecraft:diamond_sword[minecraft:damage=";
    helper.assertTrue(
        problems.size() == 3
            && problems.get(0).contains(convertedSword + "7]\"")
            && problems.get(1).contains(convertedSword + "5]\"")
            && problems.get(2).contains("was ignored"),
        "Items with 1.20.1 NBT were not reported: " + problems);
    helper.succeed();
  }

  public static void minecraft1211ItemComponentsAreConvertedAndReported(GameTestHelper helper) {
    List<String> problems = new ArrayList<>();
    JsonObject definition =
        JsonParser.parseString(
                "{\"type\":\"once\",\"days\":["
                    + "\"minecraft:wooden_pickaxe[minecraft:enchantments="
                    + "{levels:{\\\"minecraft:efficiency\\\":1}}]\","
                    + "{\"item\":\"minecraft:leather_boots"
                    + "[minecraft:dyed_color={rgb:11546150}]\"},"
                    + "\"minecraft:diamond_sword[minecraft:damage=7]\","
                    + "\"minecraft:stick[minecraft:damage={broken}]\"]}")
            .getAsJsonObject();
    JsonArray days = definition.getAsJsonArray("days");
    days.add(
        "minecraft:paper[minecraft:lore=['{\"text\":\"Sleep tight!\",\"color\":\"gray\"}']]");
    days.add("minecraft:paper[minecraft:custom_name='{\"text\":\"Night Cap\"}']");
    String plainLore = "[minecraft:lore=[\"Sleep tight!\"]]";
    String plainName = "[minecraft:custom_name=\"{Legendary} Paper\"]";
    days.add("minecraft:paper" + plainLore);
    days.add("minecraft:paper" + plainName);
    TrackDefinition track = TrackDefinition.parse("gametest_components_1211", definition, problems);
    List<RewardEntry> entries =
        track.rewards().days().stream().flatMap(day -> day.entries().stream()).toList();
    helper.assertTrue(
        entries.size() == 8
            && "[minecraft:enchantments={\"minecraft:efficiency\":1}]"
                .equals(entries.get(0).components())
            && "[minecraft:dyed_color=11546150]".equals(entries.get(1).components())
            && "[minecraft:damage=7]".equals(entries.get(2).components())
            && "[minecraft:damage={broken}]".equals(entries.get(3).components())
            && plainLore.equals(entries.get(6).components())
            && plainName.equals(entries.get(7).components()),
        "Items with 1.21.1 components were not converted: " + entries);
    HolderLookup.Provider registries = helper.getLevel().registryAccess();
    List<Component> loreLines =
        RewardItems.toItemStack(entries.get(4), registries)
            .getOrDefault(DataComponents.LORE, ItemLore.EMPTY)
            .lines();
    helper.assertTrue(
        loreLines.size() == 1
            && loreLines.get(0).getString().equals("Sleep tight!")
            && TextColor.fromLegacyFormat(ChatFormatting.GRAY)
                .equals(loreLines.get(0).getStyle().getColor()),
        "Lore with 1.21.1 JSON text was not converted: " + loreLines);
    Component customName =
        RewardItems.toItemStack(entries.get(5), registries).get(DataComponents.CUSTOM_NAME);
    helper.assertTrue(
        customName != null && customName.getString().equals("Night Cap"),
        "Custom name with 1.21.1 JSON text was not converted: " + customName);
    helper.assertTrue(
        problems.size() == 4
            && problems.get(2).contains("component syntax of Minecraft 1.21.1")
            && problems.get(2).contains("Sleep tight!")
            && problems.get(3).contains("Night Cap"),
        "Items with 1.21.1 JSON text were not reported: " + problems);
    helper.assertTrue(
        problems.get(0).contains("component syntax of Minecraft 1.21.1")
            && problems
                .get(0)
                .contains(
                    "converted to \"minecraft:wooden_pickaxe"
                        + "[minecraft:enchantments={\"minecraft:efficiency\":1}]\"")
            && problems
                .get(1)
                .contains(
                    "converted to \"minecraft:leather_boots[minecraft:dyed_color=11546150]\""),
        "Items with 1.21.1 components were not reported: " + problems);
    helper.succeed();
  }

  public static void presetItemComponentsAreValid(GameTestHelper helper) {
    ItemParser itemParser = new ItemParser(helper.getLevel().registryAccess());
    for (String preset : List.of("modern", "server")) {
      for (String file : List.of("advent", "christmas", "welcome_package")) {
        TrackDefinition track = loadPresetTrack("gametest_" + file, preset, file);
        for (RewardDay day : track.rewards().days()) {
          for (RewardEntry entry : day.entries()) {
            if (entry.components() == null) {
              continue;
            }

            try {
              itemParser.parse(new StringReader(entry.id() + entry.components()));
            } catch (CommandSyntaxException exception) {
              helper.fail(
                  "Preset "
                      + preset
                      + "/"
                      + file
                      + " has invalid components "
                      + entry.components()
                      + ": "
                      + exception.getMessage());
            }
          }
        }
      }
    }
    helper.succeed();
  }

  public static void wikiItemExamplesAreValid(GameTestHelper helper) {
    HolderLookup.Provider registries = helper.getLevel().registryAccess();
    helper.assertTrue(
        itemProblem(
                RewardEntry.item("minecraft:diamond_sword", 1, "[minecraft:not_a_component=1]"),
                registries)
            != null,
        "An unknown item component was not reported");

    List<WikiExamples.Block> examples = new ArrayList<>();
    try {
      examples.addAll(WikiExamples.trackBlocks());
      examples.addAll(WikiExamples.rewardFormatExamples());
    } catch (IllegalStateException | UncheckedIOException exception) {
      helper.fail("Unable to read the wiki examples: " + exception.getMessage());
    }
    helper.assertTrue(examples.size() >= 29, "Only " + examples.size() + " wiki examples found");

    List<ItemStack> itemStacks = new ArrayList<>();
    int skippedItemsOfMissingMods = 0;
    for (WikiExamples.Block example : examples) {
      List<String> problems = new ArrayList<>();
      TrackDefinition track =
          TrackDefinition.parse("wiki", WikiExamples.asTrackJson(example.text()), problems);
      helper.assertTrue(problems.isEmpty(), example.label() + " has problems: " + problems);
      for (RewardEntry entry : rewardEntries(track)) {
        if (entry.type() != RewardType.ITEM) {
          continue;
        }
        if (!entry.id().startsWith("minecraft:")) {
          skippedItemsOfMissingMods++;
          continue;
        }

        String problem = itemProblem(entry, registries);
        helper.assertTrue(problem == null, example.label() + ": " + problem);
        itemStacks.add(RewardItems.toItemStack(entry, registries));
      }
    }
    LogManager.getLogger(Constants.LOG_NAME)
        .info(
            "Checked {} wiki item rewards from {} examples, skipped {} items of other mods",
            itemStacks.size(),
            examples.size(),
            skippedItemsOfMissingMods);

    helper.assertTrue(
        itemStacks.stream()
            .anyMatch(
                itemStack ->
                    itemStack.is(Items.LEATHER_BOOTS) && itemStack.has(DataComponents.DYED_COLOR)),
        "The dyed leather boots example has no dyed_color");
    helper.assertTrue(
        itemStacks.stream()
            .anyMatch(
                itemStack ->
                    itemStack.is(Items.CROSSBOW) && itemStack.getEnchantments().size() == 2),
        "The crossbow example does not have its two enchantments");
    helper.assertTrue(
        itemStacks.stream()
            .anyMatch(
                itemStack ->
                    itemStack.is(Items.ENCHANTED_BOOK)
                        && itemStack.has(DataComponents.STORED_ENCHANTMENTS)),
        "The enchanted book examples have no stored_enchantments");
    helper.succeed();
  }

  private static Set<RewardEntry> rewardEntries(TrackDefinition track) {
    TrackRewards rewards = track.rewards();
    FillSettings fill = rewards.fill();
    List<RewardDay> days = new ArrayList<>(rewards.days());
    rewards.months().values().forEach(days::addAll);
    days.addAll(rewards.milestones().values());
    Set<RewardEntry> entries = new LinkedHashSet<>();
    days.forEach(day -> entries.addAll(day.entries()));
    entries.addAll(fill.normal());
    entries.addAll(fill.rare());
    entries.addAll(fill.lootBag());
    fill.pools().pools().values().forEach(pool -> entries.addAll(pool.entries()));
    return entries;
  }

  private static String itemProblem(RewardEntry entry, HolderLookup.Provider registries) {
    DataComponentPatch declaredComponents = DataComponentPatch.EMPTY;
    if (entry.components() != null) {
      try {
        declaredComponents =
            new ItemParser(registries)
                .parse(new StringReader(entry.id() + entry.components()))
                .components();
      } catch (CommandSyntaxException exception) {
        return "invalid components " + entry.components() + ": " + exception.getMessage();
      }
    }

    ItemStack itemStack = RewardItems.toItemStack(entry, registries);
    if (itemStack.isEmpty()) {
      return "unknown item " + entry.id();
    }
    DataComponentPatch.SplitResult declaredSplit = declaredComponents.split();
    for (TypedDataComponent<?> component : declaredSplit.added()) {
      if (!Objects.equals(itemStack.get(component.type()), component.value())) {
        return entry.id() + " lost the component " + component.type();
      }
    }
    for (DataComponentType<?> removedType : declaredSplit.removed()) {
      if (itemStack.has(removedType)) {
        return entry.id() + " lost the component " + removedType;
      }
    }
    return null;
  }

  public static void weightedPoolsUnlockByPlayedDays(GameTestHelper helper) {
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_weighted",
            "{\"type\":\"weekly\",\"notify_reward\":false,\"fill\":{\"mode\":\"weighted\","
                + "\"pools\":{\"legendary\":[\"nether_star\"]}}}");
    LocalDate today = RewardManager.today();

    ServerPlayer newPlayer = createMockPlayer(helper);
    helper.assertTrue(
        RewardManager.grant(newPlayer, track, today, false), "Weighted track was not granted");
    helper.assertTrue(
        trackState(newPlayer, track).pending().isEmpty(),
        "Legendary pool was unlocked for a new player");

    ServerPlayer veteranPlayer = createMockPlayer(helper);
    RewardManager.getData()
        .updateTrack(
            veteranPlayer.getUUID(),
            track.id(),
            state -> state.withPeriodKey("gametest-previous").withTotalDays(180));
    helper.assertTrue(
        RewardManager.grant(veteranPlayer, track, today, false),
        "Weighted track was not granted to the veteran");
    List<PendingReward> pending = trackState(veteranPlayer, track).pending();
    helper.assertTrue(
        pending.size() == 1
            && pending.get(0).entries().get(0).id().equals("minecraft:nether_star")
            && pending.get(0).entries().get(0).rarity() == RewardRarity.LEGENDARY,
        "Legendary pool was not unlocked after 180 days: " + pending);
    helper.succeed();
  }

  public static void legacyMarkerItemsAreSkipped(GameTestHelper helper) {
    Codec<StoredItem> itemCodec = ItemStorage.codec(ItemStorage.MINECRAFT_1_20_1_DATA_VERSION);
    for (String markerId :
        List.of("daily_rewards:lock_day", "daily_rewards:skip_day", "daily_rewards:empty")) {
      CompoundTag markerItem = new CompoundTag();
      markerItem.putString("id", markerId);
      markerItem.putByte("Count", (byte) 1);
      helper.assertTrue(
          LegacyDataMigrator.importItem(markerItem, itemCodec).isEmpty(),
          "Legacy marker " + markerId + " was imported as reward");
    }

    CompoundTag rewardItem = new CompoundTag();
    rewardItem.putString("id", "minecraft:diamond");
    rewardItem.putByte("Count", (byte) 2);
    RewardEntry entry = LegacyDataMigrator.importItem(rewardItem, itemCodec).orElse(null);
    helper.assertTrue(
        entry != null && entry.id().equals("minecraft:diamond") && entry.count() == 2,
        "Legacy reward item was not imported: " + entry);
    helper.succeed();
  }

  public static void editorOpensOnlyForAdmins(GameTestHelper helper) {
    ServerPlayer serverPlayer = createMockPlayer(helper);
    GameProfile gameProfile = serverPlayer.getGameProfile();
    int month = RewardManager.today().getMonthValue();
    PlayerSessions.setClientMod(serverPlayer.getUUID(), true);

    TrackEditorService.open(serverPlayer, null, month, 0);
    helper.assertFalse(TrackEditorService.canEdit(serverPlayer), "Player without op can edit");
    helper.assertTrue(
        PlayerSessions.getOpenEditor(serverPlayer.getUUID()) == null,
        "Editor was opened without permission");

    // GameTestServer.getOperatorUserPermissionLevel returns 0, so PlayerList.op grants no rights.
    ServerOpList operators = helper.getLevel().getServer().getPlayerList().getOps();
    operators.add(new ServerOpListEntry(
        new NameAndId(gameProfile), LevelBasedPermissionSet.ADMIN, false));
    try {
      helper.assertTrue(TrackEditorService.canEdit(serverPlayer), "Admin cannot edit");
      TrackEditorService.open(serverPlayer, null, month, 0);
      helper.assertTrue(
          PlayerSessions.getOpenEditor(serverPlayer.getUUID()) != null,
          "Editor was not opened for an admin");
    } finally {
      TrackEditorService.close(serverPlayer);
      operators.remove(new NameAndId(gameProfile));
    }
    helper.succeed();
  }

  public static void debugCommandsShiftDayAndPrepareProgress(GameTestHelper helper) {
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_debug_time",
            "{\"type\":\"weekly\",\"notify_reward\":false,\"fill\":{\"mode\":\"weighted\","
                + "\"pools\":{\"common\":[\"bread\"]}}}");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    CommandSourceStack adminSource =
        helper.getLevel().getServer().createCommandSourceStack().withEntity(serverPlayer);
    try {
      runCommand(helper, adminSource, "debug time set 2030-03-12");
      LocalDate firstDay = RewardManager.today();
      helper.assertTrue(
          firstDay.equals(LocalDate.of(2030, 3, 12)), "Reward day was not moved: " + firstDay);
      helper.assertTrue(
          RewardManager.grant(serverPlayer, track, firstDay, false), "First day was not granted");
      helper.assertFalse(
          RewardManager.grant(serverPlayer, track, firstDay, false), "Day was granted twice");

      runCommand(helper, adminSource, "debug time add 1 days");
      LocalDate secondDay = RewardManager.today();
      helper.assertTrue(
          secondDay.equals(firstDay.plusDays(1)), "Reward day did not advance: " + secondDay);
      helper.assertTrue(
          RewardManager.grant(serverPlayer, track, secondDay, false), "Next day was not granted");
      helper.assertTrue(
          trackState(serverPlayer, track).streak() == 2,
          "Streak did not continue: " + trackState(serverPlayer, track));

      runCommand(helper, adminSource, "debug online @s 30");
      helper.assertTrue(
          RewardManager.getOnlineSeconds(
                  RewardManager.getData().profile(serverPlayer.getUUID()), secondDay)
              == 30 * 60,
          "Online time was not set");

      runCommand(helper, adminSource, "debug time reset");
      helper.assertTrue(RewardManager.getTimeOffset().isZero(), "Reward time was not reset");
    } finally {
      RewardManager.setTimeOffset(Duration.ZERO);
    }

    TrackDefinition registeredTrack = TrackRegistry.getFirst();
    helper.assertTrue(registeredTrack != null, "No reward track is installed");
    runCommand(helper, adminSource, "debug played @s " + registeredTrack.id() + " 180");
    helper.assertTrue(
        trackState(serverPlayer, registeredTrack).totalDays() == 180, "Played days were not set");
    helper.succeed();
  }

  public static void debugCommandsNeedAdminPermission(GameTestHelper helper) {
    CommandSourceStack playerSource = createMockPlayer(helper).createCommandSourceStack();
    helper.assertFalse(
        canRunCommand(helper, playerSource, "debug time"), "Players can shift the reward time");
    helper.assertFalse(
        canRunCommand(
            helper, playerSource.withPermission(LevelBasedPermissionSet.GAMEMASTER), "debug time"),
        "Game masters can shift the reward time");
    helper.assertTrue(
        canRunCommand(
            helper, playerSource.withPermission(LevelBasedPermissionSet.ADMIN), "debug time"),
        "Admins cannot shift the reward time");
    helper.succeed();
  }

  public static void playerCommandsCanBeDisabled(GameTestHelper helper) {
    CommandSourceStack playerSource = createMockPlayer(helper).createCommandSourceStack();
    boolean allowPlayerCommand = DailyRewardsConfig.allowPlayerCommand;
    try {
      DailyRewardsConfig.allowPlayerCommand = false;
      helper.assertTrue(
          runCommandForResult(helper, playerSource, "claim") == Command.FAILURE,
          "Players can claim without permission");
      helper.assertTrue(
          runCommandForResult(
                  helper, playerSource.withPermission(LevelBasedPermissionSet.GAMEMASTER), "claim")
              == Command.SINGLE_SUCCESS,
          "Game masters cannot claim with allowPlayerCommand=false");

      DailyRewardsConfig.allowPlayerCommand = true;
      helper.assertTrue(
          runCommandForResult(helper, playerSource, "claim") == Command.SINGLE_SUCCESS,
          "Players cannot claim");
    } finally {
      DailyRewardsConfig.allowPlayerCommand = allowPlayerCommand;
    }
    helper.succeed();
  }

  public static void trackPermissionsLimitEligiblePlayers(GameTestHelper helper) {
    ServerPlayer listedPlayer = createMockPlayer(helper);
    ServerPlayer otherPlayer = createMockPlayer(helper);
    LocalDate today = RewardManager.today();
    TrackDefinition listTrack =
        parseTrack(
            helper,
            "gametest_players",
            "{\"type\":\"weekly\",\"players\":[\""
                + listedPlayer.getUUID()
                + "\"],\"days\":[\"bread\"]}");
    helper.assertTrue(
        RewardManager.isEligible(listedPlayer, listTrack, today), "Listed player is not eligible");
    helper.assertFalse(
        RewardManager.isEligible(otherPlayer, listTrack, today), "Unlisted player is eligible");

    TrackDefinition staffTrack =
        parseTrack(
            helper,
            "gametest_staff",
            "{\"type\":\"weekly\",\"permission_level\":2,\"days\":[\"bread\"]}");
    helper.assertFalse(
        RewardManager.isEligible(otherPlayer, staffTrack, today), "Player without op is eligible");
    GameProfile gameProfile = otherPlayer.getGameProfile();
    ServerOpList operators = helper.getLevel().getServer().getPlayerList().getOps();
    operators.add(new ServerOpListEntry(
            new NameAndId(gameProfile), LevelBasedPermissionSet.GAMEMASTER, false));
    try {
      helper.assertTrue(
          RewardManager.isEligible(otherPlayer, staffTrack, today), "Game master is not eligible");
    } finally {
      operators.remove(new NameAndId(gameProfile));
    }
    helper.succeed();
  }

  public static void adventCalendarGivesStNicholasAndChristmasRewards(GameTestHelper helper) {
    TrackDefinition advent = loadPresetTrack("gametest_advent", "modern", "advent");
    TrackDefinition christmas = loadPresetTrack("gametest_christmas", "modern", "christmas");
    ServerPlayer serverPlayer = createMockPlayer(helper);
    CommandSourceStack adminSource =
        helper.getLevel().getServer().createCommandSourceStack().withEntity(serverPlayer);
    try {
      runCommand(helper, adminSource, "debug time set 2030-11-30");
      helper.assertFalse(
          RewardManager.isEligible(serverPlayer, advent, RewardManager.today()),
          "Advent calendar is open before December");

      runCommand(helper, adminSource, "debug time set 2030-12-01");
      helper.assertTrue(
          RewardManager.grant(serverPlayer, advent, RewardManager.today(), false),
          "First door was not granted");

      runCommand(helper, adminSource, "debug time set 2030-12-06");
      LocalDate december6 = RewardManager.today();
      helper.assertTrue(
          RewardManager.grant(serverPlayer, advent, december6, false),
          "St. Nicholas door was not granted");
      List<DayState> dayStates =
          TrackLogic.dayStates(
              advent,
              trackState(serverPlayer, advent),
              december6,
              TrackLogic.plan(advent, december6, RewardManager.getSeed()));
      helper.assertTrue(dayStates.get(1) == DayState.MISSED, "Skipped door is not missed");
      helper.assertTrue(
          RewardManager.claimAll(serverPlayer, advent.id(), false) == 4,
          "Advent doors were not claimed");
      ItemStack boots = findItem(serverPlayer, Items.LEATHER_BOOTS);
      helper.assertTrue(
          boots.getHoverName().getString().equals("St. Nicholas Boots"),
          "St. Nicholas boots are missing: " + boots);
      helper.assertTrue(
          findItem(serverPlayer, Items.COOKIE).getCount() >= 12, "Cookies of the boots are missing");

      runCommand(helper, adminSource, "debug time set 2030-12-24");
      helper.assertTrue(
          RewardManager.grant(serverPlayer, advent, RewardManager.today(), false),
          "Last door was not granted");
      RewardManager.claimAll(serverPlayer, advent.id(), false);
      helper.assertFalse(
          findItem(serverPlayer, Items.ELYTRA).isEmpty(), "Christmas Eve elytra is missing");

      runCommand(helper, adminSource, "debug time set 2030-12-25");
      LocalDate december25 = RewardManager.today();
      helper.assertFalse(
          RewardManager.isEligible(serverPlayer, advent, december25),
          "Advent calendar is still open on Christmas Day");
      helper.assertTrue(
          RewardManager.isEligible(serverPlayer, christmas, december25),
          "Christmas track is not open on Christmas Day");
      helper.assertTrue(
          RewardManager.grant(serverPlayer, christmas, december25, false),
          "Christmas Day was not granted");
    } finally {
      RewardManager.setTimeOffset(Duration.ZERO);
    }
    helper.succeed();
  }

  public static void unclaimedRewardsExpireOnLoginWhenConfigured(GameTestHelper helper) {
    TrackDefinition track = TrackRegistry.getFirst();
    helper.assertTrue(track != null, "No reward track is installed");
    LocalDate today = RewardManager.today();
    PendingReward oldReward =
        new PendingReward("gametest-old", 0, List.of(RewardEntry.item("minecraft:bread", 1)));
    boolean keepUnclaimedRewards = DailyRewardsConfig.keepUnclaimedRewards;
    try {
      for (boolean keep : List.of(true, false)) {
        ServerPlayer serverPlayer = createMockPlayer(helper);
        RewardManager.getData()
            .updateTrack(
                serverPlayer.getUUID(),
                track.id(),
                state ->
                    state
                        .withPeriodKey(TrackLogic.periodKey(track, today))
                        .withPending(List.of(oldReward)));
        DailyRewardsConfig.keepUnclaimedRewards = keep;
        RewardManager.handlePlayerLoginEvent(serverPlayer);
        RewardManager.handlePlayerLogoutEvent(serverPlayer);
        helper.assertTrue(
            trackState(serverPlayer, track).pending().isEmpty() != keep,
            "keepUnclaimedRewards=" + keep + " was ignored on login");
      }
    } finally {
      DailyRewardsConfig.keepUnclaimedRewards = keepUnclaimedRewards;
    }
    helper.succeed();
  }

  public static void legacyPlayerDataIsImportedOnce(GameTestHelper helper) {
    LocalDate today = RewardManager.today();
    UUID uuid = UUID.randomUUID();
    CompoundTag diamond = new CompoundTag();
    diamond.putString("id", "minecraft:diamond");
    diamond.putByte("Count", (byte) 2);
    CompoundTag lockDay = new CompoundTag();
    lockDay.putString("id", "daily_rewards:lock_day");
    lockDay.putByte("Count", (byte) 1);
    ListTag rewardItems = new ListTag();
    rewardItems.add(diamond);
    rewardItems.add(lockDay);
    CompoundTag entry = new CompoundTag();
    entry.putString("YearMonthUser", today.getYear() + "-" + today.getMonthValue() + ":" + uuid);
    entry.putInt("RewardedDays", 2);
    entry.putString(
        "LastRewardedDay",
        today.getYear() + "-" + today.getMonthValue() + "-" + today.getDayOfMonth());
    entry.put("RewardItems", rewardItems);
    ListTag userRewards = new ListTag();
    userRewards.add(entry);
    CompoundTag legacyData = new CompoundTag();
    legacyData.put("UserRewards", userRewards);
    CompoundTag root = new CompoundTag();
    root.put("data", legacyData);

    Path dataFolder = null;
    try {
      dataFolder = Files.createTempDirectory("daily_rewards_legacy");
      NbtIo.writeCompressed(root, dataFolder.resolve(Constants.MOD_ID + "_user.dat"));
      RewardSavedData data = new RewardSavedData();
      helper.assertTrue(
          LegacyDataMigrator.migrate(dataFolder, data) == 1, "5.x player data was not imported");
      TrackState state = data.profile(uuid).trackState(LegacyConfigMigrator.DEFAULT_TRACK_ID);
      helper.assertTrue(
          state.rewardedDays().equals(List.of(0, 1)), "Rewarded days were lost: " + state);
      helper.assertTrue(
          state.lastRewardDate().equals(today.toString()), "Last reward date was lost: " + state);
      helper.assertTrue(
          state.pending().size() == 1
              && state.pending().get(0).entries().get(0).id().equals("minecraft:diamond"),
          "Unclaimed 5.x reward was not imported: " + state.pending());
      helper.assertTrue(
          LegacyDataMigrator.migrate(dataFolder, data) == 0, "5.x player data was imported twice");
    } catch (IOException exception) {
      throw new GameTestAssertException(
          Component.literal("Unable to write 5.x test data: " + exception), 0);
    } finally {
      deleteFolder(dataFolder);
    }
    helper.succeed();
  }

  public static void commandExperienceAndLootTableRewardsAreDelivered(GameTestHelper helper) {
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_special_rewards",
            "{\"type\":\"once\",\"notify_reward\":false,\"days\":[[{\"command\":\"give @s"
                + " minecraft:emerald 5\",\"icon\":\"minecraft:emerald\"},{\"xp\":50},"
                + "{\"loot_table\":\"minecraft:chests/simple_dungeon\"}]]}");
    ServerPlayer serverPlayer = createMockPlayer(helper);

    helper.assertTrue(
        RewardManager.grant(serverPlayer, track, RewardManager.today(), false),
        "Reward day was not granted");
    helper.assertTrue(
        RewardManager.claimAll(serverPlayer, track.id(), false) == 3,
        "Not all rewards of the day were claimed");
    helper.assertTrue(
        findItem(serverPlayer, Items.EMERALD).getCount() == 5, "Command reward was not run");
    helper.assertTrue(
        serverPlayer.totalExperience == 50,
        "Experience reward is missing: " + serverPlayer.totalExperience);
    helper.assertTrue(
        serverPlayer.getInventory().getNonEquipmentItems().stream()
            .anyMatch(itemStack -> !itemStack.isEmpty() && !itemStack.is(Items.EMERALD)),
        "Loot table reward is missing");
    helper.assertTrue(
        trackState(serverPlayer, track).pending().isEmpty(), "Claimed rewards are still pending");
    helper.succeed();
  }

  public static void fullInventoryKeepsOrDropsItems(GameTestHelper helper) {
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_full_inventory",
            "{\"type\":\"once\",\"notify_reward\":false,\"days\":[\"minecraft:diamond\"]}");
    String fullInventory = DailyRewardsConfig.fullInventory;
    try {
      for (String mode :
          List.of(DailyRewardsConfig.FULL_INVENTORY_KEEP, DailyRewardsConfig.FULL_INVENTORY_DROP)) {
        ServerPlayer serverPlayer = createMockPlayer(helper);
        List<ItemStack> inventory = serverPlayer.getInventory().getNonEquipmentItems();
        for (int slot = 0; slot < inventory.size(); slot++) {
          inventory.set(slot, new ItemStack(Items.STONE, 64));
        }
        helper.assertTrue(
            RewardManager.grant(serverPlayer, track, RewardManager.today(), false),
            "Reward day was not granted");
        DailyRewardsConfig.fullInventory = mode;
        boolean drop = DailyRewardsConfig.FULL_INVENTORY_DROP.equals(mode);

        int claimed = RewardManager.claimAll(serverPlayer, track.id(), false);

        helper.assertTrue(
            claimed == (drop ? 1 : 0), "fullInventory=" + mode + " claimed " + claimed);
        helper.assertTrue(
            trackState(serverPlayer, track).pending().isEmpty() == drop,
            "fullInventory=" + mode + " has the wrong pending rewards");
      }
    } finally {
      DailyRewardsConfig.fullInventory = fullInventory;
    }
    helper.succeed();
  }

  public static void autoClaimDeliversRewardsDirectly(GameTestHelper helper) {
    TrackDefinition track =
        parseTrack(
            helper,
            "gametest_auto_claim",
            "{\"type\":\"once\",\"auto_claim\":true,\"notify_reward\":false,"
                + "\"days\":[\"minecraft:bread*3\"]}");
    ServerPlayer serverPlayer = createMockPlayer(helper);

    helper.assertTrue(
        RewardManager.grant(serverPlayer, track, RewardManager.today(), false),
        "Reward day was not granted");

    helper.assertTrue(
        findItem(serverPlayer, Items.BREAD).getCount() == 3,
        "auto_claim did not put the reward into the inventory");
    helper.assertTrue(
        trackState(serverPlayer, track).pending().isEmpty(),
        "auto_claim left the reward pending");
    helper.succeed();
  }

  public static void networkItemsAndTextsSurviveTheRoundTrip(GameTestHelper helper) {
    HolderLookup.Provider registries = helper.getLevel().registryAccess();
    ItemStack itemStack = new ItemStack(Items.DIAMOND_SWORD, 2);
    itemStack.set(DataComponents.DAMAGE, 7);
    itemStack.set(DataComponents.CUSTOM_NAME, Component.literal("Old Sword"));

    ItemStack received =
        NetworkMessages.parseItemStack(
            (CompoundTag) NetworkMessages.saveItemStack(itemStack, registries), registries);
    helper.assertTrue(
        ItemStack.matches(itemStack, received), "Item changed on the way: " + received);
    helper.assertTrue(
        NetworkMessages.parseItemStack(
                (CompoundTag) NetworkMessages.saveItemStack(ItemStack.EMPTY, registries),
                registries)
            .isEmpty(),
        "An empty item did not stay empty");
    helper.assertTrue(
        NetworkMessages.parseItemStack(new CompoundTag(), registries).isEmpty(),
        "An empty tag is not an empty item");

    Component text = Component.literal("Day 5").withStyle(ChatFormatting.GOLD);
    helper.assertTrue(
        text.equals(
            NetworkMessages.componentFromJson(
                NetworkMessages.componentToJson(text, registries), registries)),
        "Text changed on the way: " + NetworkMessages.componentToJson(text, registries));
    helper.succeed();
  }

  public static void managementCommandsNeedOperatorLevel(GameTestHelper helper) {
    List<String> gameMasterCommands =
        List.of("tracks", "preview", "show @s", "reward list @s", "test calendar");
    List<String> adminCommands =
        List.of(
            "reload",
            "preset modern",
            "editor",
            "set monthly 1 clear",
            "enable monthly",
            "disable monthly",
            "remove monthly",
            "access monthly list",
            "import",
            "export",
            "config reset",
            "config clear",
            "backup list",
            "debug join @s");
    CommandSourceStack playerSource = createMockPlayer(helper).createCommandSourceStack();
    CommandSourceStack gameMasterSource = playerSource.withPermission(
        LevelBasedPermissionSet.GAMEMASTER);
    CommandSourceStack adminSource = playerSource.withPermission(LevelBasedPermissionSet.ADMIN);
    for (String command : gameMasterCommands) {
      helper.assertFalse(
          canRunCommand(helper, playerSource, command), "Players can run /" + command);
      helper.assertTrue(
          canRunCommand(helper, gameMasterSource, command), "Game masters cannot run /" + command);
    }
    for (String command : adminCommands) {
      helper.assertFalse(
          canRunCommand(helper, gameMasterSource, command), "Game masters can run /" + command);
      helper.assertTrue(
          canRunCommand(helper, adminSource, command), "Admins cannot run /" + command);
    }
    helper.succeed();
  }

  // Forge 47 PlayerList.placeNewPlayer calls NetworkHooks.sendMCRegistryPackets, which needs a
  // channel, so GameTestHelper.makeMockServerPlayerInLevel fails there.
  static ServerPlayer createMockPlayer(GameTestHelper helper) {
    CommonListenerCookie cookie =
        CommonListenerCookie.createInitial(
            new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
    ServerPlayer serverPlayer =
        new ServerPlayer(
            helper.getLevel().getServer(),
            helper.getLevel(),
            cookie.gameProfile(),
            cookie.clientInformation());
    new ServerGamePacketListenerImpl(
        helper.getLevel().getServer(),
        new Connection(PacketFlow.SERVERBOUND),
        serverPlayer,
        cookie);
    serverPlayer.setGameMode(GameType.SURVIVAL);
    return serverPlayer;
  }

  static void runCommand(
      GameTestHelper helper, CommandSourceStack source, String command) {
    helper.assertTrue(
        runCommandForResult(helper, source, command) > 0, "Command failed: " + command);
  }

  static int runCommandForResult(
      GameTestHelper helper, CommandSourceStack source, String command) {
    try {
      return parseModCommand(helper, source, command)
          .unpack()
          .executeAll(source, (context, success, result) -> {});
    } catch (CommandSyntaxException exception) {
      throw new GameTestAssertException(
          Component.literal("Command " + command + " was rejected: " + exception), 0);
    }
  }

  static CompoundTag createRewardData(ServerPlayer serverPlayer) {
    return ServerNetworkHandler.createRewardData(
        serverPlayer,
        RewardManager.getData().profile(serverPlayer.getUUID()),
        false,
        "",
        null,
        null);
  }

  static CompoundTag syncedTrack(CompoundTag payload, TrackDefinition track) {
    ListTag tracks = payload.getListOrEmpty(NetworkMessages.KEY_TRACKS);
    for (int index = 0; index < tracks.size(); index++) {
      CompoundTag trackTag = tracks.getCompoundOrEmpty(index);
      if (trackTag.getStringOr("Id", "").equals(track.id())) {
        return trackTag;
      }
    }
    throw new GameTestAssertException(
        Component.literal(track.id() + " is missing in the reward data"), 0);
  }

  private static boolean canRunCommand(
      GameTestHelper helper, CommandSourceStack source, String command) {
    try {
      parseModCommand(helper, source, command).unpack();
      return true;
    } catch (CommandSyntaxException exception) {
      return false;
    }
  }

  private static ParseBox.Result parseModCommand(
      GameTestHelper helper, CommandSourceStack source, String command) {
    return helper
        .getLevel()
        .getServer()
        .getCommands()
        .parseBox()
        .parse(Constants.MOD_COMMAND + " " + command, ParseContext.of(source));
  }

  static TrackDefinition parseTrack(GameTestHelper helper, String id, String json) {
    List<String> problems = new ArrayList<>();
    TrackDefinition track =
        TrackDefinition.parse(id, JsonParser.parseString(json).getAsJsonObject(), problems);
    helper.assertTrue(problems.isEmpty(), "Test track " + id + " has problems: " + problems);
    return track;
  }

  static TrackDefinition loadPresetTrack(String id, String preset, String file) {
    String resource = "/presets/" + Constants.MOD_ID + "/" + preset + "/" + file + ".json";
    try (InputStream inputStream = RewardGameTests.class.getResourceAsStream(resource)) {
      if (inputStream == null) {
        throw new GameTestAssertException(Component.literal("Missing preset " + resource), 0);
      }
      try (Reader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8)) {
        List<String> problems = new ArrayList<>();
        TrackDefinition track =
            TrackDefinition.parse(id, JsonParser.parseReader(reader).getAsJsonObject(), problems);
        if (!problems.isEmpty()) {
          throw new GameTestAssertException(
              Component.literal("Preset " + resource + " has problems: " + problems), 0);
        }
        return track;
      }
    } catch (IOException exception) {
      throw new GameTestAssertException(
          Component.literal("Unable to read preset " + resource + ": " + exception), 0);
    }
  }

  static void writeSavedData(Path dataFolder, Identifier id, CompoundTag savedDataTag)
      throws IOException {
    writeSavedData(dataFolder, id, savedDataTag, ItemStorage.currentDataVersion());
  }

  static void writeSavedData(
      Path dataFolder, Identifier id, CompoundTag savedDataTag, int dataVersion)
      throws IOException {
    CompoundTag fileTag = new CompoundTag();
    fileTag.put("data", savedDataTag);
    NbtUtils.addDataVersion(fileTag, dataVersion);
    Path dataFile = id.withSuffix(".dat").resolveAgainst(dataFolder);
    Files.createDirectories(dataFile.getParent());
    NbtIo.writeCompressed(fileTag, dataFile);
  }

  static void deleteFolder(Path folder) {
    if (folder == null) {
      return;
    }

    try (Stream<Path> paths = Files.walk(folder)) {
      for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
        Files.deleteIfExists(path);
      }
    } catch (IOException exception) {
      folder.toFile().deleteOnExit();
    }
  }

  static void deleteFolderAfterPendingWork(SavedDataStorage storage, Path folder) {
    try {
      if (storage != null) {
        pendingWork(storage).join();
      }
    } finally {
      deleteFolder(folder);
    }
  }

  private static CompletableFuture<?> pendingWork(SavedDataStorage storage) {
    try {
      Field pendingWriteFuture = SavedDataStorage.class.getDeclaredField("pendingWriteFuture");
      pendingWriteFuture.setAccessible(true);
      return (CompletableFuture<?>) pendingWriteFuture.get(storage);
    } catch (ReflectiveOperationException exception) {
      throw new GameTestAssertException(
          Component.literal("Unable to access the saved data storage: " + exception), 0);
    }
  }

  static TrackState trackState(ServerPlayer serverPlayer, TrackDefinition track) {
    return RewardManager.getData().profile(serverPlayer.getUUID()).trackState(track.id());
  }

  static ItemStack findItem(ServerPlayer serverPlayer, Item item) {
    for (ItemStack itemStack : serverPlayer.getInventory().getNonEquipmentItems()) {
      if (itemStack.is(item)) {
        return itemStack;
      }
    }
    return ItemStack.EMPTY;
  }
}
