@file:OptIn(ExperimentalCoroutinesApi::class)

package com.ahmadfahim.shoppinglist.ui.list

import com.ahmadfahim.shoppinglist.MainDispatcherRule
import com.ahmadfahim.shoppinglist.data.DefaultShoppingRepository
import com.ahmadfahim.shoppinglist.data.FakeClock
import com.ahmadfahim.shoppinglist.data.FakeShoppingItemDao
import com.ahmadfahim.shoppinglist.data.FakeShoppingListDao
import com.ahmadfahim.shoppinglist.data.FakeStore
import com.ahmadfahim.shoppinglist.data.MAX_LIST_NAME_LENGTH
import com.ahmadfahim.shoppinglist.data.SaveListResult
import com.ahmadfahim.shoppinglist.data.local.ShoppingItem
import com.ahmadfahim.shoppinglist.keepCollecting
import com.ahmadfahim.shoppinglist.ui.common.NameError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Tests ListViewModel together with the REAL repository rules, running on fake DAOs.
 * No database, no phone: these run in milliseconds and also in GitHub Actions.
 */
class ListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val store = FakeStore()
    private val clock = FakeClock()
    private val repo = DefaultShoppingRepository(
        listDao = FakeShoppingListDao(store),
        itemDao = FakeShoppingItemDao(store),
        clock = clock,
    )

    // ---- helpers -----------------------------------------------------------------

    // Created inside each test, because the main-dispatcher rule only starts with the test.
    private fun TestScope.newViewModel(listId: Long): ListViewModel {
        val viewModel = ListViewModel(repo, listId)
        keepCollecting(viewModel.uiState)
        return viewModel
    }

    private suspend fun createList(name: String = "Weekly"): Long {
        clock.advance()
        return (repo.createList(name) as SaveListResult.Saved).listId
    }

    /** Adds an item a moment after the previous one, so "newest first" is exact. */
    private suspend fun addItem(listId: Long, text: String): ShoppingItem {
        clock.advance()
        repo.addItem(listId, text)
        return store.items.value.first { it.listId == listId && it.text == text }
    }

    private suspend fun tick(item: ShoppingItem) {
        clock.advance()
        repo.setItemDone(item.id, true)
    }

    private fun ListViewModel.content(): ListUiState.Content = uiState.value as ListUiState.Content

    private fun ListUiState.Content.unticked() = unticked.map { it.text }
    private fun ListUiState.Content.done() = done.map { it.text }

    // ---- what the screen shows ---------------------------------------------------

    @Test
    fun showsTheListNameAndSplitsItemsIntoUntickedAndDone() = runTest {
        val listId = createList("Weekly shop")
        addItem(listId, "Milk")
        val eggs = addItem(listId, "Eggs")
        addItem(listId, "Bread")
        tick(eggs)

        val content = newViewModel(listId).content()

        assertEquals("Weekly shop", content.listName)
        // Unticked: newest first. Done: separate group.
        assertEquals(listOf("Bread", "Milk"), content.unticked())
        assertEquals(listOf("Eggs"), content.done())
    }

    @Test
    fun aListThatDoesNotExist_isGone() = runTest {
        val viewModel = newViewModel(listId = 999)

        assertEquals(ListUiState.Gone, viewModel.uiState.value)
    }

    @Test
    fun onlyShowsItemsOfItsOwnList() = runTest {
        val weekly = createList("Weekly")
        val party = createList("Party")
        addItem(weekly, "Milk")
        addItem(party, "Balloons")

        assertEquals(listOf("Milk"), newViewModel(weekly).content().unticked())
        assertEquals(listOf("Balloons"), newViewModel(party).content().unticked())
    }

    // ---- ticking -----------------------------------------------------------------

    @Test
    fun tappingAnItem_ticksIt_andTappingAgainUnticksIt() = runTest {
        val listId = createList()
        val milk = addItem(listId, "Milk")
        val viewModel = newViewModel(listId)

        viewModel.onItemToggled(milk)
        advanceUntilIdle()
        assertEquals(emptyList<String>(), viewModel.content().unticked())
        assertEquals(listOf("Milk"), viewModel.content().done())

        // The screen passes the item it was showing, which is now ticked.
        viewModel.onItemToggled(viewModel.content().done.single())
        advanceUntilIdle()
        assertEquals(listOf("Milk"), viewModel.content().unticked())
        assertEquals(emptyList<String>(), viewModel.content().done())
    }

    @Test
    fun unticking_returnsTheItemToItsOriginalPosition() = runTest {
        val listId = createList()
        addItem(listId, "Milk")
        val eggs = addItem(listId, "Eggs")
        addItem(listId, "Bread")
        val viewModel = newViewModel(listId)
        assertEquals(listOf("Bread", "Eggs", "Milk"), viewModel.content().unticked())

        viewModel.onItemToggled(eggs)
        advanceUntilIdle()
        assertEquals(listOf("Bread", "Milk"), viewModel.content().unticked())

        viewModel.onItemToggled(viewModel.content().done.single())
        advanceUntilIdle()
        assertEquals(listOf("Bread", "Eggs", "Milk"), viewModel.content().unticked())
    }

    @Test
    fun doneItems_showTheMostRecentlyTickedFirst() = runTest {
        val listId = createList()
        val milk = addItem(listId, "Milk")
        val eggs = addItem(listId, "Eggs")
        val viewModel = newViewModel(listId)

        viewModel.onItemToggled(milk)
        advanceUntilIdle()
        clock.advance()
        viewModel.onItemToggled(eggs)
        advanceUntilIdle()

        assertEquals(listOf("Eggs", "Milk"), viewModel.content().done())
    }

    // ---- the add panel -----------------------------------------------------------

    @Test
    fun addClicked_opensTheAddPanelWithNoMessage() = runTest {
        val viewModel = newViewModel(createList())

        viewModel.onAddClicked()

        assertEquals(ItemPanel.Add, viewModel.content().panel)
        assertNull(viewModel.content().message)
    }

    @Test
    fun addingAnItem_putsItOnTop_keepsThePanelOpen_andAsksToScrollUp() = runTest {
        val listId = createList()
        addItem(listId, "Milk")
        val viewModel = newViewModel(listId)
        viewModel.onAddClicked()

        clock.advance()
        viewModel.onPanelSubmitted("Eggs")
        advanceUntilIdle()

        val content = viewModel.content()
        assertEquals(listOf("Eggs", "Milk"), content.unticked())
        // The panel stays open for the next item, and the text box is told to empty itself.
        assertEquals(ItemPanel.Add, content.panel)
        assertEquals(1, content.inputResetKey)
        assertTrue(content.scrollToTop)
        assertNull(content.message)
    }

    @Test
    fun onceTheScreenHasScrolled_theRequestIsCleared() = runTest {
        val viewModel = newViewModel(createList())
        viewModel.onAddClicked()
        viewModel.onPanelSubmitted("Milk")
        advanceUntilIdle()
        assertTrue(viewModel.content().scrollToTop)

        viewModel.onScrollHandled()

        assertTrue(!viewModel.content().scrollToTop)
    }

    @Test
    fun addingSeveralItems_resetsTheInputEachTime() = runTest {
        val viewModel = newViewModel(createList())
        viewModel.onAddClicked()

        viewModel.onPanelSubmitted("Milk")
        advanceUntilIdle()
        clock.advance()
        viewModel.onPanelSubmitted("Eggs")
        advanceUntilIdle()

        assertEquals(2, viewModel.content().inputResetKey)
        assertEquals(listOf("Eggs", "Milk"), viewModel.content().unticked())
    }

    @Test
    fun addingABlankItem_showsBlankMessage_andAddsNothing() = runTest {
        val viewModel = newViewModel(createList())
        viewModel.onAddClicked()

        viewModel.onPanelSubmitted("   ")
        advanceUntilIdle()

        val content = viewModel.content()
        assertEquals(PanelMessage.Blank, content.message)
        assertEquals(emptyList<String>(), content.unticked())
        // Keep what the user typed: the text box is not reset.
        assertEquals(0, content.inputResetKey)
        assertEquals(ItemPanel.Add, content.panel)
    }

    @Test
    fun addingADuplicateOfAnUntickedItem_addsNothing_andSaysSo() = runTest {
        val listId = createList()
        addItem(listId, "Milk")
        val viewModel = newViewModel(listId)
        viewModel.onAddClicked()

        viewModel.onPanelSubmitted("  MILK ")
        advanceUntilIdle()

        val content = viewModel.content()
        assertEquals(PanelMessage.AlreadyOnList, content.message)
        assertEquals(listOf("Milk"), content.unticked())
        assertEquals(0, content.inputResetKey)
        assertTrue(!content.scrollToTop)
    }

    @Test
    fun addingADuplicateOfATickedItem_movesItBack_andSaysSo() = runTest {
        val listId = createList()
        val milk = addItem(listId, "Milk")
        addItem(listId, "Eggs")
        tick(milk)
        val viewModel = newViewModel(listId)
        viewModel.onAddClicked()

        clock.advance()
        viewModel.onPanelSubmitted("milk")
        advanceUntilIdle()

        val content = viewModel.content()
        assertEquals(PanelMessage.MovedBack, content.message)
        // Milk goes back to its original place: Eggs was added later, so Eggs is still on top.
        assertEquals(listOf("Eggs", "Milk"), content.unticked())
        assertEquals(emptyList<String>(), content.done())
        // No second "Milk" was created, and the original wording is kept.
        assertEquals(2, store.items.value.size)
        // The item is back in the list, so the box empties and the list scrolls up.
        assertEquals(1, content.inputResetKey)
        assertTrue(content.scrollToTop)
    }

    @Test
    fun typing_clearsTheMessage_butKeepsThePanelOpen() = runTest {
        val viewModel = newViewModel(createList())
        viewModel.onAddClicked()
        viewModel.onPanelSubmitted("")
        advanceUntilIdle()
        assertEquals(PanelMessage.Blank, viewModel.content().message)

        viewModel.onPanelTextChanged()

        assertNull(viewModel.content().message)
        assertEquals(ItemPanel.Add, viewModel.content().panel)
    }

    @Test
    fun dismissingThePanel_closesItAndClearsTheMessage() = runTest {
        val viewModel = newViewModel(createList())
        viewModel.onAddClicked()
        viewModel.onPanelSubmitted("")
        advanceUntilIdle()

        viewModel.onPanelDismissed()

        assertNull(viewModel.content().panel)
        assertNull(viewModel.content().message)
    }

    @Test
    fun submittingWithNoPanelOpen_doesNothing() = runTest {
        val viewModel = newViewModel(createList())

        viewModel.onPanelSubmitted("Milk")
        advanceUntilIdle()

        assertEquals(emptyList<String>(), viewModel.content().unticked())
    }

    // ---- editing an item ---------------------------------------------------------

    @Test
    fun longPress_opensTheEditPanelFilledWithTheItemText() = runTest {
        val listId = createList()
        val milk = addItem(listId, "Milk")
        val viewModel = newViewModel(listId)

        viewModel.onItemLongClicked(milk)

        assertEquals(ItemPanel.Edit(milk.id, "Milk"), viewModel.content().panel)
    }

    @Test
    fun savingAnEdit_changesTheText_andClosesThePanel() = runTest {
        val listId = createList()
        val milk = addItem(listId, "Milk")
        val viewModel = newViewModel(listId)
        viewModel.onItemLongClicked(milk)

        viewModel.onPanelSubmitted("Oat milk")
        advanceUntilIdle()

        assertEquals(listOf("Oat milk"), viewModel.content().unticked())
        assertNull(viewModel.content().panel)
    }

    @Test
    fun savingAnEditWithoutChangingIt_isFine() = runTest {
        val listId = createList()
        val milk = addItem(listId, "Milk")
        val viewModel = newViewModel(listId)
        viewModel.onItemLongClicked(milk)

        viewModel.onPanelSubmitted("Milk")
        advanceUntilIdle()

        // An item must not clash with itself.
        assertNull(viewModel.content().message)
        assertNull(viewModel.content().panel)
        assertEquals(listOf("Milk"), viewModel.content().unticked())
    }

    @Test
    fun editingIntoAnotherItemsText_isRefused_andThePanelStaysOpen() = runTest {
        val listId = createList()
        val milk = addItem(listId, "Milk")
        addItem(listId, "Eggs")
        val viewModel = newViewModel(listId)
        viewModel.onItemLongClicked(milk)

        viewModel.onPanelSubmitted(" eggs ")
        advanceUntilIdle()

        assertEquals(PanelMessage.AlreadyOnList, viewModel.content().message)
        assertEquals(ItemPanel.Edit(milk.id, "Milk"), viewModel.content().panel)
        assertEquals(listOf("Eggs", "Milk"), viewModel.content().unticked())
    }

    @Test
    fun editingToBlank_isRefused() = runTest {
        val listId = createList()
        val milk = addItem(listId, "Milk")
        val viewModel = newViewModel(listId)
        viewModel.onItemLongClicked(milk)

        viewModel.onPanelSubmitted("  ")
        advanceUntilIdle()

        assertEquals(PanelMessage.Blank, viewModel.content().message)
        assertEquals(listOf("Milk"), viewModel.content().unticked())
    }

    // ---- renaming the list -------------------------------------------------------

    @Test
    fun renameClicked_opensTheRenameBox_andClosesTheItemPanel() = runTest {
        val viewModel = newViewModel(createList())
        viewModel.onAddClicked()

        viewModel.onRenameClicked()

        assertEquals(ListDialog.Rename(error = null), viewModel.content().dialog)
        assertNull(viewModel.content().panel)
    }

    @Test
    fun renaming_changesTheName_andClosesTheBox() = runTest {
        val listId = createList("Weekly")
        val viewModel = newViewModel(listId)
        viewModel.onRenameClicked()

        viewModel.onRenameConfirmed("  Groceries ")
        advanceUntilIdle()

        assertEquals("Groceries", viewModel.content().listName)
        assertNull(viewModel.content().dialog)
    }

    // A shopping cart emoji, written as an escape so the file does not depend on its encoding.
    private val cart = "\uD83D\uDED2"

    @Test
    fun theContentCarriesTheListsIcon() = runTest {
        val listId = (repo.createList("Weekly", cart) as SaveListResult.Saved).listId
        val viewModel = newViewModel(listId)

        assertEquals(cart, viewModel.content().listEmoji)
    }

    @Test
    fun editing_canSetAnIcon_alongsideTheName() = runTest {
        val listId = createList("Weekly")
        val viewModel = newViewModel(listId)
        viewModel.onRenameClicked()

        viewModel.onRenameConfirmed("Weekly", cart)
        advanceUntilIdle()

        assertEquals(cart, viewModel.content().listEmoji)
        assertNull(viewModel.content().dialog)
    }

    @Test
    fun editing_withNoIcon_removesTheIcon() = runTest {
        val listId = (repo.createList("Weekly", cart) as SaveListResult.Saved).listId
        val viewModel = newViewModel(listId)
        viewModel.onRenameClicked()

        viewModel.onRenameConfirmed("Weekly", null)
        advanceUntilIdle()

        assertNull(viewModel.content().listEmoji)
    }

    @Test
    fun renaming_onlyTheCapitals_isAllowed() = runTest {
        val listId = createList("weekly shop")
        val viewModel = newViewModel(listId)
        viewModel.onRenameClicked()

        // The list must not count as a duplicate of itself.
        viewModel.onRenameConfirmed("Weekly Shop")
        advanceUntilIdle()

        assertEquals("Weekly Shop", viewModel.content().listName)
        assertNull(viewModel.content().dialog)
    }

    @Test
    fun renaming_toAnotherListsName_isRefused() = runTest {
        createList("Party")
        val listId = createList("Weekly")
        val viewModel = newViewModel(listId)
        viewModel.onRenameClicked()

        viewModel.onRenameConfirmed(" party ")
        advanceUntilIdle()

        assertEquals(ListDialog.Rename(NameError.Duplicate), viewModel.content().dialog)
        assertEquals("Weekly", viewModel.content().listName)
    }

    @Test
    fun renaming_toBlankOrTooLong_isRefused() = runTest {
        val viewModel = newViewModel(createList("Weekly"))
        viewModel.onRenameClicked()

        viewModel.onRenameConfirmed("   ")
        advanceUntilIdle()
        assertEquals(ListDialog.Rename(NameError.Blank), viewModel.content().dialog)

        viewModel.onRenameConfirmed("a".repeat(MAX_LIST_NAME_LENGTH + 1))
        advanceUntilIdle()
        assertEquals(ListDialog.Rename(NameError.TooLong), viewModel.content().dialog)
        assertEquals("Weekly", viewModel.content().listName)
    }

    @Test
    fun typingInTheRenameBox_clearsItsError() = runTest {
        val viewModel = newViewModel(createList("Weekly"))
        viewModel.onRenameClicked()
        viewModel.onRenameConfirmed("")
        advanceUntilIdle()

        viewModel.onRenameTextChanged()

        assertEquals(ListDialog.Rename(error = null), viewModel.content().dialog)
    }

    // ---- deleting the list -------------------------------------------------------

    @Test
    fun deleteClicked_asksFirst_andCancelKeepsEverything() = runTest {
        val listId = createList()
        addItem(listId, "Milk")
        val viewModel = newViewModel(listId)

        viewModel.onDeleteListClicked()
        assertEquals(ListDialog.DeleteList, viewModel.content().dialog)

        viewModel.onDialogDismissed()
        assertNull(viewModel.content().dialog)
        assertEquals(listOf("Milk"), viewModel.content().unticked())
    }

    @Test
    fun confirmingDeleteList_removesItAndItsItems_andTheScreenLeaves() = runTest {
        val listId = createList("Weekly")
        val otherId = createList("Party")
        addItem(listId, "Milk")
        addItem(listId, "Eggs")
        addItem(otherId, "Balloons")
        val viewModel = newViewModel(listId)
        viewModel.onDeleteListClicked()

        viewModel.onDeleteListConfirmed()
        advanceUntilIdle()

        // "Gone" is the signal for the screen to go back to Home.
        assertEquals(ListUiState.Gone, viewModel.uiState.value)
        assertEquals(listOf("Party"), store.lists.value.map { it.name })
        assertEquals(listOf("Balloons"), store.items.value.map { it.text })
    }

    // ---- deleting one item -------------------------------------------------------

    @Test
    fun deleteItemClicked_namesTheItem_andConfirmingRemovesOnlyThatOne() = runTest {
        val listId = createList()
        val milk = addItem(listId, "Milk")
        addItem(listId, "Eggs")
        val viewModel = newViewModel(listId)

        viewModel.onDeleteItemClicked(milk)
        assertEquals(ListDialog.DeleteItem(milk.id, "Milk"), viewModel.content().dialog)

        viewModel.onDeleteItemConfirmed()
        advanceUntilIdle()

        assertEquals(listOf("Eggs"), viewModel.content().unticked())
        assertNull(viewModel.content().dialog)
    }

    @Test
    fun cancellingDeleteItem_keepsTheItem() = runTest {
        val listId = createList()
        val milk = addItem(listId, "Milk")
        val viewModel = newViewModel(listId)
        viewModel.onDeleteItemClicked(milk)

        viewModel.onDialogDismissed()

        assertEquals(listOf("Milk"), viewModel.content().unticked())
        assertNull(viewModel.content().dialog)
    }

    @Test
    fun confirmingDeleteItem_withNoQuestionOpen_doesNothing() = runTest {
        val listId = createList()
        addItem(listId, "Milk")
        val viewModel = newViewModel(listId)

        viewModel.onDeleteItemConfirmed()
        advanceUntilIdle()

        assertEquals(listOf("Milk"), viewModel.content().unticked())
    }

    // ---- clear done --------------------------------------------------------------

    @Test
    fun clearDone_asksFirst_thenRemovesOnlyTickedItemsOfThisList() = runTest {
        val listId = createList("Weekly")
        val otherId = createList("Party")
        val milk = addItem(listId, "Milk")
        addItem(listId, "Eggs")
        val balloons = addItem(otherId, "Balloons")
        tick(milk)
        tick(balloons)
        val viewModel = newViewModel(listId)

        viewModel.onClearDoneClicked()
        assertEquals(ListDialog.ClearDone, viewModel.content().dialog)

        viewModel.onClearDoneConfirmed()
        advanceUntilIdle()

        assertEquals(listOf("Eggs"), viewModel.content().unticked())
        assertEquals(emptyList<String>(), viewModel.content().done())
        assertNull(viewModel.content().dialog)
        // The other list's ticked item is untouched.
        assertTrue(store.items.value.any { it.text == "Balloons" })
    }

    @Test
    fun cancellingClearDone_keepsTheTickedItems() = runTest {
        val listId = createList()
        val milk = addItem(listId, "Milk")
        tick(milk)
        val viewModel = newViewModel(listId)
        viewModel.onClearDoneClicked()

        viewModel.onDialogDismissed()

        assertEquals(listOf("Milk"), viewModel.content().done())
    }
}
