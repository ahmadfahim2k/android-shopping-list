package com.ahmadfahim.shoppinglist.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One item on a list: a row in the `shopping_items` table.
 *
 * The foreign key ties every item to its list. `onDelete = CASCADE` tells SQLite to
 * delete a list's items automatically when the list is deleted, so we can never
 * leave orphaned items behind (and we don't have to remember to delete them in code).
 *
 * `doneAt` is null until the item is ticked. We keep it so ticked items can be shown
 * most-recently-ticked first.
 */
@Entity(
    tableName = "shopping_items",
    foreignKeys = [
        ForeignKey(
            entity = ShoppingList::class,
            parentColumns = ["id"],
            childColumns = ["listId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    // SQLite does not index foreign keys by itself. Without this, every "items of list X"
    // query and every cascade delete would scan the whole table.
    indices = [Index("listId")],
)
data class ShoppingItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listId: Long,
    val text: String,
    val done: Boolean = false,
    val createdAt: Long,
    val doneAt: Long? = null,
)
