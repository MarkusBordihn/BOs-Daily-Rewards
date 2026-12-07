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

package de.markusbordihn.dailyrewards.client.toast;

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.client.screen.GuiSprites;
import de.markusbordihn.dailyrewards.client.screen.TextClipping;
import de.markusbordihn.dailyrewards.data.rewards.RewardRarity;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public class RewardToast implements Toast {

  private static final long DISPLAY_TIME = 6000L;
  private static final int TITLE_COLOR = 0xFFFFD24A;
  private static final int TEXT_COLOR = Constants.FONT_COLOR_WHITE;
  private static final int TEXT_MAX_WIDTH = 124;

  private final String title;
  private final String text;
  private final ItemStack itemStack;
  private final RewardRarity rarity;
  private final boolean milestone;
  private Visibility wantedVisibility = Visibility.SHOW;

  public RewardToast(
      List<Component> trackTitles,
      int day,
      ItemStack itemStack,
      RewardRarity rarity,
      boolean milestone) {
    Font font = Minecraft.getInstance().font;
    Component titleComponent;
    if (trackTitles.size() > 1) {
      titleComponent =
          Component.translatable(Constants.TEXT_PREFIX + "toast.summary", trackTitles.size());
    } else {
      String titleKey = Constants.TEXT_PREFIX + (milestone ? "toast.milestone" : "toast.title");
      titleComponent = Component.translatable(titleKey, day);
    }
    this.title = TextClipping.clip(font, titleComponent.getString(), TEXT_MAX_WIDTH);
    this.text =
        TextClipping.clip(
            font,
            trackTitles.stream().map(Component::getString).collect(Collectors.joining(", ")),
            TEXT_MAX_WIDTH);
    this.itemStack = itemStack;
    this.rarity = rarity;
    this.milestone = milestone;
  }

  // Forge dedicated servers verify RewardToastMessage, so it must not pass a Toast to addToast.
  public static void show(
      List<Component> trackTitles,
      int day,
      ItemStack itemStack,
      RewardRarity rarity,
      boolean milestone) {
    Minecraft.getInstance()
        .gui
        .toastManager()
        .addToast(new RewardToast(trackTitles, day, itemStack, rarity, milestone));
  }

  @Override
  public Visibility getWantedVisibility() {
    return this.wantedVisibility;
  }

  @Override
  public void update(ToastManager toastManager, long timeSinceLastVisible) {
    this.wantedVisibility =
        timeSinceLastVisible >= DISPLAY_TIME ? Visibility.HIDE : Visibility.SHOW;
  }

  @Override
  public void extractRenderState(
      GuiGraphicsExtractor guiGraphics, Font font, long timeSinceLastVisible) {
    guiGraphics.blit(
        RenderPipelines.GUI_TEXTURED,
        GuiSprites.WIDGETS,
        0,
        0,
        0,
        GuiSprites.TOAST_Y,
        this.width(),
        this.height(),
        256,
        256);
    guiGraphics.text(font, this.title, 30, 7, TITLE_COLOR, false);
    guiGraphics.text(font, this.text, 30, 18, TEXT_COLOR, false);
    if (this.itemStack.isEmpty()) {
      GuiSprites.icon(
          guiGraphics, 8, 9, this.milestone ? GuiSprites.ICON_STAR : GuiSprites.ICON_GIFT);
    } else {
      GuiSprites.rarityFrame(guiGraphics, 7, 8, this.rarity);
      guiGraphics.fakeItem(this.itemStack, 8, 9);
    }
    if ((timeSinceLastVisible / 400L) % 2L == 0L) {
      guiGraphics.blit(
          RenderPipelines.GUI_TEXTURED,
          GuiSprites.WIDGETS,
          20,
          5,
          GuiSprites.SPARKLE_A,
          GuiSprites.ICON_Y,
          7,
          7,
          256,
          256);
    }
  }
}
