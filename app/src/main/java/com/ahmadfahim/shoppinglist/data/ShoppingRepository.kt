package com.ahmadfahim.shoppinglist.data

import com.ahmadfahim.shoppinglist.data.local.ShoppingItem
import com.ahmadfahim.shoppinglist.data.local.ShoppingList
import com.ahmadfahim.shoppinglist.data.local.ShoppingListSummary
import kotlinx.coroutines.flow.Flow

/** The longest list name we accept, counted after trimming spaces at both ends. */
const val MAX_LIST_NAME_LENGTH = 50

/**
 * The single place the screens go to for data. It is the "single source of truth" in
 * Google's architecture guide: ViewModels never talk to Room directly.
 *
 * It is an interface so that ViewModel tests can use a simple fake instead of a real
 * database (see DefaultShoppingRepository for the real implementation).
 *
 * All business rules live behind this interface, in one place:
 *  - blank names/items are refused,
 *  - list names are at most [MAX_LIST_NAME_LENGTH] characters,
 *  - duplicates are refused, comparing ignoring capital letters and ignoring spaces
 *    at either end.
 *
 * Instead of throwing exceptions for these normal situations, the functions return a
 * result type. The screen then just decides what message to show.
 */
interface ShoppingRepository {

    /** All lists with counts, newest first. Emits again whenever the data changes. */
    fun observeLists(): Flow<List<ShoppingListSummary>>

    /** One list; emits null if it does not exist (for example, just deleted). */
    fun observeList(listId: Long): Flow<ShoppingList?>

    /**
     * Items of a list in display order: unticked first (newest first), then ticked
     * (most recently ticked first). The screen only has to split on `done`.
     */
    fun observeItems(listId: Long): Flow<List<ShoppingItem>>

    /**
     * Creates a list. [emoji] is an optional icon: it is trimmed and cut down to one visible
     * character (see [normalizeIcon]), and blank means none.
     */
    suspend fun createList(name: String, emoji: String? = null): SaveListResult

    /**
     * Changes a list's name and icon together, with the same rules as [createList]. Passing
     * `emoji = null` removes the icon, so callers pass the icon they want the list to END UP with.
     */
    suspend fun updateList(listId: Long, name: String, emoji: String?): SaveListResult

    /** Deletes the list and, through the database, all of its items. */
    suspend fun deleteList(listId: Long)

    suspend fun addItem(listId: Long, text: String): AddItemResult
    suspend fun editItem(itemId: Long, text: String): EditItemResult

    /** Ticks or unticks an item. Doing it twice in a row changes nothing the second time. */
    suspend fun setItemDone(itemId: Long, done: Boolean)

    suspend fun deleteItem(itemId: Long)

    /** "Clear done": removes every ticked item of the list. */
    suspend fun clearDone(listId: Long)
}

/** Outcome of creating or editing a list. */
sealed interface SaveListResult {
    data class Saved(val listId: Long) : SaveListResult
    data object Blank : SaveListResult
    data object TooLong : SaveListResult
    data object Duplicate : SaveListResult

    /** Only for editing: the list no longer exists. */
    data object NotFound : SaveListResult
}

/** Outcome of adding an item. */
sealed interface AddItemResult {
    data object Added : AddItemResult
    data object Blank : AddItemResult

    /** Same text already on the list, unticked: nothing was added. */
    data object AlreadyOnList : AddItemResult

    /** Same text was on the list but ticked: it was moved back to the unticked section. */
    data object AlreadyOnListMovedBack : AddItemResult
}

/** Outcome of editing an item's text. */
sealed interface EditItemResult {
    data object Saved : EditItemResult
    data object Blank : EditItemResult

    /** Another item on the same list (ticked or not) already has this text. */
    data object Duplicate : EditItemResult

    /** The item no longer exists. */
    data object NotFound : EditItemResult
}
