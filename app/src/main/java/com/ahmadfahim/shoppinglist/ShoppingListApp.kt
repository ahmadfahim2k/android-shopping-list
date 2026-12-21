package com.ahmadfahim.shoppinglist

import android.app.Application

/**
 * Created once when the app process starts, and lives as long as the process does.
 * Activities are recreated on rotation; this is not, so it is the right owner for [AppContainer].
 */
class ShoppingListApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
