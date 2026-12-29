package com.ahmadfahim.shoppinglist.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ahmadfahim.shoppinglist.data.SaveListResult
import com.ahmadfahim.shoppinglist.data.ShoppingRepository
import com.ahmadfahim.shoppinglist.data.local.ShoppingListSummary
import com.ahmadfahim.shoppinglist.ui.common.NameError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The "create list" box is open when this is non-null. [error] is the last refusal, if any. */
data class NameDialogState(val error: NameError? = null)

/** Everything the home screen needs to draw itself. The screen holds no other state. */
data class HomeUiState(
    val lists: List<ShoppingListSummary> = emptyList(),
    /** True until the database has answered once, so we don't flash the empty message. */
    val isLoading: Boolean = true,
    val dialog: NameDialogState? = null,
    /** Set after a list is created, so the screen can open it. Cleared once handled. */
    val openListId: Long? = null,
)

/**
 * Unidirectional data flow: state flows down to the screen, events (function calls) flow up.
 * Takes the repository interface, not Room, so a unit test can pass in a fake.
 */
class HomeViewModel(private val repository: ShoppingRepository) : ViewModel() {

    private val dialog = MutableStateFlow<NameDialogState?>(null)
    private val openListId = MutableStateFlow<Long?>(null)

    // combine() re-emits whenever the lists (from the database) or either piece of
    // local state changes. WhileSubscribed(5s) stops listening to the database shortly after
    // the app goes to the background, but survives a quick rotation without a reload.
    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeLists(),
        dialog,
        openListId,
    ) { lists, dialogState, openId ->
        HomeUiState(lists = lists, isLoading = false, dialog = dialogState, openListId = openId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun onAddClicked() {
        dialog.value = NameDialogState()
    }

    fun onDialogDismissed() {
        dialog.value = null
    }

    fun onNameChanged() {
        dialog.update { it?.copy(error = null) }
    }

    fun onCreateConfirmed(name: String, emoji: String? = null) {
        viewModelScope.launch {
            // All the rules (blank, too long, duplicate) live in the repository.
            // Here we only decide what to show for each answer.
            when (val result = repository.createList(name, emoji)) {
                is SaveListResult.Saved -> {
                    dialog.value = null
                    openListId.value = result.listId
                }
                SaveListResult.Blank -> showError(NameError.Blank)
                SaveListResult.TooLong -> showError(NameError.TooLong)
                SaveListResult.Duplicate -> showError(NameError.Duplicate)
                // Only possible when renaming, never when creating.
                SaveListResult.NotFound -> dialog.value = null
            }
        }
    }

    /** The screen calls this after navigating, so it doesn't navigate again on rotation. */
    fun onOpenListHandled() {
        openListId.value = null
    }

    private fun showError(error: NameError) {
        dialog.update { it?.copy(error = error) }
    }
}
