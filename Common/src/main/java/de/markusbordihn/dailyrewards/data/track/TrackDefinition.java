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

package de.markusbordihn.dailyrewards.data.track;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.markusbordihn.dailyrewards.core.EventWindow;
import de.markusbordihn.dailyrewards.core.storage.LenientCodecs;
import de.markusbordihn.dailyrewards.core.storage.RewardFormat;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

// The id is the file name or store key and the world records the disabled periods, not the codec.
public record TrackDefinition(
    String id,
    TrackType type,
    boolean enabled,
    TrackDisplay display,
    MissedDayPolicy missedDays,
    EventWindow eventWindow,
    Integer onlineMinutes,
    boolean autoReward,
    boolean autoClaim,
    boolean preview,
    boolean notifyJoin,
    boolean notifyReward,
    boolean shuffle,
    boolean hideCompleted,
    boolean newPlayersOnly,
    int permissionLevel,
    List<String> players,
    TrackRewards rewards,
    List<DisabledPeriod> disabledPeriods) {

  public static final int MAX_DAYS = 366;
  public static final int MAX_PERMISSION_LEVEL = 4;

  public TrackDefinition {
    onlineMinutes = onlineMinutes == null ? null : Math.max(0, onlineMinutes);
    permissionLevel = Math.max(0, Math.min(MAX_PERMISSION_LEVEL, permissionLevel));
    players = List.copyOf(players);
    disabledPeriods = disabledPeriods == null ? List.of() : List.copyOf(disabledPeriods);
  }

  public static Codec<TrackDefinition> codec(RewardFormat format, Consumer<String> problems) {
    MapCodec<TrackType> typeCodec =
        LenientCodecs.strictOptionalField("type", LenientCodecs.TEXT)
            .xmap(
                type -> TrackType.parse(type.orElse(null), TrackType.MONTHLY),
                type -> Optional.of(type.id()));
    return LenientCodecs.dispatch(
            typeCodec,
            TrackDefinition::type,
            type -> LenientCodecs.inFieldOrder(fieldsCodec(type, format, problems)))
        .codec();
  }

  public static TrackDefinition parse(String id, JsonObject json, List<String> problems) {
    return codec(RewardFormat.FILE, problems::add)
        .parse(JsonOps.INSTANCE, json)
        .getOrThrow(false, error -> {})
        .withId(id);
  }

  public JsonObject toJson() {
    return codec(RewardFormat.FILE, problem -> {})
        .encodeStart(JsonOps.INSTANCE, this)
        .getOrThrow(false, error -> {})
        .getAsJsonObject();
  }

  private static MapCodec<TrackDefinition> fieldsCodec(
      TrackType type, RewardFormat format, Consumer<String> problems) {
    MissedDayPolicy defaultMissedDays =
        type == TrackType.EVENT ? MissedDayPolicy.CALENDAR : MissedDayPolicy.KEEP;
    return RecordCodecBuilder.mapCodec(
        instance ->
            instance
                .group(
                    flag("enabled", true).forGetter(TrackDefinition::enabled),
                    TrackDisplay.mapCodec(type, problems).forGetter(TrackDefinition::display),
                    LenientCodecs.strictOptionalField("missed_days", LenientCodecs.TEXT)
                        .xmap(
                            missedDays ->
                                supportedMissedDays(
                                    type,
                                    MissedDayPolicy.parse(
                                        missedDays.orElse(null), defaultMissedDays),
                                    problems),
                            missedDays ->
                                missedDays == defaultMissedDays
                                    ? Optional.<String>empty()
                                    : Optional.of(missedDays.id()))
                        .forGetter(TrackDefinition::missedDays),
                    eventWindowCodec(type, problems)
                        .forGetter(track -> Optional.ofNullable(track.eventWindow())),
                    LenientCodecs.strictOptionalField("online_minutes", LenientCodecs.NUMBER)
                        .forGetter(track -> Optional.ofNullable(track.onlineMinutes())),
                    flag("auto_reward", true).forGetter(TrackDefinition::autoReward),
                    flag("auto_claim", false).forGetter(TrackDefinition::autoClaim),
                    flag("preview", true).forGetter(TrackDefinition::preview),
                    flag("notify_join", true).forGetter(TrackDefinition::notifyJoin),
                    flag("notify_reward", true).forGetter(TrackDefinition::notifyReward),
                    flag("shuffle", false).forGetter(TrackDefinition::shuffle),
                    flag("hide_completed", true).forGetter(TrackDefinition::hideCompleted),
                    flag("new_players_only", false).forGetter(TrackDefinition::newPlayersOnly),
                    LenientCodecs.strictOptionalField("permission_level", LenientCodecs.NUMBER, 0)
                        .forGetter(TrackDefinition::permissionLevel),
                    LenientCodecs.strictOptionalField(
                            "players", LenientCodecs.TEXT_LIST, List.of())
                        .forGetter(TrackDefinition::players),
                    TrackRewards.mapCodec(type, format, problems)
                        .forGetter(TrackDefinition::rewards))
                .apply(
                    instance,
                    (enabled,
                        display,
                        missedDays,
                        eventWindow,
                        onlineMinutes,
                        autoReward,
                        autoClaim,
                        preview,
                        notifyJoin,
                        notifyReward,
                        shuffle,
                        hideCompleted,
                        newPlayersOnly,
                        permissionLevel,
                        players,
                        rewards) ->
                        new TrackDefinition(
                            "",
                            type,
                            enabled && (type != TrackType.EVENT || eventWindow.isPresent()),
                            display,
                            missedDays,
                            eventWindow.orElse(null),
                            onlineMinutes.orElse(null),
                            autoReward,
                            autoClaim,
                            preview,
                            notifyJoin,
                            notifyReward,
                            shuffle,
                            hideCompleted,
                            newPlayersOnly,
                            permissionLevel,
                            players,
                            rewards,
                            List.of())));
  }

  private static MapCodec<Boolean> flag(String name, boolean defaultValue) {
    return LenientCodecs.strictOptionalField(name, LenientCodecs.FLAG, defaultValue);
  }

  private static MissedDayPolicy supportedMissedDays(
      TrackType type, MissedDayPolicy missedDays, Consumer<String> problems) {
    if ((type == TrackType.STREAK || type == TrackType.ONCE)
        && missedDays == MissedDayPolicy.CALENDAR) {
      problems.accept(
          "missed_days \"calendar\" is not supported for "
              + type.id()
              + " tracks, using \"keep\".");
      return MissedDayPolicy.KEEP;
    }

    return missedDays;
  }

  private static MapCodec<Optional<EventWindow>> eventWindowCodec(
      TrackType type, Consumer<String> problems) {
    return RecordCodecBuilder.mapCodec(
        instance ->
            instance
                .group(
                    LenientCodecs.strictOptionalField("start", LenientCodecs.TEXT)
                        .forGetter(window -> window.map(EventWindow::startText)),
                    LenientCodecs.strictOptionalField("end", LenientCodecs.TEXT)
                        .forGetter(window -> window.map(EventWindow::endText)))
                .apply(
                    instance,
                    (start, end) -> {
                      if (type != TrackType.EVENT) {
                        return Optional.empty();
                      }

                      try {
                        return Optional.of(EventWindow.parse(start.orElse(null), end.orElse(null)));
                      } catch (IllegalArgumentException exception) {
                        problems.accept(exception.getMessage() + " Track will stay disabled.");
                        return Optional.empty();
                      }
                    }));
  }

  public TrackDefinition withId(String id) {
    return new TrackDefinition(
        id,
        this.type,
        this.enabled,
        this.display,
        this.missedDays,
        this.eventWindow,
        this.onlineMinutes,
        this.autoReward,
        this.autoClaim,
        this.preview,
        this.notifyJoin,
        this.notifyReward,
        this.shuffle,
        this.hideCompleted,
        this.newPlayersOnly,
        this.permissionLevel,
        this.players,
        this.rewards,
        this.disabledPeriods);
  }

  public TrackDefinition withEnabled(boolean enabled) {
    return new TrackDefinition(
        this.id,
        this.type,
        enabled,
        this.display,
        this.missedDays,
        this.eventWindow,
        this.onlineMinutes,
        this.autoReward,
        this.autoClaim,
        this.preview,
        this.notifyJoin,
        this.notifyReward,
        this.shuffle,
        this.hideCompleted,
        this.newPlayersOnly,
        this.permissionLevel,
        this.players,
        this.rewards,
        this.disabledPeriods);
  }

  public TrackDefinition withPlayers(List<String> players) {
    return new TrackDefinition(
        this.id,
        this.type,
        this.enabled,
        this.display,
        this.missedDays,
        this.eventWindow,
        this.onlineMinutes,
        this.autoReward,
        this.autoClaim,
        this.preview,
        this.notifyJoin,
        this.notifyReward,
        this.shuffle,
        this.hideCompleted,
        this.newPlayersOnly,
        this.permissionLevel,
        players,
        this.rewards,
        this.disabledPeriods);
  }

  public TrackDefinition withRewards(TrackRewards rewards) {
    return new TrackDefinition(
        this.id,
        this.type,
        this.enabled,
        this.display,
        this.missedDays,
        this.eventWindow,
        this.onlineMinutes,
        this.autoReward,
        this.autoClaim,
        this.preview,
        this.notifyJoin,
        this.notifyReward,
        this.shuffle,
        this.hideCompleted,
        this.newPlayersOnly,
        this.permissionLevel,
        this.players,
        rewards,
        this.disabledPeriods);
  }

  public TrackDefinition withDisabledPeriods(List<DisabledPeriod> disabledPeriods) {
    return new TrackDefinition(
        this.id,
        this.type,
        this.enabled,
        this.display,
        this.missedDays,
        this.eventWindow,
        this.onlineMinutes,
        this.autoReward,
        this.autoClaim,
        this.preview,
        this.notifyJoin,
        this.notifyReward,
        this.shuffle,
        this.hideCompleted,
        this.newPlayersOnly,
        this.permissionLevel,
        this.players,
        this.rewards,
        disabledPeriods);
  }
}
