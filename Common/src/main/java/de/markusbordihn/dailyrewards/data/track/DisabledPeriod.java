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
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public record DisabledPeriod(LocalDate firstDay, LocalDate lastDay) {

  public static final LocalDate STILL_DISABLED = LocalDate.MAX;

  private static final Codec<LocalDate> DATE =
      Codec.STRING.comapFlatMap(
          text -> {
            try {
              return DataResult.success(LocalDate.parse(text));
            } catch (DateTimeParseException exception) {
              return DataResult.error(() -> "Invalid date: " + text);
            }
          },
          LocalDate::toString);

  public static final Codec<DisabledPeriod> CODEC =
      RecordCodecBuilder.create(
          instance ->
              instance
                  .group(
                      DATE.fieldOf("FirstDay").forGetter(DisabledPeriod::firstDay),
                      DATE.optionalFieldOf("LastDay", STILL_DISABLED)
                          .forGetter(DisabledPeriod::lastDay))
                  .apply(instance, DisabledPeriod::new));

  public boolean isOpen() {
    return this.lastDay.equals(STILL_DISABLED);
  }
}
