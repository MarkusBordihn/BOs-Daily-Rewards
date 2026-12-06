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

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.network.NetworkHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public class ClientEventHandler {

  private ClientEventHandler() {}

  @SubscribeEvent
  public static void handleLoggingInEvent(ClientPlayerNetworkEvent.LoggingIn event) {
    if (NetworkHandler.isRemotePresent(event.getConnection())) {
      ClientNetworkHandler.sendHello();
    }
  }

  @SubscribeEvent
  public static void handleClientTickEvent(TickEvent.ClientTickEvent event) {
    if (event.phase == TickEvent.Phase.END) {
      ClientKeyMappings.handleClientTick(Minecraft.getInstance());
    }
  }

  @SubscribeEvent
  public static void handleScreenInitEvent(ScreenEvent.Init.Post event) {
    Screen screen = event.getScreen();
    if (screen instanceof AbstractContainerScreen<?> containerScreen
        && InventoryButton.isShownOn(screen)) {
      event.addListener(
          new InventoryButton(
              screen,
              () -> containerScreen.getGuiLeft() + containerScreen.getXSize(),
              containerScreen::getGuiTop));
    }
  }

  @SubscribeEvent
  public static void handleScreenRenderEvent(ScreenEvent.Render.Pre event) {
    InventoryButton.updateAll(event.getScreen());
  }

  @Mod.EventBusSubscriber(
      modid = Constants.MOD_ID,
      value = Dist.CLIENT,
      bus = Mod.EventBusSubscriber.Bus.MOD)
  public static class ModEvents {

    private ModEvents() {}

    @SubscribeEvent
    public static void handleRegisterKeyMappingsEvent(RegisterKeyMappingsEvent event) {
      event.register(ClientKeyMappings.OPEN_REWARD_SCREEN);
    }
  }
}
