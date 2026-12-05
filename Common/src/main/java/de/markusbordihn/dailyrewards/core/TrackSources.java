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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.markusbordihn.dailyrewards.core.storage.JsonValues;
import de.markusbordihn.dailyrewards.data.config.TrackSourceMode;
import de.markusbordihn.dailyrewards.data.track.StoredTrack;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class TrackSources {

  public static final String ENFORCE_KEY = "enforce";

  private TrackSources() {}

  public static Resolution resolve(
      Map<String, Template> templates, Map<String, StoredTrack> stored, TrackSourceMode mode) {
    Map<String, ActiveTrack> active = new LinkedHashMap<>();
    Map<String, StoredTrack> worldUpdates = new LinkedHashMap<>();
    List<String> notices = new ArrayList<>();
    List<String> removed = new ArrayList<>();
    Map<String, ActiveTrack> invalid = new LinkedHashMap<>();

    Set<String> ids = new LinkedHashSet<>(templates.keySet());
    ids.addAll(stored.keySet());
    for (String id : ids) {
      Template template = templates.get(id);
      StoredTrack storedTrack = stored.get(id);

      // A file which can not be read at all (wrong value types) must not stop the server.
      TrackDefinition parsed = null;
      List<String> problems = new ArrayList<>();
      if (template != null) {
        try {
          parsed = TrackDefinition.parse(id, template.json(), problems);
        } catch (RuntimeException exception) {
          problems.add(exception.getMessage() + " The track file is ignored.");
        }
      }

      if (template == null && mode == TrackSourceMode.CONFIG) {
        removed.add(id);
        continue;
      }
      boolean enforced = template != null && (mode == TrackSourceMode.CONFIG || template.enforce());
      if (enforced) {
        if (parsed == null) {
          if (storedTrack != null) {
            // Keep the last working version instead of dropping the track.
            problems.add("Using the last working copy from the world until the file is fixed.");
            active.put(
                id,
                new ActiveTrack(
                    storedTrack.definition(), Origin.WORLD, template.source(), problems));
          } else {
            invalid.put(
                id, new ActiveTrack(null, Origin.CONFIG_ENFORCED, template.source(), problems));
          }
          continue;
        }
        active.put(
            id, new ActiveTrack(parsed, Origin.CONFIG_ENFORCED, template.source(), problems));
        // Keep the world copy up to date, so switching back to world mode keeps the latest rewards.
        if (storedTrack == null || !template.hash().equals(storedTrack.templateHash())) {
          worldUpdates.put(id, new StoredTrack(parsed, template.hash()));
        }
      } else if (storedTrack != null) {
        active.put(id, new ActiveTrack(storedTrack.definition(), Origin.WORLD, "world", List.of()));
        if (template != null && !template.hash().equals(storedTrack.templateHash())) {
          notices.add(
              template.source()
                  + " was changed, but the world uses its own copy of track \""
                  + id
                  + "\". Use /dailyrewards import "
                  + id
                  + " to apply the file.");
        } else if (template == null && !storedTrack.templateHash().isEmpty()) {
          notices.add(
              "The file of track \""
                  + id
                  + "\" was removed, but the world still has its own copy. Use /dailyrewards remove"
                  + " "
                  + id
                  + " to delete it or /dailyrewards disable "
                  + id
                  + " to hide it.");
        }
      } else if (parsed != null) {
        active.put(id, new ActiveTrack(parsed, Origin.IMPORTED, template.source(), problems));
        worldUpdates.put(id, new StoredTrack(parsed, template.hash()));
      } else {
        invalid.put(id, new ActiveTrack(null, Origin.IMPORTED, template.source(), problems));
      }
    }
    return new Resolution(active, worldUpdates, notices, removed, invalid);
  }

  public static String hash(JsonElement json) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-1")
              .digest(json.toString().getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException exception) {
      return Integer.toHexString(json.toString().hashCode());
    }
  }

  public enum Origin {
    IMPORTED,
    WORLD,
    CONFIG_ENFORCED;

    private final String serializedName = this.name().toLowerCase(Locale.ROOT);

    public String id() {
      return this.serializedName;
    }
  }

  public record Template(JsonObject json, String source) {
    public boolean enforce() {
      return JsonValues.getBoolean(this.json, ENFORCE_KEY, false, problem -> {});
    }

    public String hash() {
      return TrackSources.hash(this.json);
    }
  }

  public record ActiveTrack(
      TrackDefinition definition, Origin origin, String source, List<String> problems) {
    public ActiveTrack {
      problems = List.copyOf(problems);
    }
  }

  public record Resolution(
      Map<String, ActiveTrack> active,
      Map<String, StoredTrack> worldUpdates,
      List<String> notices,
      List<String> removed,
      Map<String, ActiveTrack> invalid) {}
}
