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

package de.markusbordihn.dailyrewards.clienttest;

import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameClient.TemporaryChange;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.GameMode;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.JsonValue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InventoryButtonClientTest extends ClientTestBase {

  private static final String INVENTORY_SCREEN_ID = "minecraft:inventory";
  private static final String INVENTORY_BUTTON_TOOLTIP_KEY = TEXT_PREFIX + "inventory_button";

  @Test
  @DisplayName("Survival inventory shows the reward button, which opens the reward screen")
  void inventoryButtonOpensRewardScreen() {
    try (TemporaryChange survival = client.setGameMode(GameMode.SURVIVAL)) {
      client.pressBindingAndAwaitScreen(
          "key.inventory", Until.screen(INVENTORY_SCREEN_ID), Until.settled(5));

      JsonValue inventoryButton =
          client.widget(By.tooltipTranslationKey(INVENTORY_BUTTON_TOOLTIP_KEY));
      assertTrue(inventoryButton.flag("visible"), "Inventory button is hidden");
      assertTrue(inventoryButton.flag("enabled"), "Inventory button is disabled");
      client.assertLayoutClean();
      client.saveScreenshot("inventory/survival");

      client.click(By.tooltipTranslationKey(INVENTORY_BUTTON_TOOLTIP_KEY));
      awaitRewardScreen();
      awaitClaimableReward();
      client.saveScreenshot("inventory/reward_screen_from_inventory");
    }
  }
}
