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

import de.markusbordihn.dailyrewards.client.ClientRewardData.Track;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

public class ThemeTextures {

  private static final String FOLDER = "textures/gui/theme/";

  private ThemeTextures() {}

  public static ResourceLocation findPanel(Track track, ScreenStyle style) {
    ResourceLocation panel =
        TextureLookup.findFirst(FOLDER, panelSuffix(style), track.theme(), track.id());
    return panel != null ? panel : defaultPanel(style);
  }

  static List<ResourceLocation> panelCandidates(String theme, String trackId, ScreenStyle style) {
    return TextureLookup.candidates(FOLDER, panelSuffix(style), theme, trackId);
  }

  private static String panelSuffix(ScreenStyle style) {
    return "/" + style.id() + ".png";
  }

  private static ResourceLocation defaultPanel(ScreenStyle style) {
    return switch (style) {
      case STREAK -> GuiSprites.STREAK;
      case ADVENT -> GuiSprites.ADVENT;
      case BANNER -> GuiSprites.BANNER;
      case CALENDAR, CLASSIC -> GuiSprites.CALENDAR;
    };
  }
}
