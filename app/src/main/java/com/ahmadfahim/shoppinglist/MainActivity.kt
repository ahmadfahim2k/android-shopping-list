package com.ahmadfahim.shoppinglist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ahmadfahim.shoppinglist.navigation.AppNavigation
import com.ahmadfahim.shoppinglist.ui.theme.ShoppingListTheme

/** The app's single activity. All screens are composables swapped by [AppNavigation]. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ShoppingListApp).container
        setContent {
            ShoppingListTheme {
                AppNavigation(container)
            }
        }
    }
}
