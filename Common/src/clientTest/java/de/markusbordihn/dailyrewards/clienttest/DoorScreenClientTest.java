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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.Parameters;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.Screenshot;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DoorScreenClientTest extends ClientTestBase {

  private static final String NEUTRAL_TRACK_ID = "door_neutral";
  private static final String CHRISTMAS_TRACK_ID = "door_christmas";
  private static final List<String> DOOR_TRACK_IDS = List.of(NEUTRAL_TRACK_ID, CHRISTMAS_TRACK_ID);
  private static final int DOOR_COUNT = 10;
  private static final String DOOR_DAYS =
      IntStream.rangeClosed(1, DOOR_COUNT)
          .mapToObj(count -> "\"minecraft:diamond*" + count + "\"")
          .collect(Collectors.joining(",", "\"days\":[", "]"));
  private static final long ANIMATION_TICKS = 20;
  private static final int STRAY_PIXELS = 10;

  private static final Set<Integer> HOLLY_COLORS = Set.of(0xA8202A, 0x3B8A33);
  private static final int MIN_HOLLY_PIXELS = 25;
  private static final int BANNER_SKY_COLOR = 0x6F9FE0;
  private static final int MIN_BANNER_SKY_PIXELS = 2000;

  private static final String HALLOWEEN_TRACK_ID = "halloween";
  private static final String HALLOWEEN_THIRD_DAY = "2026-10-27";
  private static final String HALLOWEEN_WIKI_EXAMPLE =
      """
      {"title": "Halloween", "icon": "minecraft:jack_o_lantern", "type": "event",
       "screen": "advent", "start": "10-25", "end": "10-31", "online_minutes": 10,
       "shuffle_doors": false,
       "days": ["pumpkin_pie*4", "carved_pumpkin*2", "candle*6", "cookie*8", "bone*16",
                "jack_o_lantern*4",
                {"item": "skeleton_skull", "rarity": "rare", "name": "Spooky Skull"}]}
      """;
  private static final int HALLOWEEN_BRICK_COLOR = 0x472D5B;
  private static final int HALLOWEEN_BANNER_SKY_COLOR = 0x1E1236;
  private static final int MIN_THEME_PIXELS = 5000;
  private static final int MIN_HALLOWEEN_SKY_PIXELS = 1000;

  @BeforeEach
  void startWithDoorTracksOnly() throws IOException {
    startWithoutModernTracks();
    installTrack(NEUTRAL_TRACK_ID, doorTrackJson("Door Neutral", "\"banner\":\"fallback\""));
    installTrack(CHRISTMAS_TRACK_ID, doorTrackJson("Door Christmas", "\"theme\":\"christmas\""));
  }

  @AfterEach
  void restoreTracks() throws IOException {
    restoreModernTracks(List.of(NEUTRAL_TRACK_ID, CHRISTMAS_TRACK_ID, HALLOWEEN_TRACK_ID));
  }

  private static String doorTrackJson(String title, String options) {
    return trackJson(title, "streak", "advent", TRACK_ONLINE_MINUTES, options + "," + DOOR_DAYS);
  }

  private static void openDoorTrack(String trackId) {
    assertEquals(ADVENT_SCREEN_ID, reopenTrack(trackId));
  }

  private static int countPixels(Screenshot screenshot, Set<Integer> colors) throws IOException {
    BufferedImage image = ImageIO.read(new ByteArrayInputStream(screenshot.imageBytes()));
    int count = 0;
    for (int y = 0; y < image.getHeight(); y++) {
      for (int x = 0; x < image.getWidth(); x++) {
        if (colors.contains(image.getRGB(x, y) & 0xFFFFFF)) {
          count++;
        }
      }
    }
    return count;
  }

  @Test
  @DisplayName("The door screen is neutral by default and shows the christmas theme and a banner")
  void themeAndBannerOnTheDoorScreen() throws IOException {
    openDoorTrack(NEUTRAL_TRACK_ID);
    client.assertLayoutClean();
    Screenshot neutral = client.screenshot();
    client.saveScreenshot("door/neutral_with_banner", neutral);

    openDoorTrack(CHRISTMAS_TRACK_ID);
    client.assertLayoutClean();
    Screenshot christmas = client.screenshot();
    client.saveScreenshot("door/christmas_theme", christmas);

    int neutralHolly = countPixels(neutral, HOLLY_COLORS);
    int christmasHolly = countPixels(christmas, HOLLY_COLORS);
    assertTrue(
        neutralHolly < STRAY_PIXELS, "The default door screen shows holly: " + neutralHolly);
    assertTrue(
        christmasHolly > MIN_HOLLY_PIXELS,
        "The christmas theme shows no holly: " + christmasHolly);

    int neutralSky = countPixels(neutral, Set.of(BANNER_SKY_COLOR));
    int christmasSky = countPixels(christmas, Set.of(BANNER_SKY_COLOR));
    assertTrue(
        neutralSky > MIN_BANNER_SKY_PIXELS, "The door screen shows no banner: " + neutralSky);
    assertTrue(christmasSky < STRAY_PIXELS, "A track without banner shows one: " + christmasSky);
  }

  @Test
  @DisplayName("The wiki Halloween example gets the shipped halloween banner and theme by its id")
  void shippedBannerAndThemeByTrackId() throws IOException {
    for (String trackId : DOOR_TRACK_IDS) {
      removeTrack(trackId);
    }
    installTrack(HALLOWEEN_TRACK_ID, HALLOWEEN_WIKI_EXAMPLE);
    client.runCommand("dailyrewards debug time set " + HALLOWEEN_THIRD_DAY);
    grantOnlineTimeRewards(HALLOWEEN_TRACK_ID);
    openDoorTrack(HALLOWEEN_TRACK_ID);
    awaitClaimAllCount(1);
    client.assertLayoutClean();
    Screenshot halloween = client.screenshot();
    client.saveScreenshot("door/halloween_by_track_id", halloween);

    int themePixels = countPixels(halloween, Set.of(HALLOWEEN_BRICK_COLOR));
    int bannerPixels = countPixels(halloween, Set.of(HALLOWEEN_BANNER_SKY_COLOR));
    assertTrue(themePixels > MIN_THEME_PIXELS, "No halloween theme: " + themePixels);
    assertTrue(bannerPixels > MIN_HALLOWEEN_SKY_PIXELS, "No halloween banner: " + bannerPixels);
  }

  @Test
  @DisplayName("debug ready opens a door, the claim animation ends in the claimed state")
  void readyDoorAndClaimAnimation() {
    client.runCommand("dailyrewards debug ready @s " + NEUTRAL_TRACK_ID + " " + DOOR_COUNT);
    openDoorTrack(NEUTRAL_TRACK_ID);
    awaitClaimAllCount(1);
    client.assertLayoutClean();
    client.saveScreenshot("door/ready_day_10");
    String pendingList = rewardList(NEUTRAL_TRACK_ID);
    assertTrue(pendingList.contains(" day " + DOOR_COUNT + "]"), pendingList);

    claimAllOnScreen();
    client.saveScreenshot("door/claim_animation");
    client.await(Until.ticksElapsed(ANIMATION_TICKS));
    client.assertLayoutClean();
    client.saveScreenshot("door/claimed_day_10");
    String claimedList = rewardList(NEUTRAL_TRACK_ID);
    assertFalse(claimedList.contains(" day " + DOOR_COUNT + "]"), claimedList);
  }

  @Test
  @DisplayName("A door that becomes claimable while the screen is open swings open")
  void doorSwingsOpenWhileTheScreenIsOpen() {
    client.runCommand("dailyrewards reward set @s " + CHRISTMAS_TRACK_ID + " 2");
    openDoorTrack(CHRISTMAS_TRACK_ID);
    client.saveScreenshot("door/day_3_closed");

    grantOnlineTimeRewards(CHRISTMAS_TRACK_ID);
    awaitClaimableReward();
    client.await(Until.ticksElapsed(ANIMATION_TICKS));
    client.assertLayoutClean();
    client.saveScreenshot("door/day_3_opened");
  }

  @Test
  @DisplayName("debug toast shows the toast and the chat hint")
  void debugToastShowsToastAndChatHint() {
    client.renderSettings(Parameters.of().with("toasts", true));
    assertTrue(
        postsChatMessage(
            () -> client.runCommand("dailyrewards debug toast @s " + NEUTRAL_TRACK_ID),
            "is ready to claim",
            Duration.ofSeconds(5)),
        "debug toast posted no chat hint");
    client.await(Until.ticksElapsed(TOAST_SLIDE_IN_TICKS));
    client.saveScreenshot("door/debug_toast");
  }
}
