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

import de.markusbordihn.dailyrewards.network.NetworkHandlerManager;
import de.markusbordihn.dailyrewards.network.NetworkMessages;
import de.markusbordihn.dailyrewards.network.message.server.ClaimRewardMessage;
import de.markusbordihn.dailyrewards.network.message.server.ClientHelloMessage;
import de.markusbordihn.dailyrewards.network.message.server.CloseRewardScreenMessage;
import de.markusbordihn.dailyrewards.network.message.server.CloseTrackEditorMessage;
import de.markusbordihn.dailyrewards.network.message.server.EditTrackDayMessage;
import de.markusbordihn.dailyrewards.network.message.server.OpenRewardScreenMessage;
import de.markusbordihn.dailyrewards.network.message.server.OpenTrackEditorMessage;
import de.markusbordihn.dailyrewards.network.message.server.SetTrackEnabledMessage;

public class ClientNetworkHandler {

  private ClientNetworkHandler() {}

  public static void sendHello() {
    NetworkHandlerManager.sendMessageToServer(
        new ClientHelloMessage(NetworkMessages.PROTOCOL_VERSION));
  }

  public static boolean canRequestRewardScreen() {
    return NetworkHandlerManager.canSendMessageToServer(OpenRewardScreenMessage.MESSAGE_ID);
  }

  public static void requestRewardScreen() {
    NetworkHandlerManager.sendMessageToServer(new OpenRewardScreenMessage());
  }

  public static void sendClose() {
    NetworkHandlerManager.sendMessageToServer(new CloseRewardScreenMessage());
  }

  public static void claimDay(String trackId, int day) {
    NetworkHandlerManager.sendMessageToServer(new ClaimRewardMessage(trackId, day, false));
  }

  public static void claimAll(String trackId) {
    NetworkHandlerManager.sendMessageToServer(new ClaimRewardMessage(trackId, 0, true));
  }

  public static boolean canOpenTrackEditor() {
    return NetworkHandlerManager.canSendMessageToServer(OpenTrackEditorMessage.MESSAGE_ID);
  }

  public static void openTrackEditor(String trackId, int month, int page) {
    NetworkHandlerManager.sendMessageToServer(new OpenTrackEditorMessage(trackId, month, page));
  }

  public static void editTrackDay(EditTrackDayMessage message) {
    NetworkHandlerManager.sendMessageToServer(message);
  }

  public static void setTrackEnabled(String trackId, boolean enabled, String revision) {
    NetworkHandlerManager.sendMessageToServer(
        new SetTrackEnabledMessage(trackId, enabled, revision));
  }

  public static void closeTrackEditor() {
    NetworkHandlerManager.sendMessageToServer(new CloseTrackEditorMessage());
  }
}
