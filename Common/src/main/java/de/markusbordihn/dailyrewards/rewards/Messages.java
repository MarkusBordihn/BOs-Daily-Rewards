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

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.data.rewards.RewardDay;
import de.markusbordihn.dailyrewards.core.TrackLogic;
import de.markusbordihn.dailyrewards.data.track.TrackDefinition;
import de.markusbordihn.dailyrewards.rewards.RewardManager.GrantedReward;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

public class Messages {

  private Messages() {}

  public static MutableComponent translate(String key, String fallback, Object... arguments) {
    return Component.translatableWithFallback(Constants.TEXT_PREFIX + key, fallback, arguments);
  }

  public static MutableComponent translateCount(
      String key, long count, String fallbackOne, String fallbackOther, Object... arguments) {
    return count == 1
        ? translate(key + ".one", fallbackOne, arguments)
        : translate(key, fallbackOther, arguments);
  }

  public static MutableComponent translatableCount(String key, long count, Object... arguments) {
    return Component.translatable(
        Constants.TEXT_PREFIX + (count == 1 ? key + ".one" : key), arguments);
  }

  public static MutableComponent claimedRewards(int claimed) {
    return translateCount(
        "claimed_rewards",
        claimed,
        "You claimed %1$s reward.",
        "You claimed %1$s rewards.",
        claimed);
  }

  public static MutableComponent unknownTrack(String trackId) {
    return translate("unknown_track", "Unknown track: %1$s", trackId);
  }

  public static MutableComponent noRewards() {
    return translate("no_rewards", "You have no rewards to claim right now.");
  }

  public static MutableComponent configProblems(int problems) {
    return translateCount(
            "config_problems",
            problems,
            "%1$s problem in the Daily Rewards config or tracks, see /dailyrewards reload",
            "%1$s problems in the Daily Rewards config or tracks, see /dailyrewards reload",
            problems)
        .withStyle(ChatFormatting.RED);
  }

  public static MutableComponent unclaimedRewards(Component playerName, int unclaimed) {
    return translateCount(
        "unclaimed_rewards",
        unclaimed,
        "%1$s, you have %2$s unclaimed reward!",
        "%1$s, you have %2$s unclaimed rewards!",
        playerName,
        unclaimed);
  }

  public static MutableComponent nextRewardOnJoin(long minutes) {
    return translateCount(
        "next_reward.join",
        minutes,
        "Stay online for %1$s more minute to get today's reward.",
        "Stay online for %1$s more minutes to get today's reward.",
        minutes);
  }

  public static MutableComponent milestoneReached(int streak) {
    return translate("milestone_reached", "Milestone reached: %1$s days in a row!", streak)
        .withStyle(ChatFormatting.GOLD);
  }

  public static MutableComponent inventoryFull() {
    return translate(
            "inventory_full", "Your inventory is full, the rest of the reward stays claimable.")
        .withStyle(ChatFormatting.RED);
  }

  public static MutableComponent rewardNotAvailable(String rewardId) {
    return translate(
            "rewarded_item_invalid",
            "The reward %1$s is not available on this server, please inform an admin.",
            rewardId)
        .withStyle(ChatFormatting.RED);
  }

  public static MutableComponent rewardReady(
      Component playerName, GrantedReward grantedReward, HolderLookup.Provider registries) {
    TrackLogic.GrantResult result = grantedReward.result();
    return translate(
        "rewarded_item",
        "Congratulations %1$s, your reward for day %3$s of %4$s is ready to claim: %2$s",
        playerName,
        describeRewards(result.day(), registries),
        result.dayIndex() + 1,
        trackTitle(grantedReward.track()));
  }

  public static MutableComponent rewardsReadySummary(
      Component playerName, List<GrantedReward> itemRewards, HolderLookup.Provider registries) {
    MutableComponent details = Component.empty();
    for (int index = 0; index < itemRewards.size(); index++) {
      if (index > 0) {
        details.append("\n");
      }
      TrackLogic.GrantResult result = itemRewards.get(index).result();
      details.append(
          translate(
              "rewarded_items.entry",
              "Day %1$s of %2$s: %3$s",
              result.dayIndex() + 1,
              trackTitle(itemRewards.get(index).track()),
              describeRewards(result.day(), registries)));
    }
    return translate(
            "rewarded_items",
            "Congratulations %1$s, %2$s new rewards are ready to claim!",
            playerName,
            itemRewards.size())
        .withStyle(
            style -> style.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, details)));
  }

  private static MutableComponent describeRewards(
      RewardDay day, HolderLookup.Provider registries) {
    List<Component> names = RewardItems.describe(day.claimableEntries(), registries);
    MutableComponent rewardNames = Component.empty();
    for (int index = 0; index < names.size(); index++) {
      if (index > 0) {
        rewardNames.append(", ");
      }
      rewardNames.append(names.get(index));
    }
    return rewardNames;
  }

  public static MutableComponent trackOverviewLine(
      TrackDefinition track, int progress, int length, long secondsUntilNextReward) {
    MutableComponent line =
        Component.literal(" - ")
            .append(trackTitle(track).copy().withStyle(ChatFormatting.GOLD))
            .append(Component.literal(" " + progress + "/" + length).withStyle(ChatFormatting.GRAY));
    if (secondsUntilNextReward >= 0) {
      line.append(
          Component.literal(" ⌚ " + formatDuration(secondsUntilNextReward))
              .withStyle(ChatFormatting.DARK_GRAY));
    }
    return line;
  }

  public static Component trackTitle(TrackDefinition track) {
    String title = track.display().title();
    if (title == null || title.isBlank()) {
      return translate("track." + track.id(), prettify(track.id()));
    }
    if (title.startsWith("text.") || title.startsWith("track.")) {
      return Component.translatableWithFallback(title, prettify(track.id()));
    }
    return Component.literal(title);
  }

  private static String prettify(String id) {
    String text = id.replace('_', ' ').replace('-', ' ');
    return text.isEmpty()
        ? text
        : text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
  }

  public static String formatDuration(long seconds) {
    long hours = seconds / 3600;
    long minutes = (seconds % 3600) / 60;
    long secs = seconds % 60;
    return hours > 0
        ? String.format("%d:%02d:%02d", hours, minutes, secs)
        : String.format("%d:%02d", minutes, secs);
  }

  public static MutableComponent claimCommand() {
    String command = "/" + Constants.MOD_COMMAND;
    return Component.literal("[" + command + "]")
        .setStyle(
            Style.EMPTY
                .withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(
                    new HoverEvent(
                        HoverEvent.Action.SHOW_TEXT,
                        translate("claim_rewards.hover", "Click to open your daily rewards"))));
  }

  public static MutableComponent prefix() {
    return Component.empty()
        .append(Component.literal("[").withStyle(ChatFormatting.DARK_GRAY))
        .append(Component.literal("Daily Rewards").withStyle(ChatFormatting.GOLD))
        .append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY));
  }
}
