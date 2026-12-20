package com.ahmadfahim.shoppinglist.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Database access for items. Like [ShoppingListDao], this is "dumb" storage:
 * ordering and the blank/duplicate rules are the repository's job.
 *
 * We use small targeted UPDATE queries (set the text, set done) instead of updating a
 * whole item object. That way one change cannot accidentally overwrite another field
 * with a stale value.
 */
@Dao
interface ShoppingItemDao {

    /** All items of a list, observed. `ORDER BY id` only makes the raw order predictable. */
    @Query("SELECT * FROM shopping_items WHERE listId = :listId ORDER BY id")
    fun observeItems(listId: Long): Flow<List<ShoppingItem>>

    /** One-off read of a list's items. The repository uses it for duplicate checks. */
    @Query("SELECT * FROM shopping_items WHERE listId = :listId ORDER BY id")
    suspend fun getItems(listId: Long): List<ShoppingItem>

    @Query("SELECT * FROM shopping_items WHERE id = :id")
    suspend fun getById(id: Long): ShoppingItem?

    @Insert
    suspend fun insert(item: ShoppingItem): Long

    @Query("UPDATE shopping_items SET text = :text WHERE id = :id")
    suspend fun setText(id: Long, text: String)

    /** Ticks or unticks an item. When unticking, pass doneAt = null. */
    @Query("UPDATE shopping_items SET done = :done, doneAt = :doneAt WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean, doneAt: Long?)

    @Query("DELETE FROM shopping_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** "Clear done": removes every ticked item of one list. */
    @Query("DELETE FROM shopping_items WHERE listId = :listId AND done = 1")
    suspend fun deleteDone(listId: Long)
}
