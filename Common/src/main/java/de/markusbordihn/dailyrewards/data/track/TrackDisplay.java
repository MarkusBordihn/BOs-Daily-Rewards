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

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.markusbordihn.dailyrewards.core.storage.LenientCodecs;
import java.util.Optional;
import java.util.function.Consumer;

public record TrackDisplay(
    String title,
    String icon,
    String banner,
    String theme,
    ScreenStyle screen,
    int order,
    boolean shuffleDoors) {

  private static final String TEXTURE_NAME_PATTERN = "([a-z0-9_.-]+:)?[a-z0-9_./-]+";

  public static MapCodec<TrackDisplay> mapCodec(TrackType type, Consumer<String> problems) {
    ScreenStyle defaultScreen = ScreenStyle.defaultFor(type);
    return RecordCodecBuilder.mapCodec(
        instance ->
            instance
                .group(
                    LenientCodecs.strictOptionalField("title", LenientCodecs.TEXT)
                        .forGetter(display -> Optional.ofNullable(display.title())),
                    LenientCodecs.strictOptionalField("icon", LenientCodecs.TEXT)
                        .forGetter(display -> Optional.ofNullable(display.icon())),
                    LenientCodecs.strictOptionalField("banner", LenientCodecs.TEXT)
                        .forGetter(display -> Optional.ofNullable(display.banner())),
                    LenientCodecs.strictOptionalField("theme", LenientCodecs.TEXT)
                        .forGetter(display -> Optional.ofNullable(display.theme())),
                    LenientCodecs.strictOptionalField("screen", LenientCodecs.TEXT)
                        .xmap(
                            screen -> ScreenStyle.parse(screen.orElse(null), defaultScreen),
                            screen ->
                                screen == defaultScreen
                                    ? Optional.<String>empty()
                                    : Optional.of(screen.id()))
                        .forGetter(TrackDisplay::screen),
                    LenientCodecs.strictOptionalField("order", LenientCodecs.NUMBER, 0)
                        .forGetter(TrackDisplay::order),
                    LenientCodecs.strictOptionalField("shuffle_doors", LenientCodecs.FLAG, true)
                        .forGetter(TrackDisplay::shuffleDoors))
                .apply(
                    instance,
                    (title, icon, banner, theme, screen, order, shuffleDoors) ->
                        new TrackDisplay(
                            title.orElse(null),
                            icon.orElse(null),
                            validTextureName("banner", banner.orElse(null), problems),
                            validTextureName("theme", theme.orElse(null), problems),
                            screen,
                            order,
                            shuffleDoors)));
  }

  private static String validTextureName(
      String fieldName, String textureName, Consumer<String> problems) {
    if (textureName == null || textureName.matches(TEXTURE_NAME_PATTERN)) {
      return textureName;
    }

    problems.accept(
        fieldName
            + " \""
            + textureName
            + "\" is no valid texture name, use lower case letters, digits and _ - . /");
    return null;
  }
}
