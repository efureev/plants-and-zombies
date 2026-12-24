package dev.efureev.sproutsquad.content.zombie

import dev.efureev.sproutsquad.registry.SquadEffects
import dev.efureev.sproutsquad.registry.SquadEntities
import dev.efureev.sproutsquad.registry.SquadSounds
import joshxviii.plantz.PazTags
import joshxviii.plantz.ai.ZombieState
import joshxviii.plantz.ai.goal.SummonMinionsGoal
import joshxviii.plantz.entity.zombie.PazZombie
import joshxviii.plantz.isHypnotized
import joshxviii.plantz.isZombieFireworkExplosion
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.UUIDUtil
import net.minecraft.core.particles.BlockParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.util.Mth
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.pathfinder.PathType
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.jvm.optionals.getOrNull
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Scarecrow Lord, a boss: a scarecrow that woke up and took the crows into its service.
 *
 * - He calls crows ([ZombieCrow]), three at a time.
 * - At three quarters, a half and a quarter of his health he vanishes in a puff of straw and stands still among [DOUBLES]
 *   straw doubles, mending himself. Whoever hits him has found him: he is dazed for two seconds, in which he can not
 *   vanish again. A double falls apart at the first hit. Only the real one has a crow on his hat, and it caws;
 *   and only the real one can be spotted by an Eyeblossom Watcher.
 *
 * A double is this same entity with [isDouble] set: it looks the same to everybody, drops nothing, takes no part in a raid, and
 * falls apart as soon as its lord is found, has come out or is gone.
 */
class ScarecrowLord(type: EntityType<out ScarecrowLord>, level: Level) : PazZombie(type, level) {
    companion object {
        const val MAX_HEALTH = 200.0
        const val ARMOR = 2.0
        const val DAMAGE = 5.0
        const val SPEED = 0.24
        const val WIDTH = 0.8f
        const val HEIGHT = 2.5f
        const val EYE_HEIGHT = 2.1f

        const val DOUBLES = 3
        /** When his health falls to these shares of it, he hides: once for each. */
        private val HIDES_AT = floatArrayOf(0.75f, 0.5f, 0.25f)
        private const val HIDE_TICKS = 160
        private const val HEAL_INTERVAL = 10
        private const val HEAL_SHARE = 0.005f
        private const val CAW_INTERVAL = 45
        private const val CROW_MOVES_TICKS = 5f
        private const val DAZED_TICKS = 40
        private const val CALL_TICKS = 42
        /** Goals tick every second tick: 13 to 17 seconds with the goal's own up to 49 more. */
        private const val CALL_PAUSE = 128

        private const val NEAREST_PLACE = 3.0
        private const val FARTHEST_PLACE = 7.0
        private const val PLACES_APART = 2.2
        private const val PLACE_TRIES = 60
        private val STEPS_UP_AND_DOWN = listOf(0, 1, -1, 2, -2, 3, -3)

        /** A chunk's entities do not load all at once: a double waits for its lord this long. */
        private const val ORPHAN_TICKS = 40
        /** The client leaves out the first frames in a new place, or everybody would see him slide there (see the renderer). */
        private const val UNSEEN_TICKS = 5

        private const val TAG_DOUBLE = "sproutsquad:double"
        private const val TAG_LORD = "sproutsquad:lord"
        private const val TAG_HIDING = "sproutsquad:hiding"
        private const val TAG_HIDDEN = "sproutsquad:times_hidden"
        private const val TAG_TICKS = "sproutsquad:act_ticks"
        private const val TAG_CROWS = "sproutsquad:crows"

        private val DOUBLE: EntityDataAccessor<Boolean> = SynchedEntityData.defineId(ScarecrowLord::class.java, EntityDataSerializers.BOOLEAN)
        private val ACT: EntityDataAccessor<Int> = SynchedEntityData.defineId(ScarecrowLord::class.java, EntityDataSerializers.INT)
        private val CALLING: EntityDataAccessor<Boolean> = SynchedEntityData.defineId(ScarecrowLord::class.java, EntityDataSerializers.BOOLEAN)
    }

    private enum class Act { FIGHTS, HIDES, DAZED }

    init {
        xpReward = 50
    }

    private var act: Act
        get() = Act.entries.getOrElse(entityData.get(ACT)) { Act.FIGHTS }
        set(value) {
            entityData.set(ACT, value.ordinal)
            actTicks = 0
        }
    private var actTicks = 0

    val isHiding: Boolean get() = act == Act.HIDES
    val isDazed: Boolean get() = act == Act.DAZED

    /** One of his straw doubles, not himself. */
    var isDouble: Boolean
        get() = entityData.get(DOUBLE)
        private set(value) = entityData.set(DOUBLE, value)

    /** Calls the crows: arms up. */
    var isCalling: Boolean
        get() = entityData.get(CALLING)
        private set(value) {
            entityData.set(CALLING, value)
            callTicks = 0
        }
    private var callTicks = 0
    /** Whether anybody sees him call: not while he plays the plain scarecrow. */
    val armsUp: Boolean get() = isCalling && !standsStill

    /** How many of [HIDES_AT] are behind him. */
    private var timesHidden = 0
    private val crows = mutableSetOf<UUID>()

    /** For a double: whose it is, and for how long he has not been around. */
    private var lordId: UUID? = null
    private var orphanTicks = 0

    /** On the client: whether he or a double has only just turned up here. */
    val isUnseen: Boolean get() = unseenTicks > 0
    private var unseenTicks = 0
    private var hidingSince = 0

    /** On the client: how far the crow is out of his hat, 0 to 1. While he hides, it ducks and only looks out to caw. */
    fun crowOut(partialTicks: Float): Float {
        if (!isHiding) return 1f
        val time = tickCount - hidingSince + partialTicks
        val half = CAW_INTERVAL / 2f
        if (time < half) return (1f - time / CROW_MOVES_TICKS).coerceAtLeast(0f)
        val toCaw = abs((time + half) % CAW_INTERVAL - half)
        return (2f - toCaw / CROW_MOVES_TICKS).coerceIn(0f, 1f)
    }

    private val standsStill: Boolean get() = isDouble || act != Act.FIGHTS

    override fun defineSynchedData(entityData: SynchedEntityData.Builder) {
        super.defineSynchedData(entityData)
        entityData.define(DOUBLE, false)
        entityData.define(ACT, Act.FIGHTS.ordinal)
        entityData.define(CALLING, false)
    }

    override fun onSyncedDataUpdated(accessor: EntityDataAccessor<*>) {
        super.onSyncedDataUpdated(accessor)
        if (level().isClientSide && (accessor == ACT && isHiding || accessor == DOUBLE && isDouble)) {
            unseenTicks = UNSEEN_TICKS
            hidingSince = tickCount
        }
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.putBoolean(TAG_DOUBLE, isDouble)
        output.storeNullable(TAG_LORD, UUIDUtil.CODEC, lordId)
        output.putBoolean(TAG_HIDING, isHiding)
        output.putInt(TAG_TICKS, actTicks)
        output.putInt(TAG_HIDDEN, timesHidden)
        output.store(TAG_CROWS, UUIDUtil.CODEC_SET, crows)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        isDouble = input.getBooleanOr(TAG_DOUBLE, false)
        lordId = input.read(TAG_LORD, UUIDUtil.CODEC).getOrNull()
        act = if (input.getBooleanOr(TAG_HIDING, false)) Act.HIDES else Act.FIGHTS
        actTicks = input.getIntOr(TAG_TICKS, 0).coerceIn(0, HIDE_TICKS)
        timesHidden = input.getIntOr(TAG_HIDDEN, 0).coerceIn(0, HIDES_AT.size)
        crows.clear()
        input.read(TAG_CROWS, UUIDUtil.CODEC_SET).ifPresent(crows::addAll)
    }

    override fun registerGoals() {
        super.registerGoals()
        goalSelector.addGoal(1, SummonMinionsGoal(this, SquadEntities.ZOMBIE_CROW.get(), { crows },
            isSummoning = { isCalling },
            beginSummoning = {
                isCalling = true
                playSound(SquadSounds.SCARECROW_LORD_CALL.get(), 1.5f, 0.95f + random.nextFloat() * 0.1f)
            },
            configureMinion = ::letCrowOut,
            delay = CALL_PAUSE))
    }

    /** Out of his sleeves, not out of the ground like other zombies that are called. */
    private fun letCrowOut(crow: PazZombie) {
        val angle = random.nextDouble() * Math.PI * 2.0
        crow.snapTo(x + cos(angle) * 0.6, y + 1.7, z + sin(angle) * 0.6, yRot, 0f)
        if (!level().noCollision(crow)) crow.snapTo(x, y + 1.7, z, yRot, 0f) // a wall at his elbow: where he stands there is room
        crow.target = target
    }

    override fun tick() {
        super.tick()
        if (unseenTicks > 0) {
            unseenTicks--
            hurtTime = 0 // he would still be red from the hit that made him hide
        }
        val level = level() as? ServerLevel ?: return
        if (isRemoved || !isAlive) return
        if (isDouble) return standFor(level)
        when (act) {
            Act.HIDES -> hideAndMend(level)
            Act.DAZED -> if (++actTicks >= DAZED_TICKS) act = Act.FIGHTS
            Act.FIGHTS -> {
                if (isCalling && ++callTicks >= CALL_TICKS) isCalling = false
                if (state == ZombieState.IDLE && wantsToHide()) hide(level)
            }
        }
    }

    // region Hide and seek
    private fun wantsToHide() = timesHidden < HIDES_AT.size && health <= maxHealth * HIDES_AT[timesHidden]

    private fun hide(level: ServerLevel) {
        while (wantsToHide()) timesHidden++ // one hit may take him past two marks
        val places = findPlaces(level)
        if (places.size < 2) return // nowhere to put a double: he fights on
        stopRiding()
        puffOfStraw(level)
        playSound(SquadSounds.SCARECROW_LORD_VANISH.get(), 1.2f, 0.95f + random.nextFloat() * 0.1f)
        val enemy = target?.position()
        act = Act.HIDES
        navigation.stop()
        clearFire()
        activeEffects.filter(::givesAway).forEach { removeEffect(it.effect) }
        standAt(level, places.removeAt(random.nextInt(places.size)), enemy)
        for (place in places) {
            val double = SquadEntities.SCARECROW_LORD.get().create(level, EntitySpawnReason.MOB_SUMMONED) ?: continue
            double.isDouble = true
            double.lordId = uuid
            double.customName = customName
            double.isCustomNameVisible = isCustomNameVisible
            double.standAt(level, place, enemy)
            level.addFreshEntity(double)
        }
    }

    /** The swirls of an effect would tell him from his doubles. The marks of an Eyeblossom Watcher are meant to. */
    private fun givesAway(effect: MobEffectInstance) =
        effect.isVisible && !effect.`is`(SquadEffects.SPOTTED) && !effect.`is`(MobEffects.GLOWING)

    /** Still as a scarecrow, facing the enemy: all of them the same way. */
    private fun standAt(level: ServerLevel, place: Vec3, enemy: Vec3?) {
        val yaw = if (enemy == null) random.nextFloat() * 360f else (Mth.atan2(enemy.z - place.z, enemy.x - place.x) * Mth.RAD_TO_DEG).toFloat() - 90f
        snapTo(place, yaw, 0f)
        yHeadRot = yaw
        yBodyRot = yaw
        deltaMovement = Vec3.ZERO
        setOnGround(true)
        puffOfStraw(level)
    }

    private fun hideAndMend(level: ServerLevel) {
        actTicks++
        if (actTicks % HEAL_INTERVAL == 0) heal(maxHealth * HEAL_SHARE)
        if (actTicks % CAW_INTERVAL == 0) playSound(SquadSounds.ZOMBIE_CROW_AMBIENT.get(), 1f, 0.9f + random.nextFloat() * 0.2f)
        if (actTicks >= HIDE_TICKS) {
            act = Act.FIGHTS
            puffOfStraw(level)
        }
    }

    /** What a double does: stands there for as long as its lord hides. */
    private fun standFor(level: ServerLevel) {
        val lord = lordId?.let { level.getEntity(it) as? ScarecrowLord }
        when {
            lord == null -> if (++orphanTicks > ORPHAN_TICKS) fallApart(level)
            !lord.isAlive || !lord.isHiding -> fallApart(level)
            else -> {
                orphanTicks = 0
                health = lord.health // a health display must not tell them apart either
            }
        }
    }

    private fun fallApart(level: ServerLevel) {
        puffOfStraw(level)
        playSound(SquadSounds.SCARECROW_LORD_FALL_APART.get(), 1f, 0.9f + random.nextFloat() * 0.2f)
        discard()
    }

    override fun hurtServer(level: ServerLevel, source: DamageSource, damage: Float): Boolean {
        if (isDouble) {
            if (isRemoved || isInvulnerableTo(level, source) || isFromZombies(source)) return false
            fallApart(level)
            return true
        }
        val hid = isHiding
        val hurt = super.hurtServer(level, source, damage)
        // a hit is what somebody does to him: fire and cactuses find nobody
        if (hurt && hid && isAlive && source.entity != null) {
            act = Act.DAZED
            playSound(SquadSounds.SCARECROW_LORD_FOUND.get(), 1.2f, 1f)
            level.sendParticles(ParticleTypes.CRIT, x, y + HEIGHT, z, 24, 0.4, 0.2, 0.4, 0.3)
        }
        return hurt
    }

    /** Zombies do not hurt zombies, unless hypnotized (PazZombie.hurtServer). */
    private fun isFromZombies(source: DamageSource) =
        (source.`is`(PazTags.DamageTypes.IGNORED_BY_ZOMBIES) || source.isZombieFireworkExplosion()) && !source.directEntity.isHypnotized()

    /** Up to one more place than there are doubles: around him, on firm ground, in his sight, free, and not next to each other. */
    private fun findPlaces(level: ServerLevel): MutableList<Vec3> {
        val places = mutableListOf<Vec3>()
        repeat(PLACE_TRIES) {
            if (places.size > DOUBLES) return places
            val angle = random.nextDouble() * Math.PI * 2.0
            val distance = Mth.lerp(random.nextDouble(), NEAREST_PLACE, FARTHEST_PLACE)
            val column = BlockPos.containing(x + cos(angle) * distance, y, z + sin(angle) * distance)
            if (!level.isLoaded(column)) return@repeat
            val place = STEPS_UP_AND_DOWN.firstNotNullOfOrNull { step -> column.above(step).takeIf { canStandAt(level, it) } } ?: return@repeat
            val feet = Vec3.atBottomCenterOf(place)
            if (places.none { it.distanceToSqr(feet) < PLACES_APART * PLACES_APART }) places += feet
        }
        return places
    }

    private fun canStandAt(level: ServerLevel, pos: BlockPos): Boolean {
        val floor = pos.below()
        if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) return false
        // not in water, fire or a berry bush either
        if (WalkNodeEvaluator.getPathTypeStatic(this, pos) != PathType.WALKABLE) return false
        val feet = Vec3.atBottomCenterOf(pos)
        val box = type.dimensions.makeBoundingBox(feet)
        if (!level.noCollision(this, box) || level.containsAnyLiquid(box)) return false
        if (level.getEntitiesOfClass(LivingEntity::class.java, box.inflate(0.1)) { it !== this }.isNotEmpty()) return false
        val sight = ClipContext(eyePosition, feet.add(0.0, eyeHeight.toDouble(), 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)
        return level.clip(sight).type == HitResult.Type.MISS // not on the other side of a wall
    }

    private fun puffOfStraw(level: ServerLevel) {
        level.sendParticles(BlockParticleOption(ParticleTypes.BLOCK, Blocks.HAY_BLOCK.defaultBlockState()), x, y + HEIGHT / 2, z, 60, 0.35, 0.7, 0.35, 0.1)
        level.sendParticles(ParticleTypes.POOF, x, y + HEIGHT / 2, z, 12, 0.35, 0.7, 0.35, 0.02)
    }
    // endregion

    // region He and his doubles stand like posts
    override fun isImmobile(): Boolean = standsStill || super.isImmobile()
    override fun isPushable(): Boolean = !standsStill && super.isPushable()
    override fun canRide(vehicle: Entity): Boolean = !standsStill && super.canRide(vehicle)
    override fun canBeAffected(newEffect: MobEffectInstance): Boolean =
        !isDouble && !(isHiding && givesAway(newEffect)) && super.canBeAffected(newEffect)
    // endregion

    // region A pole and two crossed sticks hold nothing and wear nothing
    override fun handleAttributes(difficultyModifier: Float, spawnReason: EntitySpawnReason) {}
    override fun canPickUpLoot(): Boolean = false
    override fun canHoldItem(itemStack: ItemStack): Boolean = false
    override fun canEquipBalloons(): Boolean = false
    override fun canEquipDuckyInWater(): Boolean = false
    // endregion

    // region Sounds
    override fun playAmbientSound() {
        if (!standsStill) super.playAmbientSound()
    }
    override fun getAmbientSound(): SoundEvent = SquadSounds.SCARECROW_LORD_AMBIENT.get()
    override fun getHurtSound(source: DamageSource): SoundEvent = SquadSounds.SCARECROW_LORD_HURT.get()
    override fun getDeathSound(): SoundEvent = SquadSounds.SCARECROW_LORD_DEATH.get()
    override fun getStepSound(): SoundEvent = SoundEvents.WOOD_STEP
    // endregion
}
