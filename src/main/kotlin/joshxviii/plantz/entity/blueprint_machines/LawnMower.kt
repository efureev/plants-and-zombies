package joshxviii.plantz.entity.blueprint_machines

import dev.efureev.sproutsquad.machines.LawnMowerDrive
import dev.efureev.sproutsquad.machines.PlayerMachines
import joshxviii.plantz.*
import joshxviii.plantz.entity.plant.ExplosivePlant.Companion.scaledExplosion
import joshxviii.plantz.item.BlueprintItem
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.DamageTypeTags
import net.minecraft.util.Mth
import net.minecraft.world.InteractionResult
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.*
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.gameevent.GameEvent
import net.minecraft.world.level.gamerules.GameRules
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.ICancellableEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.EventHooks
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import kotlin.math.max

/**
 * Pulled along by its handle, or driving by itself while it gets a redstone signal.
 * Sprout Squad: left alone it is the last line of defence ([LawnMowerDrive]).
 */
class LawnMower(type: EntityType<out LawnMower>, level: Level) : LivingEntity(type, level) {
    companion object {
        private val DATA_GRABBER_ID: EntityDataAccessor<Int> = SynchedEntityData.defineId(LawnMower::class.java, EntityDataSerializers.INT)
        private val AUTO_MOW_TIME_ID: EntityDataAccessor<Int> = SynchedEntityData.defineId(LawnMower::class.java, EntityDataSerializers.INT)
        /** Sprout Squad: true while the mower is on its last-defence run. */
        private val RUNNING: EntityDataAccessor<Boolean> = SynchedEntityData.defineId(LawnMower::class.java, EntityDataSerializers.BOOLEAN)

        const val MAX_HEALTH = 40f
        const val COLLISION_DAMAGE = 4f
        const val MAX_GRAB_RANGE = 8.0
        const val MAX_GRAB_RANGE_SQR = MAX_GRAB_RANGE * MAX_GRAB_RANGE
        const val MIN_GRAB_DISTANCE = 0.9
        const val MAX_GRAB_DISTANCE = 1.1
        const val AUTO_MOW_TIME = 160

        @JvmField var clientGrabHook: ((LawnMower) -> Unit)? = null

        fun isGrabbedBy(player: Player): Boolean =
            player.level().getEntitiesOfClass(LawnMower::class.java, player.boundingBox.inflate(MAX_GRAB_RANGE)) {
                it.grabberId == player.id
            }.isNotEmpty()

        /** A player pulling a mower uses nothing else (Fabric: UseBlockCallback, UseItemCallback, UseEntityCallback). */
        fun registerInteractionLock() {
            NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock::class.java) { event ->
                if (isGrabbedBy(event.entity)) { event.refuse(); event.cancellationResult = InteractionResult.FAIL }
            }
            NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickItem::class.java) { event ->
                if (isGrabbedBy(event.entity)) { event.refuse(); event.cancellationResult = InteractionResult.FAIL }
            }
            NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.EntityInteract::class.java) { event ->
                if (isGrabbedBy(event.entity)) { event.refuse(); event.cancellationResult = InteractionResult.FAIL }
            }
        }

        private fun ICancellableEvent.refuse() { isCanceled = true }
    }

    val actionAnimation = AnimationState()

    private val drive = LawnMowerDrive(this)
    private var handle: LawnMowerHandle? = null
    private var damageTaken = 0f
    private var grabDistance = 2.0

    var grabberId: Int
        get() = entityData.get(DATA_GRABBER_ID)
        private set(value) = entityData.set(DATA_GRABBER_ID, value)

    var autoMowTime: Int
        get() = entityData.get(AUTO_MOW_TIME_ID)
        private set(value) = entityData.set(AUTO_MOW_TIME_ID, value)

    var isRunning: Boolean
        get() = entityData.get(RUNNING)
        set(value) = entityData.set(RUNNING, value)

    var mowDamage: Float = COLLISION_DAMAGE

    val isGrabbed: Boolean get() = grabberId != -1
    val isAutoMowing: Boolean get() = autoMowTime > 0
    val isMowing: Boolean get() = isAutoMowing || isGrabbed
    /** Sprout Squad: the blades turn (animation, sound): mowing or on its last-defence run. */
    val isActive: Boolean get() = isMowing || isRunning

    override fun defineSynchedData(entityData: SynchedEntityData.Builder) {
        super.defineSynchedData(entityData)
        entityData.define(DATA_GRABBER_ID, -1)
        entityData.define(AUTO_MOW_TIME_ID, 0)
        entityData.define(RUNNING, false)
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.putInt("auto_mow_time", autoMowTime)
        output.putFloat("mow_damage", mowDamage)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        autoMowTime = input.getIntOr("auto_mow_time", 0)
        mowDamage = input.getFloatOr("mow_damage", COLLISION_DAMAGE)
    }

    override fun onSyncedDataUpdated(accessor: EntityDataAccessor<*>) {
        super.onSyncedDataUpdated(accessor)
        if (level().isClientSide && (accessor == DATA_GRABBER_ID || accessor == AUTO_MOW_TIME_ID || accessor == RUNNING)) {
            if (isActive) actionAnimation.startIfStopped(tickCount) else actionAnimation.stop()
        }
    }

    override fun getPickResult(): ItemStack = BlueprintItem.stackFor(this.type)

    fun startGrab(player: Player): InteractionResult {
        if (isRunning) return InteractionResult.PASS // Sprout Squad: nobody stops the last line of defence
        playSound(PazSounds.LAWN_MOWER_START)
        if (level().isClientSide) return InteractionResult.SUCCESS
        if (!isGrabbed) {
            val handleCenter = handle?.boundingBox?.center ?: position()
            grabDistance = player.eyePosition.distanceTo(handleCenter).coerceIn(MIN_GRAB_DISTANCE, MAX_GRAB_DISTANCE)
            grabberId = player.id
        }
        return InteractionResult.SUCCESS
    }

    fun release() {
        setRotation(clampYRot(yRot))
        autoMowTime = 0
        grabberId = -1
    }

    override fun canBeSeenAsEnemy(): Boolean = false
    override fun maxUpStep(): Float {
        return max(super.maxUpStep(), 1.0f)
    }

    private fun grabber(): Player? = level().getEntity(grabberId) as? Player

    override fun tick() {
        val level = level()
        if (level !is ServerLevel) {
            super.tick()
            if (isGrabbed) clientGrabHook?.invoke(this)
            return
        }

        ensureHandle()
        if (damageTaken > 0f) damageTaken -= 1f

        val player = grabber()
        if (isGrabbed && (player == null || !player.isAlive || player.isSpectator
                    || player.level() !== level || player.distanceToSqr(this) > MAX_GRAB_RANGE_SQR)) {
            release()
        }
        if (player != null && isGrabbed) pullToward(player)

        super.tick()
        if (!isRunning) autoMowWhenPowered()

        if (isMowing) {
            if (isInWater && tickCount % 5 == 0) this.hurtServer(level, this.damageSources().drown(), 1.5f)
            if (tickCount % 20 == 0) level.sendParticles(ParticleTypes.SMOKE, x, y+0.6, z, 1, 0.0, 0.0, 0.0, 0.0)
            player?.let { setRotation(Mth.rotLerp(0.3f, yRot, player.yRot)) }
            damageNearby(level, player)
            mowBlocks(level, player)
            if (isAutoMowing) {
                if (onGround()) deltaMovement = deltaMovement.add(lookAngle.scale(0.075))
                autoMowTime--
            }
        } else drive.tick()
        if (!isRemoved) handle?.followMower(this)
    }

    override fun doPush(entity: Entity) {
        if (!isActive) super.doPush(entity)
    }

    private fun pullToward(player: Player) {
        val handleCenter = handle?.boundingBox?.center ?: return
        val target = player.eyePosition.add(player.lookAngle.scale(grabDistance).add(0.0, -0.68, 0.0))
        var velocity = target.subtract(handleCenter).scale(0.5)
        if (velocity.lengthSqr() > 0.8 * 0.8) velocity = velocity.normalize().scale(0.8)
        deltaMovement = Vec3(velocity.x, velocity.y.coerceIn(-0.5, 0.5), velocity.z)
        needsSync = true
    }

    private fun setRotation(yaw: Float) {
        yRot = yaw
        yBodyRot = yaw
        yHeadRot = yaw
    }

    private fun autoMowWhenPowered() {
        val level = level() as? ServerLevel?: return
        val here = BlockPos.containing(this.position())
        if (level.getBestOwnOrNeighbourSignal(here) != 0) autoMowTime = AUTO_MOW_TIME
    }

    internal fun mowBlocks(level: ServerLevel, player: Player?) {
        val blockstate = level.getBlockState(blockPosition())
        if (!blockstate.`is`(PazTags.BlockTags.LAWN_MOWABLE)) return
        // Sprout Squad: only where the player may build (spawn protection, Adventure mode) or, by itself, mobs may
        val allowed = if (player != null) player.mayBuild() && level.mayInteract(player, blockPosition()) else EventHooks.canEntityGrief(level, this)
        if (allowed) level.destroyBlock(blockPosition(), true, player)
    }

    private fun damageNearby(level: ServerLevel, player: Player?) {
        val source = damageSources().source(PazDamageTypes.MOWED, player?:this)
        // Sprout Squad: players, plants, pets and the players' own machines are never hit, as on the last-defence run
        val targets = level.getEntitiesOfClass(LivingEntity::class.java, boundingBox.inflate(0.1)) {
            it !== this && it !is LawnMower && it.isAlive && !it.isAlliedTo(player) && !PlayerMachines.isSafeFromMower(it)
        }
        for (target in targets) target.hurtServer(level, source, mowDamage)
    }

    private fun ensureHandle() {
        val current = handle
        if (current != null && !current.isRemoved) return
        val created = LawnMowerHandle(PazEntities.LAWN_MOWER_HANDLE, level())
        created.setParent(this)
        created.followMower(this)
        level().addFreshEntity(created)
        handle = created
    }

    override fun hurtServer(level: ServerLevel, source: DamageSource, damage: Float): Boolean {
        if (isRemoved) return true
        // Sprout Squad: only a player, water while mowing, /kill and the void can break the mower; monsters cannot break
        // the last line of defence
        if (source.`is`(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            destroy(level, drop = false)
            return true
        }
        if (source.entity !is Player && !source.`is`(DamageTypes.DROWN)) return false
        if (isInvulnerableToBase(source)) return false

        hurtTime = 10
        hurtDuration = 10
        level.broadcastEntityEvent(this, 2.toByte())
        markHurt()
        damageTaken += damage * 10f
        gameEvent(GameEvent.ENTITY_DAMAGE, source.entity)

        val creative = (source.entity as? Player)?.abilities?.instabuild == true
        if (creative || damageTaken > MAX_HEALTH) {
            destroy(level, drop = !creative)
            if (source.`is`(DamageTypes.DROWN)) scaledExplosion(scale = 0.5f, playSound = true)
        }
        return true
    }

    private fun destroy(level: ServerLevel, drop: Boolean) {
        release()
        discard()
        if (drop && level.gameRules.get(GameRules.ENTITY_DROPS)) {
            val item = PazItems.BRAINZ_ALLOY.defaultInstance.copyWithCount(PazConfig.getAlloyCost(this.type))
            spawnAtLocation(level, item)
        }
    }

    override fun remove(reason: RemovalReason) {
        handle?.discard()
        handle = null
        super.remove(reason)
    }

    // never pushed: idle it holds its spot, running it must keep its line
    override fun isPushable(): Boolean = false

    override fun getMainArm(): HumanoidArm = HumanoidArm.RIGHT
}
