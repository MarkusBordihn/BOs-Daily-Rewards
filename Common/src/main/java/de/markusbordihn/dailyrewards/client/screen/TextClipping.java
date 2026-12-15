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

import net.minecraft.client.gui.Font;

public class TextClipping {

  private static final String ELLIPSIS = "...";

  private TextClipping() {}

  public static String clip(Font font, String text, int maxWidth) {
    if (font.width(text) <= maxWidth) {
      return text;
    }

    int textWidth = Math.max(0, maxWidth - font.width(ELLIPSIS));
    return font.plainSubstrByWidth(text, textWidth).stripTrailing() + ELLIPSIS;
  }

  public static int secondTextWidth(int availableWidth, int firstTextWidth, int secondTextWidth) {
    return Math.min(
        secondTextWidth, Math.max(availableWidth / 2, availableWidth - firstTextWidth));
  }
}
