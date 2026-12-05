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

package de.markusbordihn.dailyrewards.rewards;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerSessions {

  private static final Set<UUID> playersWithClientMod = ConcurrentHashMap.newKeySet();
  private static final Set<UUID> playersWithOpenScreen = ConcurrentHashMap.newKeySet();
  private static final Map<UUID, EditorView> openEditors = new ConcurrentHashMap<>();

  private PlayerSessions() {}

  public static boolean hasClientMod(UUID uuid) {
    return playersWithClientMod.contains(uuid);
  }

  public static void setClientMod(UUID uuid, boolean hasClientMod) {
    if (hasClientMod) {
      playersWithClientMod.add(uuid);
    } else {
      playersWithClientMod.remove(uuid);
    }
  }

  public static boolean isScreenOpen(UUID uuid) {
    return playersWithOpenScreen.contains(uuid);
  }

  public static void setScreenOpen(UUID uuid, boolean screenOpen) {
    if (screenOpen) {
      playersWithOpenScreen.add(uuid);
    } else {
      playersWithOpenScreen.remove(uuid);
    }
  }

  public static EditorView getOpenEditor(UUID uuid) {
    return openEditors.get(uuid);
  }

  public static Map<UUID, EditorView> getOpenEditors() {
    return Map.copyOf(openEditors);
  }

  public static void setOpenEditor(UUID uuid, EditorView editorView) {
    if (editorView == null) {
      openEditors.remove(uuid);
    } else {
      openEditors.put(uuid, editorView);
    }
  }

  public static void remove(UUID uuid) {
    playersWithClientMod.remove(uuid);
    playersWithOpenScreen.remove(uuid);
    openEditors.remove(uuid);
  }

  public static void clear() {
    playersWithClientMod.clear();
    playersWithOpenScreen.clear();
    openEditors.clear();
  }

  public record EditorView(String trackId, int month, int page) {}
}
