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
import de.markusbordihn.dailyrewards.client.ClientConfig;
import de.markusbordihn.dailyrewards.client.ClientRewardData.Track;
import de.markusbordihn.dailyrewards.client.ClientRewardData;
import de.markusbordihn.dailyrewards.data.track.ScreenStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class RewardScreens {

  private static final int MAX_GRID_LAYOUT_DAYS = 35;

  private static boolean switching = false;

  private RewardScreens() {}

  public static boolean isSwitching() {
    return switching;
  }

  public static void handleRewardData(ClientRewardData data, boolean open) {
    Minecraft minecraft = Minecraft.getInstance();
    if (minecraft.screen instanceof RewardScreen screen) {
      if (open) {
        String selectedTrack = data.getSelectedTrack();
        show(data, selectedTrack.isEmpty() ? screen.getTrackId() : selectedTrack);
      } else {
        refresh(screen, data);
      }
    } else if (open) {
      show(data, data.getSelectedTrack());
    }
  }

  // Syncs keep the style of the open screen, so a style preview survives claiming a reward.
  private static void refresh(RewardScreen screen, ClientRewardData data) {
    Track track = data.getTrack(screen.getTrackId());
    if (track == null || !fitsStyle(screen.getStyle(), track)) {
      show(data, screen.getTrackId());
      return;
    }

    screen.update(data, track);
  }

  public static void show(ClientRewardData data, String trackId) {
    Minecraft minecraft = Minecraft.getInstance();
    if (data.getTracks().isEmpty()) {
      if (minecraft.player != null) {
        minecraft.player.displayClientMessage(
            Component.translatable(Constants.TEXT_PREFIX + "no_tracks")
                .withStyle(ChatFormatting.YELLOW),
            false);
      }
      return;
    }
    Track track = data.getTrack(trackId);
    if (track == null) {
      track = data.getTracks().get(0);
    }
    ScreenStyle style = resolveStyle(data, track);
    if (minecraft.screen instanceof RewardScreen screen && screen.getStyle() == style) {
      screen.update(data, track);
      return;
    }
    setScreen(create(style, data, track));
  }

  public static void switchStyle(RewardScreen screen) {
    ScreenStyle next = nextStyle(screen.getStyle(), screen.track);
    ClientConfig.setPreferredStyle(screen.getTrackId(), next);
    ScreenInput.playClick();
    setScreen(create(next, screen.data, screen.track));
  }

  static ScreenStyle nextStyle(ScreenStyle current, Track track) {
    ScreenStyle next = current.next();
    while (!fitsStyle(next, track)) {
      next = next.next();
    }
    return next;
  }

  private static void setScreen(RewardScreen screen) {
    switching = true;
    try {
      Minecraft.getInstance().setScreen(screen);
    } finally {
      switching = false;
    }
  }

  static ScreenStyle resolveStyle(ClientRewardData data, Track track) {
    ScreenStyle style = track.style();
    if (data.getTestStyle() != null) {
      style = data.getTestStyle();
    } else if (data.getForcedStyle() != null) {
      style = data.getForcedStyle();
    } else if (data.isAllowSwitch()) {
      ScreenStyle preferred = ClientConfig.getPreferredStyle(track.id());
      if (preferred != null) {
        style = preferred;
      }
    }
    return fitsStyle(style, track) ? style : ScreenStyle.STREAK;
  }

  private static boolean fitsStyle(ScreenStyle style, Track track) {
    return (style != ScreenStyle.CALENDAR && style != ScreenStyle.ADVENT)
        || track.days().size() <= MAX_GRID_LAYOUT_DAYS;
  }

  static RewardScreen create(ScreenStyle style, ClientRewardData data, Track track) {
    return switch (style) {
      case CLASSIC -> new ClassicRewardScreen(data, track);
      case CALENDAR -> new CalendarRewardScreen(data, track);
      case STREAK -> new StreakRewardScreen(data, track);
      case ADVENT -> new AdventRewardScreen(data, track);
      case BANNER -> new BannerRewardScreen(data, track);
    };
  }
}
