package dev.efureev.sproutsquad.fixes

import dev.efureev.sproutsquad.registry.SquadEntities
import joshxviii.plantz.PazConfig
import joshxviii.plantz.PazDamageTypes
import joshxviii.plantz.PazEffects
import joshxviii.plantz.PazEntities
import joshxviii.plantz.PazItems
import joshxviii.plantz.ai.goal.BeamAttackGoal
import joshxviii.plantz.ai.goal.SummonMinionsGoal
import joshxviii.plantz.ai.pathfinding.PazFlyingPathNavigation
import joshxviii.plantz.entity.plant.PacketInteractionResult
import joshxviii.plantz.entity.plant.Plant
import joshxviii.plantz.entity.plant.processSeedPacketInteraction
import joshxviii.plantz.entity.projectile.Pea
import joshxviii.plantz.entity.projectile.PeaFire
import joshxviii.plantz.entity.zombie.BrownCoatVariant
import joshxviii.plantz.entity.zombie.PazZombie
import joshxviii.plantz.item.SeedPacketItem
import net.minecraft.core.BlockPos
import net.minecraft.core.UUIDUtil
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.ProblemReporter
import net.minecraft.world.Difficulty
import net.minecraft.world.DifficultyInstance
import net.minecraft.world.InteractionHand
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.SpawnPlacements
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.monster.zombie.Zombie
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.level.storage.TagValueOutput
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.EntityHitResult
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** GameTests of how zombies and plants fight (docs/en/UPSTREAM.md). Registered in SquadGameTests. */
object FighterGameTests {
    private fun discardMobs(helper: GameTestHelper, radius: Double = 12.0) =
        helper.level.getEntitiesOfClass(Entity::class.java, AABB(helper.absolutePos(BlockPos.ZERO)).inflate(radius)) { it !is Player }.forEach { it.discard() }

    // region zombies

    /** Raid zombies and summoned ones that are never leaders have no leader bonus, like those that spawn. */
    fun raidZombiesGetNoLeaderBonus(helper: GameTestHelper) {
        val calm = DifficultyInstance(Difficulty.PEACEFUL, 0L, 0L, 0f) // no new bonus rolled
        fun bonusKept(type: EntityType<out Zombie>, reason: EntitySpawnReason): Boolean {
            val zombie = type.create(helper.level, EntitySpawnReason.COMMAND)!!
            zombie.snapTo(helper.absolutePos(BlockPos(0, 1, 0)), 0f, 0f)
            zombie.getAttribute(Attributes.MAX_HEALTH)!!.addPermanentModifier(
                AttributeModifier(PazZombie.LEADER_MODIFIER_ID, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL))
            zombie.finalizeSpawn(helper.level, calm, reason, null)
            val kept = PazZombie.isBornLeader(zombie)
            zombie.discard()
            return kept
        }
        for (reason in listOf(EntitySpawnReason.EVENT, EntitySpawnReason.REINFORCEMENT)) {
            for (type in listOf(PazEntities.ALL_STAR, PazEntities.GARGANTUAR, PazEntities.SUPER_BRAINZ)) {
                helper.assertTrue(!bonusKept(type, reason), "$type spawned as $reason kept vanilla's leader bonus")
            }
            helper.assertTrue(bonusKept(EntityTypes.ZOMBIE_VILLAGER, reason), "a zombie villager spawned as $reason lost vanilla's leader bonus")
        }
        discardMobs(helper)
        helper.succeed()
    }

    /** A boss that is hit brings no second boss (the Robo-Zombie on dark ground: StructuresGameTests.roboJunkyard). */
    fun bossesAreNoReinforcement(helper: GameTestHelper) {
        val pos = helper.absolutePos(BlockPos(0, 40, 0)) // in the air
        val called = listOf(PazEntities.GARGANTUAR, PazEntities.SUPER_BRAINZ, PazEntities.ELECTRIC_SLIDE, PazEntities.BARON_VON_BATS,
            PazEntities.ROBO_ZOMBIE, PazEntities.PIRATE_CAPTAIN, PazEntities.PIRATE_CAPTAIN_GHOST).filter {
            SpawnPlacements.isSpawnPositionOk(it, helper.level, pos) &&
                SpawnPlacements.checkSpawnRules(it, helper.level, EntitySpawnReason.REINFORCEMENT, pos, helper.level.random)
        }
        helper.assertTrue(called.isEmpty(), "may come as a reinforcement in the air: $called")
        helper.succeed()
    }

    /** Minions that are gone from the level leave the summoner's list, which holds at most three. */
    fun goneMinionsForgotten(helper: GameTestHelper) {
        val summoner = helper.spawnWithNoFreeWill(PazEntities.DISCO_ZOMBIE, BlockPos(0, 1, 0))
        val living = helper.spawnWithNoFreeWill(PazEntities.BACKUP_DANCER, BlockPos(2, 1, 0))
        val tracked = mutableSetOf(UUID.randomUUID(), UUID.randomUUID(), living.uuid)
        val goal = SummonMinionsGoal(summoner, PazEntities.BACKUP_DANCER, { tracked }, { false }, {})
        SummonMinionsGoal::class.java.getDeclaredMethod("updateTrackedMinions", ServerLevel::class.java)
            .apply { isAccessible = true }.invoke(goal, helper.level)
        helper.assertTrue(tracked == setOf(living.uuid), "tracked minions: ${tracked.size}, one is alive")
        discardMobs(helper)
        helper.succeed()
    }

    /** Whoever calls minions keeps a list of them, so that no more than three are around: all that came are on it. */
    fun summonersKnowTheirMinions(helper: GameTestHelper) {
        val lists = mapOf(PazEntities.DISCO_ZOMBIE to "tracked_backup", PazEntities.BARON_VON_BATS to "tracked_vampire_browncoats",
            SquadEntities.SCARECROW_LORD.get() to "sproutsquad:crows")
        val victim = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, BlockPos(6, 1, 6))
        for ((type, list) in lists) {
            val summoner = helper.spawn(type, BlockPos(3, 1, 3)) as PazZombie
            summoner.target = victim
            val goal = summoner.goalSelector.availableGoals.map { it.goal }.filterIsInstance<SummonMinionsGoal>().single()
            SummonMinionsGoal::class.java.getDeclaredMethod("summonMinions").apply { isAccessible = true }.invoke(goal)
            val minions = helper.level.getEntitiesOfClass(PazZombie::class.java, helper.bounds.inflate(4.0)) { it !== summoner }
            val saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.level.registryAccess())
            summoner.saveWithoutId(saved)
            val known = TagValueInput.create(ProblemReporter.DISCARDING, helper.level.registryAccess(), saved.buildResult())
                .read(list, UUIDUtil.CODEC_SET).orElse(emptySet())
            helper.assertTrue(minions.isNotEmpty(), "$type calls nobody")
            helper.assertTrue(known == minions.map { it.uuid }.toSet(), "$type called ${minions.size}, but knows of ${known.size}")
            minions.forEach { it.discard() }
            summoner.discard()
        }
        discardMobs(helper)
        helper.succeed()
    }

    /** A call that was cut off (the summoner could not move in the middle of it) is not the last one. */
    fun summoningAfterInterruption(helper: GameTestHelper) {
        val summoner = helper.spawn(PazEntities.DISCO_ZOMBIE, BlockPos(3, 1, 3))
        summoner.target = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, BlockPos(6, 1, 6))
        val dancers = mutableSetOf<UUID>()
        var calls = 0
        var calling = false
        val goal = SummonMinionsGoal(summoner, PazEntities.BACKUP_DANCER, { dancers }, { calling }, { calls++; calling = true })
        repeat(70) { if (!calling) goal.tick() }
        helper.assertTrue(calls == 1, "$calls calls at first")
        repeat(3) { goal.tick() }
        calling = false
        repeat(5) { if (!calling) goal.tick() }
        helper.assertTrue(calls == 2 && calling, "cut off once, the summoner never calls again")
        repeat(5) { goal.tick() }
        helper.assertTrue(dancers.isEmpty(), "the second call is over before it has begun")
        repeat(10) { goal.tick() }
        helper.assertTrue(dancers.isNotEmpty(), "the second call brings nobody")
        discardMobs(helper)
        helper.succeed()
    }

    /** A saved ghost still flies through walls after loading. */
    fun loadedGhostPassesWalls(helper: GameTestHelper) {
        val ghost = helper.spawnWithNoFreeWill(PazEntities.PIRATE_CAPTAIN_GHOST, BlockPos(0, 2, 0))
        ghost.finalizeSpawn(helper.level, helper.level.getCurrentDifficultyAt(ghost.blockPosition()), EntitySpawnReason.COMMAND, null)
        val saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.level.registryAccess())
        ghost.saveWithoutId(saved)
        val loaded = PazEntities.PIRATE_CAPTAIN_GHOST.create(helper.level, EntitySpawnReason.LOAD)!!
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.level.registryAccess(), saved.buildResult()))
        fun passes(mob: net.minecraft.world.entity.Mob) = (mob.navigation as? PazFlyingPathNavigation)?.passThroughBlocks == true
        helper.assertTrue(passes(ghost), "a new ghost goes around walls")
        helper.assertTrue(passes(loaded), "a loaded ghost goes around walls")
        discardMobs(helper)
        helper.succeed()
    }

    /** Browncoats that spawn with balloons may be Balloon Zombies; the biome's variant replaced that look each time. */
    fun balloonBrowncoatsSpawn(helper: GameTestHelper) {
        val level = helper.level
        val pos = helper.absolutePos(BlockPos(0, 1, 0)).atY(level.seaLevel + 3)
        val calm = DifficultyInstance(Difficulty.PEACEFUL, 0L, 0L, 0f)
        // 2 % come with balloons, a third of those as Balloon Zombies: none in 3000 happens once in 400 million runs
        val found = (1..3000).any {
            val zombie = PazEntities.BROWN_COAT.create(level, EntitySpawnReason.COMMAND)!!
            zombie.snapTo(pos, 0f, 0f)
            zombie.finalizeSpawn(level, calm, EntitySpawnReason.SPAWNER, null)
            (zombie.variant == BrownCoatVariant.BALLOON).also { zombie.discard() }
        }
        level.getEntitiesOfClass(Entity::class.java, AABB(pos).inflate(8.0)) { it !is Player }.forEach { it.discard() }
        helper.assertTrue(found, "no Balloon Zombie among 3000 Browncoats")
        helper.succeed()
    }

    /** A Gargantuar throws its Imp from its side, also while it turns. */
    fun impThrownFromTheSide(helper: GameTestHelper) {
        val gargantuar = helper.spawnWithNoFreeWill(PazEntities.GARGANTUAR, BlockPos(0, 1, 0))
        gargantuar.xRotO = 0f
        gargantuar.xRot = 5f
        gargantuar.yRotO = 80f
        gargantuar.yRot = 90f
        gargantuar.yBodyRot = 90f
        val goalClass = Class.forName("joshxviii.plantz.entity.zombie.Gargantuar\$ThrowImpGoal")
        val goal = goalClass.declaredConstructors.first { it.parameterCount == 1 }.apply { isAccessible = true }.newInstance(gargantuar)
        goalClass.getDeclaredMethod("throwImp").apply { isAccessible = true }.invoke(goal)
        val imp = helper.level.getEntitiesOfClass(joshxviii.plantz.entity.zombie.Imp::class.java, gargantuar.boundingBox.inflate(8.0)).firstOrNull()
        helper.assertTrue(imp != null, "no Imp was thrown")
        val yaw = Math.toRadians(125.0)
        val x = gargantuar.x - sin(yaw) * 2.4
        val z = gargantuar.z + cos(yaw) * 2.4
        val at = imp!!.position()
        discardMobs(helper)
        helper.assertTrue(abs(at.x - x) < 0.1 && abs(at.z - z) < 0.1 && abs(at.y - gargantuar.y - 2.5) < 0.1,
            "the Imp starts at ${at.subtract(gargantuar.position())} from the Gargantuar")
        helper.succeed()
    }

    /** A Grave Digger summoned without the usual spawn setup (`/summon` with NBT) still has graves to dig. */
    fun summonedGraveDiggerStays(helper: GameTestHelper) {
        val digger = PazEntities.GRAVE_DIGGER.create(helper.level, EntitySpawnReason.COMMAND)!!
        digger.snapTo(helper.absolutePos(BlockPos(0, 1, 0)), 0f, 0f)
        digger.isNoAi = true
        helper.level.addFreshEntity(digger)
        helper.startSequence()
            .thenIdle(110)
            .thenExecute {
                val graves = digger.maxGraves
                val gone = digger.isRemoved
                digger.discard()
                helper.assertTrue(!gone, "the summoned Grave Digger left without digging")
                helper.assertTrue(graves in 2..5, "it has $graves graves to dig")
            }
            .thenSucceed()
    }

    // endregion
    // region plants

    /** Plants do not aim at a hypnotized zombie, and their shots pass it. */
    fun plantsSpareHypnotized(helper: GameTestHelper) {
        val shooter = helper.spawnWithNoFreeWill(PazEntities.PEA_SHOOTER, BlockPos(0, 1, 0))
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(2, 1, 0))
        val hypnotized = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(0, 1, 2))
        hypnotized.addEffect(MobEffectInstance(PazEffects.HYPNOTIZE, 600))
        val pea = Pea(helper.level, shooter)
        fun hits(entity: Entity) = pea.javaClass.superclass.getDeclaredMethod("canHitEntity", Entity::class.java)
            .apply { isAccessible = true }.invoke(pea, entity) as Boolean
        try {
            helper.assertTrue(shooter.canAttack(zombie) && hits(zombie), "a Peashooter does not fight a zombie")
            helper.assertTrue(!shooter.canAttack(hypnotized), "a Peashooter aims at a hypnotized zombie")
            helper.assertTrue(!hits(hypnotized), "a pea hits a hypnotized zombie")
            val machine = helper.spawnWithNoFreeWill(PazEntities.ZOMBIE_TURRET, BlockPos(2, 1, 2))
            helper.assertTrue(shooter.canAttack(machine), "a Peashooter does not fight a hostile machine")
            machine.setData(dev.efureev.sproutsquad.registry.SquadAttachments.PLAYER_MACHINE, true)
            helper.assertTrue(!shooter.canAttack(machine), "a Peashooter fights a player's machine")
        } finally {
            discardMobs(helper)
        }
        helper.succeed()
    }

    private fun lane(helper: GameTestHelper, roof: Boolean) {
        for (x in 0..14) for (z in 0..2) {
            helper.setBlock(BlockPos(x, -1, z), Blocks.GRASS_BLOCK)
            // the test structure is closed on top; the pults throw in a high arc
            for (y in 0..14) helper.setBlock(BlockPos(x, y, z), if (y == 5 && roof) Blocks.GLASS else Blocks.AIR)
        }
        for (y in 0..1) for (z in 0..2) helper.setBlock(BlockPos(5, y, z), Blocks.STONE)
    }

    /** Under the open sky a pult hits a zombie behind a wall. */
    fun pultsThrowOverWalls(helper: GameTestHelper) {
        lane(helper, roof = false)
        val pult = helper.spawn(PazEntities.CABBAGE_PULT, BlockPos(1, 0, 1))
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(10, 0, 1))
        val health = zombie.health
        helper.onFinish { discardMobs(helper, 24.0) }
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(pult.target === zombie, "the pult does not aim at the zombie behind the wall") }
            .thenWaitUntil { helper.assertTrue(zombie.health < health, "no cabbage hit the zombie behind the wall") }
            .thenSucceed()
    }

    /** Under a roof (glass: light passes, a cabbage does not) a high arc has no room: there a pult aims only at what it sees. */
    fun pultsUnderRoofNeedSight(helper: GameTestHelper) {
        lane(helper, roof = true)
        val pult = helper.spawn(PazEntities.CABBAGE_PULT, BlockPos(1, 0, 1))
        helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(10, 0, 1))
        helper.onFinish { discardMobs(helper, 24.0); lane(helper, roof = false) }
        helper.startSequence()
            .thenExecuteFor(80) { helper.assertTrue(pult.target == null, "the pult aims through a wall under a roof") }
            .thenExecute { for (y in 0..1) for (z in 0..2) helper.setBlock(BlockPos(5, y, z), Blocks.AIR) }
            .thenWaitUntil { helper.assertTrue(pult.target != null, "the pult does not aim at a zombie it sees") }
            .thenSucceed()
    }

    /** A target that goes under a roof out of the pult's sight is let go: the cabbages only hit the roof. */
    fun pultsLetGoOfCoveredTargets(helper: GameTestHelper) {
        lane(helper, roof = false)
        val pult = helper.spawn(PazEntities.CABBAGE_PULT, BlockPos(1, 0, 1))
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(10, 0, 1))
        zombie.getAttribute(Attributes.MAX_HEALTH)!!.baseValue = 1000.0 // it has to outlive the cabbages
        zombie.health = 1000f
        helper.onFinish { discardMobs(helper, 24.0); lane(helper, roof = false) }
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(pult.target === zombie, "the pult does not aim at the zombie behind the wall") }
            .thenExecute { for (x in 9..11) for (z in 0..2) helper.setBlock(BlockPos(x, 3, z), Blocks.STONE) }
            .thenWaitUntil { helper.assertTrue(pult.target == null, "the pult still aims at a zombie under a roof behind a wall") }
            .thenSucceed()
    }

    /** A plant's beam goes through all monsters in line, passes bystanders, and the kill is the plant's. */
    fun beamHitsOnlyMonsters(helper: GameTestHelper) {
        val shroom = helper.spawnWithNoFreeWill(PazEntities.FUME_SHROOM, BlockPos(0, 1, 0))
        val cow = helper.spawnWithNoFreeWill(EntityTypes.COW, BlockPos(2, 1, 0))
        val near = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(3, 1, 0))
        val target = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(5, 1, 0))
        try {
            shroom.target = target
            BeamAttackGoal(shroom, beamRange = 8.0, beamWidth = 2.0, damageType = PazDamageTypes.PLANT_FUME).doAction()
            helper.assertTrue(target.health < target.maxHealth && near.health < near.maxHealth, "the beam missed a zombie in its line")
            helper.assertTrue(cow.health == cow.maxHealth, "the beam hurt a cow in its line")
            helper.assertTrue(target.lastDamageSource?.entity === shroom, "nobody is behind the beam's damage (${target.lastDamageSource?.entity})")
        } finally {
            discardMobs(helper)
        }
        helper.succeed()
    }

    /** One blast, however many mobs an Explode-O-Nut or a Potato Mine touches in a tick. */
    fun oneBlastPerPlant(helper: GameTestHelper) {
        fun blastsOnce(name: String, explode: () -> Unit) {
            val golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, BlockPos(1, 1, 0))
            explode()
            val afterOne = golem.health
            explode()
            val afterTwo = golem.health
            golem.discard()
            helper.assertTrue(afterOne < golem.maxHealth, "$name did not hurt the golem beside it")
            helper.assertTrue(afterTwo == afterOne, "$name exploded twice")
        }
        try {
            val nut = helper.spawnWithNoFreeWill(PazEntities.EXPLODE_O_NUT, BlockPos(0, 1, 0))
            blastsOnce("an Explode-O-Nut") { nut.explode() }
            val mine = helper.spawnWithNoFreeWill(PazEntities.POTATO_MINE, BlockPos(0, 1, 0))
            blastsOnce("a Potato Mine") { mine.explode() }
        } finally {
            discardMobs(helper)
        }
        helper.succeed()
    }

    /** With coopPlanting off a player's plant limit counts that player's plants. */
    fun ownPlantLimit(helper: GameTestHelper) {
        val config = PazConfig.server
        val key = "${joshxviii.plantz.PazMain.MODID}:peashooter"
        val limits = config.customPlantEntityLimits
        val saved = limits[key]
        val coop = config.coopPlanting
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val other = helper.makeMockPlayer(GameType.SURVIVAL)
        try {
            limits[key] = 1
            config.coopPlanting = false
            fun plantInPumpkin(): PacketInteractionResult {
                val pumpkin = helper.spawn(PazEntities.PUMPKIN, BlockPos(0, 1, 0))
                pumpkin.tame(player)
                player.inventory.add(ItemStack(PazItems.SUN, 32))
                return pumpkin.processSeedPacketInteraction(player, SeedPacketItem.stackFor(PazEntities.PEA_SHOOTER), InteractionHand.MAIN_HAND)
            }
            val foreign = helper.spawn(PazEntities.PEA_SHOOTER, BlockPos(2, 1, 0))
            foreign.tame(other)
            helper.assertTrue(plantInPumpkin() == PacketInteractionResult.SUCCESS, "another player's plant counts towards the limit")
            helper.level.getEntitiesOfClass(Plant::class.java, AABB(helper.absolutePos(BlockPos(0, 1, 0))).inflate(6.0)) { it !== foreign }.forEach { it.discard() }
            foreign.tame(player)
            helper.assertTrue(plantInPumpkin() != PacketInteractionResult.SUCCESS, "a player planted more than the limit")
        } finally {
            config.coopPlanting = coop
            if (saved != null) limits[key] = saved else limits.remove(key)
            discardMobs(helper)
        }
        helper.succeed()
    }

    /** With playerCreditForPlantKills on, a plant's hit is not a hit by its owner: the owner's wolves do not join in. */
    fun shotsAreNotTheOwnersHits(helper: GameTestHelper) {
        val credit = PazConfig.server.playerCreditForPlantKills
        val owner = helper.makeMockPlayer(GameType.SURVIVAL)
        val shooter = helper.spawnWithNoFreeWill(PazEntities.PEA_SHOOTER, BlockPos(0, 1, 0))
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(2, 1, 0))
        try {
            PazConfig.server.playerCreditForPlantKills = true
            helper.level.addFreshEntity(owner)
            shooter.tame(owner)
            val pea = Pea(helper.level, shooter)
            pea.javaClass.superclass.getDeclaredMethod("onHitEntity", EntityHitResult::class.java)
                .apply { isAccessible = true }.invoke(pea, EntityHitResult(zombie))
            helper.assertTrue(zombie.health < zombie.maxHealth, "the pea did not hurt the zombie")
            helper.assertTrue(owner.lastHurtMob == null, "the plant's target became the owner's")
            helper.assertTrue(shooter.lastHurtMob === zombie, "the plant forgot whom it hit")
        } finally {
            PazConfig.server.playerCreditForPlantKills = credit
            owner.discard()
            discardMobs(helper)
        }
        helper.succeed()
    }

    /** A pea that catches fire becomes one fire pea, where it is. */
    fun burningPeaGoesOn(helper: GameTestHelper) {
        val shooter = helper.spawnWithNoFreeWill(PazEntities.PEA_SHOOTER, BlockPos(0, 1, 0))
        val pea = Pea(helper.level, shooter)
        val at = shooter.position().add(4.0, 1.0, 0.0)
        pea.setPos(at)
        try {
            helper.level.addFreshEntity(pea)
            pea.igniteForSeconds(5f)
            repeat(3) { pea.isOnFire }
            val burning = helper.level.getEntitiesOfClass(PeaFire::class.java, shooter.boundingBox.inflate(8.0))
            helper.assertTrue(burning.size == 1, "one pea became ${burning.size} fire peas")
            helper.assertTrue(burning[0].position().distanceTo(at) < 0.5, "the fire pea starts ${burning[0].position().distanceTo(at)} blocks from the pea")
        } finally {
            discardMobs(helper)
        }
        helper.succeed()
    }

    // endregion
}
