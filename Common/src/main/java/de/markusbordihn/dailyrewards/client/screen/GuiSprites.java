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
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public class GuiSprites {

  public static final Identifier WIDGETS =
      Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/widgets.png");
  public static final Identifier CALENDAR =
      Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/calendar.png");
  public static final Identifier STREAK =
      Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/streak.png");
  public static final Identifier ADVENT =
      Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/advent.png");
  public static final Identifier BANNER =
      Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/banner.png");

  public static final Identifier CLASSIC_COMPACT =
      Identifier.fromNamespaceAndPath(
          Constants.MOD_ID, "textures/container/compact_screen.png");
  public static final Identifier CLASSIC_COMPACT_COMBINED =
      Identifier.fromNamespaceAndPath(
          Constants.MOD_ID, "textures/container/compact_screen_combined.png");
  public static final Identifier CLASSIC_OVERVIEW =
      Identifier.fromNamespaceAndPath(
          Constants.MOD_ID, "textures/container/overview_screen.png");
  public static final Identifier CLASSIC_SPECIAL_OVERVIEW =
      Identifier.fromNamespaceAndPath(
          Constants.MOD_ID, "textures/container/special_overview_screen.png");
  public static final Identifier CLASSIC_ICONS =
      Identifier.fromNamespaceAndPath(
          Constants.MOD_ID, "textures/container/icons.png");
  public static final Identifier VANILLA_CHEST =
      Identifier.fromNamespaceAndPath("minecraft", "textures/gui/container/generic_54.png");

  public static final int CELL_Y = 0;
  public static final int CELL_WIDTH = 30;
  public static final int CELL_HEIGHT = 26;
  public static final int CELL_NORMAL = 0;
  public static final int CELL_TODAY = 30;
  public static final int CELL_CLAIMABLE = 60;
  public static final int CELL_CLAIMED = 90;
  public static final int CELL_MISSED = 120;
  public static final int CELL_EMPTY = 150;

  public static final int ICON_Y = 26;
  public static final int ICON_SIZE = 16;
  public static final int ICON_CHECK = 0;
  public static final int ICON_CROSS = 16;
  public static final int ICON_LOCK = 32;
  public static final int ICON_UNLOCK = 48;
  public static final int ICON_GIFT = 64;
  public static final int ICON_NONE = 80;
  public static final int ICON_SKIP = 96;
  public static final int ICON_CLOCK = 112;
  public static final int ICON_FLAME = 128;
  public static final int ICON_STAR = 144;
  public static final int ICON_CHEST = 160;
  public static final int ICON_CHEST_OPEN = 176;
  public static final int ICON_SACK = 208;
  public static final int SPARKLE_A = 224;
  public static final int SPARKLE_B = 232;

  public static final int DIGIT_DARK_Y = 42;
  public static final int DIGIT_LIGHT_Y = 48;
  public static final int DIGIT_BROWN_X = 40;
  public static final int DIGIT_WIDTH = 3;
  public static final int DIGIT_HEIGHT = 5;
  public static final int DIGIT_STEP = DIGIT_WIDTH + 1;

  public static final int TAB_Y = 54;
  public static final int TAB_WIDTH = 28;
  public static final int TAB_INACTIVE_X = 0;
  public static final int TAB_INACTIVE_HEIGHT = 26;
  public static final int TAB_ACTIVE_X = 28;
  public static final int TAB_ACTIVE_HEIGHT = 28;
  public static final int BADGE_X = 56;
  public static final int BADGE_SIZE = 10;

  public static final int NODE_Y = 84;
  public static final int NODE_SIZE = 24;
  public static final int NODE_FUTURE = 0;
  public static final int NODE_TODAY = 24;
  public static final int NODE_CLAIMABLE = 48;
  public static final int NODE_CLAIMED = 72;
  public static final int NODE_MISSED = 96;
  public static final int MILESTONE_SIZE = 32;
  public static final int MILESTONE_FUTURE = 120;
  public static final int MILESTONE_ACTIVE = 152;
  public static final int MILESTONE_CLAIMED = 184;
  public static final int PATH_X = 216;
  public static final int PATH_Y = 84;
  public static final int PATH_LIT_Y = 90;
  public static final int PATH_WIDTH = 8;
  public static final int PATH_HEIGHT = 6;

  public static final int DOOR_Y = 118;
  public static final int DOOR_SIZE = 28;
  public static final int DOOR_CLOSED = 0;
  public static final int DOOR_TODAY = 28;
  public static final int DOOR_OPEN = 56;
  public static final int DOOR_OPEN_CLAIMABLE = 84;
  public static final int DOOR_BOARDED = 112;

  public static final int BAR_Y = 148;
  public static final int BAR_WIDTH = 182;
  public static final int BAR_HEIGHT = 7;
  public static final int BAR_FILL_Y = 155;
  public static final int BAR_FILL_WIDTH = 180;
  public static final int BAR_FILL_HEIGHT = 5;

  public static final int TOAST_Y = 162;

  public static final int CLASSIC_MARKER_Y = 196;
  public static final int CLASSIC_MARKER_TAKEN = 0;
  public static final int CLASSIC_MARKER_HIDDEN = 16;
  public static final int CLASSIC_MARKER_SKIP = 32;
  public static final int CLASSIC_MARKER_SKIPPED = 48;
  public static final int CLASSIC_MARKER_LOCK = 64;
  public static final int CLASSIC_MARKER_UNLOCK = 80;
  public static final int CLASSIC_MARKER_EMPTY = 96;
  public static final int ICON_SWITCH = 112;
  public static final int PAGE_CHEVRON_WIDTH = 7;
  public static final int PAGE_CHEVRON_HEIGHT = 9;
  public static final int PAGE_CHEVRON_RIGHT = 128;
  public static final int PAGE_CHEVRON_RIGHT_HOVERED = 136;
  public static final int PAGE_CHEVRON_LEFT = 144;
  public static final int PAGE_CHEVRON_LEFT_HOVERED = 152;
  public static final int DOOR_STAR_X = 160;
  public static final int DOOR_STAR_SIZE = 7;

  public static final int RARITY_FRAME_Y = 212;
  public static final int RARITY_FRAME_SIZE = 18;
  public static final int RARITY_GEM_X = 72;
  public static final int RARITY_GEM_SIZE = 7;

  private GuiSprites() {}

  public static void icon(GuiGraphicsExtractor guiGraphics, int x, int y, int iconX) {
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED, WIDGETS, x, y, iconX, ICON_Y, ICON_SIZE, ICON_SIZE, 256, 256);
  }

  public static void switchIcon(GuiGraphicsExtractor guiGraphics, int x, int y) {
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        WIDGETS,
        x,
        y,
        ICON_SWITCH,
        CLASSIC_MARKER_Y,
        ICON_SIZE,
        ICON_SIZE,
        256,
        256);
  }

  public static void pageChevron(
      GuiGraphicsExtractor guiGraphics, int x, int y, boolean forward, boolean hovered) {
    int chevronX;
    if (forward) {
      chevronX = hovered ? PAGE_CHEVRON_RIGHT_HOVERED : PAGE_CHEVRON_RIGHT;
    } else {
      chevronX = hovered ? PAGE_CHEVRON_LEFT_HOVERED : PAGE_CHEVRON_LEFT;
    }
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        WIDGETS,
        x,
        y,
        chevronX,
        CLASSIC_MARKER_Y,
        PAGE_CHEVRON_WIDTH,
        PAGE_CHEVRON_HEIGHT,
        256,
        256);
  }

  public static void classicMarker(GuiGraphicsExtractor guiGraphics, int x, int y, int markerX) {
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        WIDGETS,
        x,
        y,
        markerX,
        CLASSIC_MARKER_Y,
        ICON_SIZE,
        ICON_SIZE,
        256,
        256);
  }

  public static void rarityFrame(
      GuiGraphicsExtractor guiGraphics, int x, int y, RewardRarity rarity) {
    if (rarity == RewardRarity.COMMON) {
      return;
    }

    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        WIDGETS,
        x,
        y,
        (rarity.ordinal() - 1) * RARITY_FRAME_SIZE,
        RARITY_FRAME_Y,
        RARITY_FRAME_SIZE,
        RARITY_FRAME_SIZE,
        256,
        256);
  }

  public static void rarityGem(
      GuiGraphicsExtractor guiGraphics, int x, int y, RewardRarity rarity) {
    if (rarity == RewardRarity.COMMON) {
      return;
    }

    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        WIDGETS,
        x,
        y,
        RARITY_GEM_X + (rarity.ordinal() - 1) * RARITY_GEM_SIZE,
        RARITY_FRAME_Y,
        RARITY_GEM_SIZE,
        RARITY_GEM_SIZE,
        256,
        256);
  }

  public static int number(
      GuiGraphicsExtractor guiGraphics, int x, int y, int value, boolean light) {
    String text = Integer.toString(Math.max(0, value));
    int cursor = x;
    for (char character : text.toCharArray()) {
      int digit = character - '0';
      guiGraphics.blit(
          RenderPipelines.GUI_TEXTURED,
          WIDGETS,
          cursor,
          y,
          digit * DIGIT_STEP,
          light ? DIGIT_LIGHT_Y : DIGIT_DARK_Y,
          DIGIT_WIDTH,
          DIGIT_HEIGHT,
          256,
          256);
      cursor += DIGIT_STEP;
    }
    return text.length() * DIGIT_STEP - 1;
  }

  public static int numberWidth(int value) {
    return Integer.toString(Math.max(0, value)).length() * DIGIT_STEP - 1;
  }

  public static void brownNumber(GuiGraphicsExtractor guiGraphics, int x, int y, int value) {
    String text = Integer.toString(Math.max(0, value));
    int cursor = x;
    for (char character : text.toCharArray()) {
      int digit = character - '0';
      guiGraphics.blit(
          RenderPipelines.GUI_TEXTURED,
          WIDGETS,
          cursor,
          y,
          DIGIT_BROWN_X + digit * DIGIT_STEP,
          DIGIT_DARK_Y,
          DIGIT_WIDTH,
          DIGIT_HEIGHT,
          256,
          256);
      cursor += DIGIT_STEP;
    }
  }
}
