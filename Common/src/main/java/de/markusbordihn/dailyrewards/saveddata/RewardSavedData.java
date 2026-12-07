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

package de.markusbordihn.dailyrewards.saveddata;

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.data.player.PlayerProfile;
import de.markusbordihn.dailyrewards.data.player.PlayerRewards;
import de.markusbordihn.dailyrewards.data.track.TrackState;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class RewardSavedData extends SavedData {

  public static final String FILE_ID = Constants.MOD_ID + "_players";
  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  public static final SavedDataType<RewardSavedData> TYPE =
      new SavedDataType<>(
          Identifier.fromNamespaceAndPath(Constants.MOD_ID, "players"),
          RewardSavedData::new,
          CompoundTag.CODEC.xmap(RewardSavedData::load, data -> data.save(new CompoundTag())),
          DataFixTypes.SAVED_DATA_STRUCTURE_FEATURE_INDICES);

  private final Map<UUID, PlayerProfile> profiles = new ConcurrentHashMap<>();
  private boolean legacyMigrated;

  public RewardSavedData() {
    this(PlayerRewards.EMPTY);
  }

  private RewardSavedData(PlayerRewards playerRewards) {
    this.profiles.putAll(playerRewards.players());
    this.legacyMigrated = playerRewards.legacyMigrated();
  }

  public static RewardSavedData get(MinecraftServer server) {
    return LegacySavedDataFile.computeIfAbsent(
        server.getDataStorage(), server.getWorldPath(LevelResource.DATA), TYPE, FILE_ID);
  }

  public static RewardSavedData load(CompoundTag compoundTag) {
    RewardSavedData data =
        new RewardSavedData(
            PlayerRewards.codec(ItemStorage.codecFor(compoundTag))
                .parse(NbtOps.INSTANCE, compoundTag)
                .resultOrPartial(error -> log.error("{}: {}", FILE_ID, error))
                .orElse(PlayerRewards.EMPTY));
    if (ItemStorage.needsUpgrade(compoundTag)) {
      data.setDirty();
    }
    log.info("Loaded reward data for {} player(s).", data.profiles.size());
    return data;
  }

  public CompoundTag save(CompoundTag compoundTag) {
    PlayerRewards.codec(ItemStorage.currentCodec())
        .encodeStart(NbtOps.INSTANCE, new PlayerRewards(this.profiles, this.legacyMigrated))
        .resultOrPartial(error -> log.error("Unable to save {}: {}", FILE_ID, error))
        .ifPresent(tag -> compoundTag.merge((CompoundTag) tag));
    ItemStorage.writeVersions(compoundTag);
    return compoundTag;
  }

  public PlayerProfile profile(UUID uuid) {
    return this.profiles.getOrDefault(uuid, PlayerProfile.EMPTY);
  }

  public Optional<PlayerProfile> findProfile(UUID uuid) {
    return Optional.ofNullable(this.profiles.get(uuid));
  }

  public Map<UUID, PlayerProfile> profiles() {
    return Map.copyOf(this.profiles);
  }

  public PlayerProfile update(UUID uuid, UnaryOperator<PlayerProfile> operator) {
    PlayerProfile current = this.profile(uuid);
    PlayerProfile updated = operator.apply(current);
    if (updated.equals(current)) {
      return current;
    }

    this.profiles.put(uuid, updated);
    this.setDirty();
    return updated;
  }

  public TrackState updateTrack(UUID uuid, String trackId, UnaryOperator<TrackState> operator) {
    return this.update(
            uuid,
            profile -> profile.withTrack(trackId, operator.apply(profile.trackState(trackId))))
        .trackState(trackId);
  }

  public void clearProfiles() {
    if (this.profiles.isEmpty()) {
      return;
    }

    this.profiles.clear();
    this.setDirty();
  }

  public boolean isLegacyMigrated() {
    return this.legacyMigrated;
  }

  public void setLegacyMigrated(boolean legacyMigrated) {
    if (this.legacyMigrated == legacyMigrated) {
      return;
    }

    this.legacyMigrated = legacyMigrated;
    this.setDirty();
  }
}
