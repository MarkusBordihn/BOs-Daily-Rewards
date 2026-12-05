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

package de.markusbordihn.dailyrewards.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrackEditorTest {

  private static TrackDefinition parse(String json) {
    List<String> problems = new ArrayList<>();
    TrackDefinition track =
        TrackDefinition.parse("edited", JsonParser.parseString(json).getAsJsonObject(), problems);
    assertTrue(problems.isEmpty(), "Unexpected problems: " + problems);
    return track;
  }

  @Test
  @DisplayName("Repeated days resolve to the repeated reward, days after the list are empty")
  void baseDayResolvesRepeatAndEmptyDays() {
    TrackDefinition repeat =
        parse("{\"type\":\"streak\",\"days\":[\"apple\",\"bread\"],\"fill\":{\"mode\":\"repeat\"}}");
    assertEquals("minecraft:bread", TrackEditor.baseDay(repeat, 1, 3).displayEntry().id());

    TrackDefinition plain = parse("{\"type\":\"streak\",\"days\":[\"apple\",\"bread\"]}");
    assertTrue(TrackEditor.baseDay(plain, 1, 3).isEmpty());
    assertTrue(TrackEditor.baseDay(plain, 1, -1).isEmpty());
  }

  @Test
  @DisplayName("Adding the same item twice raises the count instead of adding a second entry")
  void addOrMergeEntryMergesSameItem() {
    TrackDefinition track = parse("{\"type\":\"weekly\",\"days\":[\"apple\"]}");
    TrackDefinition added =
        TrackEditor.addOrMergeEntry(track, 1, 2, RewardEntry.item("minecraft:diamond", 2));
    TrackDefinition merged =
        TrackEditor.addOrMergeEntry(added, 1, 2, RewardEntry.item("minecraft:diamond", 3));

    List<RewardEntry> entries = merged.rewards().days().get(2).entries();
    assertEquals(1, entries.size());
    assertEquals(5, entries.get(0).count());
    assertTrue(merged.rewards().days().get(1).isEmpty());

    TrackDefinition withNbt =
        TrackEditor.addOrMergeEntry(
            merged, 1, 2, RewardEntry.item("minecraft:diamond", 1, "{Named:1b}"));
    assertEquals(2, withNbt.rewards().days().get(2).entries().size());
  }

  @Test
  @DisplayName("Monthly tracks change only the chosen month")
  void addOrMergeEntryOnMonthlyTrack() {
    TrackDefinition track =
        parse("{\"type\":\"monthly\",\"months\":{\"may\":[\"apple\"],\"june\":[\"cake\"]}}");
    TrackDefinition changed =
        TrackEditor.addOrMergeEntry(track, 5, 0, RewardEntry.item("minecraft:bread", 1));
    assertEquals(2, changed.rewards().months().get(5).get(0).entries().size());
    assertEquals(track.rewards().months().get(6), changed.rewards().months().get(6));
  }

  @Test
  @DisplayName("Replacing and removing entries change only the addressed entry")
  void replaceAndRemoveEntry() {
    TrackDefinition track = parse("{\"type\":\"streak\",\"days\":[[\"apple*2\",\"bread*3\"]]}");
    TrackDefinition replaced =
        TrackEditor.replaceEntry(
            track,
            1,
            0,
            1,
            RewardEntry.item("minecraft:bread", 9).withRarity(RewardRarity.EPIC));
    RewardEntry bread = replaced.rewards().days().get(0).entries().get(1);
    assertEquals(9, bread.count());
    assertEquals(RewardRarity.EPIC, bread.rarity());

    TrackDefinition removed = TrackEditor.removeEntry(replaced, 1, 0, 0);
    assertEquals(List.of(bread), removed.rewards().days().get(0).entries());
    assertThrows(IllegalArgumentException.class, () -> TrackEditor.removeEntry(removed, 1, 0, 1));
  }
}
