package com.ahmadfahim.shoppinglist.data

import com.ahmadfahim.shoppinglist.data.local.ShoppingItem
import com.ahmadfahim.shoppinglist.data.local.ShoppingItemDao
import com.ahmadfahim.shoppinglist.data.local.ShoppingList
import com.ahmadfahim.shoppinglist.data.local.ShoppingListDao
import com.ahmadfahim.shoppinglist.data.local.ShoppingListSummary
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Display order of items: unticked first, newest first; then ticked, most recently
 * ticked first. `id` breaks ties so the order never jumps around.
 *
 * Unticking an item only clears `done`; `createdAt` is untouched, so the item drops
 * back into its original position by itself. No extra bookkeeping is needed.
 */
private val ITEM_ORDER: Comparator<ShoppingItem> =
    compareBy<ShoppingItem> { it.done } // false (unticked) sorts before true (ticked)
        .thenByDescending { if (it.done) it.doneAt ?: 0L else it.createdAt }
        .thenByDescending { it.id }

/**
 * The real repository, backed by the Room DAOs.
 *
 * [clock] is a parameter so tests can control time. With the real clock, two items
 * created in the same millisecond would sort by id only; tests need exact control.
 */
class DefaultShoppingRepository(
    private val listDao: ShoppingListDao,
    private val itemDao: ShoppingItemDao,
    private val clock: Clock = Clock.systemUTC(),
) : ShoppingRepository {

    /**
     * Every write takes this lock. Each rule is "check, then write" (is the name taken?
     * then insert). Without the lock, two quick taps could both pass the check before
     * either one writes, and we would store a duplicate. The lock makes check+write one
     * unit. It works because the app has exactly one repository instance.
     */
    private val writeLock = Mutex()

    override fun observeLists(): Flow<List<ShoppingListSummary>> = listDao.observeSummaries()

    override fun observeList(listId: Long): Flow<ShoppingList?> = listDao.observeList(listId)

    override fun observeItems(listId: Long): Flow<List<ShoppingItem>> =
        itemDao.observeItems(listId).map { items -> items.sortedWith(ITEM_ORDER) }

    // ---- Lists -------------------------------------------------------------------

    override suspend fun createList(name: String, emoji: String?): SaveListResult =
        writeLock.withLock {
            val clean = name.trim()
            validateListName(clean, excludeListId = null)?.let { return@withLock it }
            val id = listDao.insert(
                ShoppingList(name = clean, createdAt = clock.millis(), emoji = normalizeIcon(emoji)),
            )
            SaveListResult.Saved(id)
        }

    override suspend fun updateList(listId: Long, name: String, emoji: String?): SaveListResult =
        writeLock.withLock {
            val clean = name.trim()
            if (listDao.getAll().none { it.id == listId }) return@withLock SaveListResult.NotFound
            // The list being renamed is excluded from the duplicate check. Otherwise
            // changing only the capitals ("weekly" -> "Weekly") would clash with itself.
            validateListName(clean, excludeListId = listId)?.let { return@withLock it }
            listDao.update(listId, clean, normalizeIcon(emoji))
            SaveListResult.Saved(listId)
        }

    override suspend fun deleteList(listId: Long) = writeLock.withLock {
        listDao.deleteById(listId) // items go too: foreign key with CASCADE
    }

    /** Returns the reason the (already trimmed) name is refused, or null if it is fine. */
    private suspend fun validateListName(clean: String, excludeListId: Long?): SaveListResult? =
        when {
            clean.isEmpty() -> SaveListResult.Blank
            clean.length > MAX_LIST_NAME_LENGTH -> SaveListResult.TooLong
            listDao.getAll().any {
                it.id != excludeListId && it.name.trim().equals(clean, ignoreCase = true)
            } -> SaveListResult.Duplicate
            else -> null
        }

    // ---- Items -------------------------------------------------------------------

    override suspend fun addItem(listId: Long, text: String): AddItemResult = writeLock.withLock {
        val clean = text.trim()
        if (clean.isEmpty()) return@withLock AddItemResult.Blank

        val existing = itemDao.getItems(listId)
            .firstOrNull { it.text.trim().equals(clean, ignoreCase = true) }

        if (existing == null) {
            itemDao.insert(ShoppingItem(listId = listId, text = clean, createdAt = clock.millis()))
            return@withLock AddItemResult.Added
        }
        if (existing.done) {
            // Keep the original text; just put it back among the unticked items.
            itemDao.setDone(existing.id, done = false, doneAt = null)
            return@withLock AddItemResult.AlreadyOnListMovedBack
        }
        AddItemResult.AlreadyOnList
    }

    override suspend fun editItem(itemId: Long, text: String): EditItemResult = writeLock.withLock {
        val clean = text.trim()
        if (clean.isEmpty()) return@withLock EditItemResult.Blank
        val item = itemDao.getById(itemId) ?: return@withLock EditItemResult.NotFound

        // Compare against the OTHER items only, so an item never clashes with itself
        // (changing "milk" to "Milk" is allowed).
        val clash = itemDao.getItems(item.listId)
            .any { it.id != itemId && it.text.trim().equals(clean, ignoreCase = true) }
        if (clash) return@withLock EditItemResult.Duplicate

        itemDao.setText(itemId, clean)
        EditItemResult.Saved
    }

    override suspend fun setItemDone(itemId: Long, done: Boolean) = writeLock.withLock {
        val item = itemDao.getById(itemId) ?: return@withLock
        // Already in the requested state: do nothing. Otherwise a double tap would
        // re-stamp doneAt and shuffle the ticked section for no reason.
        if (item.done == done) return@withLock
        itemDao.setDone(itemId, done = done, doneAt = if (done) clock.millis() else null)
    }

    override suspend fun deleteItem(itemId: Long) = writeLock.withLock {
        itemDao.deleteById(itemId)
    }

    override suspend fun clearDone(listId: Long) = writeLock.withLock {
        itemDao.deleteDone(listId)
    }
}
