package com.ahmadfahim.shoppinglist.data

import com.ahmadfahim.shoppinglist.data.local.ShoppingItem
import com.ahmadfahim.shoppinglist.data.local.ShoppingItemDao
import com.ahmadfahim.shoppinglist.data.local.ShoppingList
import com.ahmadfahim.shoppinglist.data.local.ShoppingListDao
import com.ahmadfahim.shoppinglist.data.local.ShoppingListSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Simple in-memory stand-ins ("fakes") for the Room DAOs, so repository rules can be
 * tested quickly on the laptop with no database and no phone.
 *
 * Fakes behave like the real thing instead of just returning canned answers (which is
 * what mocks do). The trade-off: a fake re-implements a little of the DAO behaviour, so
 * it could drift from the real one. That is why the real queries are ALSO tested against
 * real SQLite in ShoppingDaoTest (the device tests).
 */
class FakeStore {
    val lists = MutableStateFlow<List<ShoppingList>>(emptyList())
    val items = MutableStateFlow<List<ShoppingItem>>(emptyList())
    var nextListId = 1L
    var nextItemId = 1L
}

class FakeShoppingListDao(private val store: FakeStore) : ShoppingListDao {

    override fun observeSummaries(): Flow<List<ShoppingListSummary>> =
        combine(store.lists, store.items) { lists, items ->
            lists
                .sortedWith(compareByDescending<ShoppingList> { it.createdAt }.thenByDescending { it.id })
                .map { list ->
                    val mine = items.filter { it.listId == list.id }
                    ShoppingListSummary(
                        id = list.id,
                        name = list.name,
                        createdAt = list.createdAt,
                        unticked = mine.count { !it.done },
                        total = mine.size,
                        emoji = list.emoji,
                    )
                }
        }

    override fun observeList(id: Long): Flow<ShoppingList?> =
        store.lists.map { lists -> lists.firstOrNull { it.id == id } }

    override suspend fun getAll(): List<ShoppingList> = store.lists.value

    override suspend fun insert(list: ShoppingList): Long {
        val id = store.nextListId++
        store.lists.value = store.lists.value + list.copy(id = id)
        return id
    }

    override suspend fun update(id: Long, name: String, emoji: String?) {
        store.lists.value = store.lists.value.map {
            if (it.id == id) it.copy(name = name, emoji = emoji) else it
        }
    }

    override suspend fun deleteById(id: Long) {
        store.lists.value = store.lists.value.filterNot { it.id == id }
        // Mimics the foreign key CASCADE of the real database.
        store.items.value = store.items.value.filterNot { it.listId == id }
    }
}

class FakeShoppingItemDao(private val store: FakeStore) : ShoppingItemDao {

    override fun observeItems(listId: Long): Flow<List<ShoppingItem>> =
        store.items.map { all -> all.filter { it.listId == listId }.sortedBy { it.id } }

    override suspend fun getItems(listId: Long): List<ShoppingItem> =
        store.items.value.filter { it.listId == listId }.sortedBy { it.id }

    override suspend fun getById(id: Long): ShoppingItem? =
        store.items.value.firstOrNull { it.id == id }

    override suspend fun insert(item: ShoppingItem): Long {
        val id = store.nextItemId++
        store.items.value = store.items.value + item.copy(id = id)
        return id
    }

    override suspend fun setText(id: Long, text: String) {
        change(id) { it.copy(text = text) }
    }

    override suspend fun setDone(id: Long, done: Boolean, doneAt: Long?) {
        change(id) { it.copy(done = done, doneAt = doneAt) }
    }

    override suspend fun deleteById(id: Long) {
        store.items.value = store.items.value.filterNot { it.id == id }
    }

    override suspend fun deleteDone(listId: Long) {
        store.items.value = store.items.value.filterNot { it.listId == listId && it.done }
    }

    private fun change(id: Long, transform: (ShoppingItem) -> ShoppingItem) {
        store.items.value = store.items.value.map { if (it.id == id) transform(it) else it }
    }
}
