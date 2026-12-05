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

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.markusbordihn.dailyrewards.core.storage.LenientCodecs;
import de.markusbordihn.dailyrewards.core.storage.RewardFormat;
import de.markusbordihn.dailyrewards.data.rewards.StoredItem;

public record StoredTrack(TrackDefinition definition, String templateHash) {
  public StoredTrack {
    templateHash = templateHash == null ? "" : templateHash;
  }

  public static Codec<StoredTrack> codec(Codec<StoredItem> itemCodec) {
    return RecordCodecBuilder.create(
        instance ->
            instance
                .group(
                    Codec.STRING.fieldOf("Id").forGetter(track -> track.definition().id()),
                    TrackDefinition.codec(
                            RewardFormat.stored(itemCodec), LenientCodecs::warnInvalid)
                        .fieldOf("Definition")
                        .forGetter(StoredTrack::definition),
                    Codec.STRING
                        .optionalFieldOf("TemplateHash", "")
                        .forGetter(StoredTrack::templateHash))
                .apply(
                    instance,
                    (id, definition, templateHash) ->
                        new StoredTrack(definition.withId(id), templateHash)));
  }
}
