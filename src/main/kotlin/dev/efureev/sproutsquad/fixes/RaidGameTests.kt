package dev.efureev.sproutsquad.fixes

import com.mojang.authlib.GameProfile
import io.netty.channel.embedded.EmbeddedChannel
import joshxviii.plantz.PazBlocks
import joshxviii.plantz.PazConfig
import joshxviii.plantz.PazEffects
import joshxviii.plantz.PazEntities
import joshxviii.plantz.ai.ZombieState
import joshxviii.plantz.block.MailboxBlock
import joshxviii.plantz.block.MailboxState
import joshxviii.plantz.block.entity.MailboxBlockEntity
import joshxviii.plantz.api.getMailboxMailQueue
import joshxviii.plantz.raid.CompletedWave
import joshxviii.plantz.raid.GardenHeroRewards
import joshxviii.plantz.raid.WaveType
import joshxviii.plantz.raid.ZombieRaid
import joshxviii.plantz.raid.ZombieRaider
import joshxviii.plantz.raid.getZombieRaids
import net.minecraft.core.BlockPos
import net.minecraft.core.SectionPos
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.NbtOps
import net.minecraft.network.Connection
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.PacketFlow
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.CommonListenerCookie
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.util.Mth
import net.minecraft.util.ProblemReporter
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.phys.AABB
import net.neoforged.fml.loading.FMLPaths
import java.nio.file.Files
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin

/** GameTests of raids, their rewards and the mail (docs/en/UPSTREAM.md). Registered in SquadGameTests. */
object RaidGameTests {
    private fun dropped(helper: GameTestHelper, pos: BlockPos, item: Item): Int =
        helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(helper.absolutePos(pos)).inflate(4.0)) { it.item.`is`(item) }
            .sumOf { it.item.count }

    private fun clearItems(helper: GameTestHelper, pos: BlockPos) =
        helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(helper.absolutePos(pos)).inflate(8.0)).forEach { it.discard() }

    /** With nobody near, the raid waits: its clock stands still, and it loads no chunks around the flag. */
    fun waitsWithNobodyNear(helper: GameTestHelper) {
        val center = helper.absolutePos(BlockPos.ZERO).offset(3_000_000, 0, 0)
        helper.assertTrue(!helper.level.isLoaded(center), "the far flag's chunk is loaded")
        val raid = ZombieRaid(center, numWaves = 1, waveTimer = ZombieRaid.FINAL_WAVE_DURATION, status = ZombieRaid.ZombieRaidStatus.ONGOING,
            waves = mutableListOf(CompletedWave(WaveType.DEFAULT)))
        repeat(40) { raid.tick(helper.level) }
        helper.assertTrue(raid.ticksActive == 0L && raid.waveTimer == ZombieRaid.FINAL_WAVE_DURATION,
            "the raid went on with nobody near (${raid.ticksActive} ticks, ${raid.waveTimer} left)")
        helper.assertTrue(!helper.level.isLoaded(center), "the raid loaded the chunk of its far flag")
        helper.assertTrue(raid.status == ZombieRaid.ZombieRaidStatus.ONGOING, "the raid ended with nobody near (${raid.status})")
        helper.succeed()
    }

    /** A player that keeps what the chat shows it. */
    private class ListeningPlayer(helper: GameTestHelper, cookie: CommonListenerCookie = CommonListenerCookie.createInitial(GameProfile(UUID.randomUUID(), "sprout_raid_test"), false)) :
        ServerPlayer(helper.level.server, helper.level, cookie.gameProfile(), cookie.clientInformation()) {
        val heard = mutableListOf<Component>()

        init {
            val connection = Connection(PacketFlow.SERVERBOUND)
            EmbeddedChannel(connection)
            // sets the player's connection; it takes no packets, a bare one refuses the mod's
            object : ServerGamePacketListenerImpl(helper.level.server, connection, this, cookie) {
                override fun send(packet: Packet<*>) {}
            }
        }

        override fun sendSystemMessage(message: Component, overlay: Boolean) { heard += message }

        fun reminders() = heard.map { it.contents }.filterIsInstance<TranslatableContents>().filter { it.key == RaidReminder.KEY }
    }

    /** Who walks away from a running raid is told where its flag is; not when the raid is over. */
    fun tellsWhoLeftWhereTheFlagIs(helper: GameTestHelper) {
        val center = helper.absolutePos(BlockPos.ZERO).offset(3_000_000, 0, 0)
        fun leave(status: ZombieRaid.ZombieRaidStatus): List<TranslatableContents> {
            val raid = ZombieRaid(center, numWaves = 2, status = status, waves = mutableListOf(CompletedWave(WaveType.DEFAULT)))
            val player = ListeningPlayer(helper)
            raid.zombieRaidEvent.addPlayer(player)
            repeat(3) { raid.checkPlayers(helper.level) } // the player is nowhere near: the raid lets go of it
            helper.assertTrue(raid.zombieRaidEvent.players.isEmpty(), "a far player is still in the raid")
            return player.reminders()
        }
        val running = leave(ZombieRaid.ZombieRaidStatus.ONGOING)
        helper.assertTrue(running.size == 1, "a player who left a running raid got ${running.size} reminders")
        val shown = Component.translatable(RaidReminder.KEY, *running.single().args).string
        helper.assertTrue(listOf(center.x, center.y, center.z).all { it.toString() in shown }, "the reminder does not name the flag's place $center: $shown")
        val won = leave(ZombieRaid.ZombieRaidStatus.VICTORY)
        helper.assertTrue(won.isEmpty(), "a raid that is won calls its players back")
        helper.succeed()
    }

    /** Who died or was in another dimension is told once back in the raid's level and far from it, and not over and over. */
    fun tellsWhoComesBackFarAway(helper: GameTestHelper) {
        val reminder = RaidReminder(helper.absolutePos(BlockPos.ZERO))
        val died = ListeningPlayer(helper).apply { health = 0f }
        val start = helper.level.gameTime
        var online: ServerPlayer? = died
        var near = false
        fun check(after: Long) = reminder.check(helper.level, start + after, { online }, { near })

        reminder.left(helper.level, died)
        check(0)
        helper.assertTrue(died.reminders().isEmpty(), "a dead player was told on the death screen")
        online = null
        check(20)
        val respawned = ListeningPlayer(helper).apply { uuid = died.uuid }
        online = respawned
        check(40)
        check(60)
        helper.assertTrue(respawned.reminders().size == 1, "a respawned player got ${respawned.reminders().size} reminders")

        // back and forth over the edge of the raid
        repeat(5) { reminder.left(helper.level, respawned) }
        helper.assertTrue(respawned.reminders().size == 1, "a player at the edge of the raid got ${respawned.reminders().size} reminders at once")
        respawned.health = 0f
        reminder.left(helper.level, respawned)
        respawned.health = 20f
        check(80L + RaidReminder.QUIET_TICKS)
        helper.assertTrue(respawned.reminders().size == 2, "no reminder after a while")

        near = true
        val neighbour = ListeningPlayer(helper).apply { health = 0f }
        online = neighbour
        reminder.left(helper.level, neighbour)
        neighbour.health = 20f
        check(200)
        helper.assertTrue(neighbour.reminders().isEmpty(), "a player who respawned next to the flag was sent to it")
        helper.succeed()
    }

    /**
     * Raiders in unloaded chunks are part of the saved raid, in the moment they unload and later while the raid waits:
     * without them the wave counted as beaten when the world was opened again.
     */
    fun unloadedRaidersAreSaved(helper: GameTestHelper) {
        val level = helper.level
        val center = helper.absolutePos(BlockPos.ZERO).offset(3_000_000, 0, 0)
        val raid = ZombieRaid(center, numWaves = 2, waveTimer = ZombieRaid.WAVE_DURATION, status = ZombieRaid.ZombieRaidStatus.ONGOING,
            waves = mutableListOf(CompletedWave(WaveType.DEFAULT)), startedBy = UUID.randomUUID())
        fun reloaded(): ZombieRaid {
            val codec = ZombieRaid.MAP_CODEC.codec()
            return codec.parse(NbtOps.INSTANCE, codec.encodeStart(NbtOps.INSTANCE, raid).orThrow).orThrow
        }
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(0, 1, 0))
        helper.assertTrue(raid.joinRaid(level, zombie), "the zombie does not join the raid")
        zombie.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK)
        helper.assertTrue(reloaded().let { it.hasRaider(zombie.uuid) && it.getAliveRaiders() == 1 }, "a raider unloaded a moment ago is not saved")
        // the raid looks after its raiders once in 20 ticks of the level
        helper.startSequence()
            .thenExecuteFor(25) { raid.tick(level) }
            .thenExecute {
                helper.assertTrue(raid.hasRaider(zombie.uuid) && raid.getAliveRaiders() == 1, "a waiting raid forgot its unloaded raider")
                helper.assertTrue(reloaded().let { it.hasRaider(zombie.uuid) && it.getAliveRaiders() == 1 }, "the unloaded raider of a waiting raid is not saved")
            }
            .thenSucceed()
    }

    /** A flag with no ground around at its height (a sky island): the raid is called off instead of never sending a wave. */
    fun calledOffWithoutGround(helper: GameTestHelper) {
        val level = helper.level
        val center = helper.absolutePos(BlockPos(0, 150, 0))
        // every chunk a wave may come from (a circle may cut off less than a block of a chunk's corner, so in steps of a
        // hundredth of a block); the runner lets go of forced chunks after the test
        val steps = 60_000
        val chunks = (0 until steps).map {
            val angle = Math.PI * 2 * it / steps
            SectionPos.blockToSectionCoord(center.x + Mth.floor(cos(angle) * ZombieRaid.SPAWN_DISTANCE)) to
                SectionPos.blockToSectionCoord(center.z + Mth.floor(sin(angle) * ZombieRaid.SPAWN_DISTANCE))
        }.distinct()
        chunks.forEach { (x, z) -> level.setChunkForced(x, z, true) }
        // loaded here and now, with the two chunks around each that a ticking one needs: test ticks run as fast as they can,
        // so waiting for the background threads in ticks ran out of them on a busy computer
        chunks.flatMap { (x, z) -> (-2..2).flatMap { dx -> (-2..2).map { dz -> x + dx to z + dz } } }.distinct().forEach { (x, z) -> level.getChunk(x, z) }
        helper.startSequence()
            .thenWaitUntil {
                helper.assertTrue(chunks.all { (x, z) -> level.isPositionEntityTicking(BlockPos(x * 16, center.y, z * 16)) }, "the land around is not loaded yet")
            }
            .thenExecute {
                level.setBlockAndUpdate(center, PazBlocks.PLANTZ_FLAG_BLOCK.defaultBlockState())
                try {
                    val sky = ZombieRaid(center, numWaves = 2)
                    repeat(ZombieRaid.PRE_RAID_TICKS * 5) { sky.tick(level) }
                    helper.assertTrue(sky.isStopped(), "a raid no wave can reach still runs (${sky.status}, ${sky.currentWaveNumber()} waves)")
                    // a raid that lost its ground after a wave ends too
                    val later = ZombieRaid(center, numWaves = 3, status = ZombieRaid.ZombieRaidStatus.ONGOING, waves = mutableListOf(CompletedWave(WaveType.DEFAULT)))
                    repeat(ZombieRaid.PRE_RAID_TICKS * 5) { later.tick(level) }
                    helper.assertTrue(later.isStopped(), "a raid its next wave cannot reach still runs (${later.status}, ${later.currentWaveNumber()} waves)")
                    // a strip of ground five blocks wide is enough
                    val strip = center.offset(ZombieRaid.SPAWN_DISTANCE, 0, 0).let { BlockPos.betweenClosed(it.offset(-3, 0, -2), it.offset(3, 0, 2)).map(BlockPos::immutable) }
                    strip.forEach { level.setBlockAndUpdate(it, Blocks.STONE.defaultBlockState()) }
                    val calledOff = try {
                        (1..10).count { ZombieRaid(center, numWaves = 2).run { tick(level); isStopped() } }
                    } finally {
                        strip.forEach { level.setBlockAndUpdate(it, Blocks.AIR.defaultBlockState()) }
                    }
                    helper.assertTrue(calledOff == 0, "$calledOff of 10 raids with a strip of ground were called off")
                } finally {
                    level.setBlockAndUpdate(center, Blocks.AIR.defaultBlockState())
                }
            }
            .thenSucceed()
    }

    /** A raider whose raid is over (it was in an unloaded chunk) leaves; a zombie that is no raider stays. */
    fun orphanRaiderLeaves(helper: GameTestHelper) {
        val orphan = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(0, 1, 0))
        val other = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(0, 1, 2))
        (orphan as ZombieRaider).`plantz$setIsFromRaid`(true)
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(orphan.isRemoved, "a raider of no raid stays") }
            .thenExecute {
                helper.assertTrue(!other.isRemoved, "a zombie of no raid left too")
                other.discard()
            }
            .thenSucceed()
    }

    /** A raider the raid knows stays. */
    fun knownRaiderStays(helper: GameTestHelper) {
        val level = helper.level
        val raider = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(0, 1, 0))
        // its flag is far off, so the raid waits and is not decided during the test
        val raid = ZombieRaid(helper.absolutePos(BlockPos.ZERO).offset(3_000_000, 0, 0), numWaves = 2, status = ZombieRaid.ZombieRaidStatus.ONGOING)
        val raids = level.getZombieRaids().zombieRaidMap
        val raidId = -7
        raid.joinRaid(level, raider)
        raids.put(raidId, raid)
        helper.onFinish { raids.remove(raidId) }
        helper.startSequence()
            .thenIdle(130)
            .thenExecute {
                helper.assertTrue(!raider.isRemoved, "a raider of a running raid left")
                raider.discard()
            }
            .thenSucceed()
    }

    /** A raider that joined but never made it into the level does not keep the wave from ending. */
    fun raiderOutsideLevelForgotten(helper: GameTestHelper) {
        val level = helper.level
        val pos = BlockPos(0, 2, 0)
        helper.setBlock(pos.below(), Blocks.STONE)
        helper.setBlock(pos, PazBlocks.PLANTZ_FLAG_BLOCK)
        try {
            val raid = ZombieRaid(helper.absolutePos(pos), numWaves = 5, status = ZombieRaid.ZombieRaidStatus.ONGOING, waveTimer = 1000,
                waves = mutableListOf(CompletedWave(WaveType.DEFAULT)))
            val ghost = PazEntities.BROWN_COAT.create(level, EntitySpawnReason.COMMAND)!!
            ghost.snapTo(helper.absoluteVec(net.minecraft.world.phys.Vec3(0.5, 2.0, 1.5)), 0f, 0f)
            raid.joinRaid(level, ghost)
            helper.assertTrue(raid.getAliveRaiders() == 1, "the raider did not join")
            repeat(21) { raid.tick(level) }
            helper.assertTrue(raid.getAliveRaiders() == 0, "the raid still waits for a raider that is not in the level")
            raid.stop(level)
        } finally {
            helper.setBlock(pos, Blocks.AIR)
            helper.setBlock(pos.below(), Blocks.AIR)
        }
        helper.succeed()
    }

    /** A zombie that leaves (end of a raid, a Grave Digger done digging) drops what it picked up, not its own gear. */
    fun leavingZombieDropsPickedUpGear(helper: GameTestHelper) {
        val pos = BlockPos(0, 1, 0)
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, pos)
        zombie.setItemSlot(EquipmentSlot.MAINHAND, ItemStack(Items.DIAMOND_SWORD))
        zombie.setGuaranteedDrop(EquipmentSlot.MAINHAND) // as Mob does for an item it picks up
        zombie.setItemSlot(EquipmentSlot.HEAD, ItemStack(Items.BUCKET))
        zombie.state = ZombieState.RETREATING
        helper.onFinish { clearItems(helper, pos) }
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(zombie.isRemoved, "the zombie does not leave") }
            .thenExecute {
                helper.assertTrue(dropped(helper, pos, Items.DIAMOND_SWORD) == 1, "the picked up sword is gone with the zombie")
                helper.assertTrue(dropped(helper, pos, Items.BUCKET) == 0, "the zombie dropped its own bucket")
            }
            .thenSucceed()
    }

    /** A raider unloaded with its chunk keeps its gear in the saved copy: the end of the raid does not drop it as well. */
    fun unloadedZombieDropsNothing(helper: GameTestHelper) {
        val pos = BlockPos(0, 1, 0)
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, pos)
        zombie.setItemSlot(EquipmentSlot.MAINHAND, ItemStack(Items.DIAMOND_SWORD))
        zombie.setGuaranteedDrop(EquipmentSlot.MAINHAND)
        zombie.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK)
        zombie.vanish(helper.level)
        val swords = dropped(helper, pos, Items.DIAMOND_SWORD)
        clearItems(helper, pos)
        helper.assertTrue(swords == 0, "an unloaded zombie dropped its picked up sword")
        helper.succeed()
    }

    private fun placeMailbox(helper: GameTestHelper, pos: BlockPos): MailboxBlockEntity {
        helper.setBlock(pos.below(), Blocks.STONE)
        helper.setBlock(pos, PazBlocks.MAILBOX)
        return helper.getBlockEntity(pos, MailboxBlockEntity::class.java)
    }

    private fun removeMailbox(helper: GameTestHelper, pos: BlockPos) {
        helper.setBlock(pos, Blocks.AIR)
        helper.setBlock(pos.below(), Blocks.AIR)
        clearItems(helper, pos)
    }

    private fun tickMailbox(helper: GameTestHelper, pos: BlockPos, mailbox: MailboxBlockEntity, ticks: Int) = repeat(ticks) {
        MailboxBlockEntity.tick(helper.level, helper.absolutePos(pos), helper.getBlockState(pos), mailbox)
    }

    private fun withPlayer(helper: GameTestHelper, test: (ServerPlayer) -> Unit) {
        // not GameTestHelper.makeMockServerPlayerInLevel: joining sends the mod's config, which its bare connection refuses
        val server = helper.level.server
        val cookie = CommonListenerCookie.createInitial(GameProfile(UUID.randomUUID(), "sprout_hero_test"), false)
        val player = ServerPlayer(server, helper.level, cookie.gameProfile(), cookie.clientInformation())
        val connection = Connection(PacketFlow.SERVERBOUND)
        EmbeddedChannel(connection)
        ServerGamePacketListenerImpl(server, connection, player, cookie) // sets the player's connection
        test(player)
    }

    /** Hero rewards taken from a mailbox with mail in it: the mail is still shown and can be taken after them. */
    fun mailStaysAfterHeroRewards(helper: GameTestHelper) {
        val pos = BlockPos(0, 2, 0)
        val mailbox = placeMailbox(helper, pos)
        try {
            withPlayer(helper) { player ->
                mailbox.setItem(0, ItemStack(Items.DIAMOND))
                helper.assertTrue(helper.getBlockState(pos).getValue(MailboxBlock.STATE) == MailboxState.HAS_MAIL, "the mailbox does not show its mail")
                GardenHeroRewards.setPlayerRewards(player, listOf(CompletedWave(WaveType.DEFAULT)))
                helper.assertTrue(mailbox.tryToGetMail(player), "the hero got no rewards")
                tickMailbox(helper, pos, mailbox, MailboxBlockEntity.HERO_MAIL_EJECT_DELAY + 2)
                val state = helper.getBlockState(pos).getValue(MailboxBlock.STATE)
                helper.assertTrue(state == MailboxState.HAS_MAIL, "with mail in it the mailbox is $state")
                helper.assertTrue(mailbox.tryToGetMail(player) && mailbox.isEmpty, "the mail cannot be taken")
            }
        } finally {
            removeMailbox(helper, pos)
        }
        helper.succeed()
    }

    /**
     * Mail that comes while a hero's rewards are thrown out, and is taken at once, does not leave rewards behind in the
     * mailbox; and one saved with such rewards throws them out. Rewards left in it kept every later hero away.
     */
    fun mailDoesNotCutHeroRewardsShort(helper: GameTestHelper) {
        val pos = BlockPos(0, 2, 0)
        val mailbox = placeMailbox(helper, pos)
        fun rewardsLeft() = mailbox.saveWithoutMetadata(helper.level.registryAccess()).contains("HeroMail")
        try {
            withPlayer(helper) { player ->
                GardenHeroRewards.setPlayerRewards(player, List(5) { CompletedWave(WaveType.DEFAULT) })
                helper.assertTrue(mailbox.tryToGetMail(player), "the hero got no rewards")
                tickMailbox(helper, pos, mailbox, 5)
                mailbox.setItem(0, ItemStack(Items.SPONGE))
                mailbox.updateMailboxState(MailboxState.HAS_MAIL)
                helper.assertTrue(mailbox.tryToGetMail(player) && dropped(helper, pos, Items.SPONGE) == 1, "the mail cannot be taken")
                tickMailbox(helper, pos, mailbox, MailboxBlockEntity.HERO_MAIL_EJECT_DELAY)
                helper.assertTrue(!rewardsLeft(), "rewards stay in the mailbox after mail was taken in between")

                GardenHeroRewards.setPlayerRewards(player, List(5) { CompletedWave(WaveType.DEFAULT) })
                helper.assertTrue(mailbox.tryToGetMail(player) && rewardsLeft(), "the second hero got no rewards")
                val saved = mailbox.saveWithoutMetadata(helper.level.registryAccess()).apply { putInt("EjectTimer", 0) }
                mailbox.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.level.registryAccess(), saved))
                tickMailbox(helper, pos, mailbox, 200)
                helper.assertTrue(!rewardsLeft(), "rewards of a mailbox saved without a timer stay in it")
            }
        } finally {
            removeMailbox(helper, pos)
        }
        helper.succeed()
    }

    /** A mailbox saved while stuck (EJECTING, nothing to eject) shows its mail again. */
    fun stuckMailboxHeals(helper: GameTestHelper) {
        val pos = BlockPos(0, 2, 0)
        val mailbox = placeMailbox(helper, pos)
        try {
            mailbox.setItem(0, ItemStack(Items.DIAMOND))
            helper.setBlock(pos, helper.getBlockState(pos).setValue(MailboxBlock.STATE, MailboxState.EJECTING))
            tickMailbox(helper, pos, mailbox, 101)
            val state = helper.getBlockState(pos).getValue(MailboxBlock.STATE)
            helper.assertTrue(state == MailboxState.HAS_MAIL, "a stuck mailbox with mail stays $state")
        } finally {
            removeMailbox(helper, pos)
        }
        helper.succeed()
    }

    /** A removed mailbox drops the mail queued for it and the hero rewards still to come. */
    fun removedMailboxDropsWhatIsWaiting(helper: GameTestHelper) {
        val pos = BlockPos(0, 2, 0)
        val absolute = helper.absolutePos(pos)
        val mailbox = placeMailbox(helper, pos)
        try {
            withPlayer(helper) { player ->
                // not an item the rewards may hold too
                helper.level.getMailboxMailQueue().queue(absolute, ItemStack(Items.SPONGE, 3))
                GardenHeroRewards.setPlayerRewards(player, List(3) { CompletedWave(WaveType.DEFAULT) })
                mailbox.tryToGetMail(player)
                clearItems(helper, pos)
                helper.setBlock(pos, Blocks.AIR)
                helper.assertTrue(dropped(helper, pos, Items.SPONGE) == 3, "the queued mail is gone with the mailbox")
                val rewards = helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(absolute).inflate(4.0)) { !it.item.`is`(Items.SPONGE) && !it.item.`is`(PazBlocks.MAILBOX.asItem()) }
                helper.assertTrue(rewards.isNotEmpty(), "the hero rewards are gone with the mailbox")
                helper.assertTrue(!helper.level.getMailboxMailQueue().discardFor(absolute), "mail stays queued for a mailbox that is gone")
            }
        } finally {
            helper.level.getMailboxMailQueue().discardFor(absolute)
            removeMailbox(helper, pos)
        }
        helper.succeed()
    }

    /** A second victory adds its rewards to those not collected yet, each with its place in its own raid. */
    fun heroRewardsAddUp(helper: GameTestHelper) {
        withPlayer(helper) { player ->
            fun waiting() = (player as GardenHeroRewards).`plantz$getWaveList`()
            GardenHeroRewards.setPlayerRewards(player, List(3) { CompletedWave(WaveType.DEFAULT) })
            GardenHeroRewards.setPlayerRewards(player, List(2) { CompletedWave(WaveType.WINTER_WONDERLAND) })
            helper.assertTrue(waiting().size == 5, "${waiting().size} rewards wait after raids of 3 and 2 waves")
            val places = waiting().map { CompletedWave.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, it).orThrow.asJsonObject["index"]?.asInt }
            helper.assertTrue(places == listOf(0, 1, 2, 0, 1), "places of the waves in their raids: $places")
            helper.assertTrue(player.getEffect(PazEffects.GARDEN_HERO)?.amplifier == 4, "the effect shows ${player.getEffect(PazEffects.GARDEN_HERO)?.amplifier}")
            player.removeAllEffects()
            GardenHeroRewards.setPlayerRewards(player, listOf(CompletedWave(WaveType.DEFAULT)))
            helper.assertTrue(waiting().size == 1, "rewards of an effect that ran out came back")
        }
        helper.succeed()
    }

    /** A server.json that cannot be read is kept as server.json.broken before the defaults replace it. */
    fun brokenConfigKept(helper: GameTestHelper) {
        val path = FMLPaths.CONFIGDIR.get().resolve(PazConfig.SERVER_CONFIG_PATH)
        val backup = path.resolveSibling("${path.fileName}.broken")
        val original = Files.readString(path)
        val earlier = if (Files.exists(backup)) Files.readString(backup) else null
        val typo = "{ \"coopPlanting\": false,, \"sunCosts\": {} }"
        try {
            Files.writeString(path, typo)
            PazConfig.load()
            PazConfig.saveServer()
            helper.assertTrue(Files.exists(backup) && Files.readString(backup) == typo, "the broken config is lost")
        } finally {
            Files.writeString(path, original)
            if (earlier != null) Files.writeString(backup, earlier) else Files.deleteIfExists(backup)
            PazConfig.load()
        }
        helper.succeed()
    }
}
