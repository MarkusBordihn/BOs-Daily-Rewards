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
import de.markusbordihn.dailyrewards.client.ClientRewardData.Track;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public class BannerTextures {

  public static final Identifier FALLBACK =
      Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/banner/fallback.png");
  private static final String FOLDER = "textures/gui/banner/";
  private static final int ASPECT_WIDTH = 256;
  private static final int ASPECT_HEIGHT = 96;

  private BannerTextures() {}

  public static Identifier find(Track track) {
    Identifier configured = location(track.banner());
    if (configured != null && exists(configured)) {
      return configured;
    }

    Identifier byTrackId = location(track.id());
    return byTrackId != null && exists(byTrackId) ? byTrackId : null;
  }

  public static Identifier findOrFallback(Track track) {
    Identifier banner = find(track);
    return banner != null ? banner : FALLBACK;
  }

  public static void renderCentered(
      GuiGraphicsExtractor guiGraphics, Identifier texture, int x, int y, int width, int height) {
    float targetAspect = width / (float) height;
    int regionWidth = ASPECT_WIDTH;
    int regionHeight = ASPECT_HEIGHT;
    if (targetAspect >= ASPECT_WIDTH / (float) ASPECT_HEIGHT) {
      regionHeight = Math.round(ASPECT_WIDTH / targetAspect);
    } else {
      regionWidth = Math.round(ASPECT_HEIGHT * targetAspect);
    }
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        texture,
        x,
        y,
        (ASPECT_WIDTH - regionWidth) / 2f,
        (ASPECT_HEIGHT - regionHeight) / 2f,
        width,
        height,
        regionWidth,
        regionHeight,
        ASPECT_WIDTH,
        ASPECT_HEIGHT);
  }

  private static Identifier location(String name) {
    if (name == null || name.isEmpty()) {
      return null;
    }

    int separator = name.indexOf(':');
    String namespace = separator < 0 ? Constants.MOD_ID : name.substring(0, separator);
    return Identifier.tryParse(
        namespace + ":" + FOLDER + name.substring(separator + 1) + ".png");
  }

  private static boolean exists(Identifier location) {
    return Minecraft.getInstance().getResourceManager().getResource(location).isPresent();
  }
}
