package com.ahmadfahim.shoppinglist.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahmadfahim.shoppinglist.R
import com.ahmadfahim.shoppinglist.data.local.ShoppingListSummary
import com.ahmadfahim.shoppinglist.ui.common.InitialsTile
import com.ahmadfahim.shoppinglist.ui.common.ListNameDialog

// A FAB is 56dp tall with a 16dp margin. This is a little more, so the last row
// can always be scrolled clear of it.
private val FabClearance = 88.dp

/** Connects the ViewModel to the screen. It is the only part that knows about both. */
@Composable
fun HomeRoute(viewModel: HomeViewModel, onOpenList: (Long) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Runs when openListId changes to a real id: navigate, then tell the ViewModel it's done.
    LaunchedEffect(state.openListId) {
        state.openListId?.let { id ->
            onOpenList(id)
            viewModel.onOpenListHandled()
        }
    }

    HomeScreen(
        state = state,
        onAddClick = viewModel::onAddClicked,
        onListClick = onOpenList,
        onNameChange = viewModel::onNameChanged,
        onCreateConfirm = viewModel::onCreateConfirmed,
        onDialogDismiss = viewModel::onDialogDismissed,
    )
}

/** Stateless: draws whatever [state] says, reports taps upward. Easy to test and preview. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onAddClick: () -> Unit,
    onListClick: (Long) -> Unit,
    onNameChange: () -> Unit,
    onCreateConfirm: (String, String?) -> Unit,
    onDialogDismiss: () -> Unit,
) {
    val listState = rememberLazyListState()

    // New lists go to the top (newest first), but a LazyColumn keeps the row you were looking
    // at in place. So when a different list becomes the first row, jump back to the top.
    // rememberSaveable keeps the last id while this screen is off the back stack, so merely
    // returning from a list does not reset the scroll position.
    val topListId = state.lists.firstOrNull()?.id
    var lastTopListId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(topListId) {
        if (lastTopListId != null && topListId != null && topListId != lastTopListId) {
            listState.scrollToItem(0)
        }
        lastTopListId = topListId
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                // The spoken label for TalkBack, since an icon has no text of its own.
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.home_new_list))
            }
        },
    ) { innerPadding ->
        if (!state.isLoading && state.lists.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.home_empty))
            }
        } else {
            val direction = LocalLayoutDirection.current
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                // Keep the Scaffold's system-bar padding and add room at the end for the FAB.
                contentPadding = PaddingValues(
                    start = innerPadding.calculateStartPadding(direction),
                    top = innerPadding.calculateTopPadding(),
                    end = innerPadding.calculateEndPadding(direction),
                    bottom = innerPadding.calculateBottomPadding() + FabClearance,
                ),
            ) {
                // `key` lets Compose track each row by list id, not by position.
                items(state.lists, key = { it.id }) { list ->
                    ListRow(list = list, onClick = { onListClick(list.id) })
                }
            }
        }
    }

    state.dialog?.let { dialog ->
        ListNameDialog(
            title = stringResource(R.string.name_dialog_new_title),
            confirmLabel = stringResource(R.string.name_dialog_create),
            error = dialog.error,
            onNameChange = onNameChange,
            onConfirm = onCreateConfirm,
            onDismiss = onDialogDismiss,
        )
    }
}

@Composable
private fun ListRow(list: ShoppingListSummary, onClick: () -> Unit) {
    // A column so the thin divider sits under the row as part of the same list item.
    Column {
        ListItem(
            leadingContent = { InitialsTile(text = list.name, emoji = list.emoji) },
            headlineContent = {
                // One line only; a long name ends in "...".
                Text(list.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            supportingContent = { Text(statusText(list)) },
            trailingContent = {
                // A pointer that the row opens something. Decorative: the row is already
                // announced as clickable, so it needs no spoken label of its own.
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            // The padding sits inside the clickable, so the ripple covers the whole row.
            modifier = Modifier
                .clickable(onClick = onClick)
                .padding(vertical = 6.dp),
        )
        // Hairline under every row, inset like the content.
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Composable
private fun statusText(list: ShoppingListSummary): String = when {
    list.total == 0 -> stringResource(R.string.home_no_items)
    list.unticked == 0 -> stringResource(R.string.home_all_done)
    else -> stringResource(R.string.home_to_buy, list.unticked)
}
