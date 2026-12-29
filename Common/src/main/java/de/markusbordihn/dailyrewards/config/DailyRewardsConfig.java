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

package de.markusbordihn.dailyrewards.config;

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.core.RewardClock;
import de.markusbordihn.dailyrewards.data.config.ClassicView;
import de.markusbordihn.dailyrewards.data.config.DateFormat;
import de.markusbordihn.dailyrewards.data.config.JoinReminder;
import de.markusbordihn.dailyrewards.data.config.TrackSourceMode;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import de.markusbordihn.dailyrewards.rewards.TrackRegistry;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class DailyRewardsConfig {

  public static final String CONFIG_FILE_NAME = "daily_rewards.cfg";
  public static final String TRACKS_FOLDER = "tracks";
  public static final String FULL_INVENTORY_KEEP = "keep";
  public static final String FULL_INVENTORY_DROP = "drop";

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final String LOG_PREFIX = "[Config]";

  public static String preset = "modern";
  public static String timeZone = RewardClock.SERVER_TIME_ZONE;
  public static int resetHour = 0;
  public static int rewardTimePerDay = 30;
  public static String forceScreen = "";
  public static boolean allowPlayerScreenSwitch = false;
  public static String classicView = ClassicView.COMPACT.id();
  public static String dateFormat = DateFormat.DAY_FIRST.id();
  public static boolean showUnclaimedRewardsOnPlayerJoin = true;
  public static boolean showReceivedRewardMessage = true;
  public static boolean showRewardClaimCommandMessage = true;
  public static boolean showRewardMenuOnPlayerJoin = false;
  public static String joinReminder = JoinReminder.ONCE_PER_DAY.id();
  public static boolean allowPlayerCommand = true;
  public static boolean showRewardToast = true;
  public static boolean keepUnclaimedRewards = true;
  public static String fullInventory = FULL_INVENTORY_KEEP;
  public static String trackSource = TrackSourceMode.WORLD.id();

  private static RewardClock rewardClock = RewardClock.of(timeZone, resetHour);
  private static final List<String> problems = new ArrayList<>();

  // Declared after the option fields: each option keeps the initial value of its field as default.
  private static final List<Option> OPTIONS =
      List.of(
          intOption(
                  "rewardTimePerDay",
                  () -> rewardTimePerDay,
                  minutes -> rewardTimePerDay = minutes,
                  0,
                  Integer.MAX_VALUE,
                  "Minutes a player needs to be online per day to get the daily reward (0 = directly"
                      + " on join).",
                  "Tracks can override this with \"online_minutes\".")
              .startingSection("Basics - most servers only change these"),
          stringOption(
              "timeZone",
              () -> timeZone,
              DailyRewardsConfig::loadTimeZone,
              "Time zone for the reward day, e.g. Europe/Berlin or America/New_York. \"server\""
                  + " uses the server time zone."),
          intOption(
              "resetHour",
              () -> resetHour,
              hour -> resetHour = hour,
              0,
              23,
              "Hour (0-23) when a new reward day starts in the configured time zone."),
          choiceOption(
              "preset",
              () -> preset,
              name -> preset = name,
              name -> TrackRegistry.PRESETS.containsKey(name.toLowerCase(Locale.ROOT)),
              "classic, modern or server",
              "Preset which is installed if the tracks folder does not exist yet: classic, modern"
                  + " or server.",
              "Existing tracks are never overwritten. Use /dailyrewards preset <name> to install"
                  + " another one."),
          choiceOption(
                  "forceScreen",
                  () -> forceScreen,
                  style -> forceScreen = style,
                  style -> style.isEmpty() || ScreenStyle.parse(style, null) != null,
                  "classic, calendar, streak, advent, banner or empty",
                  "Force one screen style for all tracks: classic, calendar, streak, advent or"
                      + " banner.",
                  "Empty = style of each track.")
              .startingSection("Screens and messages"),
          booleanOption(
              "allowPlayerScreenSwitch",
              () -> allowPlayerScreenSwitch,
              enabled -> allowPlayerScreenSwitch = enabled,
              "Allow players to choose their own screen style in the reward screen. If false,"
                  + " every player sees",
              "the style of the track or of forceScreen."),
          choiceOption(
              "classicView",
              () -> classicView,
              view -> classicView = ClassicView.parse(view, null).id(),
              view -> ClassicView.parse(view, null) != null,
              "compact, overview or special_overview",
              "First view of the classic screen (Daily Rewards 5.x rewardScreenType): compact,"
                  + " overview or special_overview.",
              "Players can switch the view with the tabs on the left side."),
          choiceOption(
              "dateFormat",
              () -> dateFormat,
              format -> dateFormat = DateFormat.parse(format, null).id(),
              format -> DateFormat.parse(format, null) != null,
              "day_first, month_first or iso",
              "Dates on the reward screens: day_first (7. November), month_first (November 7) or"
                  + " iso (2026-11-07)."),
          booleanOption(
              "allowPlayerCommand",
              () -> allowPlayerCommand,
              enabled -> allowPlayerCommand = enabled,
              "Allow players to use /dailyrewards themselves. If false, the screen only opens on"
                  + " join or with",
              "/dailyrewards show <player> (command blocks, NPCs, console). Vanilla clients can"
                  + " then only claim that way."),
          booleanOption(
              "showUnclaimedRewardsOnPlayerJoin",
              () -> showUnclaimedRewardsOnPlayerJoin,
              enabled -> showUnclaimedRewardsOnPlayerJoin = enabled,
              "Show a chat message on join with the unclaimed rewards and the minutes left until"
                  + " today's reward."),
          booleanOption(
              "showRewardMenuOnPlayerJoin",
              () -> showRewardMenuOnPlayerJoin,
              enabled -> showRewardMenuOnPlayerJoin = enabled,
              "Open the reward screen on join if the player has unclaimed rewards."),
          choiceOption(
              "joinReminder",
              () -> joinReminder,
              reminder -> joinReminder = JoinReminder.parse(reminder, null).id(),
              reminder -> JoinReminder.parse(reminder, null) != null,
              "every_login, once_per_day or once_per_week",
              "How often the join message and the reward screen above are shown: every_login,"
                  + " once_per_day or",
              "once_per_week. Admin notices and newly granted rewards are always shown."),
          booleanOption(
              "showReceivedRewardMessage",
              () -> showReceivedRewardMessage,
              enabled -> showReceivedRewardMessage = enabled,
              "Show a chat message when a new daily reward was granted."),
          booleanOption(
              "showRewardClaimCommandMessage",
              () -> showRewardClaimCommandMessage,
              enabled -> showRewardClaimCommandMessage = enabled,
              "Show the clickable /dailyrewards command in the chat messages."),
          booleanOption(
              "showRewardToast",
              () -> showRewardToast,
              enabled -> showRewardToast = enabled,
              "Show a small toast in the corner when a new reward is ready (needs the mod on the"
                  + " client)."),
          choiceOption(
                  "trackSource",
                  () -> trackSource,
                  mode -> trackSource = TrackSourceMode.parse(mode, null).id(),
                  mode -> TrackSourceMode.parse(mode, null) != null,
                  "world or config",
                  "world: track files are imported once into the world and can then be edited in"
                      + " game (default).",
                  "config: the track files always win, in game editing is disabled. Single tracks"
                      + " can use \"enforce\": true.")
              .startingSection("Advanced"),
          booleanOption(
              "keepUnclaimedRewards",
              () -> keepUnclaimedRewards,
              enabled -> keepUnclaimedRewards = enabled,
              "Keep unclaimed rewards after the month / week / event ended. false = like Daily"
                  + " Rewards 5.x."),
          choiceOption(
              "fullInventory",
              () -> fullInventory,
              mode -> fullInventory = mode.toLowerCase(Locale.ROOT),
              mode ->
                  FULL_INVENTORY_KEEP.equalsIgnoreCase(mode)
                      || FULL_INVENTORY_DROP.equalsIgnoreCase(mode),
              "keep or drop",
              "What happens with items which do not fit into the inventory: keep (stay claimable)"
                  + " or drop."));

  private DailyRewardsConfig() {}

  public static Path getConfigDirectory() {
    return Constants.CONFIG_DIR.resolve(Constants.MOD_ID);
  }

  public static Path getTracksDirectory() {
    return getConfigDirectory().resolve(TRACKS_FOLDER);
  }

  public static Path getConfigFile() {
    return getConfigDirectory().resolve(CONFIG_FILE_NAME);
  }

  public static RewardClock clock() {
    return rewardClock;
  }

  public static ScreenStyle getForcedScreen() {
    return forceScreen == null || forceScreen.isBlank()
        ? null
        : ScreenStyle.parse(forceScreen, null);
  }

  // A Daily Rewards 5.x view name in forceScreen wins.
  public static ClassicView getClassicView() {
    ClassicView forcedView = ClassicView.parse(forceScreen, null);
    return forcedView != null ? forcedView : ClassicView.parse(classicView, ClassicView.COMPACT);
  }

  public static DateFormat getDateFormat() {
    return DateFormat.parse(dateFormat, DateFormat.DAY_FIRST);
  }

  public static TrackSourceMode getTrackSource() {
    return TrackSourceMode.parse(trackSource, TrackSourceMode.WORLD);
  }

  public static JoinReminder getJoinReminder() {
    return JoinReminder.parse(joinReminder, JoinReminder.ONCE_PER_DAY);
  }

  public static boolean dropOnFullInventory() {
    return FULL_INVENTORY_DROP.equalsIgnoreCase(fullInventory);
  }

  public static boolean exists() {
    return Files.exists(getConfigFile());
  }

  public static List<String> getProblems() {
    return List.copyOf(problems);
  }

  public static void load() {
    problems.clear();
    Path configFile = getConfigFile();
    Properties properties = new Properties();
    try {
      Files.createDirectories(getConfigDirectory());
      if (Files.exists(configFile)) {
        try (Reader reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
          properties.load(reader);
        }
      }
    } catch (IOException exception) {
      log.error("{} Unable to read {}: {}", LOG_PREFIX, configFile, exception.getMessage());
    }

    PropertiesReader values = new PropertiesReader(properties, DailyRewardsConfig::addProblem);
    for (Option option : OPTIONS) {
      option.loader().accept(values, option.key());
    }
    rewardClock = RewardClock.of(timeZone, resetHour);
    write(properties);
    log.info(
        "{} Loaded: timeZone={} ({}), resetHour={}, rewardTimePerDay={} min",
        LOG_PREFIX,
        timeZone,
        rewardClock.getZoneId(),
        resetHour,
        rewardTimePerDay);
  }

  public static void applyLegacySettings(Map<String, String> settings) {
    Properties properties = new Properties();
    try {
      if (Files.exists(getConfigFile())) {
        try (Reader reader = Files.newBufferedReader(getConfigFile(), StandardCharsets.UTF_8)) {
          properties.load(reader);
        }
      }
      settings.forEach(properties::setProperty);
      Files.createDirectories(getConfigDirectory());
      try (Writer writer = Files.newBufferedWriter(getConfigFile(), StandardCharsets.UTF_8)) {
        properties.store(writer, "Migrated from Daily Rewards 5.x");
      }
    } catch (IOException exception) {
      log.error("{} Unable to apply legacy settings: {}", LOG_PREFIX, exception.getMessage());
    }
    load();
  }

  private static void write(Properties existing) {
    StringBuilder content = new StringBuilder();
    content.append("# Daily Rewards - general settings\n");
    content.append("# Works without changes, the defaults below are only for fine tuning.\n");
    content.append("# Rewards are edited in game with /dailyrewards editor or in the\n");
    content.append("# tracks folder next to this file. Changes in this file apply with\n");
    content.append("# /dailyrewards reload, edited track files with /dailyrewards import <id>\n\n");
    for (Option option : OPTIONS) {
      if (option.section() != null) {
        content.append("# ---- ").append(option.section()).append(" ----\n\n");
      }
      for (String commentLine : option.comment()) {
        content.append("# ").append(commentLine).append('\n');
      }
      // Never replace what the admin wrote, even if it is invalid (it is reported instead).
      String value = existing.getProperty(option.key());
      content
          .append(option.key())
          .append('=')
          .append(escape(value != null ? value : option.currentValue().get()))
          .append("\n\n");
    }
    // Keep unknown options, e.g. from newer versions.
    for (String key : existing.stringPropertyNames()) {
      if (OPTIONS.stream().noneMatch(option -> option.key().equals(key))) {
        content.append(key).append('=').append(escape(existing.getProperty(key))).append('\n');
      }
    }
    try {
      String newContent = content.toString();
      Path configFile = getConfigFile();
      if (!Files.exists(configFile)
          || !Files.readString(configFile, StandardCharsets.UTF_8).equals(newContent)) {
        Files.writeString(configFile, newContent, StandardCharsets.UTF_8);
      }
    } catch (IOException exception) {
      log.error("{} Unable to write {}: {}", LOG_PREFIX, getConfigFile(), exception.getMessage());
    }
  }

  private static void loadTimeZone(String zone) {
    timeZone = zone;
    if (!RewardClock.isValidZone(timeZone)) {
      addProblem("Unknown timeZone \"" + timeZone + "\", using the server time zone.");
    }
  }

  private static String escape(String value) {
    return value == null ? "" : value.replace("\\", "\\\\");
  }

  private static void addProblem(String problem) {
    problems.add(CONFIG_FILE_NAME + ": " + problem);
    log.error("{} {}", LOG_PREFIX, problem);
  }

  private static Option stringOption(
      String key, Supplier<String> currentValue, Consumer<String> loader, String... comment) {
    String defaultValue = currentValue.get();
    return new Option(
        key,
        null,
        List.of(comment),
        currentValue,
        (values, optionKey) -> loader.accept(values.getString(optionKey, defaultValue)));
  }

  private static Option choiceOption(
      String key,
      Supplier<String> currentValue,
      Consumer<String> loader,
      Predicate<String> isValid,
      String allowedValues,
      String... comment) {
    String defaultValue = currentValue.get();
    return new Option(
        key,
        null,
        List.of(comment),
        currentValue,
        (values, optionKey) ->
            loader.accept(values.getChoice(optionKey, defaultValue, isValid, allowedValues)));
  }

  private static Option intOption(
      String key,
      IntSupplier currentValue,
      IntConsumer loader,
      int minimum,
      int maximum,
      String... comment) {
    int defaultValue = currentValue.getAsInt();
    return new Option(
        key,
        null,
        List.of(comment),
        () -> Integer.toString(currentValue.getAsInt()),
        (values, optionKey) ->
            loader.accept(values.getInt(optionKey, defaultValue, minimum, maximum)));
  }

  private static Option booleanOption(
      String key, BooleanSupplier currentValue, Consumer<Boolean> loader, String... comment) {
    boolean defaultValue = currentValue.getAsBoolean();
    return new Option(
        key,
        null,
        List.of(comment),
        () -> Boolean.toString(currentValue.getAsBoolean()),
        (values, optionKey) -> loader.accept(values.getBoolean(optionKey, defaultValue)));
  }

  private record Option(
      String key,
      String section,
      List<String> comment,
      Supplier<String> currentValue,
      BiConsumer<PropertiesReader, String> loader) {

    private Option startingSection(String title) {
      return new Option(this.key, title, this.comment, this.currentValue, this.loader);
    }
  }
}
