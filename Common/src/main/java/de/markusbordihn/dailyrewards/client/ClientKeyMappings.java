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

import com.mojang.blaze3d.platform.InputConstants;
import de.markusbordihn.dailyrewards.Constants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public class ClientKeyMappings {

  public static final KeyMapping.Category CATEGORY =
      new KeyMapping.Category(Identifier.fromNamespaceAndPath(Constants.MOD_ID, "general"));

  // Unbound by default, so it never conflicts with the keys of other mods.
  public static final KeyMapping OPEN_REWARD_SCREEN =
      new KeyMapping("key.daily_rewards.open", InputConstants.UNKNOWN.getValue(), CATEGORY);

  private ClientKeyMappings() {}

  public static void handleClientTick(Minecraft minecraft) {
    while (OPEN_REWARD_SCREEN.consumeClick()) {
      if (minecraft.player != null
          && minecraft.gui.screen() == null
          && ClientNetworkHandler.canRequestRewardScreen()) {
        ClientNetworkHandler.requestRewardScreen();
      }
    }
  }
}
