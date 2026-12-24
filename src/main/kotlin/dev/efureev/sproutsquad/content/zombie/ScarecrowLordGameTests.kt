package dev.efureev.sproutsquad.content.zombie

import com.google.gson.JsonParser
import dev.efureev.sproutsquad.registry.SquadEffects
import dev.efureev.sproutsquad.registry.SquadEntities
import dev.efureev.sproutsquad.registry.SquadItems
import joshxviii.plantz.PazEffects
import joshxviii.plantz.PazEntities
import joshxviii.plantz.ai.goal.SummonMinionsGoal
import joshxviii.plantz.entity.zombie.PazZombie
import joshxviii.plantz.pazResource
import joshxviii.plantz.raid.BossType
import joshxviii.plantz.raid.CompletedWave
import joshxviii.plantz.raid.WaveType
import joshxviii.plantz.raid.ZombieRaid
import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.tags.ItemTags
import net.minecraft.util.ProblemReporter
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntitySpawnRequest
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.SpawnPlacements
import net.minecraft.world.entity.ai.targeting.TargetingConditions
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.projectile.FireworkRocketEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.level.storage.TagValueOutput

/** GameTests of the Scarecrow Lord, his crows and his hat. Registered in SquadGameTests; the arena is an open field of grass, 22x22. */
object ScarecrowLordGameTests {
    private const val MIDDLE = 11

    /** Hurt badly enough, he vanishes in a puff of straw and stands among straw doubles: whoever hits him first has found him. */
    fun hidesAmongDoubles(helper: GameTestHelper) {
        val lord = lord(helper)
        val plant = helper.spawnWithNoFreeWill(PazEntities.WALL_NUT, at(2, 2))
        val before = lord.position()
        hit(lord, plant, lord.maxHealth * 0.2f)
        helper.startSequence()
            .thenExecuteAfter(5) { helper.assertTrue(!lord.isHiding && doubles(helper).isEmpty(), "he hides after losing a fifth of his health") }
            .thenExecute { hit(lord, plant, lord.maxHealth * 0.1f) }
            .thenExecuteAfter(5) {
                val doubles = doubles(helper)
                helper.assertTrue(lord.isHiding, "he does not hide after losing a quarter of his health")
                helper.assertValueEqual(doubles.size, ScarecrowLord.DOUBLES, "straw doubles")
                helper.assertTrue(lord.distanceToSqr(before) > 1.0, "he stands where he stood: nothing to find")
                val all = doubles + lord
                for (one in all) {
                    helper.assertTrue(one.onGround() && helper.level.noCollision(one), "$one does not stand on the ground")
                    helper.assertTrue(all.none { it !== one && it.distanceToSqr(one) < 2.0 }, "two of them stand in one place")
                    helper.assertTrue(one.name.string == lord.name.string, "its name gives a double away: ${one.name.string}")
                }
                all.forEach { it.setAttached(it.position()) }
            }
            .thenExecuteAfter(30) {
                helper.assertTrue(lord.isHiding && (doubles(helper) + lord).all { it.position().distanceToSqr(attached.getValue(it)) < 0.01 }, "they do not stand still")
                helper.assertTrue(doubles(helper).all { it.health == lord.health }, "a health display tells them apart: ${lord.health} and ${doubles(helper).map { it.health }}")
                // a double is nothing but straw
                val double = doubles(helper).first()
                hit(double, plant, 1f)
                helper.assertTrue(double.isRemoved, "a double stands a hit")
                helper.assertTrue(lord.isHiding && doubles(helper).size == ScarecrowLord.DOUBLES - 1, "hitting a double ends the game")
                val health = lord.health
                hit(lord, plant, 4f)
                helper.assertTrue(lord.health < health, "the hit that found him does nothing")
            }
            .thenExecuteAfter(3) {
                helper.assertTrue(!lord.isHiding && doubles(helper).isEmpty(), "he was found, but goes on hiding, or his doubles still stand")
                helper.assertTrue(items(helper).isEmpty(), "doubles drop ${items(helper).map { it.item }}")
                clear(helper)
            }
            .thenSucceed()
    }

    /** Nobody looks for him: he mends himself a little, comes out by himself and fights on, and hides three times at most. */
    fun comesOutByHimself(helper: GameTestHelper) {
        val lord = lord(helper, free = true)
        val villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, at(MIDDLE, 19))
        villager.addEffect(MobEffectInstance(MobEffects.RESISTANCE, 6000, 4))
        val plant = helper.spawnWithNoFreeWill(PazEntities.WALL_NUT, at(1, 1))
        plant.addEffect(MobEffectInstance(MobEffects.RESISTANCE, 6000, 4))
        var hurt = 0f
        var place = lord.position()
        var moved = 0.0
        helper.onEachTick { if (lord.isHiding) moved = maxOf(moved, lord.position().distanceTo(place)) else place = lord.position() }
        hit(lord, plant, lord.maxHealth * 0.26f)
        helper.startSequence()
            .thenExecuteAfter(5) { helper.assertTrue(lord.isHiding, "he does not hide"); hurt = lord.health; place = lord.position(); moved = 0.0 }
            .thenWaitUntil { helper.assertTrue(!lord.isHiding, "he hides forever") }
            .thenExecuteAfter(2) {
                val healed = lord.health - hurt
                helper.assertTrue(doubles(helper).isEmpty(), "he is out, but his doubles still stand")
                helper.assertTrue(moved < 0.01, "he walked $moved blocks while he was hiding")
                helper.assertTrue(healed > 4f && healed <= lord.maxHealth * 0.1f, "he mended himself by $healed")
            }
            .thenWaitUntil { helper.assertTrue(lord.target != null, "he does not fight on") }
            .thenExecute { hit(lord, plant, lord.maxHealth * 0.02f) }
            .thenExecuteAfter(5) { helper.assertTrue(!lord.isHiding, "a scratch makes him hide again") }
            .thenExecute { hurtTo(lord, plant, 0.45f) }
            .thenExecuteAfter(5) { helper.assertTrue(lord.isHiding, "he does not hide at half his health"); hit(lord, plant, 1f) }
            .thenExecuteAfter(5) { helper.assertTrue(!lord.isHiding, "found, but he goes on hiding"); hurtTo(lord, plant, 0.2f) }
            .thenExecuteAfter(10) { helper.assertTrue(!lord.isHiding && lord.isDazed, "just found, he is not dazed: he vanishes again at once") }
            .thenWaitUntil { helper.assertTrue(lord.isHiding, "he does not hide at a quarter of his health") }
            .thenExecute { hit(lord, plant, 1f) }
            .thenExecuteAfter(60) { helper.assertTrue(!lord.isDazed, "he is dazed for good"); hurtTo(lord, plant, 0.05f) }
            .thenExecuteAfter(5) { helper.assertTrue(!lord.isHiding, "he hides a fourth time"); clear(helper) }
            .thenSucceed()
    }

    /** An Eyeblossom Watcher sees at once who is who: only the real one can be spotted. */
    fun onlyTheRealOneIsSpotted(helper: GameTestHelper) {
        val lord = lord(helper)
        val plant = helper.spawnWithNoFreeWill(PazEntities.WALL_NUT, at(2, 2))
        hit(lord, plant, lord.maxHealth * 0.3f)
        helper.startSequence()
            .thenExecuteAfter(5) {
                (doubles(helper) + lord).forEach { it.addEffect(MobEffectInstance(SquadEffects.SPOTTED, 200)) }
                helper.assertTrue(lord.hasEffect(SquadEffects.SPOTTED), "the real one is not spotted")
                helper.assertTrue(doubles(helper).size == ScarecrowLord.DOUBLES && doubles(helper).none { it.hasEffect(SquadEffects.SPOTTED) }, "a double is spotted too")
                clear(helper)
            }
            .thenSucceed()
    }

    /** Flames or the swirls of an effect would tell him from his doubles: he leaves them behind, all but the marks of a Watcher. */
    fun hidesWithoutFireAndEffects(helper: GameTestHelper) {
        val lord = lord(helper)
        val plant = helper.spawnWithNoFreeWill(PazEntities.WALL_NUT, at(2, 2))
        lord.igniteForSeconds(8f)
        lord.addEffect(MobEffectInstance(PazEffects.CHILLED, 400))
        lord.addEffect(MobEffectInstance(SquadEffects.SPOTTED, 400, 0, true, false, true))
        lord.addEffect(MobEffectInstance(MobEffects.GLOWING, 400, 0, true, false, false))
        hit(lord, plant, lord.maxHealth * 0.3f)
        fun check(moment: String) {
            helper.assertTrue(lord.isHiding && doubles(helper).size == ScarecrowLord.DOUBLES, "$moment he does not hide")
            helper.assertTrue(!lord.isOnFire, "$moment he burns, and his doubles do not")
            val seen = lord.activeEffects.filter { it.isVisible }
            helper.assertTrue(seen.isEmpty(), "$moment only he has the swirls of $seen")
            helper.assertTrue(lord.hasEffect(SquadEffects.SPOTTED) && lord.hasEffect(MobEffects.GLOWING), "$moment the Watcher has lost sight of him")
        }
        helper.startSequence()
            .thenExecuteAfter(5) {
                check("just hidden,")
                lord.addEffect(MobEffectInstance(MobEffects.SPEED, 40, 1)) // what a Lantern Keeper close by does twice a second
                check("by a lantern,")
                hit(lord, plant, 1f)
                lord.addEffect(MobEffectInstance(PazEffects.CHILLED, 100))
                helper.assertTrue(lord.isDazed && lord.hasEffect(PazEffects.CHILLED), "found, he is still proof against effects")
                clear(helper)
            }
            .thenSucceed()
    }

    /** In a pit without room for doubles he fights on where he is, and nobody ends up in a wall. */
    fun noRoomToHide(helper: GameTestHelper) {
        for (x in MIDDLE - 9..MIDDLE + 9) for (z in MIDDLE - 9..MIDDLE + 9) if (x != MIDDLE || z != MIDDLE) for (y in 1..4) helper.setBlock(BlockPos(x, y, z), Blocks.STONE)
        val lord = lord(helper)
        val plant = PazEntities.WALL_NUT.create(helper.level, EntitySpawnReason.COMMAND)!!
        val place = lord.position()
        hit(lord, plant, lord.maxHealth * 0.3f)
        helper.startSequence()
            .thenExecuteAfter(10) {
                helper.assertTrue(!lord.isHiding && doubles(helper).isEmpty() && lord.position().distanceToSqr(place) < 0.5, "he hides in solid rock")
                helper.assertTrue(lord.health >= lord.maxHealth * 0.69f, "he chokes")
                clear(helper)
            }
            .thenSucceed()
    }

    /** A game of hide and seek goes on after the world was saved and loaded; a double without its lord falls apart. */
    fun hidingIsSaved(helper: GameTestHelper) {
        val lord = lord(helper)
        val plant = helper.spawnWithNoFreeWill(PazEntities.WALL_NUT, at(2, 2))
        hit(lord, plant, lord.maxHealth * 0.3f)
        helper.startSequence()
            .thenExecuteAfter(5) {
                val later = reloaded(helper, lord)
                helper.assertTrue(later.isHiding && !later.isDouble, "after a reload he does not hide")
                val double = reloaded(helper, doubles(helper).first())
                helper.assertTrue(double.isDouble, "after a reload a double is a Scarecrow Lord")
                doubles(helper).drop(1).forEach { it.discard() }
                lord.discard()
            }
            .thenWaitUntil { helper.assertTrue(doubles(helper).isEmpty(), "a double stands on without its lord") }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** Numbers in the saved data that he never writes (a command, a spawn egg with data) neither stop the server nor hide him for ever. */
    fun brokenData(helper: GameTestHelper) {
        val lord = lord(helper)
        val broken = listOf(-1, 99, Int.MIN_VALUE, Int.MAX_VALUE).map { number ->
            reloaded(helper, lord) {
                it.putInt("sproutsquad:times_hidden", number)
                it.putInt("sproutsquad:act_ticks", number)
                it.putBoolean("sproutsquad:hiding", true)
            }
        }
        lord.discard()
        broken.forEach { odd -> repeat(170) { odd.tick() } }
        helper.assertTrue(broken.none { it.isHiding }, "with odd data he hides for ever")
        clear(helper)
        helper.succeed()
    }

    /** With somebody to fight he calls crows, three at a time and no flock without end; they fly at his enemy. */
    fun callsCrows(helper: GameTestHelper) {
        val lord = lord(helper, free = true)
        val villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, at(MIDDLE, 20))
        villager.addEffect(MobEffectInstance(MobEffects.RESISTANCE, 6000, 4))
        fun crows() = helper.level.getEntitiesOfClass(ZombieCrow::class.java, helper.bounds.inflate(8.0))
        var most = 0
        helper.onEachTick { most = maxOf(most, crows().size) }
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(crows().isNotEmpty(), "he calls no crows") }
            .thenWaitUntil { helper.assertTrue(crows().any { it.isFlying && it.target == villager }, "the crows do not fly at his enemy") }
            .thenWaitUntil { helper.assertTrue(crows().any { it.distanceTo(villager) < 2.5 }, "no crow gets to his enemy") }
            .thenIdle(900) // time enough for a second call, also in a fight at close range, where he calls less often
            .thenExecute {
                helper.assertTrue(most in 2..3, "at most $most crows at a time")
                helper.assertTrue(lord.isAlive, "he is gone")
                crows().forEach { it.discard() }
            }
            .thenWaitUntil { helper.assertTrue(crows().isNotEmpty(), "his crows are gone, and he calls no others") }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** Hit in the middle of a call he stands as still as his doubles, arms down, and lets nobody out until he is found. */
    fun hidesWhileCalling(helper: GameTestHelper) {
        val lord = lord(helper, free = true)
        val villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, at(MIDDLE, 20))
        villager.addEffect(MobEffectInstance(MobEffects.RESISTANCE, 6000, 4))
        val plant = helper.spawnWithNoFreeWill(PazEntities.WALL_NUT, at(1, 1))
        fun crows() = helper.level.getEntitiesOfClass(ZombieCrow::class.java, helper.bounds.inflate(8.0))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(lord.armsUp, "he calls no crows") }
            .thenExecute { hurtTo(lord, plant, 0.7f) }
            .thenExecuteAfter(5) { helper.assertTrue(lord.isHiding && !lord.armsUp, "his doubles stand still, he waves his arms") }
            .thenExecuteAfter(40) { helper.assertTrue(lord.isHiding && crows().isEmpty(), "crows come out of one of the scarecrows"); hit(lord, plant, 1f) }
            .thenExecuteAfter(3) { helper.assertTrue(lord.isDazed && !lord.armsUp, "dazed, he goes on waving") }
            .thenWaitUntil { helper.assertTrue(crows().isNotEmpty(), "the call he was hit in was his last one") }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** Crows, bats of the graveyard and phantoms keep away from a Straw Hat, unless its wearer hurts them. */
    fun hatScaresFlyers(helper: GameTestHelper) {
        val wearer = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, at(MIDDLE, MIDDLE))
        val bare = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, at(MIDDLE, MIDDLE + 3))
        wearer.setItemSlot(EquipmentSlot.HEAD, SquadItems.STRAW_HAT.get().defaultInstance)
        val flyers = listOf(SquadEntities.ZOMBIE_CROW.get(), PazEntities.ZOMBAT, EntityTypes.PHANTOM).map { helper.spawnWithNoFreeWill(it, at(4, 4)) as Mob }
        val walker = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(5, 5))
        for (flyer in flyers) {
            flyer.target = wearer
            helper.assertTrue(flyer.target == null, "$flyer is not afraid of the hat")
            flyer.target = bare
            helper.assertTrue(flyer.target == bare, "$flyer leaves somebody without a hat alone")
            flyer.target = null
            flyer.lastHurtByMob = wearer
            flyer.target = wearer
            helper.assertTrue(flyer.target == wearer, "$flyer lets the wearer of the hat beat it")
        }
        walker.target = wearer
        helper.assertTrue(walker.target == wearer, "a Browncoat is afraid of the hat")
        clear(helper)
        helper.succeed()
    }

    /** Whoever wears the hat protects only himself: the flyers around go for the next one, though the wearer is nearer. */
    fun hatShieldsOnlyItsWearer(helper: GameTestHelper) {
        val wearer = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, at(8, 8))
        val bare = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, at(18, 18))
        wearer.setItemSlot(EquipmentSlot.HEAD, SquadItems.STRAW_HAT.get().defaultInstance)
        listOf(wearer, bare).forEach { it.addEffect(MobEffectInstance(MobEffects.RESISTANCE, 6000, 4)) }
        val flyers = listOf(SquadEntities.ZOMBIE_CROW.get(), PazEntities.ZOMBAT).map { helper.spawn(it, at(4, 4)) as Mob }
        val conditions = TargetingConditions.forCombat().range(32.0).ignoreLineOfSight()
        val phantom = helper.spawnWithNoFreeWill(EntityTypes.PHANTOM, at(4, 6))
        helper.assertTrue(!conditions.test(helper.level, phantom, wearer) && conditions.test(helper.level, phantom, bare), "a Phantom picks the wearer of the hat")
        helper.startSequence()
            .thenWaitUntil { flyers.forEach { helper.assertTrue(it.target == bare, "$it goes for ${it.target}, not for the one without a hat") } }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** The hat takes the enchantments of any headgear: it says it is enchantable. */
    fun hatIsEnchantable(helper: GameTestHelper) {
        val hat = SquadItems.STRAW_HAT.get().defaultInstance
        helper.assertTrue(hat.isEnchantable, "the hat is not enchantable")
        for (tag in listOf(ItemTags.HEAD_ARMOR_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE)) helper.assertTrue(hat.`is`(tag), "the hat is not in #${tag.location()}")
        helper.succeed()
    }

    /** With walls all around him his crows still come out into the air, not into the stone. */
    fun crowsComeOutBetweenWalls(helper: GameTestHelper) {
        for (x in MIDDLE - 3..MIDDLE + 3) for (z in MIDDLE - 3..MIDDLE + 3) if (x != MIDDLE || z != MIDDLE) for (y in 1..4) helper.setBlock(BlockPos(x, y, z), Blocks.STONE)
        val lord = helper.spawn(SquadEntities.SCARECROW_LORD.get(), at(MIDDLE, MIDDLE))
        lord.target = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, at(2, 2))
        val goal = lord.goalSelector.availableGoals.map { it.goal }.filterIsInstance<SummonMinionsGoal>().single()
        val summon = SummonMinionsGoal::class.java.getDeclaredMethod("summonMinions").apply { isAccessible = true }
        repeat(5) {
            summon.invoke(goal)
            val crows = helper.level.getEntitiesOfClass(ZombieCrow::class.java, helper.bounds)
            helper.assertTrue(crows.isNotEmpty(), "he calls nobody")
            helper.assertTrue(crows.all { helper.level.noCollision(it) }, "${crows.count { !helper.level.noCollision(it) }} of ${crows.size} crows are in the wall")
            crows.forEach { it.discard() }
        }
        clear(helper)
        helper.succeed()
    }

    /** A Pirate Captain's fireworks do not hurt zombies: neither him nor his doubles, or they would show who is who. */
    fun zombieFireworksSpareDoubles(helper: GameTestHelper) {
        val lord = lord(helper)
        val plant = helper.spawnWithNoFreeWill(PazEntities.WALL_NUT, at(2, 2))
        val captain = helper.spawnWithNoFreeWill(PazEntities.PIRATE_CAPTAIN, at(20, 2))
        hit(lord, plant, lord.maxHealth * 0.3f)
        helper.startSequence()
            .thenExecuteAfter(5) {
                val rocket = FireworkRocketEntity(helper.level, Items.FIREWORK_ROCKET.defaultInstance, captain, lord.x, lord.y, lord.z, true)
                (doubles(helper) + lord).forEach { it.hurtServer(helper.level, helper.level.damageSources().fireworks(rocket, captain), 5f) }
                helper.assertTrue(lord.isHiding, "a zombie's fireworks found him")
                helper.assertValueEqual(doubles(helper).size, ScarecrowLord.DOUBLES, "doubles after a zombie's fireworks")
                clear(helper)
            }
            .thenSucceed()
    }

    /** A boss of raids, waves 6 to 14: of ordinary ones, of Zomboween and of the Night of the Bedsheets; the last in the list, for saved raids. */
    fun bossOfRaids(helper: GameTestHelper) {
        val boss = BossType.entries.firstOrNull { it.serializedName == "scarecrow_lord" } ?: return helper.fail("there is no boss scarecrow_lord")
        helper.assertValueEqual(boss, BossType.entries.last(), "the last boss")
        for (wave in 1..20) {
            val raid = ZombieRaid(helper.absolutePos(BlockPos.ZERO), numWaves = 20, waves = MutableList(wave - 1) { CompletedWave(WaveType.DEFAULT) })
            helper.assertValueEqual(boss.isAvailable(raid), wave in 6..14, "boss of wave $wave")
            if (wave !in 6..14) continue
            for (type in WaveType.entries) {
                val share = List(300) { BossType.pickBossType(raid, type) }.count { it == boss } / 300.0
                val his = type.serializedName in listOf("default", "zomboween", "ghost_night")
                helper.assertTrue(if (his) share > 0.1 else share == 0.0, "he is the boss of $share of the waves $wave ${type.serializedName}")
            }
        }
        val raid = ZombieRaid(helper.absolutePos(BlockPos.ZERO), numWaves = 20, waves = MutableList(6) { CompletedWave(WaveType.DEFAULT) })
        val entries = boss.bossEntityEntries(raid, WaveType.DEFAULT)
        helper.assertTrue(entries.size == 1 && entries.single().entityType == SquadEntities.SCARECROW_LORD.get(), "wave 6 brings $entries")
        helper.succeed()
    }

    /** In the wild he comes at night, one at a time, and a hit never calls a second one (see MachineReinforcements). */
    fun aloneInTheWild(helper: GameTestHelper) {
        val spot = helper.absolutePos(at(MIDDLE, MIDDLE))
        fun comes(reason: EntitySpawnReason = EntitySpawnReason.NATURAL) = (1..100).any {
            SpawnPlacements.checkSpawnRules(SquadEntities.SCARECROW_LORD.get(), helper.level, reason, spot, helper.level.random)
        }
        helper.setTime(6000)
        helper.startSequence()
            .thenExecuteAfter(5) { helper.assertTrue(!comes(), "he comes by day"); helper.setTime(18000) }
            .thenExecuteAfter(5) {
                helper.assertTrue(comes(), "he does not come at night")
                helper.assertTrue(!comes(EntitySpawnReason.REINFORCEMENT), "he comes as a reinforcement")
                val other = lord(helper)
                helper.assertTrue(!comes(), "a second one comes beside the first")
                other.discard()
                helper.setTime(6000)
                clear(helper)
            }
            .thenSucceed()
    }

    /** The feat is for the real one. */
    fun feat(helper: GameTestHelper) {
        val file = helper.level.server.resourceManager.getResource(pazResource("advancement/scarecrow_lord.json")).orElse(null) ?: return helper.fail("no advancement for beating him")
        val text = file.openAsReader().use { JsonParser.parseReader(it).toString() }
        helper.assertTrue("sproutsquad:scarecrow_lord" in text && "player_killed_entity" in text, "the advancement is for something else: $text")
        helper.succeed()
    }

    /** His hat is a rare trophy, his straw is not; a crow leaves feathers. */
    fun trophies(helper: GameTestHelper) {
        val lord = lord(helper)
        val crow = helper.spawnWithNoFreeWill(SquadEntities.ZOMBIE_CROW.get(), at(5, 5))
        val plant = PazEntities.SUNFLOWER.create(helper.level, EntitySpawnReason.COMMAND)!!
        fun drops(mob: PazZombie): List<List<ItemStack>> = List(ROLLS) {
            mob.dropFromLootTable(helper.level, helper.level.damageSources().mobAttack(plant), true, mob.lootTable.orElseThrow())
            items(helper).map { item -> item.item.also { item.discard() } }
        }
        val his = drops(lord)
        helper.assertTrue(his.all { items -> items.sumOf { if (it.`is`(Items.WHEAT)) it.count else 0 } in 6..14 }, "he is not made of straw")
        val hats = his.count { items -> items.any { it.`is`(SquadItems.STRAW_HAT) } } * 100.0 / ROLLS
        helper.assertTrue(hats in 4.0..12.5, "$hats % of the Scarecrow Lords leave their hat")
        helper.assertTrue(drops(crow).any { items -> items.any { it.`is`(Items.FEATHER) } }, "a crow without feathers")
        clear(helper)
        helper.succeed()
    }

    private const val ROLLS = 600
    private val attached = java.util.WeakHashMap<LivingEntity, net.minecraft.world.phys.Vec3>()
    private fun LivingEntity.setAttached(place: net.minecraft.world.phys.Vec3) { attached[this] = place }

    private fun at(x: Int, z: Int) = BlockPos(x, 1, z)

    private fun lord(helper: GameTestHelper, free: Boolean = false): ScarecrowLord {
        val type = SquadEntities.SCARECROW_LORD.get()
        return if (free) helper.spawn(type, at(MIDDLE, MIDDLE)) else helper.spawnWithNoFreeWill(type, at(MIDDLE, MIDDLE))
    }

    private fun doubles(helper: GameTestHelper): List<ScarecrowLord> =
        helper.level.getEntitiesOfClass(ScarecrowLord::class.java, helper.bounds.inflate(8.0)) { it.isDouble && it.isAlive }

    private fun items(helper: GameTestHelper) = helper.level.getEntitiesOfClass(ItemEntity::class.java, helper.bounds.inflate(8.0))

    private fun hit(target: LivingEntity, by: LivingEntity, damage: Float) {
        target.damageCooldownTime = 0
        target.hurtServer(target.level() as net.minecraft.server.level.ServerLevel, target.damageSources().mobAttack(by), damage)
    }

    /** One hit that leaves him with this share of his health. */
    private fun hurtTo(lord: ScarecrowLord, by: LivingEntity, share: Float) {
        lord.health = lord.maxHealth * share + 1f
        hit(lord, by, 2f)
    }

    private fun reloaded(helper: GameTestHelper, lord: ScarecrowLord, edit: (CompoundTag) -> Unit = {}): ScarecrowLord {
        val output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.level.registryAccess())
        lord.save(output)
        val data = output.buildResult().also(edit)
        return EntityType.create(TagValueInput.create(ProblemReporter.DISCARDING, helper.level.registryAccess(), data),
            helper.level, EntitySpawnRequest(EntitySpawnReason.LOAD, false)).orElseThrow() as ScarecrowLord
    }

    private fun clear(helper: GameTestHelper) = helper.killAllEntities()
}
