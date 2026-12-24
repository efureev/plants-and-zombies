package dev.efureev.sproutsquad.structures

import com.google.gson.JsonParser
import com.mojang.authlib.GameProfile
import com.mojang.serialization.JsonOps
import dev.efureev.sproutsquad.fixes.finishLight
import dev.efureev.sproutsquad.registry.SquadEntities
import io.netty.channel.embedded.EmbeddedChannel
import joshxviii.plantz.PazEntities
import joshxviii.plantz.PazItems
import joshxviii.plantz.PazMain
import joshxviii.plantz.entity.zombie.PazZombie
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.network.Connection
import net.minecraft.network.protocol.PacketFlow
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.CommonListenerCookie
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.core.component.DataComponents
import net.minecraft.tags.BlockTags
import net.minecraft.tags.TagKey
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.entity.SpawnPlacementTypes
import net.minecraft.world.entity.SpawnPlacements
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.EmptyBlockGetter
import net.minecraft.world.level.GameType
import net.minecraft.world.level.LevelHeightAccessor
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator
import net.minecraft.world.level.levelgen.RandomState
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext
import net.minecraft.world.level.levelgen.presets.WorldPresets
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.SlabBlock
import net.minecraft.world.level.block.StairBlock
import net.minecraft.world.level.block.TrialSpawnerBlock
import net.minecraft.world.level.block.VaultBlock
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity
import net.minecraft.world.level.block.entity.trialspawner.PlayerDetector
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerState
import net.minecraft.world.level.block.entity.vault.VaultState
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.ChestType
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece
import net.minecraft.world.level.levelgen.structure.Structure
import net.minecraft.world.level.levelgen.structure.StructurePiece
import net.minecraft.world.level.levelgen.structure.StructureStart
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings
import net.minecraft.world.phys.AABB
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import java.util.Optional
import java.util.UUID

/**
 * GameTests for the Crypt under the graveyard (docs/en/STRUCTURES.md): it is put together out of pieces, its trial
 * gives the key, and the key opens the vault. Registered in [dev.efureev.sproutsquad.debug.SquadGameTests].
 */
object CryptGameTests {
    private const val NAME = "graveyard_crypt"
    /** The crypts laid out by [assembles]: far more than one ever meets, to find the rare layout that does not fit. */
    private const val LAYOUTS = 300
    /** The crypts whose blocks are walked through by [walkable]. */
    private const val WALKED = 25
    /** From corner to corner of the biggest piece. */
    private val ARENA = BlockPos(12, 44, 14)
    /** The crypts looked for in the overworld by [staysUnderTheGround]. */
    private const val PLACED = 60
    /** The least number of blocks of earth over the rooms where the ground is flat. */
    private const val EARTH_ABOVE = 5
    private const val LOOT_ROLLS = 400

    private fun id(path: String) = Identifier.fromNamespaceAndPath(PazMain.MODID, path)
    private fun item(path: String): Item? = BuiltInRegistries.ITEM.getOptional(id(path)).orElse(null)
    private fun block(path: String): Block? = BuiltInRegistries.BLOCK.getOptional(id(path)).orElse(null)

    /** One piece of an assembled crypt. */
    private class Piece(val name: String, val piece: PoolElementStructurePiece)
    /** An assembled crypt, the entrance first; [surface] is the layer of the entrance that lies in the ground's surface. */
    private class Crypt(val pieces: List<Piece>, val surface: Int)

    private fun pieces(pieces: List<StructurePiece>) = pieces.map { piece ->
        piece as PoolElementStructurePiece
        Piece((piece.element as SinglePoolElement).templateLocation.path.removePrefix("$NAME/"), piece)
    }

    /**
     * Lays a crypt out the way the world generation does, but at y = 100 instead of under the ground of a flat test
     * world, and with each of its entrances in turn: which one it gets in the world depends on the ground.
     */
    private fun layOut(helper: GameTestHelper, seed: Long): Crypt? {
        val level = helper.level
        val registries = level.registryAccess()
        val file = level.server.resourceManager.getResource(id("worldgen/structure/$NAME.json")).orElse(null) ?: return null
        val json = file.openAsReader().use { JsonParser.parseReader(it).asJsonObject }
        val entrances = json["entrances"].asJsonArray.map { it.asJsonObject }
        val entrance = entrances[(seed % entrances.size).toInt()]
        val pool = registries.lookupOrThrow(Registries.TEMPLATE_POOL)
            .get(ResourceKey.create(Registries.TEMPLATE_POOL, Identifier.parse(entrance["pool"].asString))).orElse(null) ?: return null
        val generator = level.chunkSource.generator
        val random = level.chunkSource.randomState()
        val context = Structure.GenerationContext(registries, generator, generator.biomeSource, random.createClimateSampler(SamplerContext.EMPTY_UNCACHED),
            random, level.structureTemplateManager, seed, ChunkPos(0, 0), level) { true }
        val stub = JigsawPlacement.addPieces(context, pool, Optional.empty(), json["size"].asInt, BlockPos(0, 100, 0), false, Optional.empty(),
            JigsawStructure.MaxDistance(json["max_distance_from_center"].asInt), PoolAliasLookup.EMPTY, DimensionPadding.ZERO, LiquidSettings.IGNORE_WATERLOGGING)
        val pieces = pieces(stub.orElse(null)?.piecesBuilder?.build()?.pieces() ?: return null)
        return Crypt(pieces, pieces.first().piece.boundingBox.minY() + entrance["depth"].asInt)
    }

    /**
     * Whatever way the crypt is laid out, it has one entrance, one hall of graves, one trial and one vault
     * room; every side corridor leads to a room; nothing but the entrance comes near the
     * surface; and there are many different crypts.
     */
    fun assembles(helper: GameTestHelper) {
        val problems = sortedMapOf<String, Int>()
        fun problem(text: String) = problems.merge(text, 1, Int::plus)
        val seen = mutableSetOf<String>()
        val layouts = mutableSetOf<List<Pair<String, BlockPos>>>()
        for (seed in 1L..LAYOUTS) {
            val crypt = layOut(helper, seed) ?: return helper.fail("the crypt cannot be laid out")
            val pieces = crypt.pieces
            val names = pieces.map { it.name }
            seen += names
            layouts += pieces.map { it.name to it.piece.position }
            for (only in listOf("entrance", "grave_hall", "trial", "vault_room")) {
                val count = names.count { it.startsWith(only) }
                if (count != 1) problem("$count of $only")
            }
            val rooms = names.count { it in listOf("ossuary", "chapel", "nook") }
            // a fork of the main way opens into a room at once, or is walled up; a side corridor always leads to one
            val sideCorridors = names.count { it.startsWith("corridor/side") }
            val forks = names.count { "_fork_" in it }
            val walledUp = names.count { it == "cap" }
            if (rooms + walledUp != 2 + forks) problem("an open passage")
            if (rooms < sideCorridors) problem("a side corridor without a room")
            pieces.drop(1).filter { it.piece.boundingBox.maxY() > crypt.surface - EARTH_ABOVE }.forEach { problem("${it.name} comes near the surface") }
        }
        val missing = listOf("ossuary", "chapel").filter { it !in seen }
        helper.assertTrue(missing.isEmpty(), "never in a crypt: $missing")
        helper.assertTrue(problems.isEmpty(), "of $LAYOUTS crypts: ${problems.map { "${it.value} with ${it.key}" }}")
        helper.assertTrue(layouts.size > LAYOUTS / 4, "only ${layouts.size} different crypts of $LAYOUTS")
        helper.succeed()
    }

    /**
     * On the hills and shores of the real overworld (a test world is flat) a crypt has no room that sticks out of a slope, and its entrance
     * stands on dry, even ground. Where that cannot be, none is built, but most places have room for one.
     */
    fun staysUnderTheGround(helper: GameTestHelper) {
        val level = helper.level
        val registries = level.registryAccess()
        val structure = registries.lookupOrThrow(Registries.STRUCTURE).get(ResourceKey.create(Registries.STRUCTURE, id(NAME))).orElse(null) ?: return helper.fail("no crypt")
        val generator = WorldPresets.getNormalOverworld(registries).generator() as NoiseBasedChunkGenerator
        val random = RandomState.create(registries.lookupOrThrow(Registries.NOISE), 20261224L, generator.generatorSettings().value())
        val heights = LevelHeightAccessor.create(-64, 384)
        fun ground(x: Int, z: Int, map: Heightmap.Types = Heightmap.Types.OCEAN_FLOOR_WG) = generator.getFirstFreeHeight(x, z, map, heights, random) - 1
        val problems = mutableListOf<String>()
        var land = 0
        var built = 0
        for (i in 0 until PLACED) {
            val chunk = ChunkPos((i % 8) * 60, (i / 8) * 60)
            if (ground(chunk.middleBlockX, chunk.middleBlockZ, Heightmap.Types.WORLD_SURFACE_WG) != ground(chunk.middleBlockX, chunk.middleBlockZ)) continue
            land++
            val start = structure.value().generate(structure, level.dimension(), registries, generator, generator.biomeSource, random.createClimateSampler(SamplerContext.EMPTY_UNCACHED),
                random, level.structureTemplateManager, 20261224L, chunk, 0, heights) { true }
            if (!start.isValid) continue
            built++
            val pieces = pieces(start.pieces)
            for (piece in pieces.drop(1)) {
                val box = piece.piece.boundingBox
                val out = BlockPos.betweenClosed(box.minX(), 0, box.minZ(), box.maxX(), 0, box.maxZ()).count { (it.x + it.z) % 2 == 0 && ground(it.x, it.z) <= box.maxY() }
                if (out > 0) problems += "${piece.name} sticks out of the ground at ${box.center.toShortString()}"
            }
            val box = pieces.first().piece.boundingBox
            val dry = listOf(box.minX(), box.maxX()).all { x -> listOf(box.minZ(), box.maxZ()).all { z -> ground(x, z) == ground(x, z, Heightmap.Types.WORLD_SURFACE_WG) } }
            if (!dry) problems += "the entrance at ${box.center.toShortString()} stands in water"
        }
        helper.assertTrue(problems.isEmpty(), "${problems.size} problems with $built crypts: ${problems.take(5)}")
        helper.assertTrue(built * 3 > land * 2, "only $built crypts in $land places on land")
        helper.succeed()
    }

    /**
     * Somebody lives in every crypt from the start, for good and with room to stand: caves and the surface use up the world's
     * monsters, and hardly any are left to come out by themselves. A Lantern Keeper has the corridor before the trial,
     * a Bedsheet Ghost every chapel and two Zombats every ossuary.
     */
    fun residents(helper: GameTestHelper) {
        val level = helper.level
        val corner = helper.absolutePos(BlockPos.ZERO)
        val lives = mutableMapOf<String, List<EntityType<*>>>()
        val problems = mutableListOf<String>()
        for (seed in 1L..WALKED) for (piece in (layOut(helper, seed) ?: return helper.fail("the crypt cannot be laid out")).pieces) lives.getOrPut(piece.name) {
            val template = level.structureTemplateManager.getOrCreate(id("$NAME/${piece.name}"))
            template.placeInWorld(level, corner, corner, StructurePlaceSettings().setFinalizeEntities(true), level.random, Block.UPDATE_CLIENTS)
            val box = AABB.encapsulatingFullBlocks(corner, corner.offset(template.size.x - 1, template.size.y - 1, template.size.z - 1))
            val mobs = level.getEntitiesOfClass(Mob::class.java, box)
            for (mob in mobs) {
                if (!mob.isPersistenceRequired) problems += "$mob in ${piece.name} may despawn"
                if (!level.noCollision(mob)) problems += "$mob is stuck in a wall of ${piece.name}"
                if (mob.type == PazEntities.ZOMBAT && !(mob as PazZombie).isFlying) problems += "a Zombat of ${piece.name} does not fly"
            }
            mobs.map { it.type }.also { mobs.forEach(Mob::discard) }
        }
        val expected = lives.keys.associateWith { name -> when {
            name == "chapel" -> listOf(SquadEntities.BEDSHEET_GHOST.get())
            name == "ossuary" -> listOf(PazEntities.ZOMBAT, PazEntities.ZOMBAT)
            name.startsWith("corridor/deep_") -> listOf(SquadEntities.LANTERN_KEEPER.get())
            else -> emptyList()
        } }
        for ((name, mobs) in lives) if (mobs != expected[name]) problems += "$name: $mobs instead of ${expected[name]}"
        helper.assertTrue(lives.keys.containsAll(listOf("chapel", "ossuary")) && lives.keys.count { it.startsWith("corridor/deep_") } > 3, "not every room was looked at: ${lives.keys}")
        BlockPos.betweenClosed(corner, corner.offset(ARENA)).forEach { level.setBlock(it, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS or Block.UPDATE_SUPPRESS_DROPS) }
        helper.assertTrue(problems.isEmpty(), "${problems.size} problems: ${problems.take(5)}")
        helper.succeed()
    }

    /** Bedsheet Ghosts and Lantern Keepers come out only at night, but under the ground, in a crypt, it is always night. */
    fun nightZombiesByDay(helper: GameTestHelper) {
        val level = helper.level
        // a dark hole, and a piece of a crypt around it
        for (x in 1..5) for (y in 1..5) for (z in 1..5) helper.setBlock(BlockPos(x, y, z), Blocks.STONE)
        for (y in 2..4) helper.setBlock(BlockPos(3, y, 3), Blocks.AIR)
        val spot = helper.absolutePos(BlockPos(3, 2, 3))
        val structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(ResourceKey.create(Registries.STRUCTURE, id(NAME))).orElse(null)?.value() ?: return helper.fail("no crypt")
        val piece = (layOut(helper, 0) ?: return helper.fail("the crypt cannot be laid out")).pieces.first { it.name == "trial" }.piece
        val center = piece.boundingBox.center
        piece.move(spot.x - center.x, spot.y - center.y, spot.z - center.z)
        val chunk = level.getChunk(spot)
        fun count(type: EntityType<*>) = (1..100).count { SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.NATURAL, spot, level.random) }
        val types = listOf(SquadEntities.BEDSHEET_GHOST.get(), SquadEntities.LANTERN_KEEPER.get())
        helper.setTime(6000)
        helper.startSequence()
            .thenIdle(5)
            .thenWaitUntil {
                helper.finishLight() // the light in the hole goes out a while after it was closed
                helper.assertTrue(count(PazEntities.BROWN_COAT) > 50, "no Browncoats come out in the dark: the test says nothing")
            }
            .thenExecute {
                types.forEach { helper.assertTrue(count(it) == 0, "$it comes out by day outside a crypt") }
                chunk.setStartForStructure(structure, StructureStart(structure, chunk.pos, 0, PiecesContainer(listOf(piece))))
                chunk.addReferenceForStructure(structure, chunk.pos.pack())
                val counts = types.map { count(it) }
                chunk.setAllStarts(emptyMap()); chunk.setAllReferences(emptyMap())
                helper.assertTrue(counts.all { it > 50 }, "by day they come out in a crypt $counts times of 100")
            }
            .thenSucceed()
    }

    /** The blocks of all pieces as the generation places them, before the ageing. */
    private fun blocks(helper: GameTestHelper, pieces: List<Piece>): Map<BlockPos, BlockState> {
        val blocks = HashMap<BlockPos, BlockState>()
        val ops = helper.level.registryAccess().createSerializationContext(NbtOps.INSTANCE)
        for ((name, piece) in pieces.map { it.name to it.piece }) {
            val tag = helper.level.structureTemplateManager.get(id("$NAME/$name")).orElseThrow().save(CompoundTag())
            val palette = tag.getListOrEmpty(StructureTemplate.PALETTE_TAG).map { BlockState.CODEC.parse(ops, it).orThrow.rotate(piece.rotation) }
            val settings = StructurePlaceSettings().setRotation(piece.rotation)
            for (entry in tag.getListOrEmpty(StructureTemplate.BLOCKS_TAG)) {
                entry as CompoundTag
                val at = entry.getListOrEmpty(StructureTemplate.BLOCK_TAG_POS)
                val pos = BlockPos(at.getIntOr(0, 0), at.getIntOr(1, 0), at.getIntOr(2, 0))
                var state = palette[entry.getIntOr(StructureTemplate.BLOCK_TAG_STATE, 0)]
                if (state.`is`(Blocks.JIGSAW)) {
                    val final = entry.getCompoundOrEmpty(StructureTemplate.BLOCK_TAG_NBT).getStringOr("final_state", "minecraft:air").substringBefore('[')
                    state = BuiltInRegistries.BLOCK.getValue(Identifier.parse(final)).defaultBlockState()
                }
                blocks[StructureTemplate.calculateRelativePosition(settings, pos).offset(piece.position)] = state
            }
        }
        return blocks
    }

    private fun solid(state: BlockState) = state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
    private fun free(state: BlockState?) = state != null && state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty

    /** Everything reached from [start] by [next]. */
    private fun reach(start: BlockPos, next: (BlockPos) -> List<BlockPos>): Set<BlockPos> {
        val seen = hashSetOf(start)
        val queue = ArrayDeque(listOf(start))
        while (queue.isNotEmpty()) for (pos in next(queue.removeFirst())) if (seen.add(pos)) queue += pos
        return seen
    }

    /**
     * The crypts are whole: no opening leads out of the pieces into the earth, a player can walk from the pavilion to
     * every room, the spawner, the vault and every chest, and back up the stairs without a block to climb with.
     */
    fun walkable(helper: GameTestHelper) {
        for (seed in 1L..WALKED) {
            val crypt = layOut(helper, seed) ?: return helper.fail("the crypt cannot be laid out")
            val pieces = crypt.pieces
            val surface = crypt.surface
            val blocks = blocks(helper, pieces)
            val entrance = pieces.first().piece.boundingBox
            val trial = blocks.entries.single { it.value.`is`(Blocks.TRIAL_SPAWNER) }.key
            val vault = blocks.entries.single { it.value.`is`(Blocks.VAULT) }.key

            // air spreading from the trial comes to the surface by the stairs only
            val holes = sortedSetOf<BlockPos>()
            val air = reach(trial.above()) { pos ->
                Direction.entries.map { pos.relative(it) }.filter { to ->
                    val state = blocks[to]
                    if (state == null && to.y <= surface) holes += to
                    state != null && !solid(state)
                }
            }
            helper.assertTrue(holes.isEmpty(), "crypt $seed: ${holes.size} holes into the earth, the first at ${holes.firstOrNull()?.subtract(pieces.first().piece.position)}")
            helper.assertTrue(air.any { it.y > surface }, "crypt $seed: no air from the surface")

            // on foot: up and down by one block over stairs and slabs only
            fun stands(pos: BlockPos) = free(blocks[pos]) && free(blocks[pos.above()]) && blocks[pos.below()].let { it != null && !free(it) }
            fun step(pos: BlockPos) = blocks[pos]?.block.let { it is StairBlock || it is SlabBlock }
            fun steps(pos: BlockPos) = Direction.Plane.HORIZONTAL.flatMap { side ->
                val to = pos.relative(side)
                buildList {
                    if (stands(to)) add(to)
                    if (stands(to.above()) && free(blocks[pos.above(2)]) && step(to)) add(to.above())
                    if (stands(to.below()) && free(blocks[to.above()]) && step(pos.below())) add(to.below())
                }
            }
            val door = BlockPos.betweenClosed(entrance.minX(), surface + 1, entrance.minZ(), entrance.maxX(), surface + 1, entrance.maxZ())
                .map { it.immutable() }.filter { stands(it) && (it.x == entrance.minX() || it.x == entrance.maxX() || it.z == entrance.minZ() || it.z == entrance.maxZ()) }
            helper.assertTrue(door.isNotEmpty(), "crypt $seed: the pavilion is closed on every side")
            val walked = reach(door.first(), ::steps)
            fun beside(pos: BlockPos) = BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1)).any { it in walked }
            helper.assertTrue(beside(trial), "crypt $seed: no way on foot to the trial")
            helper.assertTrue(beside(vault), "crypt $seed: no way on foot to the vault")
            for ((pos, state) in blocks) {
                if (!state.`is`(Blocks.CHEST)) continue
                // a double chest opens from either half
                val halves = listOfNotNull(pos, pos.relative(ChestBlock.getConnectedDirection(state)).takeIf { state.getValue(ChestBlock.TYPE) != ChestType.SINGLE })
                val room = pieces.first { it.piece.boundingBox.isInside(pos) }
                helper.assertTrue(halves.any(::beside), "crypt $seed: the chest at ${pos.subtract(room.piece.position).toShortString()} of ${room.name} cannot be reached")
            }
            for (piece in pieces) {
                if (piece.name.startsWith("cap")) continue
                helper.assertTrue(walked.any { piece.piece.boundingBox.isInside(it) }, "crypt $seed: no way on foot into ${piece.name}")
            }
            // the same steps lead back up
            val up = reach(walked.first { it.distManhattan(vault) <= 2 }, ::steps)
            helper.assertTrue(door.any { it in up }, "crypt $seed: no way back up from the vault")
        }
        helper.succeed()
    }

    /** A zombie finds its way down the winding stair of the entrance, and up again: [walkable] with real feet. */
    fun stairs(helper: GameTestHelper) = stairs(helper, depth = 14)

    /** The same for the longest stair, three rounds and more. */
    fun longestStairs(helper: GameTestHelper) = stairs(helper, depth = 38)

    private fun stairs(helper: GameTestHelper, depth: Int) {
        // the template's own places: on the pavilion's floor by the open side, and before the way out below
        val top = helper.absolutePos(BlockPos(3, depth + 1, 1))
        val bottom = helper.absolutePos(BlockPos(3, 1, 5))
        val walker = PazEntities.BROWN_COAT.create(helper.level, null, top, EntitySpawnReason.EVENT, false, false)!!
        walker.goalSelector.removeAllGoals { true }
        walker.targetSelector.removeAllGoals { true }
        helper.level.addFreshEntity(walker)
        fun goTo(place: BlockPos, where: String): () -> Unit = {
            if (walker.navigation.isDone) walker.navigation.moveTo(place.x + 0.5, place.y.toDouble(), place.z + 0.5, 1.0)
            helper.assertTrue(walker.blockPosition().distManhattan(place) <= 1, "the zombie is stuck at ${walker.blockPosition().subtract(helper.absolutePos(BlockPos.ZERO)).toShortString()} on its way $where")
        }
        helper.startSequence()
            .thenWaitUntil(goTo(bottom, "down"))
            .thenExecute { walker.navigation.stop() }
            .thenWaitUntil(goTo(top, "up"))
            .thenExecute { walker.discard() }
            .thenSucceed()
    }

    private fun trial(helper: GameTestHelper, players: Int) {
        val level = helper.level
        val area = helper.bounds
        val pos = BlockPos.betweenClosedStream(area).map { it.immutable() }.filter { level.getBlockState(it).`is`(Blocks.TRIAL_SPAWNER) }.findFirst().orElse(null)
            ?: return helper.fail("no trial spawner in the trial's room")
        val key = item("crypt_key") ?: return helper.fail("no Crypt Key")
        val spawner = (level.getBlockEntity(pos) as TrialSpawnerBlockEntity).trialSpawner
        val here = List(players) { UUID.randomUUID() }
        spawner.setPlayerDetector { _, _, _, _, _ -> here }
        @Suppress("DEPRECATION", "removal")
        spawner.overridePeacefulAndMobSpawnRule() // the test server spawns no mobs
        val spawned = mutableMapOf<UUID, EntityType<*>>()
        var most = 0
        helper.onEachTick {
            val mobs = level.getEntitiesOfClass(Mob::class.java, area.inflate(4.0)) { it.isAlive }
            most = maxOf(most, mobs.size)
            mobs.forEach { spawned[it.uuid] = it.type }
            // two seconds of life each: enough for the others to come
            mobs.filter { it.tickCount > 60 }.forEach { it.kill(level) }
        }
        helper.startSequence()
            .thenWaitUntil {
                val state = level.getBlockState(pos).getValue(TrialSpawnerBlock.STATE)
                helper.assertTrue(state == TrialSpawnerState.COOLDOWN, "the trial is $state after ${spawned.size} mobs")
            }
            .thenExecute {
                val keys = level.getEntitiesOfClass(ItemEntity::class.java, area.inflate(4.0)) { it.item.`is`(key) }.sumOf { it.item.count }
                val ghost = BuiltInRegistries.ENTITY_TYPE.getValue(id("bedsheet_ghost"))
                // each of the six is drawn by lot: in one trial of eleven all are ghosts
                val both = setOf(ghost, PazEntities.ZOMBAT)
                val drawnFrom = spawner.normalConfig().spawnPotentialsDefinition().unwrap()
                    .map { it.value().entityToSpawn().getStringOr("id", "") }.toSet()
                helper.assertTrue(drawnFrom == both.map { EntityType.getKey(it).toString() }.toSet(), "the trial draws from $drawnFrom")
                helper.assertTrue(both.containsAll(spawned.values), "the trial is fought against ${spawned.values.toSet().map { it.toShortString() }}")
                helper.assertTrue(spawned.size == 6 + 2 * (players - 1), "${spawned.size} mobs for $players players")
                helper.assertTrue(most in 2..2 + players, "up to $most mobs at once for $players players")
                helper.assertTrue(keys == players, "$keys keys for $players players")
            }
            .thenSucceed()
    }

    /** The trial: six Bedsheet Ghosts and Zombats, up to three at once, and a Crypt Key at the end. */
    fun trialGivesTheKey(helper: GameTestHelper) = trial(helper, players = 1)

    /** Two players fight more of them, and each gets a key. */
    fun trialForTwo(helper: GameTestHelper) = trial(helper, players = 2)

    private fun player(helper: GameTestHelper): ServerPlayer {
        val server = helper.level.server
        val cookie = CommonListenerCookie.createInitial(GameProfile(UUID.randomUUID(), "sprout_crypt_test"), false)
        val player = ServerPlayer(server, helper.level, cookie.gameProfile(), cookie.clientInformation())
        val connection = Connection(PacketFlow.SERVERBOUND)
        EmbeddedChannel(connection)
        ServerGamePacketListenerImpl(server, connection, player, cookie) // sets the player's connection
        player.setGameMode(GameType.SURVIVAL) // the test server's players are creative and keep what they use
        return player
    }

    /** The vault opens to the Crypt Key alone, once for every player, and each gets loot. */
    fun vaultRewardsEachPlayer(helper: GameTestHelper) {
        val level = helper.level
        val pos = BlockPos.betweenClosedStream(helper.bounds).map { it.immutable() }.filter { level.getBlockState(it).`is`(Blocks.VAULT) }.findFirst().orElse(null)
            ?: return helper.fail("no vault in the vault room")
        val key = item("crypt_key") ?: return helper.fail("no Crypt Key")
        val first = player(helper)
        val second = player(helper)
        fun items() = level.getEntitiesOfClass(ItemEntity::class.java, helper.bounds.inflate(4.0))
        /** The keys left of one after [player] has used it on the vault. */
        fun use(player: ServerPlayer, item: Item): Int {
            val stack = ItemStack(item)
            // nobody stands near, so the vault has closed its eye: open it
            level.setBlockAndUpdate(pos, level.getBlockState(pos).setValue(VaultBlock.STATE, VaultState.ACTIVE))
            level.getBlockState(pos).useItemOn(stack, level, player, InteractionHand.MAIN_HAND, BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false))
            return stack.count
        }
        fun loot(who: String) {
            helper.assertTrue(level.getBlockState(pos).getValue(VaultBlock.STATE) == VaultState.INACTIVE, "the vault is still open")
            helper.assertTrue(items().isNotEmpty(), "nothing from the vault for $who")
        }
        helper.startSequence()
            .thenExecute {
                helper.assertTrue(use(first, Items.TRIAL_KEY) == 1, "the vault opens to a vanilla trial key")
                helper.assertTrue(use(first, key) == 0, "the vault does not take the Crypt Key")
            }
            .thenIdle(20)
            .thenWaitUntil { loot("the first player") }
            .thenExecute {
                items().forEach { it.discard() }
                helper.assertTrue(use(first, key) == 1, "the vault takes a second key from the same player")
                helper.assertTrue(use(second, key) == 0, "the vault does not take the second player's key")
            }
            .thenIdle(20)
            .thenWaitUntil { loot("the second player") }
            .thenSucceed()
    }

    private fun rolls(helper: GameTestHelper, table: String): List<List<ItemStack>> {
        val level = helper.level
        val loot = level.server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id(table)))
        helper.assertTrue(loot != LootTable.EMPTY, "no loot table $table")
        val params = LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO))).create(LootContextParamSets.CHEST)
        return List(LOOT_ROLLS) { loot.getRandomItems(params) }
    }

    /** What lies in the vault and in the chests of the corridors. */
    fun loot(helper: GameTestHelper) {
        val vault = rolls(helper, "chests/$NAME/vault")
        val graveBricks = item("grave_bricks") ?: return helper.fail("no grave bricks")
        val brainzFlag = item("brainz_flag")!!
        val plants = listOf("eyeblossom_watcher", "firefly_buddy", "grave_buster").map { BuiltInRegistries.ENTITY_TYPE.getValue(id(it)) }
        helper.assertTrue(vault.all { items -> items.any { it.`is`(graveBricks) || it.item === item("chiseled_grave_bricks") || it.item === item("mossy_grave_bricks") } }, "a vault without blocks of the crypt")
        for (items in vault) {
            val seeds = items.filter { it.`is`(PazItems.SEED_PACKET) }
            helper.assertTrue(seeds.sumOf { it.count } in 1..2, "a vault with ${seeds.size} seed packets")
            helper.assertTrue(seeds.all { it.get(DataComponents.ENTITY_DATA)?.type() in plants }, "a vault with seeds of ${seeds.map { it.get(DataComponents.ENTITY_DATA)?.type() }}")
        }
        fun share(item: Item) = vault.count { items -> items.any { it.`is`(item) } } * 100 / vault.size
        val flags = share(brainzFlag)
        val coffins = share(item("coffin")!!)
        helper.assertTrue(flags in 20..40, "$flags % of the vaults have a Brainz Flag")
        helper.assertTrue(coffins in 10..30, "$coffins % of the vaults have a coffin")
        val hats = share(item("straw_hat")!!)
        helper.assertTrue(hats in 2..16, "$hats % of the vaults have a Straw Hat")
        val corridor = rolls(helper, "chests/$NAME/corridor")
        helper.assertTrue(corridor.none { it.isEmpty() }, "an empty chest in a corridor")
        helper.succeed()
    }

    /** The crypt is found, its map is sold, its zombies come at night and in the dark, and its feats are rewarded. */
    fun registered(helper: GameTestHelper) {
        val level = helper.level
        val registries = level.registryAccess()
        val graveyard = ResourceKey.create(Registries.BIOME, id("graveyard"))
        val problems = StructuresGameTests.registrationProblems(helper, NAME, graveyard, tradeLevel = 3).toMutableList()
        val structure = registries.lookupOrThrow(Registries.STRUCTURE).get(ResourceKey.create(Registries.STRUCTURE, id(NAME))).orElse(null)
        val monsters = structure?.value()?.spawnOverrides()?.get(MobCategory.MONSTER)?.spawns()?.unwrap()?.map { it.value().type() }.orEmpty()
        val expected = listOf("browncoat", "bedsheet_ghost", "lantern_keeper", "zombat")
        val names = monsters.map { EntityType.getKey(it).path }
        if (names.toSet() != expected.toSet()) problems += "the monsters of the crypt are $names"
        // the original lets the Browncoat spawn anywhere, water included
        for (type in monsters - PazEntities.BROWN_COAT) if (SpawnPlacements.getPlacementType(type) != SpawnPlacementTypes.ON_GROUND) problems += "${type.toShortString()} has no spawn rules on the ground"
        for (feat in listOf("crypt_key", "open_crypt_vault")) if (level.server.advancements.get(id(feat)) == null) problems += "no advancement $feat"
        val trader = TagKey.create(Registries.VILLAGER_TRADE, Identifier.withDefaultNamespace("wandering_trader/uncommon"))
        val map = ResourceKey.create(Registries.VILLAGER_TRADE, id("wandering_trader/${NAME}_map"))
        if (registries.lookupOrThrow(Registries.VILLAGER_TRADE).get(trader).map { set -> set.none { it.`is`(map) } }.orElse(true)) problems += "the wandering trader never sells the map"

        for (name in listOf("grave_bricks", "cracked_grave_bricks", "mossy_grave_bricks", "chiseled_grave_bricks")) {
            val block = block(name)
            if (block == null) { problems += "no block $name"; continue }
            if (!block.defaultBlockState().`is`(BlockTags.MINEABLE_WITH_PICKAXE)) problems += "$name is not mined with a pickaxe"
            val drops = Block.getDrops(block.defaultBlockState(), level, helper.absolutePos(BlockPos.ZERO), null, null, ItemStack(Items.IRON_PICKAXE))
            if (drops.size != 1 || !drops.single().`is`(block.asItem())) problems += "$name drops $drops"
            val recipes = level.server.recipeManager.recipes.map { it.id().identifier() }
            if (recipes.none { it.namespace == PazMain.MODID && it.path.startsWith(name) }) problems += "no recipe for $name"
        }
        helper.assertTrue(problems.isEmpty(), problems.joinToString("; "))
        helper.succeed()
    }
}
