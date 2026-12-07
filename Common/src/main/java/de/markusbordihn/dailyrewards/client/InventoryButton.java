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

package de.markusbordihn.dailyrewards.client;

import de.markusbordihn.dailyrewards.client.screen.GuiSprites;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

public class InventoryButton extends Button {

  private static final String LABEL_KEY = "text.daily_rewards.inventory_button";
  private static final int SIZE = 20;
  private static final int PANEL_GAP = 2;
  private static final int ICON_INSET = 2;

  private final Screen screen;
  private final IntSupplier panelRight;
  private final IntSupplier panelTop;

  // The recipe book moves the inventory panel after init, so the position is read on every frame.
  public InventoryButton(Screen screen, IntSupplier panelRight, IntSupplier panelTop) {
    super(
        0,
        0,
        SIZE,
        SIZE,
        Component.empty(),
        button -> ClientNetworkHandler.requestRewardScreen(),
        DEFAULT_NARRATION);
    this.screen = screen;
    this.panelRight = panelRight;
    this.panelTop = panelTop;
    this.setTooltip(Tooltip.create(Component.translatable(LABEL_KEY)));
    this.updatePosition();
  }

  public static boolean isShownOn(Screen screen) {
    return (screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen)
        && ClientConfig.isInventoryButtonEnabled()
        && ClientNetworkHandler.canRequestRewardScreen();
  }

  private void updatePosition() {
    int x = this.panelRight.getAsInt() + PANEL_GAP + ClientConfig.getInventoryButtonOffsetX();
    int y = this.panelTop.getAsInt() + ClientConfig.getInventoryButtonOffsetY();
    this.setPosition(
        Math.max(0, Math.min(x, this.screen.width - SIZE)),
        Math.max(0, Math.min(y, this.screen.height - SIZE)));
  }

  public static void updateAll(Screen screen) {
    for (GuiEventListener child : screen.children()) {
      if (child instanceof InventoryButton inventoryButton) {
        inventoryButton.update();
      }
    }
  }

  private void update() {
    this.visible =
        !(this.screen instanceof CreativeModeInventoryScreen creativeScreen)
            || creativeScreen.isInventoryOpen();
    this.updatePosition();
  }

  @Override
  protected void extractContents(
      GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
    this.extractDefaultSprite(guiGraphics);
    GuiSprites.icon(
        guiGraphics, this.getX() + ICON_INSET, this.getY() + ICON_INSET, GuiSprites.ICON_GIFT);
  }
}
