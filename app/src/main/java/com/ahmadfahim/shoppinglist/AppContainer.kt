package com.ahmadfahim.shoppinglist

import android.content.Context
import androidx.room.Room
import com.ahmadfahim.shoppinglist.data.DefaultShoppingRepository
import com.ahmadfahim.shoppinglist.data.ShoppingRepository
import com.ahmadfahim.shoppinglist.data.local.ShoppingDatabase

/**
 * Manual dependency injection: the one place that knows how to build the app's long-lived objects.
 *
 * Screens never create the database or repository themselves. They are handed a
 * [ShoppingRepository], so tests can hand in a fake instead.
 *
 * The container is given its database instead of building it, so a UI test can pass in an
 * in-memory database that disappears when the test ends, while the real app uses [create].
 */
class AppContainer(database: ShoppingDatabase) {

    val repository: ShoppingRepository =
        DefaultShoppingRepository(database.listDao(), database.itemDao())

    companion object {
        /** The real app: a database file on the phone. */
        fun create(context: Context): AppContainer {
            // Opening a Room database is expensive and two instances on one file would be a bug,
            // so the app builds this exactly once (see ShoppingListApp).
            val database = Room.databaseBuilder(
                context.applicationContext,
                ShoppingDatabase::class.java,
                ShoppingDatabase.FILE_NAME,
            ).build()
            return AppContainer(database)
        }
    }
}
