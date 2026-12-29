package com.ahmadfahim.shoppinglist.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * The Room database: lists the tables (entities) and hands out the DAOs.
 *
 * `version = 2`. Version 1 had no list icons; version 2 adds the optional `emoji` column on
 * lists. If the tables ever change after the app has been released, the version must go up
 * and a migration must be written, otherwise users would lose their lists. For a change this
 * simple (a new nullable column) Room can write the migration itself: `AutoMigration` compares
 * the exported schema files 1.json and 2.json and generates the SQL. `exportSchema = true` makes Room write a JSON snapshot of the
 * schema into app/schemas on every build; we commit those files so the history of the
 * database structure is visible in Git.
 *
 * The database itself is created once in the app (not here), so tests can build their
 * own in-memory copy.
 */
@Database(
    entities = [ShoppingList::class, ShoppingItem::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class ShoppingDatabase : RoomDatabase() {
    abstract fun listDao(): ShoppingListDao
    abstract fun itemDao(): ShoppingItemDao

    companion object {
        const val FILE_NAME = "shopping.db"
    }
}
