package com.ahmadfahim.shoppinglist.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.ahmadfahim.shoppinglist.AppContainer

@Composable
fun AppNavigation(container: AppContainer) {
    // We own the back stack: navigating forward is adding a key, going back is removing one.
    // rememberNavBackStack also saves it across process death (hence the @Serializable keys).
    val backStack = rememberNavBackStack(Home)

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            // Keeps each screen's remembered UI state (e.g. scroll position) while it is on the stack.
            rememberSaveableStateHolderNavEntryDecorator(),
            // Gives each screen its own ViewModels, cleared when the screen is popped.
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<Home> {
                // Placeholder until step 3c. `container` will be used to build HomeViewModel.
                Text("Home")
            }
            entry<ListDetail> { key ->
                // Placeholder until step 4.
                Text("List ${key.listId}")
            }
        },
    )
}
