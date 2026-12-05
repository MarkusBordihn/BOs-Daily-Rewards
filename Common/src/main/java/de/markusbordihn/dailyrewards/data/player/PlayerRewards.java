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

package de.markusbordihn.dailyrewards.data.player;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.markusbordihn.dailyrewards.core.storage.LenientCodecs;
import de.markusbordihn.dailyrewards.data.rewards.StoredItem;
import java.util.Map;
import java.util.UUID;

public record PlayerRewards(Map<UUID, PlayerProfile> players, boolean legacyMigrated) {

  public static final PlayerRewards EMPTY = new PlayerRewards(Map.of(), false);

  private static final Codec<UUID> UUID_KEY_CODEC =
      Codec.STRING.comapFlatMap(PlayerRewards::parseUuid, UUID::toString);

  public PlayerRewards {
    players = players == null ? Map.of() : Map.copyOf(players);
  }

  public static Codec<PlayerRewards> codec(Codec<StoredItem> itemCodec) {
    return RecordCodecBuilder.create(
        instance ->
            instance
                .group(
                    LenientCodecs.map(UUID_KEY_CODEC, PlayerProfile.codec(itemCodec))
                        .optionalFieldOf("Players", Map.of())
                        .forGetter(PlayerRewards::players),
                    Codec.BOOL
                        .optionalFieldOf("LegacyMigrated", false)
                        .forGetter(PlayerRewards::legacyMigrated))
                .apply(instance, PlayerRewards::new));
  }

  private static DataResult<UUID> parseUuid(String value) {
    try {
      return DataResult.success(UUID.fromString(value));
    } catch (IllegalArgumentException exception) {
      return DataResult.error(() -> "Invalid player UUID " + value);
    }
  }
}
