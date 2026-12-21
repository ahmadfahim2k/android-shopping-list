package com.ahmadfahim.shoppinglist.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.ahmadfahim.shoppinglist.AppContainer
import com.ahmadfahim.shoppinglist.ui.home.HomeRoute
import com.ahmadfahim.shoppinglist.ui.home.HomeViewModel
import com.ahmadfahim.shoppinglist.ui.list.ListRoute
import com.ahmadfahim.shoppinglist.ui.list.ListViewModel

private const val TransitionMillis = 200

@Composable
fun AppNavigation(container: AppContainer) {
    // We own the back stack: navigating forward is adding a key, going back is removing one.
    // rememberNavBackStack also saves it across process death (hence the @Serializable keys).
    val backStack = rememberNavBackStack(Home)

    // Never pop the last screen: an empty back stack has nothing to show. This also protects
    // against two "go back" requests arriving together (e.g. the user presses back just as
    // a list is deleted).
    val goBack: () -> Unit = { if (backStack.size > 1) backStack.removeLastOrNull() }

    NavDisplay(
        backStack = backStack,
        onBack = goBack,
        entryDecorators = listOf(
            // Keeps each screen's remembered UI state (e.g. scroll position) while it is on the stack.
            rememberSaveableStateHolderNavEntryDecorator(),
            // Gives each screen its own ViewModels, cleared when the screen is popped.
            rememberViewModelStoreNavEntryDecorator(),
        ),
        // Short, simple transitions so the app feels snappy: about 200 ms, and the new screen
        // slides only a quarter of the width instead of travelling all the way across.
        transitionSpec = {
            (slideInHorizontally(tween(TransitionMillis)) { it / 4 } + fadeIn(tween(TransitionMillis))) togetherWith
                fadeOut(tween(TransitionMillis / 2))
        },
        popTransitionSpec = {
            fadeIn(tween(TransitionMillis)) togetherWith
                (slideOutHorizontally(tween(TransitionMillis)) { it / 4 } + fadeOut(tween(TransitionMillis)))
        },
        predictivePopTransitionSpec = {
            fadeIn(tween(TransitionMillis)) togetherWith
                (slideOutHorizontally(tween(TransitionMillis)) { it / 4 } + fadeOut(tween(TransitionMillis)))
        },
        entryProvider = entryProvider {
            entry<Home> {
                // The factory tells Android how to build a ViewModel that needs a constructor argument.
                val viewModel = viewModel<HomeViewModel>(
                    factory = viewModelFactory {
                        initializer { HomeViewModel(container.repository) }
                    },
                )
                HomeRoute(
                    viewModel = viewModel,
                    onOpenList = { listId -> backStack.add(ListDetail(listId)) },
                )
            }
            entry<ListDetail> { key ->
                // Each list gets its own ViewModel, built with that list's id from the key.
                val viewModel = viewModel<ListViewModel>(
                    factory = viewModelFactory {
                        initializer { ListViewModel(container.repository, key.listId) }
                    },
                )
                ListRoute(viewModel = viewModel, onBack = goBack)
            }
        },
    )
}
