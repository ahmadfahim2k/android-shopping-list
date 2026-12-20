package com.ahmadfahim.shoppinglist.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One shopping list: a row in the `shopping_lists` table.
 *
 * It is called ShoppingList (not List) because `List` is already a Kotlin type.
 * Times are stored as epoch milliseconds in a Long: easy to store, easy to sort,
 * and easy to fake in tests.
 */
@Entity(tableName = "shopping_lists")
data class ShoppingList(
    // 0 means "not saved yet". Room replaces it with a generated id when we insert.
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)
