@file:OptIn(ExperimentalCoroutinesApi::class)

package com.ahmadfahim.shoppinglist.ui.home

import com.ahmadfahim.shoppinglist.MainDispatcherRule
import com.ahmadfahim.shoppinglist.data.DefaultShoppingRepository
import com.ahmadfahim.shoppinglist.data.FakeClock
import com.ahmadfahim.shoppinglist.data.FakeShoppingItemDao
import com.ahmadfahim.shoppinglist.data.FakeShoppingListDao
import com.ahmadfahim.shoppinglist.data.FakeStore
import com.ahmadfahim.shoppinglist.data.MAX_LIST_NAME_LENGTH
import com.ahmadfahim.shoppinglist.data.SaveListResult
import com.ahmadfahim.shoppinglist.keepCollecting
import com.ahmadfahim.shoppinglist.ui.common.NameError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Tests HomeViewModel together with the REAL repository rules, running on fake DAOs.
 * No database, no phone: these run in milliseconds and also in GitHub Actions.
 */
class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val store = FakeStore()
    private val clock = FakeClock()
    private val repo = DefaultShoppingRepository(
        listDao = FakeShoppingListDao(store),
        itemDao = FakeShoppingItemDao(store),
        clock = clock,
    )

    // The ViewModel is created inside each test (not as a property), because the rule that
    // replaces the main dispatcher only starts once the test begins.
    private fun TestScope.newViewModel(): HomeViewModel {
        val viewModel = HomeViewModel(repo)
        keepCollecting(viewModel.uiState)
        return viewModel
    }

    private suspend fun createList(name: String): Long {
        clock.advance()
        return (repo.createList(name) as SaveListResult.Saved).listId
    }

    // ---- what the screen shows ---------------------------------------------------

    @Test
    fun startsLoading_thenShowsAnEmptyList() = runTest {
        val viewModel = HomeViewModel(repo)
        assertTrue(viewModel.uiState.value.isLoading)

        keepCollecting(viewModel.uiState)

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(emptyList<String>(), viewModel.uiState.value.lists.map { it.name })
    }

    @Test
    fun showsListsNewestFirst_withTheirCounts() = runTest {
        val first = createList("First")
        createList("Second")
        repo.addItem(first, "Milk")
        repo.addItem(first, "Eggs")

        val viewModel = newViewModel()

        val lists = viewModel.uiState.value.lists
        assertEquals(listOf("Second", "First"), lists.map { it.name })
        assertEquals(0, lists[0].total)
        assertEquals(2, lists[1].total)
        assertEquals(2, lists[1].unticked)
    }

    @Test
    fun countsOnlyUntickedItems_andKnowsWhenAllAreDone() = runTest {
        val listId = createList("Weekly")
        repo.addItem(listId, "Milk")
        repo.addItem(listId, "Eggs")
        val viewModel = newViewModel()
        val milkId = store.items.value.first { it.text == "Milk" }.id

        repo.setItemDone(milkId, true)
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.lists.single().unticked)

        val eggsId = store.items.value.first { it.text == "Eggs" }.id
        repo.setItemDone(eggsId, true)
        advanceUntilIdle()
        val summary = viewModel.uiState.value.lists.single()
        // total > 0 and unticked == 0 is how the screen knows to say "All done".
        assertEquals(0, summary.unticked)
        assertEquals(2, summary.total)
    }

    // ---- the create-list box -----------------------------------------------------

    @Test
    fun addClicked_opensTheBoxWithNoError() = runTest {
        val viewModel = newViewModel()

        viewModel.onAddClicked()

        assertEquals(NameDialogState(error = null), viewModel.uiState.value.dialog)
    }

    @Test
    fun dismissing_closesTheBox() = runTest {
        val viewModel = newViewModel()
        viewModel.onAddClicked()

        viewModel.onDialogDismissed()

        assertNull(viewModel.uiState.value.dialog)
    }

    @Test
    fun blankName_showsBlankError_andKeepsTheBoxOpen() = runTest {
        val viewModel = newViewModel()
        viewModel.onAddClicked()

        viewModel.onCreateConfirmed("   ")
        advanceUntilIdle()

        assertEquals(NameError.Blank, viewModel.uiState.value.dialog?.error)
        assertTrue(viewModel.uiState.value.lists.isEmpty())
        assertNull(viewModel.uiState.value.openListId)
    }

    @Test
    fun tooLongName_showsTooLongError() = runTest {
        val viewModel = newViewModel()
        viewModel.onAddClicked()

        viewModel.onCreateConfirmed("a".repeat(MAX_LIST_NAME_LENGTH + 1))
        advanceUntilIdle()

        assertEquals(NameError.TooLong, viewModel.uiState.value.dialog?.error)
        assertTrue(viewModel.uiState.value.lists.isEmpty())
    }

    @Test
    fun duplicateName_ignoringCapitalsAndOuterSpaces_showsDuplicateError() = runTest {
        createList("Weekly shop")
        val viewModel = newViewModel()
        viewModel.onAddClicked()

        viewModel.onCreateConfirmed("  weekly SHOP ")
        advanceUntilIdle()

        assertEquals(NameError.Duplicate, viewModel.uiState.value.dialog?.error)
        assertEquals(1, viewModel.uiState.value.lists.size)
        assertNull(viewModel.uiState.value.openListId)
    }

    @Test
    fun typing_clearsTheError() = runTest {
        val viewModel = newViewModel()
        viewModel.onAddClicked()
        viewModel.onCreateConfirmed("")
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.dialog?.error)

        viewModel.onNameChanged()

        assertNull(viewModel.uiState.value.dialog?.error)
        // Only the message went away: the box itself is still open.
        assertNotNull(viewModel.uiState.value.dialog)
    }

    @Test
    fun reopeningTheBox_startsWithoutTheOldError() = runTest {
        val viewModel = newViewModel()
        viewModel.onAddClicked()
        viewModel.onCreateConfirmed("")
        advanceUntilIdle()
        viewModel.onDialogDismissed()

        viewModel.onAddClicked()

        assertNull(viewModel.uiState.value.dialog?.error)
    }

    @Test
    fun validName_createsTheList_closesTheBox_andAsksToOpenIt() = runTest {
        val viewModel = newViewModel()
        viewModel.onAddClicked()

        viewModel.onCreateConfirmed("  Weekly shop ")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        val created = state.lists.single()
        assertEquals("Weekly shop", created.name)
        assertNull(state.dialog)
        assertEquals(created.id, state.openListId)
    }

    @Test
    fun createdWithAnIcon_theListKeepsIt() = runTest {
        val viewModel = newViewModel()
        viewModel.onAddClicked()

        // A shopping cart emoji, written as an escape so the file does not depend on its encoding.
        viewModel.onCreateConfirmed("Weekly shop", "\uD83D\uDED2")
        advanceUntilIdle()

        assertEquals("\uD83D\uDED2", viewModel.uiState.value.lists.single().emoji)
    }

    @Test
    fun onceTheScreenHasOpenedTheList_theRequestIsCleared() = runTest {
        val viewModel = newViewModel()
        viewModel.onAddClicked()
        viewModel.onCreateConfirmed("Weekly shop")
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.openListId)

        viewModel.onOpenListHandled()

        // Without this, rotating the phone would open the list a second time.
        assertNull(viewModel.uiState.value.openListId)
    }

    @Test
    fun newListsAppearAtTheTop() = runTest {
        val viewModel = newViewModel()

        viewModel.onAddClicked()
        viewModel.onCreateConfirmed("First")
        advanceUntilIdle()
        clock.advance()
        viewModel.onAddClicked()
        viewModel.onCreateConfirmed("Second")
        advanceUntilIdle()

        assertEquals(listOf("Second", "First"), viewModel.uiState.value.lists.map { it.name })
    }
}
