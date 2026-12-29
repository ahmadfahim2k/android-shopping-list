package com.ahmadfahim.shoppinglist.data.local

/**
 * What one row on the home screen needs: the list plus two counts.
 *
 * This is NOT a table. It is the shape of the result of a query (see
 * [ShoppingListDao.observeSummaries]); Room fills it by matching column names to
 * the property names here.
 *
 * We need both counts to pick the right label:
 *  - total == 0                -> "No items"
 *  - total > 0, unticked == 0  -> "All done"
 *  - otherwise                 -> "<unticked> to buy"
 * "unticked == 0" alone could mean either of the first two, hence two numbers.
 */
data class ShoppingListSummary(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val unticked: Int,
    val total: Int,
    /** The list's optional icon, or null (see [ShoppingList.emoji]). */
    val emoji: String? = null,
)
