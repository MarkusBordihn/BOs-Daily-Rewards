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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ThemeTexturesTest {

  private static final String GUI_FOLDER = "/assets/daily_rewards/textures/gui";

  @Test
  @DisplayName("The theme key comes first, then the track id, both per screen style")
  void themeBeforeTrackId() {
    assertEquals(
        List.of(
            ResourceLocation.fromNamespaceAndPath(
                "daily_rewards", "textures/gui/theme/christmas/advent.png"),
            ResourceLocation.fromNamespaceAndPath(
                "daily_rewards", "textures/gui/theme/xmas_2026/advent.png")),
        ThemeTextures.panelCandidates("christmas", "xmas_2026", ScreenStyle.ADVENT));
  }

  @Test
  @DisplayName("A theme of a resource pack namespace and a track without theme")
  void namespacedThemeAndMissingTheme() {
    assertEquals(
        List.of(
            ResourceLocation.fromNamespaceAndPath(
                "myserver", "textures/gui/theme/halloween/calendar.png"),
            ResourceLocation.fromNamespaceAndPath(
                "daily_rewards", "textures/gui/theme/monthly/calendar.png")),
        ThemeTextures.panelCandidates("myserver:halloween", "monthly", ScreenStyle.CALENDAR));
    assertEquals(
        List.of(
            ResourceLocation.fromNamespaceAndPath(
                "daily_rewards", "textures/gui/theme/monthly/streak.png")),
        ThemeTextures.panelCandidates("", "monthly", ScreenStyle.STREAK));
  }

  @Test
  @DisplayName("Shipped banners are 8:3 and themes keep the size of their screen texture")
  void shippedBannersAndThemesFitTheScreens() throws Exception {
    Path gui = Path.of(ThemeTexturesTest.class.getResource(GUI_FOLDER).toURI());
    try (Stream<Path> banners = Files.list(gui.resolve("banner"))) {
      for (Path banner : banners.toList()) {
        BufferedImage image = ImageIO.read(banner.toFile());
        assertEquals(
            image.getWidth() * 3, image.getHeight() * 8, banner.getFileName() + " is not 8:3");
      }
    }
    try (Stream<Path> themeFiles = Files.walk(gui.resolve("theme"))) {
      for (Path themeFile : themeFiles.filter(Files::isRegularFile).toList()) {
        String style = themeFile.getFileName().toString().replace(".png", "");
        ScreenStyle screenStyle = ScreenStyle.parse(style, null);
        assertTrue(
            screenStyle != null
                && screenStyle != ScreenStyle.CLASSIC
                && screenStyle.id().equals(style),
            themeFile + " is no themeable screen style");
        BufferedImage image = ImageIO.read(themeFile.toFile());
        BufferedImage original = ImageIO.read(gui.resolve(style + ".png").toFile());
        assertEquals(original.getWidth(), image.getWidth(), themeFile + " width");
        assertEquals(original.getHeight(), image.getHeight(), themeFile + " height");
      }
    }
  }
}
