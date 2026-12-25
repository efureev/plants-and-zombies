package dev.efureev.sproutsquad.debug

import dev.efureev.sproutsquad.content.item.GiftBoxGameTests
import dev.efureev.sproutsquad.content.plant.DoubleSunflowerGameTests
import dev.efureev.sproutsquad.content.plant.CornCannonGameTests
import dev.efureev.sproutsquad.content.plant.EyeblossomWatcherGameTests
import dev.efureev.sproutsquad.content.plant.FireflyBuddyGameTests
import dev.efureev.sproutsquad.content.plant.NeedleSpruceGameTests
import dev.efureev.sproutsquad.content.plant.PoppyRattleGameTests
import dev.efureev.sproutsquad.content.zombie.BedsheetGhostGameTests
import dev.efureev.sproutsquad.content.zombie.ChristmasZombieGameTests
import dev.efureev.sproutsquad.content.zombie.GhostNightGameTests
import dev.efureev.sproutsquad.content.zombie.LanternKeeperGameTests
import dev.efureev.sproutsquad.content.zombie.ScarecrowLordGameTests
import dev.efureev.sproutsquad.content.plant.TorchwoodGameTests
import dev.efureev.sproutsquad.fixes.F2GameTests
import dev.efureev.sproutsquad.fixes.F2WorldGameTests
import dev.efureev.sproutsquad.fixes.FighterGameTests
import dev.efureev.sproutsquad.fixes.ItemGameTests
import dev.efureev.sproutsquad.fixes.OriginalBugsGameTests
import dev.efureev.sproutsquad.fixes.OriginalGapsGameTests
import dev.efureev.sproutsquad.fixes.PortGameTests
import dev.efureev.sproutsquad.fixes.RaidGameTests
import dev.efureev.sproutsquad.fixes.UpstreamPortGameTests
import dev.efureev.sproutsquad.fixes.UpstreamReviewGameTests
import dev.efureev.sproutsquad.hud.HintsGameTests
import dev.efureev.sproutsquad.machines.MachinesGameTests
import dev.efureev.sproutsquad.structures.CryptGameTests
import dev.efureev.sproutsquad.structures.StructuresGameTests
import joshxviii.plantz.PazMain
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.FunctionGameTestInstance
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.gametest.framework.GameTestServer
import net.minecraft.gametest.framework.TestData
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.AABB
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.event.RegisterGameTestsEvent
import net.neoforged.neoforge.registries.RegisterEvent
import java.util.function.Consumer

/**
 * All of Sprout Squad's GameTests, run by `./gradlew runGameTestServer`.
 * Each test gets its own environment (same id as the test), so it runs in its own batch: the
 * gallery spawns a wide area of mobs and must not overlap another test's structure.
 * An environment id can be registered only once.
 */
object SquadGameTests {
    /**
     * [structure] is the test's arena; the framework loads its whole area before the test starts, and only the chunks the
     * arena is in tick. The default one is an empty 8x6x8 yard. It used to be vanilla's 1x1x1 `empty`: when that landed on a
     * chunk's edge, a mob one block further stood in the next chunk, where nothing ticks, and the test timed out.
     */
    private class Test(val name: String, val run: (GameTestHelper) -> Unit, val maxTicks: Int = 100,
                       val structure: Identifier = id("gametest/yard"))

    private val tests = listOf(
        Test("gallery", GalleryGameTest::run, structure = id("gametest/gallery_area")),
        Test("squad_plants", SquadPlantsGameTest::run),
        Test("squad_zombies", SquadZombiesGameTest::run),
        Test("f2_data", F2GameTests::data),
        Test("f2_squash", F2GameTests::squash, maxTicks = 600),
        Test("f2_zombie_goat", F2WorldGameTests::zombieGoat),
        Test("f2_balloon_flight", F2WorldGameTests::balloonFlight),
        Test("gaps_seed_timer", OriginalGapsGameTests::seedTimer, maxTicks = 400),
        Test("gaps_baby_zombies", OriginalGapsGameTests::babyZombies),
        Test("gaps_flint_and_steel", OriginalGapsGameTests::flintAndSteel),
        Test("gaps_plant_cooldown", OriginalGapsGameTests::plantCooldown),
        Test("gaps_digger_mines", OriginalGapsGameTests::diggerMines, maxTicks = 600),
        Test("gaps_digger_walks_around", OriginalGapsGameTests::diggerWalksAround, maxTicks = 400),
        Test("gaps_marigold_dye", OriginalGapsGameTests::marigoldDye),
        Test("gaps_citron_ball", OriginalGapsGameTests::citronBall),
        Test("gaps_head_plant_ticks", OriginalGapsGameTests::headPlantTicks, maxTicks = 200),
        Test("gaps_queued_mail_leaves", OriginalGapsGameTests::queuedMailLeaves),
        Test("gaps_pumpkin_armor_cost", OriginalGapsGameTests::pumpkinArmorCost),
        Test("gaps_config_off_server_thread", OriginalGapsGameTests::configOffServerThread),
        Test("bugs_chomper_spares_unchompable", OriginalBugsGameTests::chomperSparesUnchompable),
        Test("bugs_pumpkin_keeps_plant_attributes", OriginalBugsGameTests::pumpkinKeepsPlantAttributes, maxTicks = 200),
        Test("bugs_minecart_planting_costs_sun", OriginalBugsGameTests::minecartPlantingCostsSun),
        Test("bugs_skates_modifiers_cleared", OriginalBugsGameTests::skatesModifiersCleared, maxTicks = 200),
        Test("bugs_newspaper_anger", OriginalBugsGameTests::newspaperAnger, maxTicks = 200),
        Test("bugs_sun_battery_saved", OriginalBugsGameTests::sunBatterySaved),
        Test("bugs_gravestone_forgets_vanished", OriginalBugsGameTests::gravestoneForgetsVanished),
        Test("bugs_panic_teleport_window", OriginalBugsGameTests::panicTeleportWindow),
        Test("bugs_zombie_unknown_state", OriginalBugsGameTests::zombieUnknownState),
        Test("bugs_block_names", OriginalBugsGameTests::blockNames),
        Test("bugs_shears_follow_ownership", OriginalBugsGameTests::shearsFollowOwnership),
        Test("bugs_grave_buster_needs_grave", OriginalBugsGameTests::graveBusterNeedsGrave),
        Test("bugs_coffee_bean_needs_sleeper", OriginalBugsGameTests::coffeeBeanNeedsSleeper),
        Test("bugs_citron_chases_when_new", OriginalBugsGameTests::citronChasesWhenNew),
        Test("bugs_letter_menu_keeps_its_letter", OriginalBugsGameTests::letterMenuKeepsItsLetter),
        Test("bugs_letter_data_equality", OriginalBugsGameTests::letterDataEquality),
        Test("bugs_conversion_keeps_pumpkin", OriginalBugsGameTests::conversionKeepsPumpkin),
        Test("bugs_seeds_after_required_sun", OriginalBugsGameTests::seedsAfterRequiredSun),
        Test("bugs_flag_healing_saved", OriginalBugsGameTests::flagHealingSaved),
        Test("bugs_mailbox_list_loads_no_chunks", OriginalBugsGameTests::mailboxListLoadsNoChunks),
        Test("bugs_plant_spawn_roll", OriginalBugsGameTests::plantSpawnRoll),
        Test("bugs_plants_are_ambient", OriginalBugsGameTests::plantsAreAmbient),
        Test("bugs_mob_helmet_wears", OriginalBugsGameTests::mobHelmetWears),
        Test("bugs_hero_wave_list_mutable", OriginalBugsGameTests::heroWaveListMutable),
        Test("bugs_worn_plant_snapshot_fresh", OriginalBugsGameTests::wornPlantSnapshotFresh, maxTicks = 200),
        Test("bugs_conversion_keeps_offline_owner", OriginalBugsGameTests::conversionKeepsOfflineOwner),
        Test("bugs_letter_author_limit", OriginalBugsGameTests::letterAuthorLimit),
        Test("bugs_removed_mailbox_unlisted", OriginalBugsGameTests::removedMailboxUnlisted),
        Test("bugs_pumpkin_planting_limit", OriginalBugsGameTests::pumpkinPlantingLimit),
        Test("bugs_glove_break_keeps_plant", OriginalBugsGameTests::gloveBreakKeepsPlant),
        Test("bugs_mailbox_menu_reach", OriginalBugsGameTests::mailboxMenuReach),
        Test("bugs_glove_gets_no_cooldown", OriginalBugsGameTests::gloveGetsNoCooldown),
        Test("bugs_blocker_lets_piercing_through", OriginalBugsGameTests::blockerLetsPiercingThrough),
        Test("bugs_blocker_sends_back_only_shots", OriginalBugsGameTests::blockerSendsBackOnlyShots),
        Test("bugs_watering_can_last_drop", OriginalBugsGameTests::wateringCanLastDrop),
        Test("bugs_dispenser_needs_owner", OriginalBugsGameTests::dispenserNeedsOwner),
        Test("bugs_battery_respects_slot", OriginalBugsGameTests::batteryRespectsSlot),
        Test("bugs_flag_crack_ids", OriginalBugsGameTests::flagCrackIds),
        Test("bugs_villagers_trust_allies", OriginalBugsGameTests::villagersTrustAllies),
        Test("bugs_leader_bonus_only_off_mod_zombies", OriginalBugsGameTests::leaderBonusOnlyOffModZombies),
        Test("bugs_block_knockback_only_for_mod_blockers", OriginalBugsGameTests::blockKnockbackOnlyForModBlockers),
        Test("bugs_wearer_gone_drops_plant", OriginalBugsGameTests::wearerGoneDropsPlant),
        Test("bugs_riding_wearer_plant_follows", OriginalBugsGameTests::ridingWearerPlantFollows),
        Test("bugs_dispenser_limit_and_spot", OriginalBugsGameTests::dispenserLimitAndSpot),
        Test("bugs_shots_hit_whomever_they_reach", OriginalBugsGameTests::shotsHitWhomeverTheyReach, structure = id("gametest/lane")),
        Test("bugs_needle_gets_through_on_client", OriginalBugsGameTests::needleGetsThroughOnClient),
        Test("needle_spruce_stats", NeedleSpruceGameTests::stats),
        Test("needle_spruce_face", NeedleSpruceGameTests::face),
        Test("needle_spruce_volley", NeedleSpruceGameTests::volley, maxTicks = 400, structure = id("gametest/lane")),
        Test("needle_spruce_out_of_range", NeedleSpruceGameTests::outOfRange, maxTicks = 400, structure = id("gametest/lane")),
        Test("needle_spruce_lives_on_snow", NeedleSpruceGameTests::livesOnSnow, structure = id("gametest/lane")),
        Test("needle_spruce_needs_headroom", NeedleSpruceGameTests::needsHeadroom, structure = id("gametest/lane")),
        Test("needle_spruce_powder_snow", NeedleSpruceGameTests::powderSnow, structure = id("gametest/lane")),
        Test("needle_spruce_spawns", NeedleSpruceGameTests::spawns, structure = id("gametest/lane")),
        Test("needle_spruce_stump_on_death", NeedleSpruceGameTests::stumpOnDeath, structure = id("gametest/lane")),
        Test("needle_spruce_killed_by_zombie", NeedleSpruceGameTests::killedByZombie, structure = id("gametest/lane")),
        Test("needle_spruce_stump_replaces_snow_layer", NeedleSpruceGameTests::stumpReplacesSnowLayer, structure = id("gametest/lane")),
        Test("needle_spruce_no_stump_in_water_or_on_slab", NeedleSpruceGameTests::noStumpInWaterOrOnSlab, structure = id("gametest/lane")),
        Test("needle_spruce_no_stump_without_death", NeedleSpruceGameTests::noStumpWithoutDeath, structure = id("gametest/lane")),
        Test("needle_spruce_stump_on_farmland_path_and_mud", NeedleSpruceGameTests::stumpOnFarmlandPathAndMud, structure = id("gametest/lane")),
        Test("needle_spruce_stands_on_its_stump", NeedleSpruceGameTests::standsOnItsStumpOnlyWithAStump, structure = id("gametest/lane")),
        Test("needle_spruce_stump_loot", NeedleSpruceGameTests::stumpLoot, structure = id("gametest/lane")),
        Test("poppy_rattle_stats", PoppyRattleGameTests::stats),
        Test("poppy_rattle_pool", PoppyRattleGameTests::pool),
        Test("poppy_rattle_phases", PoppyRattleGameTests::phases),
        Test("poppy_rattle_skipped_night", PoppyRattleGameTests::skippedNight),
        Test("poppy_rattle_time_rewind", PoppyRattleGameTests::timeRewind),
        Test("poppy_rattle_capacity", PoppyRattleGameTests::capacity),
        Test("poppy_rattle_worn", PoppyRattleGameTests::worn),
        Test("poppy_rattle_collect", PoppyRattleGameTests::collect),
        Test("poppy_rattle_drops", PoppyRattleGameTests::drops),
        Test("poppy_rattle_saved", PoppyRattleGameTests::saved),
        Test("poppy_rattle_night_texture", PoppyRattleGameTests::nightTexture),
        Test("poppy_rattle_entity_limit_fallback", PoppyRattleGameTests::entityLimitFallback),
        Test("poppy_rattle_asleep_waits", PoppyRattleGameTests::asleepWaits),
        Test("poppy_rattle_full_owes_nothing", PoppyRattleGameTests::fullOwesNothing),
        Test("poppy_rattle_look", PoppyRattleGameTests::look),
        Test("poppy_rattle_under_low_ceiling", PoppyRattleGameTests::underLowCeiling),
        Test("double_sunflower_stats", DoubleSunflowerGameTests::stats),
        Test("double_sunflower_two_suns", DoubleSunflowerGameTests::twoSuns),
        Test("double_sunflower_sun_not_in_wall", DoubleSunflowerGameTests::sunNotInWall),
        Test("double_sunflower_sun_under_low_ceiling", DoubleSunflowerGameTests::sunUnderLowCeiling),
        Test("double_sunflower_recipe", DoubleSunflowerGameTests::recipe),
        Test("double_sunflower_mutation", DoubleSunflowerGameTests::mutation),
        Test("corn_cannon_stats", CornCannonGameTests::stats),
        Test("corn_cannon_face", CornCannonGameTests::face),
        Test("corn_cannon_size", CornCannonGameTests::size),
        Test("corn_cannon_under_low_ceiling", CornCannonGameTests::underLowCeiling),
        Test("corn_cannon_fires", CornCannonGameTests::fires, maxTicks = 400, structure = id("gametest/lane")),
        Test("corn_cannon_dead_zone", CornCannonGameTests::deadZone, maxTicks = 600, structure = id("gametest/lane")),
        Test("corn_cannon_spares_friends", CornCannonGameTests::sparesFriends, structure = id("gametest/lane")),
        Test("corn_cannon_wall_in_front", CornCannonGameTests::wallInFront, maxTicks = 400, structure = id("gametest/lane")),
        Test("corn_cannon_cob_after_reload", CornCannonGameTests::cobAfterReload, structure = id("gametest/lane")),
        Test("corn_cannon_covered_target", CornCannonGameTests::coveredTarget, maxTicks = 400, structure = id("gametest/lane")),
        Test("corn_cannon_spares_allies", CornCannonGameTests::sparesAllies, structure = id("gametest/lane")),
        Test("corn_cannon_cancelled_shot", CornCannonGameTests::cancelledShot, maxTicks = 400, structure = id("gametest/lane")),
        Test("corn_cannon_cob_growth", CornCannonGameTests::cobGrowth),
        Test("corn_cannon_blast_behind_wall", CornCannonGameTests::blastBehindWall, structure = id("gametest/lane")),
        Test("corn_cannon_scaled_blast", CornCannonGameTests::scaledBlast),
        Test("corn_cannon_hits_target_block", CornCannonGameTests::hitsTargetBlock, maxTicks = 100, structure = id("gametest/lane")),
        Test("corn_cannon_leaf_roof", CornCannonGameTests::leafRoof, maxTicks = 300, structure = id("gametest/lane")),
        Test("corn_cannon_zombie_in_water", CornCannonGameTests::zombieInWater, maxTicks = 600, structure = id("gametest/lane")),
        Test("corn_cannon_under_roof", CornCannonGameTests::cannonUnderRoof, maxTicks = 400, structure = id("gametest/lane")),
        Test("corn_cannon_scale_saved", CornCannonGameTests::scaleSaved),
        Test("corn_cannon_scaffolding_roof", CornCannonGameTests::scaffoldingRoof, maxTicks = 300, structure = id("gametest/lane")),
        Test("corn_cannon_misses_drop_target", CornCannonGameTests::missesDropTarget, maxTicks = 400, structure = id("gametest/lane")),
        Test("corn_cannon_cob_keeps_speed_in_water", CornCannonGameTests::cobKeepsSpeedInWater, structure = id("gametest/lane")),
        Test("corn_cannon_blocked_blast_is_no_miss", CornCannonGameTests::blockedBlastIsNoMiss, structure = id("gametest/lane")),
        Test("corn_cannon_overhang_misses", CornCannonGameTests::overhangMisses, structure = id("gametest/lane")),
        Test("corn_cannon_ignored_targets_forgotten", CornCannonGameTests::ignoredTargetsForgotten, maxTicks = 300, structure = id("gametest/lane")),
        Test("corn_cannon_scaffolding_over_cannon", CornCannonGameTests::scaffoldingOverCannon, maxTicks = 400, structure = id("gametest/lane")),
        Test("corn_cannon_blocked_path_not_fired", CornCannonGameTests::blockedPathNotFired, structure = id("gametest/lane")),
        Test("corn_cannon_canopy_beside_target", CornCannonGameTests::canopyBesideTarget, maxTicks = 400, structure = id("gametest/lane")),
        Test("corn_cannon_out_of_reach_not_fired", CornCannonGameTests::outOfReachNotFired, structure = id("gametest/lane")),
        Test("corn_cannon_recipe", CornCannonGameTests::recipe),
        Test("corn_cannon_not_from_poppy_rattle", CornCannonGameTests::notFromPoppyRattle),
        Test("port_saved_player_loads", PortGameTests::savedPlayerLoads),
        Test("machines_build", MachinesGameTests::build),
        Test("machines_allies", MachinesGameTests::allies, maxTicks = 400),
        Test("machines_turret", MachinesGameTests::turret, maxTicks = 1200),
        Test("machines_electro_turret", MachinesGameTests::electroTurret, maxTicks = 1200),
        Test("machines_mower", MachinesGameTests::mower, maxTicks = 400),
        Test("structures_templates", StructuresGameTests::templates),
        Test("structures_garden_shack", StructuresGameTests::gardenShack, structure = id("garden_shack/oak")),
        Test("structures_garden_shack_mailbox_in_new_chunk", StructuresGameTests::gardenShackMailboxInNewChunk),
        Test("structures_robo_junkyard", StructuresGameTests::roboJunkyard, maxTicks = 400, structure = id("robo_junkyard/yard")),
        Test("crypt_registered", CryptGameTests::registered),
        Test("crypt_assembles", CryptGameTests::assembles),
        Test("crypt_walkable", CryptGameTests::walkable),
        Test("crypt_stairs", CryptGameTests::stairs, maxTicks = 1200, structure = id("graveyard_crypt/entrance")),
        Test("crypt_longest_stairs", CryptGameTests::longestStairs, maxTicks = 2400, structure = id("graveyard_crypt/entrance_deepest")),
        Test("crypt_stays_under_the_ground", CryptGameTests::staysUnderTheGround),
        Test("crypt_residents", CryptGameTests::residents, structure = id("graveyard_crypt/grave_hall")),
        Test("crypt_night_zombies_by_day", CryptGameTests::nightZombiesByDay, maxTicks = 200),
        Test("crypt_loot", CryptGameTests::loot),
        Test("crypt_trial_gives_the_key", CryptGameTests::trialGivesTheKey, maxTicks = 1200, structure = id("graveyard_crypt/trial")),
        Test("crypt_trial_for_two", CryptGameTests::trialForTwo, maxTicks = 1200, structure = id("graveyard_crypt/trial")),
        Test("crypt_vault_rewards_each_player", CryptGameTests::vaultRewardsEachPlayer, maxTicks = 600, structure = id("graveyard_crypt/vault_room")),
        Test("torchwood_stats", TorchwoodGameTests::stats, structure = id("gametest/lane")),
        Test("torchwood_peashooter_behind_it", TorchwoodGameTests::peashooterBehindIt, maxTicks = 200, structure = id("gametest/lane")),
        Test("torchwood_far_zombie", TorchwoodGameTests::farZombie, maxTicks = 200, structure = id("gametest/lane")),
        Test("torchwood_far_zombie_midway", TorchwoodGameTests::farZombieMidway, maxTicks = 200, structure = id("gametest/lane")),
        Test("torchwood_lit_pea_is_stronger", TorchwoodGameTests::litPeaIsStronger, structure = id("gametest/lane")),
        Test("torchwood_zombie_at_it", TorchwoodGameTests::zombieAtTheTorchwood, structure = id("gametest/lane")),
        Test("torchwood_zombie_before_it", TorchwoodGameTests::zombieBeforeTheTorchwood, structure = id("gametest/lane")),
        Test("torchwood_ice_pea_thaws", TorchwoodGameTests::icePeaThaws, structure = id("gametest/lane")),
        Test("torchwood_other_peas_pass", TorchwoodGameTests::otherPeasPass, structure = id("gametest/lane")),
        Test("torchwood_out_in_water", TorchwoodGameTests::outInWater, structure = id("gametest/lane")),
        Test("torchwood_under_low_ceiling", TorchwoodGameTests::underLowCeiling, structure = id("gametest/lane")),
        Test("watcher_stats", EyeblossomWatcherGameTests::stats),
        Test("watcher_marks_zombies_in_sight", EyeblossomWatcherGameTests::marksZombiesInSight, maxTicks = 300, structure = id("gametest/lane")),
        Test("watcher_marked_take_a_fifth_more", EyeblossomWatcherGameTests::markedTakeAFifthMore),
        Test("watcher_sleeps_by_day", EyeblossomWatcherGameTests::sleepsByDay, maxTicks = 400, structure = id("gametest/lane")),
        Test("watcher_coffee_opens_its_eyes", EyeblossomWatcherGameTests::coffeeOpensItsEyes, maxTicks = 400, structure = id("gametest/lane")),
        Test("watcher_spares_allies", EyeblossomWatcherGameTests::sparesAllies, maxTicks = 300, structure = id("gametest/lane")),
        Test("watcher_under_low_ceiling", EyeblossomWatcherGameTests::underLowCeiling, maxTicks = 300, structure = id("gametest/lane")),
        Test("firefly_stats", FireflyBuddyGameTests::stats),
        Test("firefly_lights_up", FireflyBuddyGameTests::lightsUp, maxTicks = 200, structure = id("gametest/lane")),
        Test("firefly_keeps_the_block_it_stands_in", FireflyBuddyGameTests::keepsTheBlockItStandsIn, structure = id("gametest/lane")),
        Test("firefly_stray_light_goes_out", FireflyBuddyGameTests::strayLightGoesOut, structure = id("gametest/lane")),
        Test("firefly_keeps_day_plants_awake", FireflyBuddyGameTests::keepsDayPlantsAwake, maxTicks = 400, structure = id("gametest/lane")),
        Test("firefly_wakes_and_lets_sleep", FireflyBuddyGameTests::wakesAndLetsSleep, maxTicks = 800, structure = id("gametest/lane")),
        Test("firefly_half_speed_at_night", FireflyBuddyGameTests::halfSpeedAtNight, maxTicks = 300, structure = id("gametest/lane")),
        Test("firefly_sun_at_night", FireflyBuddyGameTests::sunAtNight, maxTicks = 300, structure = id("gametest/lane")),
        Test("firefly_worn_on_a_head", FireflyBuddyGameTests::wornOnAHead, maxTicks = 200, structure = id("gametest/lane")),
        Test("firefly_grows_by_water", FireflyBuddyGameTests::growsByWater, structure = id("gametest/lane")),
        Test("firefly_mushrooms_still_sleep_by_day", FireflyBuddyGameTests::mushroomsStillSleepByDay, maxTicks = 400, structure = id("gametest/lane")),
        Test("ghost_first_hit_goes_through", BedsheetGhostGameTests::firstHitGoesThrough),
        Test("ghost_mishaps_hurt_at_once", BedsheetGhostGameTests::mishapsHurtAtOnce),
        Test("ghost_pea_flies_on", BedsheetGhostGameTests::peaFliesOn, maxTicks = 400, structure = id("gametest/lane")),
        Test("ghost_walks_through_plants", BedsheetGhostGameTests::walksThroughPlants, maxTicks = 500, structure = id("gametest/lane")),
        Test("ghost_spotted_is_ordinary", BedsheetGhostGameTests::spottedIsOrdinary, maxTicks = 500, structure = id("gametest/lane")),
        Test("ghost_leaves_plants_alone", BedsheetGhostGameTests::leavesPlantsAlone, maxTicks = 400, structure = id("gametest/lane")),
        Test("ghost_hole_is_saved", BedsheetGhostGameTests::holeIsSaved),
        Test("ghost_only_at_night", BedsheetGhostGameTests::onlyAtNight, maxTicks = 200),
        Test("keeper_speeds_up_neighbours", LanternKeeperGameTests::speedsUpNeighbours, maxTicks = 400, structure = id("gametest/lane")),
        Test("keeper_loses_the_lantern", LanternKeeperGameTests::losesTheLantern, maxTicks = 400, structure = id("gametest/lane")),
        Test("keeper_lost_without_lantern", LanternKeeperGameTests::lostWithoutLantern, maxTicks = 400, structure = id("gametest/lane")),
        Test("keeper_lantern_is_saved", LanternKeeperGameTests::lanternIsSaved),
        Test("keeper_raids_from_the_fourth_wave", LanternKeeperGameTests::raidsFromTheFourthWave),
        Test("scarecrow_hides_among_doubles", ScarecrowLordGameTests::hidesAmongDoubles, maxTicks = 200, structure = id("gametest/field")),
        Test("scarecrow_comes_out_by_himself", ScarecrowLordGameTests::comesOutByHimself, maxTicks = 600, structure = id("gametest/field")),
        Test("scarecrow_only_the_real_one_is_spotted", ScarecrowLordGameTests::onlyTheRealOneIsSpotted, structure = id("gametest/field")),
        Test("scarecrow_hides_without_fire_and_effects", ScarecrowLordGameTests::hidesWithoutFireAndEffects, structure = id("gametest/field")),
        Test("scarecrow_no_room_to_hide", ScarecrowLordGameTests::noRoomToHide, structure = id("gametest/field")),
        Test("scarecrow_hiding_is_saved", ScarecrowLordGameTests::hidingIsSaved, maxTicks = 200, structure = id("gametest/field")),
        Test("scarecrow_broken_data", ScarecrowLordGameTests::brokenData, structure = id("gametest/field")),
        Test("scarecrow_calls_crows", ScarecrowLordGameTests::callsCrows, maxTicks = 3000, structure = id("gametest/field")),
        Test("scarecrow_hides_in_the_middle_of_a_call", ScarecrowLordGameTests::hidesWhileCalling, maxTicks = 600, structure = id("gametest/field")),
        Test("scarecrow_hat_scares_flyers", ScarecrowLordGameTests::hatScaresFlyers, structure = id("gametest/field")),
        Test("scarecrow_hat_shields_only_its_wearer", ScarecrowLordGameTests::hatShieldsOnlyItsWearer, maxTicks = 400, structure = id("gametest/field")),
        Test("scarecrow_hat_is_enchantable", ScarecrowLordGameTests::hatIsEnchantable),
        Test("scarecrow_crows_come_out_between_walls", ScarecrowLordGameTests::crowsComeOutBetweenWalls, structure = id("gametest/field")),
        Test("scarecrow_zombie_fireworks_spare_doubles", ScarecrowLordGameTests::zombieFireworksSpareDoubles, structure = id("gametest/field")),
        Test("scarecrow_boss_of_raids", ScarecrowLordGameTests::bossOfRaids, structure = id("gametest/field")),
        Test("scarecrow_alone_in_the_wild", ScarecrowLordGameTests::aloneInTheWild, structure = id("gametest/field")),
        Test("scarecrow_trophies", ScarecrowLordGameTests::trophies, structure = id("gametest/field")),
        Test("scarecrow_feat", ScarecrowLordGameTests::feat, structure = id("gametest/field")),
        Test("ghost_night_comes_by_itself", GhostNightGameTests::comesByItself),
        Test("ghost_night_who_comes", GhostNightGameTests::whoComes),
        Test("ghost_night_letter", GhostNightGameTests::letter),
        Test("ghost_night_named", GhostNightGameTests::named),
        Test("raid_waits_with_nobody_near", RaidGameTests::waitsWithNobodyNear),
        Test("raid_tells_who_left", RaidGameTests::tellsWhoLeftWhereTheFlagIs),
        Test("raid_tells_who_comes_back_far_away", RaidGameTests::tellsWhoComesBackFarAway),
        Test("raid_unloaded_raiders_are_saved", RaidGameTests::unloadedRaidersAreSaved),
        Test("raid_called_off_without_ground", RaidGameTests::calledOffWithoutGround, maxTicks = 6000),
        Test("raid_orphan_raider_leaves", RaidGameTests::orphanRaiderLeaves, maxTicks = 200),
        Test("raid_known_raider_stays", RaidGameTests::knownRaiderStays, maxTicks = 200),
        Test("raid_raider_outside_level_forgotten", RaidGameTests::raiderOutsideLevelForgotten),
        Test("raid_leaving_zombie_drops_picked_up_gear", RaidGameTests::leavingZombieDropsPickedUpGear),
        Test("raid_unloaded_zombie_drops_nothing", RaidGameTests::unloadedZombieDropsNothing),
        Test("raid_mail_does_not_cut_hero_rewards_short", RaidGameTests::mailDoesNotCutHeroRewardsShort),
        Test("raid_mail_stays_after_hero_rewards", RaidGameTests::mailStaysAfterHeroRewards),
        Test("raid_stuck_mailbox_heals", RaidGameTests::stuckMailboxHeals),
        Test("raid_removed_mailbox_drops_what_is_waiting", RaidGameTests::removedMailboxDropsWhatIsWaiting),
        Test("raid_hero_rewards_add_up", RaidGameTests::heroRewardsAddUp),
        Test("raid_broken_config_kept", RaidGameTests::brokenConfigKept),
        Test("fight_raid_zombies_get_no_leader_bonus", FighterGameTests::raidZombiesGetNoLeaderBonus),
        Test("fight_bosses_are_no_reinforcement", FighterGameTests::bossesAreNoReinforcement),
        Test("fight_gone_minions_forgotten", FighterGameTests::goneMinionsForgotten),
        Test("fight_summoners_know_their_minions", FighterGameTests::summonersKnowTheirMinions),
        Test("fight_summoning_after_interruption", FighterGameTests::summoningAfterInterruption),
        Test("fight_loaded_ghost_passes_walls", FighterGameTests::loadedGhostPassesWalls),
        Test("fight_balloon_browncoats_spawn", FighterGameTests::balloonBrowncoatsSpawn),
        Test("fight_imp_thrown_from_the_side", FighterGameTests::impThrownFromTheSide),
        Test("fight_summoned_grave_digger_stays", FighterGameTests::summonedGraveDiggerStays, maxTicks = 200),
        Test("fight_plants_spare_hypnotized", FighterGameTests::plantsSpareHypnotized),
        Test("fight_pults_throw_over_walls", FighterGameTests::pultsThrowOverWalls, maxTicks = 400, structure = id("gametest/lane")),
        Test("fight_pults_under_roof_need_sight", FighterGameTests::pultsUnderRoofNeedSight, maxTicks = 400, structure = id("gametest/lane")),
        Test("fight_pults_let_go_of_covered_targets", FighterGameTests::pultsLetGoOfCoveredTargets, maxTicks = 600, structure = id("gametest/lane")),
        Test("fight_beam_hits_only_monsters", FighterGameTests::beamHitsOnlyMonsters),
        Test("fight_one_blast_per_plant", FighterGameTests::oneBlastPerPlant),
        Test("fight_own_plant_limit", FighterGameTests::ownPlantLimit),
        Test("fight_shots_are_not_the_owners_hits", FighterGameTests::shotsAreNotTheOwnersHits),
        Test("fight_burning_pea_goes_on", FighterGameTests::burningPeaGoesOn),
        Test("item_recipes_can_be_sent", ItemGameTests::recipesCanBeSent),
        Test("item_door_shield_keeps_shield", ItemGameTests::doorShieldKeepsShield),
        Test("item_mailbox_dyes", ItemGameTests::mailboxDyes),
        Test("item_no_old_loot_fields", ItemGameTests::noOldLootFields),
        Test("item_alloy_drops", ItemGameTests::alloyDrops),
        Test("item_glove_leaves_stems", ItemGameTests::gloveLeavesStems),
        Test("item_watering_can_keeps_adventure_rules", ItemGameTests::wateringCanKeepsAdventureRules),
        Test("port_tier_survives_reload", UpstreamPortGameTests::tierSurvivesReload),
        Test("port_own_plants_have_affinity", UpstreamPortGameTests::ownPlantsHaveAffinity),
        Test("port_marigold_color_migrates", UpstreamPortGameTests::marigoldColorMigrates),
        Test("port_reward_letters", UpstreamPortGameTests::rewardLetters),
        Test("port_almanac_keeps_packets", UpstreamPortGameTests::almanacKeepsPackets),
        Test("port_skates_grind_rails", UpstreamPortGameTests::skatesGrindRails, structure = id("gametest/lane")),
        Test("port_mower_drives_on_redstone", UpstreamPortGameTests::mowerDrivesOnRedstone, maxTicks = 400, structure = id("gametest/lane")),
        Test("port_mower_follows_its_handle", UpstreamPortGameTests::mowerFollowsItsHandle, maxTicks = 400, structure = id("gametest/lane")),
        Test("port_brains_drop", UpstreamPortGameTests::brainsDrop),
        Test("port_worn_plant_leaves_with_player", UpstreamPortGameTests::wornPlantLeavesWithItsPlayer),
        Test("review_almanac_stays_with_opened", UpstreamReviewGameTests::almanacStaysWithTheOpenedOne),
        Test("review_dispenser_fills_a_cart_once", UpstreamReviewGameTests::dispenserFillsACartOnce),
        Test("review_one_plant_per_block", UpstreamReviewGameTests::onePlantPerBlock, structure = id("gametest/lane")),
        Test("review_tier_in_a_pumpkin", UpstreamReviewGameTests::tierInAPumpkin),
        Test("review_teleport_ends_the_grind", UpstreamReviewGameTests::teleportEndsTheGrind, structure = id("gametest/lane")),
        Test("review_mower_asks_for_leave", UpstreamReviewGameTests::mowerAsksForLeave),
        Test("review_raid_browncoats_may_be_babies", UpstreamReviewGameTests::raidBrowncoatsMayBeBabies),
        Test("review_old_imp_keeps_no_barrel", UpstreamReviewGameTests::oldImpKeepsNoBarrel),
        Test("review_newspaper_only_of_a_blank_letter", UpstreamReviewGameTests::newspaperOnlyOfABlankLetter),
        Test("christmas_season", ChristmasZombieGameTests::season),
        Test("christmas_spawn_share", ChristmasZombieGameTests::spawnShare),
        Test("christmas_every_look_is_complete", ChristmasZombieGameTests::everyLookIsComplete),
        Test("christmas_presents", ChristmasZombieGameTests::presents),
        Test("christmas_winter_wave", ChristmasZombieGameTests::winterWave),
        Test("christmas_look_is_saved", ChristmasZombieGameTests::lookIsSaved),
        Test("gift_opens_one_at_a_time", GiftBoxGameTests::opensOneAtATime),
        Test("gift_last_one_keeps_its_contents", GiftBoxGameTests::lastOneKeepsItsContents),
        Test("gift_offhand_leaves_the_main_hand_empty", GiftBoxGameTests::offhandLeavesTheMainHandEmpty),
        Test("gift_full_inventory_loses_nothing", GiftBoxGameTests::fullInventoryLosesNothing),
        Test("gift_holds_what_it_promises", GiftBoxGameTests::holdsWhatItPromises),
        Test("gift_from_christmas_zombies", GiftBoxGameTests::fromChristmasZombies),
        Test("gift_is_complete", GiftBoxGameTests::isComplete),
        Test("hint_price_is_red_when_sun_is_short", HintsGameTests::priceIsRedWhenSunIsShort, structure = id("gametest/lane")),
        Test("hint_tooltip_price_is_red_when_sun_is_short", HintsGameTests::tooltipPriceIsRedWhenSunIsShort),
        Test("hint_ally_mark_follows_hypnosis", HintsGameTests::allyMarkFollowsHypnosis, maxTicks = 100),
        Test("hang_watchdog_dumps_stuck_thread", HangWatchdogGameTests::dumpsStuckThread),
        Test("hang_watchdog_quiet_while_beating", HangWatchdogGameTests::quietWhileBeating),
        Test("hang_watchdog_skips_suspension", HangWatchdogGameTests::skipsSuspension),
        Test("hang_watchdog_beat_after_waking", HangWatchdogGameTests::beatAfterWaking),
        Test("hang_watchdog_gc_pauses_count", HangWatchdogGameTests::gcPausesCount),
    )

    fun register(modBus: IEventBus) {
        modBus.addListener(RegisterEvent::class.java) { event ->
            tests.forEach { test ->
                event.register(Registries.TEST_FUNCTION, id(test.name)) { Consumer<GameTestHelper> { helper -> clearStrays(helper); test.run(helper) } }
            }
        }
        modBus.addListener(RegisterGameTestsEvent::class.java) { event ->
            tests.forEach { test ->
                val environment = event.registerEnvironment(id(test.name))
                val function = ResourceKey.create(Registries.TEST_FUNCTION, id(test.name))
                event.registerTest(id(test.name), FunctionGameTestInstance(function, TestData(environment, test.structure, test.maxTicks, 0, true)))
            }
        }
    }

    /** How far from a test's position what earlier tests left behind is removed. */
    private const val STRAY_RADIUS = 48.0

    /**
     * The GameTest server lays the tests out side by side, eight in a row, without clearing between
     * batches, and the runner clears only what is inside a test's structure. Many tests work on a strip
     * of ground beside their structure, so what they left there (diggers tunnelling off,
     * zombies knocked aside, a lawn mower) walked or drove into the next tests and was targeted
     * instead of their own mobs. On the GameTest server (`runGameTestServer`) each test starts with
     * every entity but players within [STRAY_RADIUS] removed, except inside its own structure: the
     * runner has just cleared that area and placed the structure's own entities there. A test started
     * with `/test` in a normal world leaves everything around it alone: it may be someone's base.
     */
    private fun clearStrays(helper: GameTestHelper) {
        if (helper.level.server !is GameTestServer) return
        val arena = helper.bounds
        val area = AABB(helper.absolutePos(BlockPos.ZERO)).inflate(STRAY_RADIUS)
        helper.level.getEntities(null as Entity?, area) { it !is Player && !arena.intersects(it.boundingBox) }.forEach { it.discard() }
    }

    private fun id(path: String): Identifier = Identifier.fromNamespaceAndPath(PazMain.MODID, path)
}
