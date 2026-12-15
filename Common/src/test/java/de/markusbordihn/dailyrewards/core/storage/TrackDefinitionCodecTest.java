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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import de.markusbordihn.dailyrewards.core.FillSettings;
import de.markusbordihn.dailyrewards.core.RarityPool;
import de.markusbordihn.dailyrewards.core.RarityPools;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.core.TrackLogic;
import de.markusbordihn.dailyrewards.data.player.PlayerProfile;
import de.markusbordihn.dailyrewards.data.player.PlayerRewards;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.data.rewards.StoredItem;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import de.markusbordihn.dailyrewards.data.track.TrackType;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrackDefinitionCodecTest {

  private static final Codec<TrackDefinition> TRACK_CODEC =
      TrackDefinition.codec(RewardFormat.stored(StoredItem.PLAIN_CODEC), problem -> {});
  private static final Codec<RewardEntry> ENTRY_CODEC = RewardEntry.codec(StoredItem.PLAIN_CODEC);
  private static final Codec<PlayerRewards> PLAYER_REWARDS_CODEC =
      PlayerRewards.codec(StoredItem.PLAIN_CODEC);

  private static final Map<String, List<String>> PRESETS =
      Map.of(
          "classic", List.of("default", "special"),
          "modern", List.of("welcome_package", "monthly", "login_streak", "advent", "christmas"),
          "server",
          List.of("welcome_package", "login_streak", "monthly_commands", "advent", "christmas"));

  private static <A> JsonElement encode(Codec<A> codec, A value) {
    return codec.encodeStart(JsonOps.INSTANCE, value).result().orElseThrow();
  }

  private static <A> A decode(Codec<A> codec, JsonElement json) {
    return codec.parse(JsonOps.INSTANCE, json).result().orElseThrow();
  }

  private static TrackDefinition parse(String id, String json) {
    List<String> problems = new ArrayList<>();
    TrackDefinition track =
        TrackDefinition.parse(id, JsonParser.parseString(json).getAsJsonObject(), problems);
    assertTrue(problems.isEmpty(), problems.toString());
    return track;
  }

  private static void assertRoundTrips(TrackDefinition track, String name) {
    JsonElement stored = encode(TRACK_CODEC, track);
    TrackDefinition loaded = decode(TRACK_CODEC, stored);
    assertEquals(stored, encode(TRACK_CODEC, loaded), name + ": storage round trip");

    JsonObject exported = loaded.toJson();
    List<String> problems = new ArrayList<>();
    TrackDefinition reimported = TrackDefinition.parse(track.id(), exported, problems);
    assertTrue(problems.isEmpty(), name + ": " + problems);
    assertEquals(stored, encode(TRACK_CODEC, reimported), name + ": export round trip " + exported);
  }

  @Test
  void presetsRoundTrip() throws Exception {
    for (Map.Entry<String, List<String>> preset : PRESETS.entrySet()) {
      for (String file : preset.getValue()) {
        String resource = "/presets/daily_rewards/" + preset.getKey() + "/" + file + ".json";
        try (InputStream inputStream = TrackDefinitionCodecTest.class.getResourceAsStream(resource)) {
          assertNotNull(inputStream, "Missing " + resource);
          try (Reader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8)) {
            TrackDefinition track =
                TrackDefinition.parse(
                    file, JsonParser.parseReader(reader).getAsJsonObject(), new ArrayList<>());
            assertRoundTrips(track, resource);
          }
        }
      }
    }
  }

  @Test
  void allSettingsRoundTrip() {
    TrackDefinition track =
        parse(
            "event",
            """
{"type": "event", "start": "12-20", "end": "01-06", "title": "Winter", "icon": "snowball",
 "screen": "calendar", "order": 3, "missed_days": "reset", "online_minutes": 15,
 "auto_reward": false, "auto_claim": true, "preview": false, "notify_join": false,
 "notify_reward": false, "shuffle": true, "permission_level": 2, "players": ["Kaworru"],
 "cycle_length": 12, "hide_completed": false, "banner": "myserver:winter/top", "theme": "christmas",
 "shuffle_doors": false,
 "days": [
   "minecraft:bread*8",
   {"item": "minecraft:diamond_sword[minecraft:damage=3,minecraft:custom_name='{\\"text\\":\\"Frost\\"}']", "rarity": "epic"},
   ["minecraft:apple", {"xp": 50}],
   {"commands": ["give %player% minecraft:emerald 5", "say hi"], "icon": "emerald", "name": "Emeralds"},
   {"loot_table": "chests/simple_dungeon"},
   "skip_day", "empty", "othermod:magic_gem*3"
 ],
 "milestones": {"7": ["minecraft:diamond*2"]},
 "fill": {"mode": "random", "normal": ["minecraft:bread"], "rare": ["minecraft:diamond"],
          "rare_chance": 5, "loot_bag": ["daily_rewards:loot_bag"], "loot_bag_chance": 9}}
""");
    assertEquals(TrackType.EVENT, track.type());
    assertFalse(track.hideCompleted());
    assertEquals("myserver:winter/top", track.display().banner());
    assertEquals("christmas", track.display().theme());
    assertFalse(track.display().shuffleDoors());
    assertRoundTrips(track, "event");
  }

  @Test
  @DisplayName("Doors are shuffled by default and the default is not exported")
  void doorsAreShuffledByDefault() {
    TrackDefinition track = parse("doors", "{\"type\": \"streak\", \"days\": [\"bread\"]}");
    assertTrue(track.display().shuffleDoors());
    assertFalse(track.toJson().has("shuffle_doors"));
  }

  @Test
  @DisplayName("Invalid banner names are reported and ignored")
  void invalidBannerIsReported() {
    List<String> problems = new ArrayList<>();
    TrackDefinition track =
        TrackDefinition.parse(
            "summer",
            JsonParser.parseString("{\"banner\": \"Summer Banner.png\"}").getAsJsonObject(),
            problems);
    assertEquals(1, problems.size(), problems.toString());
    assertNull(track.display().banner());
    assertRoundTrips(track, "summer");
  }

  @Test
  void weightedFillRoundTrip() {
    TrackDefinition track =
        parse(
            "weighted",
            """
{"type": "monthly", "fill": {"mode": "weighted",
 "pools": {"common": ["minecraft:bread*4"], "epic": [{"item": "minecraft:diamond", "name": "Gem"}],
           "legendary": ["minecraft:nether_star"]},
 "weights": {"common": 20, "legendary": 1}, "unlock_days": {"epic": 7}}}
""");
    RarityPool epic = track.rewards().fill().pools().pools().get(RewardRarity.EPIC);
    assertEquals(RewardRarity.EPIC.defaultWeight(), epic.weight());
    assertEquals(7, epic.unlockDays());
    assertRoundTrips(track, "weighted");
  }

  @Test
  void invalidRarityPoolsAreReported() {
    List<String> problems = new ArrayList<>();
    TrackDefinition track =
        TrackDefinition.parse(
            "weighted",
            JsonParser.parseString(
                    """
{"type": "monthly", "fill": {"mode": "weighted",
 "pools": {"common": ["minecraft:bread"], "mythic": ["minecraft:dragon_egg"]},
 "weights": {"common": -3}}}
""")
                .getAsJsonObject(),
            problems);
    assertEquals(2, problems.size(), problems.toString());
    RarityPool commonWithoutWeight = new RarityPool(List.of(RewardEntry.item("bread", 1)), 0, 0);
    assertEquals(
        Map.of(RewardRarity.COMMON, commonWithoutWeight), track.rewards().fill().pools().pools());

    List<String> emptyProblems = new ArrayList<>();
    TrackDefinition.parse(
        "empty",
        JsonParser.parseString("{\"type\":\"weekly\",\"fill\":{\"mode\":\"weighted\"}}")
            .getAsJsonObject(),
        emptyProblems);
    assertEquals(1, emptyProblems.size(), emptyProblems.toString());
  }

  @Test
  void rarityPoolsSkipUnknownRarities() {
    JsonElement stored =
        JsonParser.parseString(
            "{\"mode\":\"weighted\",\"pools\":{\"rare\":[],\"mythic\":[]},"
                + "\"weights\":{\"rare\":3,\"mythic\":1},"
                + "\"unlock_days\":{\"rare\":1,\"mythic\":0}}");
    RarityPools pools =
        decode(
                FillSettings.codec(RewardFormat.stored(StoredItem.PLAIN_CODEC), problem -> {}),
                stored)
            .pools();
    assertEquals(Map.of(RewardRarity.RARE, new RarityPool(List.of(), 3, 1)), pools.pools());
  }

  @Test
  void monthlyTracksWithPlayersRoundTrip() {
    assertRoundTrips(
        parse(
            "special",
            "{\"type\":\"monthly\",\"months\":{\"december\":[\"cake\",\"skip_day\"],"
                + "\"2\":{\"rewards\":[\"apple\"],\"players\":[\"Kaworru\"]}}}"),
        "special");
    assertRoundTrips(
        parse("every_month", "{\"type\":\"monthly\",\"days\":[\"apple\",\"bread*2\"]}"),
        "every_month");
    assertRoundTrips(
        parse(
            "fixed_event",
            "{\"type\":\"event\",\"start\":\"2026-12-01\",\"end\":\"2026-12-24\",\"days\":[\"apple\"]}"),
        "fixed_event");
  }

  @Test
  void itemsUseTheItemStackLayout() {
    RewardEntry sword = RewardEntry.item("minecraft:diamond_sword", 2, "[minecraft:damage=3]");
    JsonObject json = encode(ENTRY_CODEC, sword).getAsJsonObject();
    assertEquals("item", json.get("Type").getAsString());
    JsonObject item = json.getAsJsonObject("Item");
    assertEquals("minecraft:diamond_sword", item.get("id").getAsString());
    assertEquals(2, item.get("count").getAsInt());
    assertEquals("[minecraft:damage=3]", item.get("components").getAsString());
    assertFalse(json.has("Amount"), "only fields of the reward type are written");
    assertEquals(sword, decode(ENTRY_CODEC, json));
  }

  @Test
  void unknownItemsAndRewardTypesAreHandled() {
    RewardEntry modItem = RewardEntry.item("othermod:magic_gem", 3);
    assertEquals(
        modItem,
        decode(ENTRY_CODEC, encode(ENTRY_CODEC, modItem)),
        "items of missing mods are kept");
    JsonElement unknown = JsonParser.parseString("{\"Type\":\"teleport\"}");
    assertTrue(ENTRY_CODEC.parse(JsonOps.INSTANCE, unknown).result().isEmpty());

    JsonElement day =
        JsonParser.parseString(
            "[{\"Type\":\"item\",\"Item\":{\"id\":\"minecraft:apple\"}},{\"Type\":\"teleport\"}]");
    RewardDay partial =
        RewardDay.codec(StoredItem.PLAIN_CODEC)
            .parse(JsonOps.INSTANCE, day)
            .resultOrPartial(error -> {})
            .orElseThrow();
    assertEquals(1, partial.entries().size(), "a broken entry keeps the other rewards");
  }

  @Test
  void playerProgressRoundTrips() {
    TrackDefinition track =
        parse(
            "streak",
            "{\"type\":\"streak\",\"days\":[\"minecraft:apple[minecraft:custom_data={a:1b}]*5\","
                + "\"xp\"],\"auto_reward\":false}");
    LocalDate date = LocalDate.of(2026, 3, 1);
    TrackState state =
        TrackLogic.grant(track, TrackState.EMPTY, date, TrackLogic.plan(track, date, 0)).state();
    assertFalse(state.pending().isEmpty());

    Codec<TrackState> codec = TrackState.codec(StoredItem.PLAIN_CODEC);
    JsonElement json = encode(codec, state);
    assertEquals(state, decode(codec, json));
    assertEquals(json, encode(codec, decode(codec, json)));
  }

  @Test
  void playerRewardsRoundTrip() {
    PlayerProfile profile =
        PlayerProfile.EMPTY
            .withName("Kaworru")
            .withOnlineDate("2026-03-01")
            .withOnlineSeconds(120)
            .withRemindedDate("2026-03-01")
            .withTrack("monthly", TrackState.EMPTY.withPeriodKey("2026-03").withStreak(4));
    PlayerRewards rewards = new PlayerRewards(Map.of(UUID.randomUUID(), profile), true);
    JsonElement json = encode(PLAYER_REWARDS_CODEC, rewards);
    assertEquals(rewards, decode(PLAYER_REWARDS_CODEC, json));
    assertEquals(4, profile.trackState("monthly").bestStreak());
  }

  @Test
  void profileWithoutReminderDateLoads() {
    Codec<PlayerProfile> codec = PlayerProfile.codec(StoredItem.PLAIN_CODEC);
    JsonObject json =
        encode(codec, PlayerProfile.EMPTY.withName("Kaworru").withRemindedDate("2026-03-01"))
            .getAsJsonObject();
    json.remove("RemindedDate");
    PlayerProfile loaded = decode(codec, json);
    assertEquals("Kaworru", loaded.name());
    assertEquals("", loaded.remindedDate());
  }

  @Test
  void invalidPlayerEntriesAreSkipped() {
    UUID uuid = UUID.randomUUID();
    PlayerProfile profile = PlayerProfile.EMPTY.withName("Kaworru");
    JsonObject json =
        encode(PLAYER_REWARDS_CODEC, new PlayerRewards(Map.of(uuid, profile), true))
            .getAsJsonObject();
    json.getAsJsonObject("Players")
        .add("not-a-uuid", encode(PlayerProfile.codec(StoredItem.PLAIN_CODEC), profile));
    PlayerRewards loaded =
        PLAYER_REWARDS_CODEC
            .parse(JsonOps.INSTANCE, json)
            .resultOrPartial(error -> {})
            .orElseThrow();
    assertEquals(Map.of(uuid, profile), loaded.players());
    assertTrue(loaded.legacyMigrated());
  }

  @Test
  void brokenTrackStatesAreSkipped() {
    PlayerProfile profile =
        PlayerProfile.EMPTY.withTrack("monthly", TrackState.EMPTY.withPeriodKey("2026-03"));
    Codec<PlayerProfile> codec = PlayerProfile.codec(StoredItem.PLAIN_CODEC);
    JsonObject json = encode(codec, profile).getAsJsonObject();
    json.getAsJsonObject("Tracks").addProperty("broken", "not a track");
    PlayerProfile loaded =
        codec.parse(JsonOps.INSTANCE, json).resultOrPartial(error -> {}).orElseThrow();
    assertEquals(profile.tracks(), loaded.tracks());
  }
}
