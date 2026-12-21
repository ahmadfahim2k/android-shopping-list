package com.ahmadfahim.shoppinglist.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmadfahim.shoppinglist.data.ShoppingRepository
import com.ahmadfahim.shoppinglist.data.local.ShoppingItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the list screen can be showing. A sealed type makes the screen handle every case. */
sealed interface ListUiState {
    data object Loading : ListUiState

    /** The list no longer exists (for example, it was just deleted). The screen leaves. */
    data object Gone : ListUiState

    data class Content(
        val listName: String,
        val unticked: List<ShoppingItem>,
        val done: List<ShoppingItem>,
    ) : ListUiState
}

/**
 * One instance per open list. [listId] comes from the navigation key.
 * Takes the repository interface, so a unit test can pass in a fake.
 */
class ListViewModel(
    private val repository: ShoppingRepository,
    private val listId: Long,
) : ViewModel() {

    // The repository already returns items in display order (unticked newest first, then
    // ticked most-recently-ticked first), so splitting on `done` keeps each group in order.
    val uiState: StateFlow<ListUiState> = combine(
        repository.observeList(listId),
        repository.observeItems(listId),
    ) { list, items ->
        if (list == null) {
            ListUiState.Gone
        } else {
            ListUiState.Content(
                listName = list.name,
                unticked = items.filter { !it.done },
                done = items.filter { it.done },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListUiState.Loading)

    fun onItemToggled(item: ShoppingItem) {
        viewModelScope.launch { repository.setItemDone(item.id, !item.done) }
    }
}
