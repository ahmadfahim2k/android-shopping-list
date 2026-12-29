package com.ahmadfahim.shoppinglist.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Database access for lists. A DAO (Data Access Object) is just an interface: Room
 * generates the implementation at build time (via KSP) and checks every SQL query
 * against our entities, so a typo in a query fails the build, not the app.
 *
 * This layer is deliberately "dumb": it stores and fetches. The business rules
 * (blank names, duplicates, length) live in the repository, in one place.
 */
@Dao
interface ShoppingListDao {

    /**
     * Every list with its counts, newest first. Returns a Flow: Room re-runs the query
     * and emits a fresh result whenever either table changes, so the home screen
     * updates by itself.
     *
     * LEFT JOIN keeps lists that have no items (they get total = 0).
     * `createdAt` can tie if two lists are created within the same millisecond, so
     * `id DESC` is a tie-breaker that keeps the order stable.
     */
    @Query(
        """
        SELECT l.id AS id,
               l.name AS name,
               l.createdAt AS createdAt,
               l.emoji AS emoji,
               COALESCE(SUM(CASE WHEN i.done = 0 THEN 1 ELSE 0 END), 0) AS unticked,
               COUNT(i.id) AS total
        FROM shopping_lists AS l
        LEFT JOIN shopping_items AS i ON i.listId = l.id
        GROUP BY l.id
        ORDER BY l.createdAt DESC, l.id DESC
        """,
    )
    fun observeSummaries(): Flow<List<ShoppingListSummary>>

    /** One list, observed. Emits null if the list does not exist (e.g. just deleted). */
    @Query("SELECT * FROM shopping_lists WHERE id = :id")
    fun observeList(id: Long): Flow<ShoppingList?>

    /** One-off read of all lists. The repository uses it for duplicate-name checks. */
    @Query("SELECT * FROM shopping_lists")
    suspend fun getAll(): List<ShoppingList>

    /** Inserts a list and returns its new id. */
    @Insert
    suspend fun insert(list: ShoppingList): Long

    /** Changes a list's name and icon together. Pass emoji = null to remove the icon. */
    @Query("UPDATE shopping_lists SET name = :name, emoji = :emoji WHERE id = :id")
    suspend fun update(id: Long, name: String, emoji: String?)

    /** Deleting a list also deletes its items (foreign key with CASCADE). */
    @Query("DELETE FROM shopping_lists WHERE id = :id")
    suspend fun deleteById(id: Long)
}
