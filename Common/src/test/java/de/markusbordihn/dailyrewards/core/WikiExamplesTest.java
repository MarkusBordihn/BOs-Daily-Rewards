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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.data.rewards.RewardEntry;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import de.markusbordihn.dailyrewards.data.rewards.RewardType;
import de.markusbordihn.dailyrewards.data.track.MissedDayPolicy;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import de.markusbordihn.dailyrewards.data.track.TrackType;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WikiExamplesTest {

  private static final List<String> PAGES_WITH_TRACKS =
      List.of("Example-Tracks.md", "Reward-Tracks.md", "Rewards-and-Rarities.md", "Advent-Calendar.md");
  private static final String EXAMPLES = "Example-Tracks.md";
  private static final Pattern HEADING = Pattern.compile("^#{2,3} +(.+)$", Pattern.MULTILINE);
  private static final Pattern TABLE_ROW = Pattern.compile("^\\|(.+?)\\|(.+)\\|$", Pattern.MULTILINE);
  private static final Pattern CODE_SPAN = Pattern.compile("`([^`]+)`");
  private static final String MINECRAFT_VERSION = "1.20.1";
  private static final Pattern VERSION_LABEL =
      Pattern.compile("Minecraft (\\d+(?:\\.\\d+)*)( and newer)?:|\\((\\d+(?:\\.\\d+)*)(\\+)?\\)");
  private static final LocalDate MONDAY = LocalDate.of(2027, 1, 4);
  private static final long SEED = 42L;

  private record WikiBlock(String page, String section, String text) {
    String label() {
      return this.page + " / " + this.section;
    }
  }

  private static Path wikiDirectory() {
    Path workingDirectory = Path.of("").toAbsolutePath();
    Path projectRoot = workingDirectory;
    while (projectRoot != null && !Files.isRegularFile(projectRoot.resolve("settings.gradle"))) {
      projectRoot = projectRoot.getParent();
    }
    assertNotNull(projectRoot, "No settings.gradle above " + workingDirectory);
    Path wiki = projectRoot.resolve("wiki");
    assertTrue(
        Files.isRegularFile(wiki.resolve(EXAMPLES)),
        "The wiki submodule is missing at " + wiki + ", run: git submodule update --init wiki");
    return wiki;
  }

  private static String markdown(String page) {
    try {
      return Files.readString(wikiDirectory().resolve(page), StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new AssertionError("Unable to read wiki page " + page, exception);
    }
  }

  private static boolean isForMinecraftVersion(String label, String minecraftVersion) {
    Matcher labelMatcher = VERSION_LABEL.matcher(label);
    if (!labelMatcher.find()) {
      return true;
    }

    String labelVersion =
        labelMatcher.group(1) != null ? labelMatcher.group(1) : labelMatcher.group(3);
    boolean andNewer = labelMatcher.group(2) != null || labelMatcher.group(4) != null;
    int comparison = compareVersions(minecraftVersion, labelVersion);
    return andNewer ? comparison >= 0 : comparison == 0;
  }

  private static int compareVersions(String version, String otherVersion) {
    String[] parts = version.split("\\.");
    String[] otherParts = otherVersion.split("\\.");
    for (int i = 0; i < Math.max(parts.length, otherParts.length); i++) {
      int part = i < parts.length ? Integer.parseInt(parts[i]) : 0;
      int otherPart = i < otherParts.length ? Integer.parseInt(otherParts[i]) : 0;
      if (part != otherPart) {
        return Integer.compare(part, otherPart);
      }
    }
    return 0;
  }

  private static List<WikiBlock> blocks(String page, String language) {
    String markdown = markdown(page);
    Matcher blockMatcher =
        Pattern.compile("```" + language + "\\R(.*?)```", Pattern.DOTALL).matcher(markdown);
    List<WikiBlock> result = new ArrayList<>();
    while (blockMatcher.find()) {
      String textBeforeBlock = markdown.substring(0, blockMatcher.start()).stripTrailing();
      String lineBeforeBlock = textBeforeBlock.substring(textBeforeBlock.lastIndexOf('\n') + 1);
      if (!isForMinecraftVersion(lineBeforeBlock, MINECRAFT_VERSION)) {
        continue;
      }

      Matcher headingMatcher = HEADING.matcher(textBeforeBlock);
      String section = "";
      while (headingMatcher.find()) {
        section = headingMatcher.group(1).trim();
      }
      result.add(new WikiBlock(page, section, blockMatcher.group(1)));
    }
    assertFalse(result.isEmpty(), "No ```" + language + " block in " + page);
    return result;
  }

  private static boolean isTrack(JsonObject json) {
    return json.has("type") || json.has("days") || json.has("months");
  }

  private static JsonObject asTrackJson(String text) {
    String trimmed = text.trim();
    if (trimmed.startsWith("\"")) {
      return JsonParser.parseString("{\"type\":\"monthly\"," + trimmed + "}").getAsJsonObject();
    }

    JsonElement json = JsonParser.parseString(trimmed);
    JsonObject track = new JsonObject();
    track.addProperty("type", "once");
    if (json.isJsonArray()) {
      track.add("days", json);
      return track;
    }
    if (isTrack(json.getAsJsonObject())) {
      return json.getAsJsonObject();
    }
    track.add("days", JsonParser.parseString("[" + trimmed + "]"));
    return track;
  }

  private static TrackDefinition parse(WikiBlock block) {
    List<String> problems = new ArrayList<>();
    TrackDefinition track =
        assertDoesNotThrow(
            () -> TrackDefinition.parse("wiki", asTrackJson(block.text()), problems),
            block.label());
    assertEquals(List.of(), problems, block.label());
    return track;
  }

  private static Stream<WikiBlock> allJsonBlocks() {
    return PAGES_WITH_TRACKS.stream().flatMap(page -> blocks(page, "json").stream());
  }

  private static List<TrackDefinition> tracks(String page, String section) {
    List<TrackDefinition> result =
        blocks(page, "json").stream()
            .filter(block -> block.section().equals(section))
            .map(WikiExamplesTest::parse)
            .toList();
    assertFalse(result.isEmpty(), "No JSON example in " + page + " / " + section);
    return result;
  }

  private static TrackDefinition track(String page, String section) {
    List<TrackDefinition> result = tracks(page, section);
    assertEquals(1, result.size(), page + " / " + section);
    return result.get(0);
  }

  private static TrackLogic.GrantResult grantOn(
      TrackDefinition track, TrackState state, LocalDate date) {
    return TrackLogic.grant(
        track,
        state,
        date,
        TrackLogic.plan(track, date, SEED, TrackLogic.unlockedDays(track, state, date)));
  }

  private static TrackState playDays(
      TrackDefinition track, TrackState state, LocalDate firstDay, int days) {
    TrackState current = state;
    for (int day = 0; day < days; day++) {
      TrackLogic.GrantResult result = grantOn(track, current, firstDay.plusDays(day));
      assertNotNull(result, "Played day " + firstDay.plusDays(day) + " was not granted");
      current = result.state();
    }
    return current;
  }

  private static List<Integer> milestoneStreaks(TrackDefinition track, int days) {
    List<Integer> result = new ArrayList<>();
    TrackState state = TrackState.EMPTY;
    for (int day = 0; day < days; day++) {
      TrackLogic.GrantResult granted = grantOn(track, state, MONDAY.plusDays(day));
      if (granted.milestone() != null) {
        result.add(granted.state().streak());
      }
      state = granted.state();
    }
    return result;
  }

  private static int expectedDayIndex(TrackDefinition track, LocalDate date, int grantsInPeriod) {
    if (track.missedDays() == MissedDayPolicy.CALENDAR) {
      return TrackLogic.calendarIndex(track, date);
    }
    if (track.type() == TrackType.STREAK) {
      return grantsInPeriod % track.rewards().cycleLength();
    }
    return grantsInPeriod;
  }

  private static List<String> commands(TrackDefinition track) {
    List<RewardDay> days = new ArrayList<>(track.rewards().days());
    days.addAll(track.rewards().milestones().values());
    return days.stream()
        .flatMap(day -> day.entries().stream())
        .flatMap(entry -> entry.commands().stream())
        .toList();
  }

  private static boolean isActiveOnlyOn(
      TrackDefinition track, LocalDate firstDay, LocalDate lastDay, Set<LocalDate> activeDates) {
    for (LocalDate date = firstDay; !date.isAfter(lastDay); date = date.plusDays(1)) {
      if (TrackLogic.isActive(track, date) != activeDates.contains(date)) {
        return false;
      }
    }
    return true;
  }

  @Test
  @DisplayName("Every JSON block of the wiki parses without problems")
  void everyJsonBlockParsesWithoutProblems() {
    assertTrue(allJsonBlocks().map(WikiExamplesTest::parse).count() >= 19);
  }

  @Test
  @DisplayName("Version labels apply to their version, with \"and newer\" or + also to newer ones")
  void versionLabelsApplyToTheirMinecraftVersion() {
    assertTrue(isForMinecraftVersion("Item with name and rarity", "1.20.1"));
    assertTrue(isForMinecraftVersion("Minecraft 1.20.1:", "1.20.1"));
    assertFalse(isForMinecraftVersion("Minecraft 1.21.1:", "1.21.11"));
    assertTrue(isForMinecraftVersion("Minecraft 1.21.11 and newer:", "1.21.11"));
    assertTrue(isForMinecraftVersion("Minecraft 1.21.11 and newer:", "26.1"));
    assertFalse(isForMinecraftVersion("Minecraft 1.21.11 and newer:", "1.21.2"));
    assertFalse(isForMinecraftVersion("Item with NBT (1.20.1)", "1.21.1"));
    assertTrue(isForMinecraftVersion("Item with components (1.21.1+)", "1.21.11"));
    assertFalse(isForMinecraftVersion("Item with components (1.21.1+)", "1.20.1"));
  }

  @Test
  @DisplayName("Every reward format example of the wiki table parses without problems")
  void everyRewardFormatExampleParsesWithoutProblems() {
    Matcher rowMatcher = TABLE_ROW.matcher(markdown("Rewards-and-Rarities.md"));
    int examples = 0;
    while (rowMatcher.find()) {
      String rewardName = rowMatcher.group(1).trim();
      if (!isForMinecraftVersion(rewardName, MINECRAFT_VERSION)) {
        continue;
      }

      Matcher codeSpanMatcher = CODE_SPAN.matcher(rowMatcher.group(2));
      while (codeSpanMatcher.find()) {
        parse(
            new WikiBlock(
                "Rewards-and-Rarities.md", rewardName, "[" + codeSpanMatcher.group(1) + "]"));
        examples++;
      }
    }
    assertTrue(examples >= 11, "reward format examples: " + examples);
  }

  @Test
  @DisplayName("Every wiki track gives one reward per played day for 400 days")
  void everyWikiTrackGivesOneRewardPerPlayedDay() {
    for (WikiBlock block : allJsonBlocks().toList()) {
      TrackDefinition track = parse(block);
      TrackState state = TrackState.EMPTY;
      Map<String, Integer> grantsPerPeriod = new HashMap<>();
      for (int day = 0; day < 400; day++) {
        LocalDate date = MONDAY.plusDays(day);
        String label = block.label() + " on " + date;
        List<RewardDay> plan =
            TrackLogic.plan(track, date, SEED, TrackLogic.unlockedDays(track, state, date));
        TrackLogic.GrantResult result = TrackLogic.grant(track, state, date, plan);
        if (!TrackLogic.isActive(track, date) || TrackLogic.isComplete(track, state, date)) {
          assertNull(result, label + " gave a reward outside of the track");
          continue;
        }

        assertNotNull(result, label + " gave no reward");
        String periodKey = TrackLogic.periodKey(track, date);
        assertEquals(
            expectedDayIndex(track, date, grantsPerPeriod.getOrDefault(periodKey, 0)),
            result.dayIndex(),
            label);
        RewardDay milestone = track.rewards().milestones().get(result.state().streak());
        assertEquals(milestone, result.milestone(), label);
        int newRewards =
            (plan.get(result.dayIndex()).hasClaimableEntries() ? 1 : 0)
                + (milestone != null && milestone.hasClaimableEntries() ? 1 : 0);
        assertEquals(state.pending().size() + newRewards, result.state().pending().size(), label);
        assertNull(TrackLogic.grant(track, result.state(), date, plan), label + " twice");
        grantsPerPeriod.merge(periodKey, 1, Integer::sum);
        state = result.state();
      }
    }
  }

  @Test
  @DisplayName("7 day login streak: big reward on day 7, round 2 on day 8, reset after a missed day")
  void sevenDayLoginStreak() {
    TrackDefinition track = track(EXAMPLES, "7 day login streak");
    assertEquals(TrackType.STREAK, track.type());
    assertEquals(MissedDayPolicy.RESET, track.missedDays());
    assertEquals(10, track.onlineMinutes());

    TrackState week = playDays(track, TrackState.EMPTY, MONDAY, 7);
    RewardEntry daySeven = week.pending().get(6).entries().get(0);
    assertEquals("minecraft:diamond", daySeven.id());
    assertEquals(RewardRarity.RARE, daySeven.rarity());
    TrackLogic.GrantResult dayEight = grantOn(track, week, MONDAY.plusDays(7));
    assertEquals(0, dayEight.dayIndex());
    assertEquals(1, dayEight.state().cycles());

    TrackState threeDays = playDays(track, TrackState.EMPTY, MONDAY, 3);
    TrackLogic.GrantResult afterMissedDay = grantOn(track, threeDays, MONDAY.plusDays(4));
    assertEquals(0, afterMissedDay.dayIndex(), "a missed day starts at day 1 again");
    assertEquals(1, afterMissedDay.state().streak());

    assertEquals(List.of(30, 100), milestoneStreaks(track, 100));
  }

  @Test
  @DisplayName("Long streak: milestones on day 7, 14, 30, 60 and 100, a missed day keeps the round")
  void longStreakWithMilestones() {
    TrackDefinition track = track(EXAMPLES, "Long streak with milestones");
    assertEquals(MissedDayPolicy.KEEP, track.missedDays());
    assertEquals(List.of(7, 14, 30, 60, 100), milestoneStreaks(track, 100));

    TrackState tenDays = playDays(track, TrackState.EMPTY, MONDAY, 10);
    TrackLogic.GrantResult afterMissedDay = grantOn(track, tenDays, MONDAY.plusDays(11));
    assertEquals(3, afterMissedDay.dayIndex(), "keep continues the round with day 4");
    assertEquals(1, afterMissedDay.state().streak(), "milestones count from 1 again");
    TrackState sixMoreDays = playDays(track, afterMissedDay.state(), MONDAY.plusDays(12), 5);
    TrackLogic.GrantResult seventhDayInARow = grantOn(track, sixMoreDays, MONDAY.plusDays(17));
    assertNotNull(seventhDayInARow.milestone(), "the 7 day milestone needs 7 days in a row");
  }

  @Test
  @DisplayName("Monthly rewards with random fill: a reward on every day of every month")
  void monthlyRewardsWithRandomFill() {
    TrackDefinition track = track(EXAMPLES, "Monthly rewards with random fill");
    for (int month = 1; month <= 12; month++) {
      LocalDate firstOfMonth = LocalDate.of(2027, month, 1);
      List<RewardDay> plan = TrackLogic.plan(track, firstOfMonth, SEED);
      assertEquals(firstOfMonth.lengthOfMonth(), plan.size());
      assertTrue(plan.stream().allMatch(RewardDay::hasClaimableEntries), "month " + month);
      assertEquals(
          List.of("minecraft:bread", "minecraft:torch", "minecraft:iron_ingot"),
          plan.subList(0, 3).stream().map(day -> day.displayEntry().id()).toList());
    }
  }

  @Test
  @DisplayName("Weekly rewards start again on Monday")
  void weeklyRewardsStartOnMonday() {
    TrackDefinition track = track(EXAMPLES, "Weekly rewards");
    TrackState week = playDays(track, TrackState.EMPTY, MONDAY, 7);
    assertEquals(List.of(0, 1, 2, 3, 4, 5, 6), week.rewardedDays());
    assertEquals(0, grantOn(track, week, MONDAY.plusDays(7)).dayIndex());
  }

  @Test
  @DisplayName("Reward after one hour of playtime waits for 60 minutes")
  void rewardAfterOneHourOfPlaytime() {
    TrackDefinition track = track(EXAMPLES, "Reward after one hour of playtime");
    assertEquals(60, track.onlineMinutes());
    assertTrue(
        TrackLogic.plan(track, MONDAY, SEED).stream().allMatch(RewardDay::hasClaimableEntries));
  }

  @Test
  @DisplayName("Welcome package: seven rewards right after joining, then never again")
  void welcomePackageIsGivenOnce() {
    TrackDefinition track = track(EXAMPLES, "Welcome package");
    assertEquals(TrackType.ONCE, track.type());
    assertEquals(0, track.onlineMinutes());
    assertTrue(track.hideCompleted());
    TrackState completed = playDays(track, TrackState.EMPTY, MONDAY, 7);
    assertEquals(7, completed.pending().size());
    for (int day = 7; day < 40; day++) {
      assertNull(grantOn(track, completed, MONDAY.plusDays(day)), "day " + (day + 1));
    }
    assertTrue(TrackLogic.isComplete(track, completed, MONDAY.plusDays(40)));
  }

  @Test
  @DisplayName("Rewards for supporters: only the listed players, a reward on every day")
  void rewardsForSupporters() {
    TrackDefinition track = track(EXAMPLES, "Rewards for supporters");
    for (int month = 1; month <= 12; month++) {
      assertEquals(List.of("Steve", "Alex"), TrackLogic.playersFor(track, month));
    }
    assertTrue(
        TrackLogic.plan(track, LocalDate.of(2027, 2, 1), SEED).stream()
            .allMatch(RewardDay::hasClaimableEntries));
  }

  @Test
  @DisplayName("Command rewards use vanilla commands as the player and a loot table")
  void commandRewards() {
    TrackDefinition track = track(EXAMPLES, "Command rewards");
    assertEquals(
        List.of(RewardType.COMMAND, RewardType.COMMAND, RewardType.LOOT_TABLE),
        track.rewards().days().stream().map(day -> day.displayEntry().type()).toList());
    assertTrue(commands(track).stream().allMatch(command -> command.contains("@s")));
  }

  @Test
  @DisplayName("Money, crate keys and ranks: %player% in every command, rank on day 30 in a row")
  void moneyCrateKeysAndRanks() {
    TrackDefinition track = track(EXAMPLES, "Server money, crate keys and ranks");
    List<String> commands = commands(track);
    assertEquals(9, commands.size());
    assertTrue(commands.stream().allMatch(command -> command.contains("%player%")), commands::toString);
    assertTrue(commands.stream().noneMatch(command -> command.contains("{player}")));
    assertTrue(
        track.rewards().days().stream()
            .allMatch(day -> day.displayEntry().type() == RewardType.COMMAND));
    assertEquals(
        "crate key give %player% vote 1", track.rewards().days().get(6).displayEntry().commands().get(0));
    assertEquals(List.of(30, 100), milestoneStreaks(track, 100));
    assertEquals(
        List.of("lp user %player% parent add vip"),
        track.rewards().milestones().get(30).displayEntry().commands());
    assertEquals(
        List.of("dailyrewards access supporter add %player%"),
        track.rewards().milestones().get(100).displayEntry().commands());
    assertNotNull(track(EXAMPLES, "Rewards for supporters"), "the linked supporter example");
  }

  @Test
  @DisplayName("Modpack items keep their mod namespace and NBT")
  void modpackItems() {
    TrackDefinition track = track(EXAMPLES, "Modpack items");
    List<RewardEntry> entries =
        track.rewards().days().stream().map(RewardDay::displayEntry).toList();
    assertEquals(
        List.of("create", "mekanism", "ae2", "create", "twilightforest"),
        entries.stream().map(entry -> entry.id().substring(0, entry.id().indexOf(':'))).toList());
    RewardEntry sword = entries.get(4);
    assertEquals("{Enchantments:[{id:\"minecraft:fire_aspect\",lvl:2s}]}", sword.nbt());
    assertEquals(RewardRarity.EPIC, sword.rarity());
  }

  @Test
  @DisplayName("A one-day event is active on March 14 of every year only")
  void oneDayEvent() {
    TrackDefinition track = track(EXAMPLES, "A one-day event");
    Set<LocalDate> birthdays = new HashSet<>();
    for (int year = 2027; year <= 2029; year++) {
      birthdays.add(LocalDate.of(year, 3, 14));
    }
    assertTrue(
        isActiveOnlyOn(track, LocalDate.of(2027, 1, 1), LocalDate.of(2029, 12, 31), birthdays));
    assertEquals(1, TrackLogic.plan(track, LocalDate.of(2027, 3, 14), SEED).size());
  }

  @Test
  @DisplayName("Monthly tracks with different rewards per month use the month's list")
  void differentRewardsPerMonth() {
    TrackDefinition track =
        track("Reward-Tracks.md", "Monthly tracks with different rewards per month");
    Map<Integer, String> firstReward =
        Map.of(
            3, "minecraft:bread",
            10, "minecraft:pumpkin_pie",
            12, "minecraft:cookie");
    firstReward.forEach(
        (month, item) ->
            assertEquals(
                item,
                TrackLogic.plan(track, LocalDate.of(2027, month, 1), SEED)
                    .get(0)
                    .displayEntry()
                    .id(),
                "month " + month));
  }

  @Test
  @DisplayName("Random rewards: rare chance 7, weighted pools with the documented defaults")
  void randomRewards() {
    List<TrackDefinition> fills = tracks("Rewards-and-Rarities.md", "Random rewards");
    assertEquals(2, fills.size());
    FillSettings random = fills.get(0).rewards().fill();
    assertEquals(FillSettings.Mode.RANDOM, random.mode());
    assertEquals(7, random.rareChance());

    TrackDefinition weighted = fills.get(1);
    assertEquals(FillSettings.Mode.WEIGHTED, weighted.rewards().fill().mode());
    Map<RewardRarity, RarityPool> pools = weighted.rewards().fill().pools().pools();
    assertEquals(RewardRarity.values().length, pools.size());
    pools.forEach(
        (rarity, pool) -> {
          assertEquals(rarity.defaultWeight(), pool.weight(), rarity.id());
          assertEquals(rarity.defaultUnlockDays(), pool.unlockDays(), rarity.id());
        });

    Set<String> startPoolItems = new HashSet<>();
    for (RewardRarity rarity : List.of(RewardRarity.COMMON, RewardRarity.UNCOMMON)) {
      pools.get(rarity).entries().forEach(entry -> startPoolItems.add(entry.id()));
    }
    Set<String> newPlayerItems = new HashSet<>();
    Set<String> loyalPlayerItems = new HashSet<>();
    for (int month = 1; month <= 12; month++) {
      LocalDate firstOfMonth = LocalDate.of(2027, month, 1);
      TrackLogic.plan(weighted, firstOfMonth, SEED, 0)
          .forEach(day -> newPlayerItems.add(day.displayEntry().id()));
      TrackLogic.plan(weighted, firstOfMonth, SEED, 180)
          .forEach(day -> loyalPlayerItems.add(day.displayEntry().id()));
    }
    assertEquals(startPoolItems, newPlayerItems, "only common and uncommon at the start");
    assertTrue(
        loyalPlayerItems.contains("minecraft:enchanted_golden_apple"),
        "legendary is unlocked after 180 days");
  }

  @Test
  @DisplayName("Advent page events: Halloween every year, the launch week once, advent screen")
  void adventPageEvents() {
    List<TrackDefinition> events = tracks("Advent-Calendar.md", "Your own events");
    assertEquals(2, events.size());
    TrackDefinition halloween = events.get(0);
    Set<LocalDate> halloweenDates = new HashSet<>();
    for (int year = 2027; year <= 2028; year++) {
      for (int day = 25; day <= 31; day++) {
        halloweenDates.add(LocalDate.of(year, 10, day));
      }
    }
    assertTrue(
        isActiveOnlyOn(
            halloween, LocalDate.of(2027, 1, 1), LocalDate.of(2028, 12, 31), halloweenDates));
    assertEquals(7, TrackLogic.plan(halloween, LocalDate.of(2027, 10, 25), SEED).size());

    TrackDefinition launchWeek = events.get(1);
    assertEquals(MissedDayPolicy.CALENDAR, launchWeek.missedDays());
    assertEquals(ScreenStyle.ADVENT, launchWeek.display().screen());
    assertTrue(
        isActiveOnlyOn(
            launchWeek,
            LocalDate.of(2027, 1, 1),
            LocalDate.of(2028, 12, 31),
            Set.of(
                LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 2), LocalDate.of(2027, 3, 3))));
  }

  @Test
  @DisplayName("Players in another time zone: the day starts at 6:00 New York time, also on DST day")
  void playersInAnotherTimeZone() throws IOException {
    List<WikiBlock> settings =
        blocks("Configuration.md", "properties").stream()
            .filter(block -> block.section().equals("Players in another time zone"))
            .toList();
    assertEquals(1, settings.size());
    Properties properties = new Properties();
    properties.load(new StringReader(settings.get(0).text()));
    RewardClock clock =
        RewardClock.of(
            properties.getProperty("timeZone"),
            Integer.parseInt(properties.getProperty("resetHour")));

    assertEquals(ZoneId.of("America/New_York"), clock.getZoneId());
    assertEquals(LocalDate.of(2027, 1, 14), clock.today(Instant.parse("2027-01-15T10:59:59Z")));
    assertEquals(LocalDate.of(2027, 1, 15), clock.today(Instant.parse("2027-01-15T11:00:00Z")));
    assertEquals(LocalDate.of(2027, 3, 13), clock.today(Instant.parse("2027-03-14T09:59:59Z")));
    assertEquals(LocalDate.of(2027, 3, 14), clock.today(Instant.parse("2027-03-14T10:00:00Z")));
  }
}
