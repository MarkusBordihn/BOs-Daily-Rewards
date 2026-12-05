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

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.config.DailyRewardsConfig;
import de.markusbordihn.dailyrewards.core.LegacyConfigMigrator;
import de.markusbordihn.dailyrewards.core.TrackSources.ActiveTrack;
import de.markusbordihn.dailyrewards.core.TrackSources.Origin;
import de.markusbordihn.dailyrewards.core.TrackSources.Resolution;
import de.markusbordihn.dailyrewards.core.TrackSources.Template;
import de.markusbordihn.dailyrewards.core.TrackLogic;
import de.markusbordihn.dailyrewards.core.TrackSources;
import de.markusbordihn.dailyrewards.data.config.TrackSourceMode;
import de.markusbordihn.dailyrewards.data.track.DisabledPeriod;
import de.markusbordihn.dailyrewards.data.track.StoredTrack;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.saveddata.TrackSavedData;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class TrackRegistry {

  public static final String LEGACY_CONFIG_FILE = "common.json";
  public static final String DATA_PACK_PATH = "daily_rewards/tracks";
  public static final Map<String, List<String>> PRESETS =
      Map.of(
          "classic", List.of("default", "special"),
          "modern", List.of("welcome_package", "monthly", "login_streak", "advent", "christmas"),
          "server",
          List.of("welcome_package", "login_streak", "monthly_commands", "advent", "christmas"));

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final String LOG_PREFIX = "[Tracks]";
  private static final Gson GSON =
      new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
  private static final Map<String, TrackDefinition> tracks = new LinkedHashMap<>();
  private static final List<String> lastProblems = new ArrayList<>();
  private static final List<String> lastNotices = new ArrayList<>();
  private static final Map<String, ActiveTrack> origins = new LinkedHashMap<>();

  private TrackRegistry() {}

  public static Collection<TrackDefinition> getTracks() {
    return tracks.values();
  }

  public static TrackDefinition get(String id) {
    return id == null ? null : tracks.get(id);
  }

  public static boolean contains(String id) {
    return get(id) != null;
  }

  public static TrackDefinition getFirst() {
    return tracks.values().stream().findFirst().orElse(null);
  }

  public static Set<String> getTrackIds() {
    return tracks.keySet();
  }

  public static List<String> getLastProblems() {
    return List.copyOf(lastProblems);
  }

  public static void prepareConfig() {
    Path tracksDirectory = DailyRewardsConfig.getTracksDirectory();
    if (Files.isDirectory(tracksDirectory)) {
      return;
    }
    try {
      Files.createDirectories(tracksDirectory);
    } catch (IOException exception) {
      log.error("{} Unable to create {}: {}", LOG_PREFIX, tracksDirectory, exception.getMessage());
      return;
    }

    Path legacyConfig = DailyRewardsConfig.getConfigDirectory().resolve(LEGACY_CONFIG_FILE);
    if (Files.exists(legacyConfig)) {
      migrateLegacyConfig(legacyConfig);
    } else {
      installPreset(DailyRewardsConfig.preset, false);
    }
  }

  private static void migrateLegacyConfig(Path legacyConfig) {
    log.warn(
        "{} Found deprecated Daily Rewards 5.x configuration {}, migrating it to {}. Please review"
            + " the migrated tracks, the 5.x migration will be removed in a future version.",
        LOG_PREFIX,
        legacyConfig,
        DailyRewardsConfig.getTracksDirectory());
    try (Reader reader = Files.newBufferedReader(legacyConfig, StandardCharsets.UTF_8)) {
      JsonObject legacy = JsonParser.parseReader(reader).getAsJsonObject();
      LegacyConfigMigrator.Result result = LegacyConfigMigrator.migrate(legacy);
      result
          .problems()
          .forEach(
              problem ->
                  log.warn(
                      "{} {}: {}, using the default.", LOG_PREFIX, LEGACY_CONFIG_FILE, problem));
      for (Map.Entry<String, JsonObject> track : result.tracks().entrySet()) {
        writeTrack(track.getKey(), GSON.toJson(track.getValue()), false);
      }
      DailyRewardsConfig.applyLegacySettings(result.settings());
      Files.writeString(
          DailyRewardsConfig.getConfigDirectory().resolve("MIGRATED_FROM_5.x.txt"),
          "The rewards of common.json were migrated to the tracks folder.\n"
              + "common.json is not used anymore and was kept as backup.\n",
          StandardCharsets.UTF_8);
      log.info("{} Migrated Daily Rewards 5.x tracks: {}", LOG_PREFIX, result.trackIds());
    } catch (Exception exception) {
      log.error(
          "{} Unable to migrate {}: {}. Installing preset instead.",
          LOG_PREFIX,
          legacyConfig,
          exception.getMessage());
      installPreset("classic", false);
    }
  }

  public static int installPreset(String presetName, boolean overwrite) {
    String preset = presetName == null ? "modern" : presetName.trim().toLowerCase(Locale.ROOT);
    List<String> files = PRESETS.get(preset);
    if (files == null) {
      log.error(
          "{} Unknown preset \"{}\", available: {}", LOG_PREFIX, presetName, PRESETS.keySet());
      return 0;
    }
    int written = 0;
    for (String file : files) {
      String resource = "/presets/" + Constants.MOD_ID + "/" + preset + "/" + file + ".json";
      try (InputStream inputStream = TrackRegistry.class.getResourceAsStream(resource)) {
        if (inputStream == null) {
          log.error("{} Missing preset resource {}", LOG_PREFIX, resource);
          continue;
        }
        if (writeTrack(
            file, new String(inputStream.readAllBytes(), StandardCharsets.UTF_8), overwrite)) {
          written++;
        }
      } catch (IOException exception) {
        log.error(
            "{} Unable to install preset file {}: {}",
            LOG_PREFIX,
            resource,
            exception.getMessage());
      }
    }
    log.info("{} Installed preset {} with {} track file(s).", LOG_PREFIX, preset, written);
    return written;
  }

  private static boolean writeTrack(String id, String content, boolean overwrite)
      throws IOException {
    Path file = DailyRewardsConfig.getTracksDirectory().resolve(id + ".json");
    if (Files.exists(file) && !overwrite) {
      return false;
    }
    Files.createDirectories(file.getParent());
    Files.writeString(file, content, StandardCharsets.UTF_8);
    return true;
  }

  public static synchronized List<String> load(MinecraftServer server) {
    lastProblems.clear();
    lastNotices.clear();
    Map<String, ActiveTrack> active = resolveActiveTracks(server, loadTemplates(server));
    origins.clear();
    for (Map.Entry<String, ActiveTrack> entry : active.entrySet()) {
      ActiveTrack activeTrack = entry.getValue();
      for (String problem : activeTrack.problems()) {
        addProblem(activeTrack.source() + " (" + entry.getKey() + ")", problem);
      }
      origins.put(entry.getKey(), activeTrack);
    }
    registerTracks(
        recordDisabledPeriods(
            server, active.values().stream().map(ActiveTrack::definition).toList()));
    return getLastProblems();
  }

  private static List<TrackDefinition> recordDisabledPeriods(
      MinecraftServer server, List<TrackDefinition> definitions) {
    if (server == null) {
      return definitions;
    }

    TrackSavedData trackData = TrackSavedData.get(server);
    LocalDate today = RewardManager.today();
    List<TrackDefinition> result = new ArrayList<>(definitions.size());
    for (TrackDefinition track : definitions) {
      List<DisabledPeriod> periods =
          TrackLogic.recordEnabledState(
              trackData.disabledPeriods(track.id()), track.enabled(), today);
      trackData.putDisabledPeriods(track.id(), periods);
      result.add(track.withDisabledPeriods(periods));
    }
    return result;
  }

  private static Map<String, ActiveTrack> resolveActiveTracks(
      MinecraftServer server, Map<String, Template> templates) {
    if (server == null) {
      // Should not happen, without a server there are no world copies.
      Resolution resolution = TrackSources.resolve(templates, Map.of(), TrackSourceMode.CONFIG);
      reportInvalid(resolution);
      return resolution.active();
    }

    TrackSavedData trackData = TrackSavedData.get(server);
    Resolution resolution =
        TrackSources.resolve(templates, trackData.tracks(), DailyRewardsConfig.getTrackSource());
    resolution.worldUpdates().forEach(trackData::put);
    resolution.removed().forEach(trackData::remove);
    reportInvalid(resolution);
    lastNotices.addAll(resolution.notices());
    resolution.notices().forEach(notice -> log.warn("{} {}", LOG_PREFIX, notice));
    return resolution.active();
  }

  private static void registerTracks(List<TrackDefinition> definitions) {
    List<TrackDefinition> sortedTracks = new ArrayList<>(definitions);
    sortedTracks.sort(
        Comparator.comparingInt((TrackDefinition track) -> track.display().order())
            .thenComparing(TrackDefinition::id));
    tracks.clear();
    List<String> trackInfo = new ArrayList<>();
    for (TrackDefinition track : sortedTracks) {
      tracks.put(track.id(), track);
      trackInfo.add(
          track.id()
              + " ["
              + origins.get(track.id()).origin().id()
              + "]"
              + (track.enabled() ? "" : " (disabled)"));
    }
    log.info("{} Loaded {} track(s): {}", LOG_PREFIX, tracks.size(), trackInfo);
    if (tracks.isEmpty()) {
      log.warn(
          "{} No reward tracks found! Use /dailyrewards preset modern to install some.",
          LOG_PREFIX);
    }
  }

  // Config folder files override data pack templates.
  private static Map<String, Template> loadTemplates(MinecraftServer server) {
    Map<String, Template> templates = new LinkedHashMap<>();
    if (server != null) {
      loadDataPackTemplates(server, templates);
    }
    loadConfigTemplates(templates);
    return templates;
  }

  private static void loadDataPackTemplates(
      MinecraftServer server, Map<String, Template> templates) {
    try {
      Map<ResourceLocation, Resource> resources =
          server
              .getResourceManager()
              .listResources(DATA_PACK_PATH, location -> location.getPath().endsWith(".json"));
      for (Map.Entry<ResourceLocation, Resource> entry : resources.entrySet()) {
        String path = entry.getKey().getPath();
        String id = path.substring(DATA_PACK_PATH.length() + 1, path.length() - ".json".length());
        try (Reader reader = entry.getValue().openAsReader()) {
          templates.put(
              id,
              new Template(
                  JsonParser.parseReader(reader).getAsJsonObject(), entry.getKey().toString()));
        } catch (Exception exception) {
          addProblem(entry.getKey().toString(), "Invalid JSON: " + exception.getMessage());
        }
      }
    } catch (Exception exception) {
      log.error("{} Unable to read data pack tracks: {}", LOG_PREFIX, exception.getMessage());
    }
  }

  private static void loadConfigTemplates(Map<String, Template> templates) {
    Path tracksDirectory = DailyRewardsConfig.getTracksDirectory();
    if (!Files.isDirectory(tracksDirectory)) {
      return;
    }

    try (Stream<Path> files = Files.list(tracksDirectory)) {
      for (Path file : files.filter(path -> path.toString().endsWith(".json")).sorted().toList()) {
        String fileName = file.getFileName().toString();
        String id =
            fileName.substring(0, fileName.length() - ".json".length()).toLowerCase(Locale.ROOT);
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
          if (templates.containsKey(id)) {
            log.info(
                "{} tracks/{} overrides the data pack track with the same id.",
                LOG_PREFIX,
                fileName);
          }
          templates.put(
              id,
              new Template(JsonParser.parseReader(reader).getAsJsonObject(), "tracks/" + fileName));
        } catch (Exception exception) {
          addProblem("tracks/" + fileName, "Invalid JSON: " + exception.getMessage());
        }
      }
    } catch (IOException exception) {
      log.error("{} Unable to list {}: {}", LOG_PREFIX, tracksDirectory, exception.getMessage());
    }
  }

  public static List<String> getLastNotices() {
    return List.copyOf(lastNotices);
  }

  public static Origin getOrigin(String id) {
    ActiveTrack activeTrack = origins.get(id);
    return activeTrack == null ? null : activeTrack.origin();
  }

  public static String getSource(String id) {
    ActiveTrack activeTrack = origins.get(id);
    return activeTrack == null ? "" : activeTrack.source();
  }

  public static boolean isEnforced(String id) {
    return getOrigin(id) == Origin.CONFIG_ENFORCED;
  }

  public static synchronized Component editTrack(
      MinecraftServer server, String id, UnaryOperator<TrackDefinition> change) {
    ActiveTrack activeTrack = origins.get(id);
    if (server == null || activeTrack == null) {
      return Messages.unknownTrack(id);
    }
    if (activeTrack.origin() == Origin.CONFIG_ENFORCED) {
      return Component.literal(
          "Track "
              + id
              + " is enforced by "
              + activeTrack.source()
              + ". Edit the file or remove \"enforce\" / set trackSource=world.");
    }
    TrackSavedData trackData = TrackSavedData.get(server);
    StoredTrack stored = trackData.tracks().get(id);
    TrackDefinition changed;
    try {
      changed = change.apply(activeTrack.definition());
    } catch (RuntimeException exception) {
      return Component.literal(String.valueOf(exception.getMessage()));
    }
    trackData.put(id, new StoredTrack(changed, stored == null ? "" : stored.templateHash()));
    load(server);
    return null;
  }

  public static synchronized int importTemplates(MinecraftServer server, String id) {
    if (server == null) {
      return 0;
    }
    TrackSavedData trackData = TrackSavedData.get(server);
    Map<String, Template> templates = new LinkedHashMap<>(loadTemplates(server));
    if (id != null) {
      templates.keySet().retainAll(Set.of(id));
    }
    // Config mode, so the files win and are written into the world.
    Resolution resolution = TrackSources.resolve(templates, Map.of(), TrackSourceMode.CONFIG);
    resolution.worldUpdates().forEach(trackData::put);
    load(server);
    reportInvalid(resolution);
    // Report problems of the imported files, the world copy skips invalid rewards.
    resolution
        .active()
        .forEach(
            (trackId, activeTrack) ->
                activeTrack
                    .problems()
                    .forEach(
                        problem ->
                            addProblem(activeTrack.source() + " (" + trackId + ")", problem)));
    return templates.size();
  }

  public static synchronized int exportTracks(MinecraftServer server, String id)
      throws IOException {
    if (server == null) {
      return 0;
    }
    TrackSavedData trackData = TrackSavedData.get(server);
    int exported = 0;
    for (Map.Entry<String, StoredTrack> entry : trackData.tracks().entrySet()) {
      if (id != null && !id.equals(entry.getKey())) {
        continue;
      }
      if (isEnforced(entry.getKey())) {
        // The file is the source of enforced tracks, writing it would remove "enforce".
        continue;
      }
      JsonObject json = entry.getValue().definition().toJson();
      writeTrack(entry.getKey(), GSON.toJson(json), true);
      // The file now matches the world copy, so it is not reported as changed.
      trackData.put(
          entry.getKey(), new StoredTrack(entry.getValue().definition(), TrackSources.hash(json)));
      exported++;
    }
    load(server);
    return exported;
  }

  private static void reportInvalid(Resolution resolution) {
    resolution
        .invalid()
        .forEach(
            (trackId, activeTrack) ->
                activeTrack
                    .problems()
                    .forEach(
                        problem ->
                            addProblem(activeTrack.source() + " (" + trackId + ")", problem)));
  }

  public static synchronized Component removeTrack(MinecraftServer server, String id) {
    if (server == null) {
      return Component.literal("No server");
    }
    TrackSavedData trackData = TrackSavedData.get(server);
    if (!trackData.tracks().containsKey(id)) {
      return Messages.unknownTrack(id);
    }
    if (loadTemplates(server).containsKey(id)) {
      return Component.literal(
          "Track "
              + id
              + " still has a file (tracks/"
              + id
              + ".json or a data pack) and would be"
              + " imported again. Delete the file first or use /dailyrewards disable "
              + id
              + ".");
    }
    trackData.remove(id);
    load(server);
    return null;
  }

  private static void addProblem(String source, String problem) {
    String message = source + ": " + problem;
    lastProblems.add(message);
    log.error("{} {}", LOG_PREFIX, message);
  }
}
