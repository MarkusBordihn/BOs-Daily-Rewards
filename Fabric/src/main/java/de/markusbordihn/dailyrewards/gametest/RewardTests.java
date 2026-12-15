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

package de.markusbordihn.dailyrewards.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public class RewardTests {

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void claimedItemKeepsComponentsAndOnceTrackCompletes(GameTestHelper helper) {
    RewardGameTests.claimedItemKeepsComponentsAndOnceTrackCompletes(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void storedItemsAreUpgradedByDataFixer(GameTestHelper helper) {
    RewardGameTests.storedItemsAreUpgradedByDataFixer(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void legacyItemNbtIsConvertedAndReported(GameTestHelper helper) {
    RewardGameTests.legacyItemNbtIsConvertedAndReported(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void minecraft1211ItemComponentsAreConvertedAndReported(GameTestHelper helper) {
    RewardGameTests.minecraft1211ItemComponentsAreConvertedAndReported(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void presetItemComponentsAreValid(GameTestHelper helper) {
    RewardGameTests.presetItemComponentsAreValid(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void wikiItemExamplesAreValid(GameTestHelper helper) {
    RewardGameTests.wikiItemExamplesAreValid(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void weightedPoolsUnlockByPlayedDays(GameTestHelper helper) {
    RewardGameTests.weightedPoolsUnlockByPlayedDays(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void legacyMarkerItemsAreSkipped(GameTestHelper helper) {
    RewardGameTests.legacyMarkerItemsAreSkipped(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void editorOpensOnlyForAdmins(GameTestHelper helper) {
    RewardGameTests.editorOpensOnlyForAdmins(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3", environment = "daily_rewards:debug_time")
  public void debugCommandsShiftDayAndPrepareProgress(GameTestHelper helper) {
    RewardGameTests.debugCommandsShiftDayAndPrepareProgress(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void debugCommandsNeedAdminPermission(GameTestHelper helper) {
    RewardGameTests.debugCommandsNeedAdminPermission(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void playerCommandsCanBeDisabled(GameTestHelper helper) {
    RewardGameTests.playerCommandsCanBeDisabled(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void trackPermissionsLimitEligiblePlayers(GameTestHelper helper) {
    RewardGameTests.trackPermissionsLimitEligiblePlayers(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3", environment = "daily_rewards:debug_time")
  public void adventCalendarGivesStNicholasAndChristmasRewards(GameTestHelper helper) {
    RewardGameTests.adventCalendarGivesStNicholasAndChristmasRewards(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void unclaimedRewardsExpireOnLoginWhenConfigured(GameTestHelper helper) {
    RewardGameTests.unclaimedRewardsExpireOnLoginWhenConfigured(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void legacyPlayerDataIsImportedOnce(GameTestHelper helper) {
    RewardGameTests.legacyPlayerDataIsImportedOnce(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void commandExperienceAndLootTableRewardsAreDelivered(GameTestHelper helper) {
    RewardGameTests.commandExperienceAndLootTableRewardsAreDelivered(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void fullInventoryKeepsOrDropsItems(GameTestHelper helper) {
    RewardGameTests.fullInventoryKeepsOrDropsItems(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void autoClaimDeliversRewardsDirectly(GameTestHelper helper) {
    RewardGameTests.autoClaimDeliversRewardsDirectly(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void networkItemsAndTextsSurviveTheRoundTrip(GameTestHelper helper) {
    RewardGameTests.networkItemsAndTextsSurviveTheRoundTrip(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void managementCommandsNeedOperatorLevel(GameTestHelper helper) {
    RewardGameTests.managementCommandsNeedOperatorLevel(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void onlineTimeGrantsTodaysRewardOnce(GameTestHelper helper) {
    RewardFlowGameTests.onlineTimeGrantsTodaysRewardOnce(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3", environment = "daily_rewards:debug_time")
  public void absentPlayerGetsOneRewardOnReturn(GameTestHelper helper) {
    RewardFlowGameTests.absentPlayerGetsOneRewardOnReturn(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void unclaimedRewardsAccumulateUntilClaimAll(GameTestHelper helper) {
    RewardFlowGameTests.unclaimedRewardsAccumulateUntilClaimAll(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void worldDataSurvivesSaveAndLoad(GameTestHelper helper) {
    RewardFlowGameTests.worldDataSurvivesSaveAndLoad(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void worldDataOfMinecraft1201IsUpgraded(GameTestHelper helper) {
    RewardFlowGameTests.worldDataOfMinecraft1201IsUpgraded(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void worldDataOfMinecraft1211IsUpgraded(GameTestHelper helper) {
    RewardFlowGameTests.worldDataOfMinecraft1211IsUpgraded(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void worldDataOfMinecraft12111IsUpgraded(GameTestHelper helper) {
    RewardFlowGameTests.worldDataOfMinecraft12111IsUpgraded(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void worldDataOfMinecraft2612IsUpgraded(GameTestHelper helper) {
    RewardFlowGameTests.worldDataOfMinecraft2612IsUpgraded(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void worldDataOfMinecraft262IsUpgraded(GameTestHelper helper) {
    RewardFlowGameTests.worldDataOfMinecraft262IsUpgraded(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void worldDataOfMinecraft263IsUpgraded(GameTestHelper helper) {
    RewardFlowGameTests.worldDataOfMinecraft263IsUpgraded(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void exportImportRoundTripKeepsTrack(GameTestHelper helper) {
    RewardFlowGameTests.exportImportRoundTripKeepsTrack(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void setCommandChangesTheDay(GameTestHelper helper) {
    RewardFlowGameTests.setCommandChangesTheDay(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void skipAndLockDaysKeepTheStreak(GameTestHelper helper) {
    RewardFlowGameTests.skipAndLockDaysKeepTheStreak(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void syncHidesRewardsOfUngrantedDays(GameTestHelper helper) {
    RewardScenarioGameTests.syncHidesRewardsOfUngrantedDays(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3", environment = "daily_rewards:debug_time")
  public void allPresetTracksGrantOncePerDayTogether(GameTestHelper helper) {
    RewardScenarioGameTests.allPresetTracksGrantOncePerDayTogether(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3", environment = "daily_rewards:debug_time")
  public void welcomePackageIsGrantedOnlyOnce(GameTestHelper helper) {
    RewardScenarioGameTests.welcomePackageIsGrantedOnlyOnce(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3", environment = "daily_rewards:debug_time")
  public void disabledTrackKeepsProgressAndPendingRewards(GameTestHelper helper) {
    RewardScenarioGameTests.disabledTrackKeepsProgressAndPendingRewards(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void commandRewardsUsePlayerNameAndMilestoneDay(GameTestHelper helper) {
    RewardScenarioGameTests.commandRewardsUsePlayerNameAndMilestoneDay(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void clickOnMilestoneDayClaimsTheMilestone(GameTestHelper helper) {
    RewardScenarioGameTests.clickOnMilestoneDayClaimsTheMilestone(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void olderRewardsShowOnlyOnTheirOwnTrack(GameTestHelper helper) {
    RewardScenarioGameTests.olderRewardsShowOnlyOnTheirOwnTrack(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void editedRewardKeepsGrantedPendingReward(GameTestHelper helper) {
    RewardScenarioGameTests.editedRewardKeepsGrantedPendingReward(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void shuffledPlanStaysStableAfterSaveAndLoad(GameTestHelper helper) {
    RewardScenarioGameTests.shuffledPlanStaysStableAfterSaveAndLoad(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void newPlayersOnlyTrackSkipsReturningPlayers(GameTestHelper helper) {
    RewardOptionGameTests.newPlayersOnlyTrackSkipsReturningPlayers(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void debugReadyMakesTheDayClaimable(GameTestHelper helper) {
    RewardOptionGameTests.debugReadyMakesTheDayClaimable(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void debugToastGrantsNothing(GameTestHelper helper) {
    RewardOptionGameTests.debugToastGrantsNothing(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3", environment = "daily_rewards:debug_time")
  public void turningTheTimeBackUnlocksTheTrack(GameTestHelper helper) {
    RewardOptionGameTests.turningTheTimeBackUnlocksTheTrack(helper);
  }

  @GameTest(structure = "daily_rewards:gametest.3x3x3")
  public void themeAndDoorOrderAreSentToTheClient(GameTestHelper helper) {
    RewardOptionGameTests.themeAndDoorOrderAreSentToTheClient(helper);
  }
}
