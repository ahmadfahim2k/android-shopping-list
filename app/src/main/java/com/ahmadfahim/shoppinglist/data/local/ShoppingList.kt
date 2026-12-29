package com.ahmadfahim.shoppinglist.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One shopping list: a row in the `shopping_lists` table.
 *
 * It is called ShoppingList (not List) because `List` is already a Kotlin type.
 * Times are stored as epoch milliseconds in a Long: easy to store, easy to sort,
 * and easy to fake in tests.
 *
 * [emoji] is the optional icon shown in the list's tile. It is null when the user has not
 * chosen one (the tile then shows the first letters of the name). It was added in database
 * version 2, so lists made before that simply have null.
 */
@Entity(tableName = "shopping_lists")
data class ShoppingList(
    // 0 means "not saved yet". Room replaces it with a generated id when we insert.
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    val emoji: String? = null,
)
