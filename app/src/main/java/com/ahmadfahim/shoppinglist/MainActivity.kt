package com.ahmadfahim.shoppinglist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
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
                // A solid background behind all screens. While one screen fades out and the next
                // fades in, this shows through instead of the window's default (white) background.
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AppNavigation(container)
                }
            }
        }
    }
}
