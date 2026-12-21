package com.ahmadfahim.shoppinglist

import android.app.Application

/**
 * Created once when the app process starts, and lives as long as the process does.
 * Activities are recreated on rotation; this is not, so it is the right owner for [AppContainer].
 */
class ShoppingListApp : Application() {
    // `lazy`: the database is only set up the first time something asks for it.
    val container: AppContainer by lazy { AppContainer.create(this) }
}
