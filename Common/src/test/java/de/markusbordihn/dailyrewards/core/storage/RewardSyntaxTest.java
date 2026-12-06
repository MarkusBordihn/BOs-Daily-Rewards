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

package de.markusbordihn.dailyrewards.core.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.data.rewards.RewardType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RewardSyntaxTest {

  @Test
  void parsesLegacyItemFormat() {
    RewardEntry entry = RewardSyntax.parseShorthand("minecraft:cooked_beef:16");
    assertEquals(RewardType.ITEM, entry.type());
    assertEquals("minecraft:cooked_beef", entry.id());
    assertEquals(16, entry.count());
  }

  @Test
  void parsesItemWithoutNamespaceAndCount() {
    RewardEntry entry = RewardSyntax.parseShorthand("diamond");
    assertEquals("minecraft:diamond", entry.id());
    assertEquals(1, entry.count());
  }

  @Test
  void parsesStarCountAndComponents() {
    RewardEntry entry =
        RewardSyntax.parseShorthand("minecraft:diamond_sword[minecraft:damage=10]*2");
    assertEquals("minecraft:diamond_sword", entry.id());
    assertEquals(2, entry.count());
    assertEquals("[minecraft:damage=10]", entry.components());
  }

  @Test
  void reportsLegacyNbtAndKeepsTheItem() {
    List<String> problems = new ArrayList<>();
    RewardEntry entry =
        RewardSyntax.parseShorthand("minecraft:diamond_sword{Damage:10}*2", problems::add);
    assertEquals("minecraft:diamond_sword", entry.id());
    assertEquals(2, entry.count());
    assertNull(entry.components());
    assertEquals(1, problems.size());
    assertTrue(
        problems.get(0).contains("Item NBT {Damage:10}")
            && problems.get(0).contains("NBT syntax of Minecraft 1.20.4 and older")
            && problems.get(0).contains("[components] syntax"),
        problems.get(0));
  }

  @Test
  void convertsLegacyNbtFieldWithInstalledConverter() {
    List<String> problems = new ArrayList<>();
    try {
      RewardSyntax.setLegacyNbtConverter(
          (id, legacyNbt) -> Optional.of("[minecraft:damage=10]"));
      RewardEntry entry =
          RewardSyntax.parseEntry(
              JsonParser.parseString(
                  "{\"item\": \"diamond_sword\", \"nbt\": \"{Damage:10}\", \"name\": \"Old\"}"),
              problems::add);
      assertEquals("minecraft:diamond_sword", entry.id());
      assertEquals("[minecraft:damage=10]", entry.components());
      assertEquals("Old", entry.name());
    } finally {
      RewardSyntax.setLegacyNbtConverter((id, legacyNbt) -> Optional.empty());
    }
    assertEquals(1, problems.size());
    assertTrue(
        problems
            .get(0)
            .contains("was converted to \"minecraft:diamond_sword[minecraft:damage=10]\""),
        problems.get(0));
  }

  @Test
  void parsesModdedItemWithLegacyCount() {
    RewardEntry entry = RewardSyntax.parseShorthand("lootbagmod:lootbag:2");
    assertEquals("lootbagmod:lootbag", entry.id());
    assertEquals(2, entry.count());
  }

  @Test
  void parsesLegacySpecialDays() {
    assertEquals(RewardType.SKIP_DAY, RewardSyntax.parseShorthand("skip_day").type());
    assertEquals(
        RewardType.LOCK_DAY, RewardSyntax.parseShorthand("daily_rewards:lock_day").type());
    assertFalse(RewardSyntax.parseShorthand("skip_day").isClaimable());
  }

  @Test
  void rejectsInvalidValues() {
    assertThrows(
        IllegalArgumentException.class, () -> RewardSyntax.parseShorthand("minecraft:diamond:abc"));
    assertThrows(
        IllegalArgumentException.class, () -> RewardSyntax.parseShorthand("minecraft:diamond*0"));
    assertThrows(IllegalArgumentException.class, () -> RewardSyntax.parseShorthand("not valid!"));
  }

  @Test
  void parsesObjectFormats() {
    RewardEntry command =
        RewardSyntax.parseEntry(
            JsonParser.parseString(
                "{\"command\":\"give %player% minecraft:emerald"
                    + " 5\",\"icon\":\"emerald\",\"name\":\"5 Emeralds\"}"));
    assertEquals(RewardType.COMMAND, command.type());
    assertEquals("minecraft:emerald", command.displayIcon());
    assertTrue(command.isClaimable());

    RewardEntry lootTable =
        RewardSyntax.parseEntry(
            JsonParser.parseString("{\"loot_table\":\"minecraft:chests/simple_dungeon\"}"));
    assertEquals(RewardType.LOOT_TABLE, lootTable.type());
    assertEquals("minecraft:chest", lootTable.displayIcon());

    RewardEntry xp = RewardSyntax.parseEntry(JsonParser.parseString("{\"xp\":50}"));
    assertEquals(50, xp.count());

    RewardEntry item =
        RewardSyntax.parseEntry(
            JsonParser.parseString(
                "{\"item\":\"minecraft:diamond\",\"count\":3,\"rarity\":\"rare\"}"));
    assertEquals(3, item.count());
    assertEquals(RewardRarity.RARE, item.rarity());
  }
}
