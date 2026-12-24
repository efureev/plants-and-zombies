package joshxviii.plantz.api

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import joshxviii.plantz.MailboxData
import joshxviii.plantz.block.MailboxState
import joshxviii.plantz.block.entity.MailboxBlockEntity
import joshxviii.plantz.pazResource
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.datafix.DataFixTypes
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType
import java.util.Locale
import java.util.function.Function

fun ServerLevel.getMailboxMailQueue(): MailboxMailQueue {
    return dataStorage.computeIfAbsent(MailboxMailQueue.TYPE)
}

class MailboxMailQueue private constructor(
    private val queuedMail: MutableList<QueuedMail> = mutableListOf()
) : SavedData() {

    init {
        setDirty()
    }

    fun queue(targetPos: BlockPos, stack: ItemStack) {
        if (stack.isEmpty) return
        queuedMail.add(QueuedMail(targetPos.immutable(), stack.copy()))
        setDirty()
    }

    fun discardFor(targetPos: BlockPos): Boolean {
        val removed = queuedMail.removeIf { it.targetPos == targetPos }
        if (removed) setDirty()
        return removed
    }

    /** Sprout Squad: takes all mail waiting for [targetPos] out of the queue. */
    fun takeFor(targetPos: BlockPos): List<ItemStack> {
        val taken = queuedMail.filter { it.targetPos == targetPos }.map { it.stack }
        discardFor(targetPos)
        return taken
    }

    fun deliverTo(target: MailboxBlockEntity): Boolean {
        var delivered = false
        val iterator = queuedMail.iterator()

        while (iterator.hasNext()) {
            val mail = iterator.next()
            if (mail.targetPos != target.blockPos) continue

            if (tryInsertIntoMailbox(target, mail.stack.copy())) {
                iterator.remove()
                delivered = true
            }
        }

        if (delivered) {
            target.setChanged()
            target.updateMailboxState(MailboxState.HAS_MAIL)
            setDirty()
        }

        return delivered
    }

    companion object {
        private val MAIL_QUEUE_FILE_ID = pazResource("mailbox_mail_queue")

        private val QUEUED_MAIL_CODEC: Codec<QueuedMail> = RecordCodecBuilder.create<QueuedMail>(
            Function { instance ->
                instance.group(
                    BlockPos.CODEC.fieldOf("target_pos").forGetter<QueuedMail>(QueuedMail::targetPos),
                    ItemStack.CODEC.fieldOf("stack").forGetter<QueuedMail>(QueuedMail::stack)
                ).apply<QueuedMail>(instance, ::QueuedMail)
            }
        )

        val CODEC: Codec<MailboxMailQueue> = RecordCodecBuilder.create<MailboxMailQueue>(
            Function { instance ->
                instance.group(
                    QUEUED_MAIL_CODEC
                        .listOf()
                        .optionalFieldOf("queued_mail", emptyList())
                        .forGetter<MailboxMailQueue> { it.queuedMail }
                ).apply<MailboxMailQueue>(instance) { mail -> MailboxMailQueue(mail.toMutableList()) }
            }
        )

        val TYPE: SavedDataType<MailboxMailQueue> =
            SavedDataType<MailboxMailQueue>(MAIL_QUEUE_FILE_ID, ::MailboxMailQueue, CODEC, DataFixTypes.LEVEL)

        fun tryInsertIntoMailbox(target: MailboxBlockEntity, stack: ItemStack): Boolean {
            if (stack.isEmpty) return false
            if (!hasSpaceFor(target, stack)) return false

            val inserted = stack.copy()
            for (i in 0 until target.containerSize) {
                val existing = target.getItem(i)

                if (existing.isEmpty) {
                    target.setItem(i, inserted.copy())
                    return true
                }

                if (ItemStack.isSameItemSameComponents(existing, inserted) && existing.count < existing.maxStackSize) {
                    val space = existing.maxStackSize - existing.count
                    val toAdd = minOf(space, inserted.count)
                    existing.grow(toAdd)
                    inserted.shrink(toAdd)
                    target.setItem(i, existing)

                    if (inserted.isEmpty) return true
                }
            }

            return false
        }

        private fun hasSpaceFor(target: MailboxBlockEntity, stack: ItemStack): Boolean {
            var space = 0
            for (i in 0 until target.containerSize) {
                val existing = target.getItem(i)
                space += when {
                    existing.isEmpty -> stack.maxStackSize
                    ItemStack.isSameItemSameComponents(existing, stack) -> existing.maxStackSize - existing.count
                    else -> 0
                }

                if (space >= stack.count) return true
            }

            return false
        }
    }

    private data class QueuedMail(val targetPos: BlockPos, val stack: ItemStack)
}

object MailboxManager {

    // Sprout Squad: each mailbox's data is kept with its position. The list was built with getBlockEntity, which
    // loads the chunk on the spot: opening any mailbox loaded the chunks of all the known mailboxes on the server
    // thread. Mailboxes whose chunk is not loaded are listed with the data they had when last seen.
    private val mailboxes: MutableMap<ResourceKey<Level>, MutableMap<BlockPos, MailboxData>> = mutableMapOf()

    /** Called when a server starts: the registry is in memory and used to keep the mailboxes of the last world. */
    fun clearMailboxes() {
        mailboxes.clear()
    }

    fun registerMailbox(level: Level, blockEntity: MailboxBlockEntity) {
        val levelKey = level.dimension()
        mailboxes.getOrPut(levelKey) { mutableMapOf() }[blockEntity.blockPos.immutable()] = blockEntity.asMailBoxData()
    }

    /** Updates the stored data of a registered mailbox (name, colour). */
    fun refreshMailbox(level: Level, blockEntity: MailboxBlockEntity) {
        mailboxes[level.dimension()]?.computeIfPresent(blockEntity.blockPos) { _, _ -> blockEntity.asMailBoxData() }
    }

    fun isRegistered(level: Level, pos: BlockPos): Boolean = mailboxes[level.dimension()]?.containsKey(pos) == true

    fun unregisterMailbox(level: Level, pos: BlockPos) {
        val levelKey = level.dimension()
        mailboxes[levelKey]?.remove(pos)
    }

    fun getMailboxesInLevel(level: Level): List<MailboxData> {
        val known = mailboxes[level.dimension()] ?: return emptyList()
        val result = mutableListOf<MailboxData>()
        val iterator = known.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (level.isLoaded(entry.key)) {
                val mailbox = level.getBlockEntity(entry.key) as? MailboxBlockEntity
                if (mailbox == null) {// loaded, but the mailbox is gone
                    iterator.remove()
                    continue
                }
                entry.setValue(mailbox.asMailBoxData())
            }
            result += entry.value
        }
        return result
    }

    fun searchMailboxes(mailboxes: List<MailboxData>, search: String): List<MailboxData> {
        if (search.isEmpty()) return mailboxes

        return mailboxes.filter { mailbox ->
            mailbox.name.string.lowercase(Locale.getDefault())
                .contains(search.lowercase(Locale.getDefault()))
        }
    }
}