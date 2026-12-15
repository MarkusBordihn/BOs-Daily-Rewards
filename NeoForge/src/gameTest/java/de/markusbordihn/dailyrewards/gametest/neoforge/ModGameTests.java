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

package de.markusbordihn.dailyrewards.gametest.neoforge;

import de.markusbordihn.dailyrewards.Constants;
import de.markusbordihn.dailyrewards.gametest.RewardFlowGameTests;
import de.markusbordihn.dailyrewards.gametest.RewardGameTests;
import de.markusbordihn.dailyrewards.gametest.RewardOptionGameTests;
import de.markusbordihn.dailyrewards.gametest.RewardScenarioGameTests;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModGameTests {

  private static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
      DeferredRegister.create(Registries.TEST_FUNCTION, Constants.MOD_ID);

  static {
    register("smoke_test_mod_is_loaded", SmokeTest::modIsLoaded);
    register(
        "reward_tests_claimed_item_keeps_components_and_once_track_completes",
        RewardGameTests::claimedItemKeepsComponentsAndOnceTrackCompletes);
    register(
        "reward_tests_stored_items_are_upgraded_by_data_fixer",
        RewardGameTests::storedItemsAreUpgradedByDataFixer);
    register(
        "reward_tests_legacy_item_nbt_is_converted_and_reported",
        RewardGameTests::legacyItemNbtIsConvertedAndReported);
    register(
        "reward_tests_minecraft1211_item_components_are_converted_and_reported",
        RewardGameTests::minecraft1211ItemComponentsAreConvertedAndReported);
    register(
        "reward_tests_preset_item_components_are_valid",
        RewardGameTests::presetItemComponentsAreValid);
    register(
        "reward_tests_wiki_item_examples_are_valid",
        RewardGameTests::wikiItemExamplesAreValid);
    register(
        "reward_tests_weighted_pools_unlock_by_played_days",
        RewardGameTests::weightedPoolsUnlockByPlayedDays);
    register(
        "reward_tests_legacy_marker_items_are_skipped",
        RewardGameTests::legacyMarkerItemsAreSkipped);
    register(
        "reward_tests_editor_opens_only_for_admins",
        RewardGameTests::editorOpensOnlyForAdmins);
    register(
        "reward_tests_debug_commands_shift_day_and_prepare_progress",
        RewardGameTests::debugCommandsShiftDayAndPrepareProgress);
    register(
        "reward_tests_debug_commands_need_admin_permission",
        RewardGameTests::debugCommandsNeedAdminPermission);
    register(
        "reward_tests_player_commands_can_be_disabled",
        RewardGameTests::playerCommandsCanBeDisabled);
    register(
        "reward_tests_track_permissions_limit_eligible_players",
        RewardGameTests::trackPermissionsLimitEligiblePlayers);
    register(
        "reward_tests_advent_calendar_gives_st_nicholas_and_christmas_rewards",
        RewardGameTests::adventCalendarGivesStNicholasAndChristmasRewards);
    register(
        "reward_tests_unclaimed_rewards_expire_on_login_when_configured",
        RewardGameTests::unclaimedRewardsExpireOnLoginWhenConfigured);
    register(
        "reward_tests_legacy_player_data_is_imported_once",
        RewardGameTests::legacyPlayerDataIsImportedOnce);
    register(
        "reward_tests_command_experience_and_loot_table_rewards_are_delivered",
        RewardGameTests::commandExperienceAndLootTableRewardsAreDelivered);
    register(
        "reward_tests_full_inventory_keeps_or_drops_items",
        RewardGameTests::fullInventoryKeepsOrDropsItems);
    register(
        "reward_tests_auto_claim_delivers_rewards_directly",
        RewardGameTests::autoClaimDeliversRewardsDirectly);
    register(
        "reward_tests_network_items_and_texts_survive_the_round_trip",
        RewardGameTests::networkItemsAndTextsSurviveTheRoundTrip);
    register(
        "reward_tests_management_commands_need_operator_level",
        RewardGameTests::managementCommandsNeedOperatorLevel);
    register(
        "reward_tests_online_time_grants_todays_reward_once",
        RewardFlowGameTests::onlineTimeGrantsTodaysRewardOnce);
    register(
        "reward_tests_absent_player_gets_one_reward_on_return",
        RewardFlowGameTests::absentPlayerGetsOneRewardOnReturn);
    register(
        "reward_tests_unclaimed_rewards_accumulate_until_claim_all",
        RewardFlowGameTests::unclaimedRewardsAccumulateUntilClaimAll);
    register(
        "reward_tests_world_data_survives_save_and_load",
        RewardFlowGameTests::worldDataSurvivesSaveAndLoad);
    register(
        "reward_tests_world_data_of_minecraft1201_is_upgraded",
        RewardFlowGameTests::worldDataOfMinecraft1201IsUpgraded);
    register(
        "reward_tests_world_data_of_minecraft1211_is_upgraded",
        RewardFlowGameTests::worldDataOfMinecraft1211IsUpgraded);
    register(
        "reward_tests_world_data_of_minecraft12111_is_upgraded",
        RewardFlowGameTests::worldDataOfMinecraft12111IsUpgraded);
    register(
        "reward_tests_world_data_of_minecraft2612_is_upgraded",
        RewardFlowGameTests::worldDataOfMinecraft2612IsUpgraded);
    register(
        "reward_tests_world_data_of_minecraft262_is_upgraded",
        RewardFlowGameTests::worldDataOfMinecraft262IsUpgraded);
    register(
        "reward_tests_world_data_of_minecraft263_is_upgraded",
        RewardFlowGameTests::worldDataOfMinecraft263IsUpgraded);
    register(
        "reward_tests_export_import_round_trip_keeps_track",
        RewardFlowGameTests::exportImportRoundTripKeepsTrack);
    register(
        "reward_tests_set_command_changes_the_day",
        RewardFlowGameTests::setCommandChangesTheDay);
    register(
        "reward_tests_skip_and_lock_days_keep_the_streak",
        RewardFlowGameTests::skipAndLockDaysKeepTheStreak);
    register(
        "reward_tests_sync_hides_rewards_of_ungranted_days",
        RewardScenarioGameTests::syncHidesRewardsOfUngrantedDays);
    register(
        "reward_tests_all_preset_tracks_grant_once_per_day_together",
        RewardScenarioGameTests::allPresetTracksGrantOncePerDayTogether);
    register(
        "reward_tests_welcome_package_is_granted_only_once",
        RewardScenarioGameTests::welcomePackageIsGrantedOnlyOnce);
    register(
        "reward_tests_disabled_track_keeps_progress_and_pending_rewards",
        RewardScenarioGameTests::disabledTrackKeepsProgressAndPendingRewards);
    register(
        "reward_tests_command_rewards_use_player_name_and_milestone_day",
        RewardScenarioGameTests::commandRewardsUsePlayerNameAndMilestoneDay);
    register(
        "reward_tests_click_on_milestone_day_claims_the_milestone",
        RewardScenarioGameTests::clickOnMilestoneDayClaimsTheMilestone);
    register(
        "reward_tests_older_rewards_show_only_on_their_own_track",
        RewardScenarioGameTests::olderRewardsShowOnlyOnTheirOwnTrack);
    register(
        "reward_tests_edited_reward_keeps_granted_pending_reward",
        RewardScenarioGameTests::editedRewardKeepsGrantedPendingReward);
    register(
        "reward_tests_shuffled_plan_stays_stable_after_save_and_load",
        RewardScenarioGameTests::shuffledPlanStaysStableAfterSaveAndLoad);
    register(
        "reward_tests_new_players_only_track_skips_returning_players",
        RewardOptionGameTests::newPlayersOnlyTrackSkipsReturningPlayers);
    register(
        "reward_tests_debug_ready_makes_the_day_claimable",
        RewardOptionGameTests::debugReadyMakesTheDayClaimable);
    register(
        "reward_tests_debug_toast_grants_nothing",
        RewardOptionGameTests::debugToastGrantsNothing);
    register(
        "reward_tests_turning_the_time_back_unlocks_the_track",
        RewardOptionGameTests::turningTheTimeBackUnlocksTheTrack);
    register(
        "reward_tests_theme_and_door_order_are_sent_to_the_client",
        RewardOptionGameTests::themeAndDoorOrderAreSentToTheClient);
  }

  private ModGameTests() {}

  public static void register(IEventBus modEventBus) {
    if (FMLEnvironment.isProduction()) {
      return;
    }

    TEST_FUNCTIONS.register(modEventBus);
  }

  private static void register(String name, Consumer<GameTestHelper> testFunction) {
    TEST_FUNCTIONS.register(name, () -> testFunction);
  }
}
