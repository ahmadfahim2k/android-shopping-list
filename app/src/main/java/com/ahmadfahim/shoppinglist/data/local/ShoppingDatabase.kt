package com.ahmadfahim.shoppinglist.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * The Room database: lists the tables (entities) and hands out the DAOs.
 *
 * `version = 1` is the first schema. If the tables ever change after the app has been
 * released, the version must go up and a migration must be written, otherwise users
 * would lose their lists. `exportSchema = true` makes Room write a JSON snapshot of the
 * schema into app/schemas on every build; we commit those files so the history of the
 * database structure is visible in Git.
 *
 * The database itself is created once in the app (not here), so tests can build their
 * own in-memory copy.
 */
@Database(
    entities = [ShoppingList::class, ShoppingItem::class],
    version = 1,
    exportSchema = true,
)
abstract class ShoppingDatabase : RoomDatabase() {
    abstract fun listDao(): ShoppingListDao
    abstract fun itemDao(): ShoppingItemDao

    companion object {
        const val FILE_NAME = "shopping.db"
    }
}
