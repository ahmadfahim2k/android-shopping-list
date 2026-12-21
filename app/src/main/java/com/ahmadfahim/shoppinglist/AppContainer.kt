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
 */
class AppContainer(context: Context) {

    // Opening a Room database is expensive and two instances on one file would be a bug,
    // so it is built exactly once, here. `lazy` defers the work until first use.
    private val database: ShoppingDatabase by lazy {
        Room.databaseBuilder(
            context.applicationContext,
            ShoppingDatabase::class.java,
            ShoppingDatabase.FILE_NAME,
        ).build()
    }

    val repository: ShoppingRepository by lazy {
        DefaultShoppingRepository(database.listDao(), database.itemDao())
    }
}
