package dev.efureev.sproutsquad.content.item

import com.google.gson.JsonParser
import com.mojang.authlib.GameProfile
import dev.efureev.sproutsquad.registry.SquadItems
import io.netty.channel.embedded.EmbeddedChannel
import joshxviii.plantz.PazCreativeTabs
import joshxviii.plantz.PazEntities
import joshxviii.plantz.PazItems
import joshxviii.plantz.entity.zombie.BrownCoatVariant
import joshxviii.plantz.pazResource
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.network.Connection
import net.minecraft.network.protocol.PacketFlow
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.CommonListenerCookie
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.util.UUID

/**
 * GameTests for the Gift Box. They open it the way a player's click does (`ServerPlayerGameMode.useItem`): that code puts the
 * hand's slot in order after the item's own `use`, and can wipe what was just put there. Registered in
 * [dev.efureev.sproutsquad.debug.SquadGameTests].
 */
object GiftBoxGameTests {
    private fun player(helper: GameTestHelper, mode: GameType = GameType.SURVIVAL): ServerPlayer {
        val cookie = CommonListenerCookie.createInitial(GameProfile(UUID.randomUUID(), "gift-opener"), false)
        val player = ServerPlayer(helper.level.server, helper.level, cookie.gameProfile(), cookie.clientInformation())
        val connection = Connection(PacketFlow.SERVERBOUND)
        EmbeddedChannel(connection)
        player.connection = ServerGamePacketListenerImpl(helper.level.server, connection, player, cookie)
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(BlockPos(0, 1, 0))))
        player.setGameMode(mode)
        return player
    }

    private fun gifts(count: Int) = ItemStack(SquadItems.GIFT_BOX.get(), count)

    private fun ServerPlayer.open(hand: InteractionHand = InteractionHand.MAIN_HAND): InteractionResult =
        gameMode.useItem(this, level(), getItemInHand(hand), hand)

    /** The next click comes after the cooldown. */
    private fun ServerPlayer.rest() = cooldowns.removeCooldown(cooldowns.getCooldownGroup(gifts(1)))

    /** Everything the player carries but unopened gifts. */
    private fun ServerPlayer.received(): List<ItemStack> =
        (0 until inventory.containerSize).map { inventory.getItem(it) }.filter { !it.isEmpty && !it.`is`(SquadItems.GIFT_BOX.get()) }

    private fun onTheGround(helper: GameTestHelper): List<ItemEntity> =
        helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(helper.absolutePos(BlockPos.ZERO)).inflate(8.0))

    /** One click opens one gift, a second click right after it none; in Creative the gift is not used up. */
    fun opensOneAtATime(helper: GameTestHelper) {
        val player = player(helper)
        player.setItemInHand(InteractionHand.MAIN_HAND, gifts(3))
        val first = player.open()
        helper.assertTrue(first is InteractionResult.Success, "opening a gift gave $first")
        helper.assertTrue(player.mainHandItem.count == 2, "${player.mainHandItem.count} of 3 gifts are left after one click")
        val contents = player.received()
        helper.assertTrue(contents.size >= 2, "a gift held $contents")
        player.open()
        helper.assertTrue(player.mainHandItem.count == 2, "a held button opened another gift at once")
        player.rest()
        player.open()
        helper.assertTrue(player.mainHandItem.count == 1, "the next gift did not open after a pause")

        val creative = player(helper, GameType.CREATIVE)
        creative.setItemInHand(InteractionHand.MAIN_HAND, gifts(1))
        creative.open()
        helper.assertTrue(creative.mainHandItem.count == 1 && creative.received().size >= 2,
            "in Creative ${creative.mainHandItem.count} gifts are left and ${creative.received()} came out")
        onTheGround(helper).forEach { it.discard() }
        helper.succeed()
    }

    /**
     * Both things in the last gift stay, and none of them in the hand that held it: a button held a moment longer would place the
     * cake or throw the snowball.
     */
    fun lastOneKeepsItsContents(helper: GameTestHelper) {
        val problems = mutableListOf<String>()
        for (hand in InteractionHand.entries) repeat(30) {
            val player = player(helper)
            player.setItemInHand(hand, gifts(1))
            player.open(hand)
            val received = player.received()
            if (received.size < 2) problems += "$hand: only $received is left of the last gift"
            if (!player.getItemInHand(hand).isEmpty) problems += "$hand: ${player.getItemInHand(hand)} is in the hand after the last gift"
        }
        helper.assertTrue(onTheGround(helper).isEmpty(), "an empty inventory was not used: ${onTheGround(helper).map { it.item }}")
        helper.assertTrue(problems.isEmpty(), "${problems.size} times: ${problems.take(3)}")
        helper.succeed()
    }

    /**
     * A gift opened from the offhand puts nothing into the empty main hand, which a held button uses first. With no other slot
     * free the contents fall at the player's feet.
     */
    fun offhandLeavesTheMainHandEmpty(helper: GameTestHelper) {
        for (full in listOf(false, true)) for (count in listOf(2, 1)) {
            val player = player(helper)
            if (full) for (slot in 0 until 36) if (slot != player.inventory.selectedSlot) player.inventory.setItem(slot, ItemStack(Items.STONE_SWORD))
            player.setItemInHand(InteractionHand.OFF_HAND, gifts(count))
            player.open(InteractionHand.OFF_HAND)
            val case = "$count gifts in the offhand, ${if (full) "a full" else "an empty"} inventory"
            helper.assertTrue(player.mainHandItem.isEmpty, "$case: ${player.mainHandItem} is in the main hand")
            helper.assertTrue(player.offhandItem.count == count - 1, "$case: ${player.offhandItem} is left in the offhand")
            val dropped = onTheGround(helper).map { it.item }
            val out = player.received().filter { !it.`is`(Items.STONE_SWORD) } + dropped
            helper.assertTrue(out.size >= 2 && dropped.isEmpty() != full, "$case: $out came out, $dropped of it on the ground")
            onTheGround(helper).forEach { it.discard() }
        }
        helper.succeed()
    }

    /** With no room left the contents fall at the player's feet, those of the last gift too. */
    fun fullInventoryLosesNothing(helper: GameTestHelper) {
        for (count in listOf(2, 1)) {
            val player = player(helper)
            for (slot in 0 until 36) player.inventory.setItem(slot, ItemStack(Items.STONE_SWORD))
            player.setItemInHand(InteractionHand.MAIN_HAND, gifts(count))
            player.open()
            val kept = player.received().filter { !it.`is`(Items.STONE_SWORD) }
            val dropped = onTheGround(helper).map { it.item }
            helper.assertTrue(player.received().count { it.`is`(Items.STONE_SWORD) } == 35, "a full inventory lost something of its own")
            helper.assertTrue(dropped.size >= 2 && kept.isEmpty(), "with $count gifts and a full inventory $kept was kept and $dropped dropped")
            helper.assertTrue(player.mainHandItem.count == count - 1, "${player.mainHandItem} is in the hand after opening one of $count gifts")
            onTheGround(helper).forEach { it.discard() }
        }
        helper.succeed()
    }

    /** Every gift holds a treat and a present; everything promised in the docs does come out, and never another gift. */
    fun holdsWhatItPromises(helper: GameTestHelper) {
        val table = helper.level.server.reloadableRegistries().getLootTable(GiftBoxItem.LOOT)
        val opener = player(helper)
        val params = LootParams.Builder(helper.level).withParameter(LootContextParams.ORIGIN, opener.position())
            .withParameter(LootContextParams.THIS_ENTITY, opener).create(LootContextParamSets.GIFT)
        val rolls = (1..3000).map { table.getRandomItems(params) }
        val poor = rolls.count { it.size < 2 || it.any(ItemStack::isEmpty) }
        helper.assertTrue(poor == 0, "$poor of ${rolls.size} gifts held less than two things")

        val all = rolls.flatten()
        fun id(stack: ItemStack) = BuiltInRegistries.ITEM.getKey(stack.item).path
        val found = all.map(::id).toSet()
        val promised = listOf("cookie", "pumpkin_pie", "cake", "taco", "golden_apple", "sun", "snowball", "firework_rocket", "party_hat",
            "seed_packet", "music_disc_grassy_groove")
        val missing = promised.filter { it !in found } + listOf("balloon", "garden_gnome").filter { kind -> found.none { it.endsWith(kind) } }
        helper.assertTrue(missing.isEmpty(), "never came out: $missing")
        helper.assertTrue("gift_box" !in found, "a gift holds a gift")
        val seeds = all.filter { it.`is`(PazItems.SEED_PACKET) }.map { it.get(DataComponents.ENTITY_DATA)?.type()?.let(BuiltInRegistries.ENTITY_TYPE::getKey)?.path }.toSet()
        helper.assertTrue(seeds == setOf("needle_spruce", "ice_peashooter", "torchwood"), "seeds of $seeds")
        val tooBig = all.filter { it.count > it.maxStackSize }
        helper.assertTrue(tooBig.isEmpty(), "stacks too big: ${tooBig.take(3)}")
        helper.succeed()
    }

    /** Every second Christmas Zombie somebody defeats drops one; so does the treasure of the winter wave at times. */
    fun fromChristmasZombies(helper: GameTestHelper) {
        val level = helper.level
        val at = Vec3.atBottomCenterOf(helper.absolutePos(BlockPos(0, 1, 0)))
        val plant = helper.spawn(PazEntities.SUNFLOWER, BlockPos(1, 1, 0))
        fun gifts(look: BrownCoatVariant, killed: Boolean): Int = (1..400).count {
            val zombie = PazEntities.BROWN_COAT.create(level, EntitySpawnReason.COMMAND)!!
            zombie.variant = look
            zombie.setPos(at)
            zombie.dropFromLootTable(level, if (killed) level.damageSources().mobAttack(plant) else level.damageSources().generic(), killed, zombie.lootTable.get())
            val dropped = onTheGround(helper)
            dropped.forEach { it.discard() }
            dropped.any { it.item.`is`(SquadItems.GIFT_BOX.get()) }
        }
        val share = gifts(BrownCoatVariant.CHRISTMAS, killed = true)
        val byItself = gifts(BrownCoatVariant.CHRISTMAS, killed = false)
        val plain = gifts(BrownCoatVariant.SNOWCOAT, killed = true)
        plant.discard()
        helper.assertTrue(share in 150..250, "400 Christmas Zombies dropped $share gifts")
        helper.assertTrue(byItself == 0 && plain == 0, "$byItself gifts without a killer, $plain from Snowcoats")

        val treasure = level.server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, pazResource("raid/winter/treasure")))
        val chest = LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, at).create(LootContextParamSets.CHEST)
        val inTreasure = (1..1000).count { treasure.getRandomItems(chest).any { it.`is`(SquadItems.GIFT_BOX.get()) } }
        helper.assertTrue(inTreasure in 50..250, "$inTreasure of 1000 winter treasures hold a gift")
        helper.succeed()
    }

    /** A picture, a name and a sound with its subtitle in both languages, a place in the creative tab. */
    fun isComplete(helper: GameTestHelper) {
        fun resource(path: String): ByteArray? =
            GiftBoxGameTests::class.java.classLoader.getResourceAsStream("assets/sproutsquad/$path")?.use { it.readBytes() }
        val problems = mutableListOf<String>()
        for (file in listOf("items/gift_box.json", "models/item/gift_box.json", "textures/item/gift_box.png"))
            if (resource(file) == null) problems += "no $file"
        for (language in listOf("en_us", "ru_ru")) {
            val texts = JsonParser.parseString(String(resource("lang/$language.json")!!)).asJsonObject
            for (key in listOf("item.sproutsquad.gift_box", "item.sproutsquad.gift_box.description", "sproutsquad.subtitles.item.gift_box.open"))
                if (!texts.has(key)) problems += "no $key in $language"
        }
        if (!JsonParser.parseString(String(resource("sounds.json")!!)).asJsonObject.has("item.gift_box.open")) problems += "no sound"
        val tab = mutableListOf<ItemStack>()
        PazCreativeTabs.miscItems(CreativeModeTab.Output { stack, _ -> tab += stack })
        if (tab.count { it.`is`(SquadItems.GIFT_BOX.get()) } != 1) problems += "not in the creative tab"
        helper.assertTrue(problems.isEmpty(), problems.joinToString("; "))
        helper.succeed()
    }
}
