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

package de.markusbordihn.dailyrewards;

import de.markusbordihn.dailyrewards.client.ClientKeyMappings;
import de.markusbordihn.dailyrewards.client.ClientNetworkHandler;
import de.markusbordihn.dailyrewards.client.InventoryButton;
import de.markusbordihn.dailyrewards.network.NetworkHandler;
import de.markusbordihn.dailyrewards.network.message.server.ClientHelloMessage;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ServerboundPlayChannelEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class DailyRewardsClient implements ClientModInitializer {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  @Override
  public void onInitializeClient() {
    log.info("Initializing {} (Fabric-Client) ...", Constants.MOD_NAME);
    NetworkHandler.registerClientNetworkMessageHandler();

    // Say hello as soon as the server announced our channel (not on vanilla servers).
    ServerboundPlayChannelEvents.REGISTER.register(
        (handler, sender, client, channels) -> {
          if (channels.contains(ClientHelloMessage.MESSAGE_ID)) {
            client.execute(ClientNetworkHandler::sendHello);
          }
        });

    KeyMapping.Category.register(ClientKeyMappings.CATEGORY.id());
    KeyMappingHelper.registerKeyMapping(ClientKeyMappings.OPEN_REWARD_SCREEN);
    ClientTickEvents.END_CLIENT_TICK.register(ClientKeyMappings::handleClientTick);
    ScreenEvents.AFTER_INIT.register(
        (client, screen, scaledWidth, scaledHeight) -> {
          if (screen instanceof AbstractContainerScreen<?> containerScreen
              && InventoryButton.isShownOn(screen)) {
            Screens.getWidgets(screen)
                .add(
                    new InventoryButton(
                        screen,
                        () -> containerScreen.leftPos + containerScreen.imageWidth,
                        () -> containerScreen.topPos));
            ScreenEvents.beforeExtract(screen)
                .register(
                    (renderedScreen, guiGraphics, mouseX, mouseY, partialTick) ->
                        InventoryButton.updateAll(renderedScreen));
          }
        });
  }
}
