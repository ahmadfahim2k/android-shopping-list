package com.ahmadfahim.shoppinglist.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmadfahim.shoppinglist.data.AddItemResult
import com.ahmadfahim.shoppinglist.data.EditItemResult
import com.ahmadfahim.shoppinglist.data.ShoppingRepository
import com.ahmadfahim.shoppinglist.data.local.ShoppingItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The panel above the keyboard, in one of its two modes. Null in the state means closed. */
sealed interface ItemPanel {
    data object Add : ItemPanel

    /** [text] is the item's current text, used to pre-fill the box. */
    data class Edit(val itemId: Long, val text: String) : ItemPanel
}

/** A short message shown in the panel after the repository refuses or adjusts something. */
enum class PanelMessage { Blank, AlreadyOnList, MovedBack }

/** What the list screen can be showing. A sealed type makes the screen handle every case. */
sealed interface ListUiState {
    data object Loading : ListUiState

    /** The list no longer exists (for example, it was just deleted). The screen leaves. */
    data object Gone : ListUiState

    data class Content(
        val listName: String,
        val unticked: List<ShoppingItem>,
        val done: List<ShoppingItem>,
        val panel: ItemPanel? = null,
        val message: PanelMessage? = null,
        /** Changes each time the panel's text box should be emptied (after a successful add). */
        val inputResetKey: Int = 0,
        /** True after an add, so the screen scrolls up to show the new item. Cleared once handled. */
        val scrollToTop: Boolean = false,
    ) : ListUiState
}

/** Screen-only state that is not stored in the database. */
private data class LocalState(
    val panel: ItemPanel? = null,
    val message: PanelMessage? = null,
    val inputResetKey: Int = 0,
    val scrollToTop: Boolean = false,
)

/**
 * One instance per open list. [listId] comes from the navigation key.
 * Takes the repository interface, so a unit test can pass in a fake.
 */
class ListViewModel(
    private val repository: ShoppingRepository,
    private val listId: Long,
) : ViewModel() {

    private val local = MutableStateFlow(LocalState())

    // The repository already returns items in display order (unticked newest first, then
    // ticked most-recently-ticked first), so splitting on `done` keeps each group in order.
    val uiState: StateFlow<ListUiState> = combine(
        repository.observeList(listId),
        repository.observeItems(listId),
        local,
    ) { list, items, localState ->
        if (list == null) {
            ListUiState.Gone
        } else {
            ListUiState.Content(
                listName = list.name,
                unticked = items.filter { !it.done },
                done = items.filter { it.done },
                panel = localState.panel,
                message = localState.message,
                inputResetKey = localState.inputResetKey,
                scrollToTop = localState.scrollToTop,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListUiState.Loading)

    fun onItemToggled(item: ShoppingItem) {
        viewModelScope.launch { repository.setItemDone(item.id, !item.done) }
    }

    fun onAddClicked() {
        local.update { it.copy(panel = ItemPanel.Add, message = null) }
    }

    fun onItemLongClicked(item: ShoppingItem) {
        local.update { it.copy(panel = ItemPanel.Edit(item.id, item.text), message = null) }
    }

    fun onPanelDismissed() {
        local.update { it.copy(panel = null, message = null) }
    }

    /** The user typed, so any old message no longer applies. */
    fun onPanelTextChanged() {
        local.update { it.copy(message = null) }
    }

    fun onScrollHandled() {
        local.update { it.copy(scrollToTop = false) }
    }

    fun onPanelSubmitted(text: String) {
        val panel = local.value.panel ?: return
        viewModelScope.launch {
            // The repository applies every rule (blank, duplicates, moving a ticked item back).
            // Here we only decide what the screen shows for each answer.
            when (panel) {
                ItemPanel.Add -> when (repository.addItem(listId, text)) {
                    // The panel stays open and its box is emptied, ready for the next item.
                    AddItemResult.Added -> local.update {
                        it.copy(message = null, inputResetKey = it.inputResetKey + 1, scrollToTop = true)
                    }
                    AddItemResult.AlreadyOnListMovedBack -> local.update {
                        it.copy(
                            message = PanelMessage.MovedBack,
                            inputResetKey = it.inputResetKey + 1,
                            scrollToTop = true,
                        )
                    }
                    // Nothing was added, so keep the text the user typed.
                    AddItemResult.AlreadyOnList -> showMessage(PanelMessage.AlreadyOnList)
                    AddItemResult.Blank -> showMessage(PanelMessage.Blank)
                }

                is ItemPanel.Edit -> when (repository.editItem(panel.itemId, text)) {
                    // A successful edit closes the panel. So does "item no longer exists".
                    EditItemResult.Saved, EditItemResult.NotFound -> onPanelDismissed()
                    EditItemResult.Blank -> showMessage(PanelMessage.Blank)
                    EditItemResult.Duplicate -> showMessage(PanelMessage.AlreadyOnList)
                }
            }
        }
    }

    private fun showMessage(message: PanelMessage) {
        local.update { it.copy(message = message) }
    }
}
