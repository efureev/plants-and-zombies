package joshxviii.plantz.item

import joshxviii.plantz.*
import joshxviii.plantz.block.entity.SunBatteryBlockEntity
import joshxviii.plantz.entity.PlantPotMinecart
import joshxviii.plantz.entity.plant.GraveBuster
import joshxviii.plantz.entity.plant.MarigoldColor
import joshxviii.plantz.entity.plant.Plant
import joshxviii.plantz.entity.plant.PlantTier
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.stats.Stats
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySelector
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.TamableAnimal
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.TypedEntityData
import net.minecraft.world.item.component.UseCooldown
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.LiquidBlock
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.gameevent.GameEvent
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import java.util.*
import kotlin.jvm.optionals.getOrNull

/**
 *TODO: create a centralized way to place / use plants
 * Should work for [PlantHeadAttachment], [GardeningGloveItem], and [SeedPacketItem]
 * Should work with Plant Interactions, Plant Pot Helmet.
**/
class SeedPacketItem(properties: Properties) : Item(properties) {

    override fun getName(itemStack: ItemStack): Component {
        val entityData = itemStack.get(DataComponents.ENTITY_DATA) ?: return super.getName(itemStack)
        val entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entityData.type())
        var entityName: Component = Component.translatable("entity.${entityId.namespace}.${entityId.path}")
//        if (entityData.type() == PazEntities.MARIGOLD) {
//            val color = MarigoldColor.fromName(entityData.copyTagWithoutId().getString("color").getOrNull())
//            if (color != MarigoldColor.NONE) entityName = Component.translatable("entity.sproutsquad.marigold.color.${color.name.lowercase()}")
//        }
        return Component.translatable("item.sproutsquad.seed_packet.entity", entityName)
    }

    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        return Companion.use(level, player, hand)
    }

    override fun useOn(context: UseOnContext): InteractionResult {
        return Companion.useOn(context)
    }

    companion object {
        val previewEntities = HashMap<EntityType<*>, Entity?>()

        fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
            val itemStack = player.getItemInHand(hand)

            val entityData = itemStack.get(DataComponents.ENTITY_DATA)
            val entityType = entityData?.type()
            val waterPlaceable = entityType!=null && BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(entityType).`is`(PazTags.EntityTypes.PLANTABLE_ON_WATER)

            if (!waterPlaceable) return InteractionResult.PASS
            val hitResult = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY)
            if (hitResult.type != HitResult.Type.BLOCK) return InteractionResult.PASS
            else if (level is ServerLevel) {
                val pos: BlockPos = hitResult.blockPos
                if (level.getBlockState(pos).block !is LiquidBlock) return InteractionResult.PASS
                else if (level.mayInteract(player, pos) && player.mayUseItemAt(pos, hitResult.direction, itemStack)) {
                    val result = tryPlant(level, player, itemStack, pos, UseOnContext(player, hand, hitResult).clickedFace, player.direction, checkWater = true)
                    if (result === InteractionResult.SUCCESS) player.awardStat(Stats.ITEM_USED.get(itemStack.item))

                    return result
                } else return InteractionResult.FAIL
            }
            return InteractionResult.SUCCESS
        }

        fun useOn(context: UseOnContext): InteractionResult {
            val level: Level = context.level
            if (level !is ServerLevel) return InteractionResult.SUCCESS
            else {
                val itemStack = context.itemInHand
                val type = itemStack.get(DataComponents.ENTITY_DATA)?.type()
                val pos: BlockPos = context.clickedPos
                val blockState = level.getBlockState(pos)
                val clickedFace: Direction = if (blockState.`is`(PazTags.BlockTags.PLANT_POT)) Direction.UP else context.clickedFace
                val spawnPos = if (blockState.getCollisionShape(level, pos).isEmpty) pos
                else if (blockState.`is`(PazBlocks.GRAVESTONE) && type == PazEntities.GRAVE_BUSTER) pos.above()
                else pos.relative(clickedFace)

                return tryPlant(level, context.player, itemStack, spawnPos, clickedFace, context.horizontalDirection)
            }
        }

        fun tryPlant(
            level: Level,
            player: Player?,
            itemStack: ItemStack,
            pos: BlockPos,
            face: Direction,
            horizontalDir: Direction,
            checkWater: Boolean = false,
            ignoreSunRequirement: Boolean = false,
            consumeItem: Boolean = true
        ): InteractionResult {
            if (level !is ServerLevel || player == null) return InteractionResult.PASS

            val entityData = itemStack.get(DataComponents.ENTITY_DATA)
            val entityType = entityData?.type()
            // Sprout Squad: the cooldown belongs to the plant type, not only to the stack that was used
            if (consumeItem && !ignoreSunRequirement && dev.efureev.sproutsquad.fixes.PlantingCooldown.refuse(player, entityType)) return InteractionResult.FAIL

            val spawnPos = if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty) pos
            else pos.relative(face)

            val availableSun = player.getTotalSun()
            val sunCost = itemStack.get(PazComponents.SUN_COST)?.getSunCost(entityType) ?: 0
            if (!ignoreSunRequirement && sunCost > availableSun && !player.hasInfiniteMaterials()) {
                player.sendOverlayMessage(
                    Component.translatable("message.sproutsquad.not_enough_item", PazItems.SUN.name(), availableSun, sunCost).withStyle(ChatFormatting.RED)
                )
                return InteractionResult.FAIL
            }

            val entity = entityType?.create(
                level,
                EntityType.createDefaultStackConfig(level, itemStack, player),
                spawnPos,
                EntitySpawnReason.SPAWN_ITEM_USE,
                !checkWater,
                face == Direction.UP
            )?: return InteractionResult.FAIL
            entityData.loadInto(entity)
            // Sprout Squad: not for a glove that moves a plant (it healed it for free)
            (entity as? Plant)?.applyAffinity(healToFull = consumeItem)

            if (entity is Plant) {

                val entityLimit = PazConfig.getEntityLimit(entityType)
                if (entityLimit > -1 && !player.hasInfiniteMaterials()) {
                    // Sprout Squad: with coopPlanting off the limit counts the owner's plants, so the owner is set first
                    entity.setOwnerReference(net.minecraft.world.entity.EntityReference.of(player))
                    if (entity.isOverEntityLimit()) {
                        player.sendOverlayMessage(
                            Component.translatable("message.sproutsquad.entity_limit", entityType.description.copy().withStyle(ChatFormatting.RED)).withStyle(ChatFormatting.DARK_RED)
                        )
                        return InteractionResult.FAIL
                    }
                }

                val spawnBlockCollisionShape = level.getBlockState(spawnPos).getCollisionShape(level, spawnPos).let { if (it.isEmpty.not()) it.bounds() else null }
                val entityBox = entity.boundingBox.move(spawnPos.multiply(-1))
                val blockBelow = level.getBlockState(spawnPos.below())
                if (
                    !(entity.canPlaceOn(blockBelow) || checkWater)
                    || !(spawnBlockCollisionShape==null || !entityBox.intersects(spawnBlockCollisionShape))
                    || !entity.hasRoomAt(level, spawnPos) // Sprout Squad: tall plants
                ) {
                    player.sendOverlayMessage(
                        Component.translatable("message.sproutsquad.cannot_place", entity.name.copy().withStyle(ChatFormatting.RED)).withStyle(ChatFormatting.DARK_RED)
                    )
                    return InteractionResult.FAIL
                }
                val yaw =
                    if (blockBelow.`is`(PazTags.BlockTags.PLANT_POT) || (blockBelow.`is`(PazBlocks.GRAVESTONE) && entity is GraveBuster))
                        blockBelow.getOptionalValue(BlockStateProperties.HORIZONTAL_FACING).getOrNull()?.toYRot()
                            ?:
                            horizontalDir.opposite.toYRot()
                    else
                        horizontalDir.opposite.toYRot()
                entity.yRot = yaw
                entity.yHeadRot = yaw
                entity.yBodyRot = yaw

                entity.let {
                    // Sprout Squad: also not into the side of a plant wider than its block (a Corn Cannon)
                    if (entity.isOverlappingWithOther() || entity.isInsideAnother()) {
                        player.sendOverlayMessage(
                            Component.translatable("message.sproutsquad.already_planted").withStyle(ChatFormatting.RED)
                        )
                        return InteractionResult.FAIL
                    }
                }
            }

            if (!level.addFreshEntity(entity)) {
                entity.discard()
                return InteractionResult.FAIL
            }

            // Sprout Squad: the plantCooldownEnabled option was never applied to planting. Only for real
            // planting (not a gardening glove move); the stacks are not changed, so they keep stacking.
            if (consumeItem && !ignoreSunRequirement) dev.efureev.sproutsquad.fixes.PlantingCooldown.start(player, entityType, sunCost)
            if (consumeItem) itemStack.consume(1, player)
            if (!player.hasInfiniteMaterials() && !ignoreSunRequirement) {
                player.removeSunFromStorageAndInventory(sunCost)
            }
            entity.playSound(SoundEvents.BIG_DRIPLEAF_PLACE)
            if (entity is TamableAnimal) entity.tame(player)
            level.gameEvent(player, GameEvent.ENTITY_PLACE, spawnPos)

            return InteractionResult.SUCCESS
        }

        fun tryPlantFromDispenser(
            level: ServerLevel,
            itemStack: ItemStack,
            dispenserPos: BlockPos,
            pos: BlockPos,
            face: Direction,
            horizontalDir: Direction,
        ): Boolean {
            val entityData = itemStack.get(DataComponents.ENTITY_DATA) ?: return false
            val entityType = entityData.type()

            val sunCost = itemStack.get(PazComponents.SUN_COST)?.getSunCost(entityType) ?: 0
            val battery = SunBatteryBlockEntity.findAttachedSunBattery(level, dispenserPos, sunCost)?: return false

            // Sprout Squad: the spot in front must be free (both branches were `pos`, so a plant went into a solid block)
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty) return false
            val spawnPos = pos

            val plantPotCart = level.getEntitiesOfClass(PlantPotMinecart::class.java, AABB(spawnPos), EntitySelector.NO_SPECTATORS).firstOrNull()
            if (plantPotCart != null && plantPotCart.passengers.isNotEmpty()) return false // Sprout Squad: plants piled up in one cart

            val entity = entityType.create(
                level,
                EntityType.createDefaultStackConfig(level, itemStack, null),
                spawnPos,
                EntitySpawnReason.DISPENSER,
                true,
                face == Direction.UP
            ) ?: return false

            entityData.loadInto(entity)
            (entity as? Plant)?.applyAffinity(healToFull = true)

            if (plantPotCart == null && entity is Plant) {
                val blockBelow = level.getBlockState(spawnPos.below())
                if (!entity.canPlaceOn(blockBelow) || !entity.hasRoomAt(level, spawnPos)) return false // Sprout Squad: tall plants

                if (level.getEntitiesOfClass(Plant::class.java, AABB(spawnPos)).isNotEmpty()) return false
                val yaw = horizontalDir.toYRot()
                entity.yRot = yaw
                entity.yBodyRot = yaw
                entity.yHeadRot = yaw
            }

            // Sprout Squad: a plant goes to the nearest player within 64 blocks; with nobody there nothing is planted
            // (a wild plant fights players and plants)
            val owner = if (entity is TamableAnimal) level.getNearestPlayer(entity, 64.0) ?: run { entity.discard(); return false } else null
            // Sprout Squad: the plant limit applies to dispensers as to players (a redstone clock planted without end);
            // it counts the owner's plants, so the owner is set first
            if (entity is Plant && owner != null && PazConfig.getEntityLimit(entityType) > -1) {
                entity.setOwnerReference(net.minecraft.world.entity.EntityReference.of(owner))
                if (entity.isOverEntityLimit()) return false
            }
            // Sprout Squad: only now that nothing refuses the plant; a refused one stayed in the cart, unseen, and blocked it
            plantPotCart?.addPlant(entity)

            if (!level.addFreshEntity(entity)) {
                entity.discard()
                return false
            }

            entity.playSound(SoundEvents.BIG_DRIPLEAF_PLACE)
            level.gameEvent(null, GameEvent.ENTITY_PLACE, spawnPos)
            if (sunCost > 0) battery.removeSun(sunCost)
            if (entity is TamableAnimal && owner != null) entity.tame(owner)
            return true
        }

        fun applyCooldown(itemStack: ItemStack, player: Player) {
            val entityType = itemStack.get(DataComponents.ENTITY_DATA)?.type()?: return
            val group = BuiltInRegistries.ENTITY_TYPE.getKey(entityType)
            if (PazConfig.PLANT_COOLDOWN_ENABLED) {
                val cooldownTime = PazConfig.getCooldownTime(PazConfig.getSunCost(entityType))
                itemStack.set(DataComponents.USE_COOLDOWN, UseCooldown(cooldownTime, Optional.of(group)))
                player.cooldowns.addCooldown(group, (cooldownTime*20).toInt())
            } else {
                player.cooldowns.removeCooldown(group)
                itemStack.remove(DataComponents.USE_COOLDOWN)
            }
        }

        fun stackFor(type: EntityType<*>, retainedData: CompoundTag = CompoundTag()): ItemStack {
            val stack = ItemStack(PazItems.SEED_PACKET)
            stack.set(DataComponents.ENTITY_DATA, TypedEntityData.of(type, retainedData))

            return stack
        }

        fun addToTooltip(lines: MutableList<Component>, itemStack: ItemStack) {
            val type = typeFromStack(itemStack) ?: return
            val tier = PlantTier.fromOrdinal(itemStack.get(DataComponents.ENTITY_DATA)?.copyTagWithoutId()?.getInt("tier")?.orElse(0) ?: 0)
            lines.add(1, Component.translatable("item.sproutsquad.seed_packet.description", type.description.copy().withStyle(ChatFormatting.GRAY), tier.title))
        }

        fun typeFromStack(itemStack: ItemStack): EntityType<*>? {
            val type = itemStack.get(DataComponents.ENTITY_DATA)?.type()?: return null
            return type
        }
    }
}
