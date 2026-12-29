package com.ahmadfahim.shoppinglist.data

import com.ahmadfahim.shoppinglist.data.local.ShoppingItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests the business rules in DefaultShoppingRepository using fakes instead of a real
 * database. They run on the laptop in milliseconds and also run in GitHub Actions.
 */
class DefaultShoppingRepositoryTest {

    private val store = FakeStore()
    private val clock = FakeClock()
    private val repo = DefaultShoppingRepository(
        listDao = FakeShoppingListDao(store),
        itemDao = FakeShoppingItemDao(store),
        clock = clock,
    )

    // ---- helpers -----------------------------------------------------------------

    private suspend fun newList(name: String = "Weekly"): Long =
        (repo.createList(name) as SaveListResult.Saved).listId

    private suspend fun items(listId: Long): List<ShoppingItem> = repo.observeItems(listId).first()

    private suspend fun texts(listId: Long): List<String> = items(listId).map { it.text }

    private suspend fun idOf(listId: Long, text: String): Long =
        items(listId).first { it.text == text }.id

    private suspend fun listNames(): List<String> = repo.observeLists().first().map { it.name }

    // ---- creating lists ----------------------------------------------------------

    @Test
    fun createList_trimsTheNameAndSavesIt() = runTest {
        val result = repo.createList("  Weekly shop  ")

        assertTrue(result is SaveListResult.Saved)
        assertEquals(listOf("Weekly shop"), listNames())
    }

    @Test
    fun createList_refusesBlankNames() = runTest {
        assertEquals(SaveListResult.Blank, repo.createList(""))
        assertEquals(SaveListResult.Blank, repo.createList("   "))
        assertEquals(emptyList<String>(), listNames())
    }

    @Test
    fun createList_allowsExactly50Characters_andRefuses51() = runTest {
        assertTrue(repo.createList("a".repeat(MAX_LIST_NAME_LENGTH)) is SaveListResult.Saved)
        assertEquals(SaveListResult.TooLong, repo.createList("b".repeat(MAX_LIST_NAME_LENGTH + 1)))
    }

    @Test
    fun createList_countsLengthAfterTrimming() = runTest {
        val padded = "  " + "a".repeat(MAX_LIST_NAME_LENGTH) + "  "

        assertTrue(repo.createList(padded) is SaveListResult.Saved)
        assertEquals(MAX_LIST_NAME_LENGTH, listNames().single().length)
    }

    @Test
    fun createList_refusesDuplicates_ignoringCapitalsAndOuterSpaces() = runTest {
        newList("Weekly shop")

        assertEquals(SaveListResult.Duplicate, repo.createList("weekly SHOP"))
        assertEquals(SaveListResult.Duplicate, repo.createList("  Weekly shop "))
        assertEquals(listOf("Weekly shop"), listNames())
    }

    @Test
    fun createList_newestListComesFirst() = runTest {
        newList("First")
        clock.advance()
        newList("Second")

        assertEquals(listOf("Second", "First"), listNames())
    }

    // ---- editing lists -----------------------------------------------------------

    @Test
    fun updateList_changesTheName() = runTest {
        val id = newList("Weekly")

        assertEquals(SaveListResult.Saved(id), repo.updateList(id, "  Party  ", null))
        assertEquals(listOf("Party"), listNames())
    }

    @Test
    fun updateList_allowsChangingOnlyTheCapitals() = runTest {
        val id = newList("weekly shop")

        // The list being renamed must not count as a duplicate of itself.
        assertEquals(SaveListResult.Saved(id), repo.updateList(id, "Weekly Shop", null))
        assertEquals(listOf("Weekly Shop"), listNames())
    }

    @Test
    fun updateList_refusesTheNameOfAnotherList() = runTest {
        newList("Weekly")
        val other = newList("Party")

        assertEquals(SaveListResult.Duplicate, repo.updateList(other, " WEEKLY ", null))
        assertTrue("Party" in listNames())
    }

    @Test
    fun updateList_refusesBlankAndTooLongNames() = runTest {
        val id = newList("Weekly")

        assertEquals(SaveListResult.Blank, repo.updateList(id, "  ", null))
        assertEquals(SaveListResult.TooLong, repo.updateList(id, "x".repeat(MAX_LIST_NAME_LENGTH + 1), null))
        assertEquals(listOf("Weekly"), listNames())
    }

    @Test
    fun updateList_reportsNotFoundForAMissingList() = runTest {
        assertEquals(SaveListResult.NotFound, repo.updateList(999, "Anything", null))
    }

    // ---- list icons --------------------------------------------------------------

    // Written as escapes so the file does not depend on how an editor saves emoji.
    private val cart = "\uD83D\uDED2" // shopping cart, stored as two Chars
    private val party = "\uD83C\uDF89" // party popper

    private suspend fun iconOf(listId: Long): String? =
        repo.observeLists().first().first { it.id == listId }.emoji

    @Test
    fun createList_savesTheIcon() = runTest {
        val id = (repo.createList("Weekly", cart) as SaveListResult.Saved).listId

        assertEquals(cart, iconOf(id))
    }

    @Test
    fun createList_withoutAnIcon_hasNone() = runTest {
        val id = newList("Weekly")

        assertNull(iconOf(id))
    }

    @Test
    fun createList_aBlankIconMeansNoIcon() = runTest {
        val id = (repo.createList("Weekly", "   ") as SaveListResult.Saved).listId

        assertNull(iconOf(id))
    }

    @Test
    fun createList_keepsOnlyTheFirstCharacterOfTheIcon() = runTest {
        val id = (repo.createList("Weekly", " $cart$party ") as SaveListResult.Saved).listId

        assertEquals(cart, iconOf(id))
    }

    @Test
    fun createList_aRefusedNameSavesNoIcon() = runTest {
        assertEquals(SaveListResult.Blank, repo.createList("  ", cart))

        assertEquals(emptyList<String>(), listNames())
    }

    @Test
    fun updateList_changesTheNameAndTheIconTogether() = runTest {
        val id = newList("Weekly")

        assertEquals(SaveListResult.Saved(id), repo.updateList(id, "Party", party))

        assertEquals(listOf("Party"), listNames())
        assertEquals(party, iconOf(id))
    }

    @Test
    fun updateList_withNoIconRemovesTheIcon() = runTest {
        val id = (repo.createList("Weekly", cart) as SaveListResult.Saved).listId

        repo.updateList(id, "Weekly", null)

        assertNull(iconOf(id))
    }

    @Test
    fun updateList_aRefusedNameLeavesTheIconAlone() = runTest {
        val id = (repo.createList("Weekly", cart) as SaveListResult.Saved).listId

        assertEquals(SaveListResult.Blank, repo.updateList(id, "  ", party))

        assertEquals(cart, iconOf(id))
    }

    // ---- deleting lists ----------------------------------------------------------

    @Test
    fun deleteList_removesTheListAndItsItems() = runTest {
        val list = newList("Doomed")
        repo.addItem(list, "milk")
        val other = newList("Safe")
        repo.addItem(other, "bread")

        repo.deleteList(list)

        assertEquals(listOf("Safe"), listNames())
        assertEquals(emptyList<String>(), texts(list))
        assertEquals(listOf("bread"), texts(other))
    }

    // ---- adding items ------------------------------------------------------------

    @Test
    fun addItem_trimsTheTextAndSavesIt() = runTest {
        val list = newList()

        assertEquals(AddItemResult.Added, repo.addItem(list, "  2 x milk  "))
        assertEquals(listOf("2 x milk"), texts(list))
    }

    @Test
    fun addItem_refusesBlankText() = runTest {
        val list = newList()

        assertEquals(AddItemResult.Blank, repo.addItem(list, ""))
        assertEquals(AddItemResult.Blank, repo.addItem(list, "   "))
        assertEquals(emptyList<String>(), texts(list))
    }

    @Test
    fun addItem_refusesAnUntickedDuplicate() = runTest {
        val list = newList()
        repo.addItem(list, "Milk")

        assertEquals(AddItemResult.AlreadyOnList, repo.addItem(list, "  milk "))
        assertEquals(listOf("Milk"), texts(list))
    }

    @Test
    fun addItem_withTextOfATickedItem_movesItBack_andKeepsTheOriginalText() = runTest {
        val list = newList()
        repo.addItem(list, "Milk")
        repo.setItemDone(idOf(list, "Milk"), done = true)

        assertEquals(AddItemResult.AlreadyOnListMovedBack, repo.addItem(list, "  milk "))

        val milk = items(list).single()
        assertEquals("Milk", milk.text) // not overwritten with "milk"
        assertEquals(false, milk.done)
        assertNull(milk.doneAt)
    }

    @Test
    fun addItem_sameTextOnADifferentListIsFine() = runTest {
        val a = newList("A")
        val b = newList("B")

        assertEquals(AddItemResult.Added, repo.addItem(a, "milk"))
        assertEquals(AddItemResult.Added, repo.addItem(b, "milk"))
    }

    // ---- ordering ----------------------------------------------------------------

    @Test
    fun newItemsGoToTheTopOfTheUntickedSection() = runTest {
        val list = newList()
        repo.addItem(list, "a")
        clock.advance()
        repo.addItem(list, "b")

        assertEquals(listOf("b", "a"), texts(list))
    }

    @Test
    fun untickedAreNewestFirst_tickedAreMostRecentlyTickedFirst() = runTest {
        val list = newList()
        repo.addItem(list, "a"); clock.advance()
        repo.addItem(list, "b"); clock.advance()
        repo.addItem(list, "c"); clock.advance()
        repo.setItemDone(idOf(list, "a"), done = true); clock.advance()
        repo.setItemDone(idOf(list, "c"), done = true)

        // unticked: b. ticked: c (ticked last) before a.
        assertEquals(listOf("b", "c", "a"), texts(list))
    }

    @Test
    fun untickingReturnsTheItemToItsOriginalPosition() = runTest {
        val list = newList()
        repo.addItem(list, "a"); clock.advance()
        repo.addItem(list, "b"); clock.advance()
        repo.addItem(list, "c"); clock.advance()
        assertEquals(listOf("c", "b", "a"), texts(list))

        val b = idOf(list, "b")
        repo.setItemDone(b, done = true); clock.advance()
        assertEquals(listOf("c", "a", "b"), texts(list))

        repo.setItemDone(b, done = false)
        assertEquals(listOf("c", "b", "a"), texts(list))
    }

    @Test
    fun tickingAnAlreadyTickedItemDoesNotChangeWhenItWasTicked() = runTest {
        val list = newList()
        repo.addItem(list, "a")
        val a = idOf(list, "a")
        repo.setItemDone(a, done = true)
        val firstDoneAt = items(list).single().doneAt
        clock.advance(500)

        repo.setItemDone(a, done = true)

        assertEquals(firstDoneAt, items(list).single().doneAt)
    }

    // ---- editing items -----------------------------------------------------------

    @Test
    fun editItem_changesTheText() = runTest {
        val list = newList()
        repo.addItem(list, "milk")

        assertEquals(EditItemResult.Saved, repo.editItem(idOf(list, "milk"), "  2 x milk "))
        assertEquals(listOf("2 x milk"), texts(list))
    }

    @Test
    fun editItem_allowsChangingOnlyTheCapitals() = runTest {
        val list = newList()
        repo.addItem(list, "milk")

        // The item being edited must not count as a duplicate of itself.
        assertEquals(EditItemResult.Saved, repo.editItem(idOf(list, "milk"), "Milk"))
        assertEquals(listOf("Milk"), texts(list))
    }

    @Test
    fun editItem_refusesTheTextOfAnotherItem_tickedOrNot() = runTest {
        val list = newList()
        repo.addItem(list, "milk"); clock.advance()
        repo.addItem(list, "bread"); clock.advance()
        repo.addItem(list, "eggs")
        repo.setItemDone(idOf(list, "bread"), done = true)

        assertEquals(EditItemResult.Duplicate, repo.editItem(idOf(list, "milk"), " EGGS"))
        assertEquals(EditItemResult.Duplicate, repo.editItem(idOf(list, "milk"), "Bread"))
        assertTrue("milk" in texts(list))
    }

    @Test
    fun editItem_refusesBlankText_andReportsNotFound() = runTest {
        val list = newList()
        repo.addItem(list, "milk")

        assertEquals(EditItemResult.Blank, repo.editItem(idOf(list, "milk"), "   "))
        assertEquals(EditItemResult.NotFound, repo.editItem(999, "anything"))
    }

    // ---- deleting and clearing ---------------------------------------------------

    @Test
    fun deleteItem_removesOnlyThatItem() = runTest {
        val list = newList()
        repo.addItem(list, "a"); clock.advance()
        repo.addItem(list, "b")

        repo.deleteItem(idOf(list, "a"))

        assertEquals(listOf("b"), texts(list))
    }

    @Test
    fun clearDone_removesOnlyTickedItemsOfThatList() = runTest {
        val list = newList("L")
        val other = newList("Other")
        repo.addItem(list, "keep"); clock.advance()
        repo.addItem(list, "gone")
        repo.addItem(other, "other ticked")
        repo.setItemDone(idOf(list, "gone"), done = true)
        repo.setItemDone(idOf(other, "other ticked"), done = true)

        repo.clearDone(list)

        assertEquals(listOf("keep"), texts(list))
        assertEquals(listOf("other ticked"), texts(other))
    }

    // ---- home screen counts (through the repository) -----------------------------

    @Test
    fun summaries_reflectTickedAndUntickedCounts() = runTest {
        val list = newList("Weekly")
        newList("Empty")
        repo.addItem(list, "a"); clock.advance()
        repo.addItem(list, "b")
        repo.setItemDone(idOf(list, "a"), done = true)

        val summaries = repo.observeLists().first().associateBy { it.name }

        assertEquals(1, summaries.getValue("Weekly").unticked)
        assertEquals(2, summaries.getValue("Weekly").total)
        assertEquals(0, summaries.getValue("Empty").total)
    }
}
