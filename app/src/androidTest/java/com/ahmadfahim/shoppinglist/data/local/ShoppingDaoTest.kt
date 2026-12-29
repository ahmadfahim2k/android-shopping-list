package com.ahmadfahim.shoppinglist.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests the real Room database and SQL queries. These need Android's SQLite, so they are
 * "instrumented" tests that run on your phone (or an emulator), not on the laptop.
 *
 * Each test gets a brand-new in-memory database, so tests cannot affect each other and
 * nothing is written to the phone's storage.
 */
@RunWith(AndroidJUnit4::class)
class ShoppingDaoTest {

    private lateinit var db: ShoppingDatabase
    private lateinit var listDao: ShoppingListDao
    private lateinit var itemDao: ShoppingItemDao

    @Before
    fun createDatabase() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, ShoppingDatabase::class.java).build()
        listDao = db.listDao()
        itemDao = db.itemDao()
    }

    @After
    fun closeDatabase() {
        db.close()
    }

    private fun item(listId: Long, text: String, createdAt: Long) =
        ShoppingItem(listId = listId, text = text, createdAt = createdAt)

    @Test
    fun summaries_areNewestListFirst() = runTest {
        listDao.insert(ShoppingList(name = "Old", createdAt = 1))
        listDao.insert(ShoppingList(name = "New", createdAt = 2))

        val names = listDao.observeSummaries().first().map { it.name }

        assertEquals(listOf("New", "Old"), names)
    }

    @Test
    fun summaries_withSameCreatedAt_fallBackToNewestIdFirst() = runTest {
        listDao.insert(ShoppingList(name = "First", createdAt = 5))
        listDao.insert(ShoppingList(name = "Second", createdAt = 5))

        val names = listDao.observeSummaries().first().map { it.name }

        assertEquals(listOf("Second", "First"), names)
    }

    @Test
    fun summaries_countUntickedAndTotalItems() = runTest {
        val weekly = listDao.insert(ShoppingList(name = "Weekly", createdAt = 1))
        val empty = listDao.insert(ShoppingList(name = "Empty", createdAt = 2))
        itemDao.insert(item(weekly, "milk", createdAt = 1))
        val bread = itemDao.insert(item(weekly, "bread", createdAt = 2))
        itemDao.setDone(bread, done = true, doneAt = 3)

        val summaries = listDao.observeSummaries().first()
        val weeklySummary = summaries.first { it.id == weekly }
        val emptySummary = summaries.first { it.id == empty }

        assertEquals(1, weeklySummary.unticked)
        assertEquals(2, weeklySummary.total)
        // A list with no items must still appear, with zero counts (the LEFT JOIN).
        assertEquals(0, emptySummary.unticked)
        assertEquals(0, emptySummary.total)
    }

    @Test
    fun deletingAList_deletesItsItems_butNotOtherListsItems() = runTest {
        val doomed = listDao.insert(ShoppingList(name = "Doomed", createdAt = 1))
        val safe = listDao.insert(ShoppingList(name = "Safe", createdAt = 2))
        itemDao.insert(item(doomed, "a", createdAt = 1))
        itemDao.insert(item(doomed, "b", createdAt = 2))
        itemDao.insert(item(safe, "c", createdAt = 3))

        listDao.deleteById(doomed)

        assertEquals(emptyList<ShoppingItem>(), itemDao.getItems(doomed))
        assertEquals(listOf("c"), itemDao.getItems(safe).map { it.text })
        assertNull(listDao.observeList(doomed).first())
    }

    @Test
    fun setDone_storesAndClearsDoneAt() = runTest {
        val list = listDao.insert(ShoppingList(name = "L", createdAt = 1))
        val id = itemDao.insert(item(list, "eggs", createdAt = 1))

        itemDao.setDone(id, done = true, doneAt = 42)
        val ticked = itemDao.getById(id)!!
        assertEquals(true, ticked.done)
        assertEquals(42L, ticked.doneAt)

        itemDao.setDone(id, done = false, doneAt = null)
        val unticked = itemDao.getById(id)!!
        assertEquals(false, unticked.done)
        assertNull(unticked.doneAt)
    }

    @Test
    fun deleteDone_removesOnlyTickedItemsOfThatList() = runTest {
        val list = listDao.insert(ShoppingList(name = "L", createdAt = 1))
        val other = listDao.insert(ShoppingList(name = "Other", createdAt = 2))
        val keep = itemDao.insert(item(list, "keep", createdAt = 1))
        val gone = itemDao.insert(item(list, "gone", createdAt = 2))
        val otherTicked = itemDao.insert(item(other, "other ticked", createdAt = 3))
        itemDao.setDone(gone, done = true, doneAt = 10)
        itemDao.setDone(otherTicked, done = true, doneAt = 11)

        itemDao.deleteDone(list)

        assertEquals(listOf(keep), itemDao.getItems(list).map { it.id })
        // Another list's ticked items must not be touched.
        assertEquals(listOf(otherTicked), itemDao.getItems(other).map { it.id })
    }

    @Test
    fun update_changesTheNameAndIconButNotTheCreationTime() = runTest {
        val id = listDao.insert(ShoppingList(name = "Weekly shop", createdAt = 7))

        listDao.update(id, "weekly shop", "\uD83D\uDED2")

        val list = listDao.getAll().single()
        assertEquals("weekly shop", list.name)
        assertEquals("\uD83D\uDED2", list.emoji)
        assertEquals(7L, list.createdAt)
    }

    @Test
    fun update_withANullIconRemovesIt() = runTest {
        val id = listDao.insert(ShoppingList(name = "Weekly", createdAt = 1, emoji = "\uD83D\uDED2"))

        listDao.update(id, "Weekly", null)

        assertNull(listDao.getAll().single().emoji)
    }

    @Test
    fun summaries_carryTheIcon() = runTest {
        listDao.insert(ShoppingList(name = "With", createdAt = 1, emoji = "\uD83D\uDED2"))
        listDao.insert(ShoppingList(name = "Without", createdAt = 2))

        val byName = listDao.observeSummaries().first().associateBy { it.name }

        assertEquals("\uD83D\uDED2", byName.getValue("With").emoji)
        assertNull(byName.getValue("Without").emoji)
    }
}
