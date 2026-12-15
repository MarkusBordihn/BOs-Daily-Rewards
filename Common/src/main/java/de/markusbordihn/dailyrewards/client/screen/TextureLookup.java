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

package de.markusbordihn.dailyrewards.client.screen;

import de.markusbordihn.dailyrewards.Constants;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

final class TextureLookup {

  private TextureLookup() {}

  private static ResourceLocation location(String name, String folder, String suffix) {
    if (name == null || name.isEmpty()) {
      return null;
    }

    int separator = name.indexOf(':');
    String namespace = separator < 0 ? Constants.MOD_ID : name.substring(0, separator);
    return ResourceLocation.tryParse(
        namespace + ":" + folder + name.substring(separator + 1) + suffix);
  }

  static List<ResourceLocation> candidates(String folder, String suffix, String... names) {
    return Stream.of(names)
        .map(name -> location(name, folder, suffix))
        .filter(Objects::nonNull)
        .toList();
  }

  static ResourceLocation findFirst(String folder, String suffix, String... names) {
    return candidates(folder, suffix, names).stream()
        .filter(TextureLookup::exists)
        .findFirst()
        .orElse(null);
  }

  private static boolean exists(ResourceLocation location) {
    return Minecraft.getInstance().getResourceManager().getResource(location).isPresent();
  }
}
