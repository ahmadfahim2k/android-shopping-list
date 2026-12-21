package com.ahmadfahim.shoppinglist.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahmadfahim.shoppinglist.R
import com.ahmadfahim.shoppinglist.data.local.ShoppingItem

// Same idea as on the home screen: enough room for the last row to scroll clear of the FAB.
private val FabClearance = 88.dp

/** Connects the ViewModel to the screen. */
@Composable
fun ListRoute(viewModel: ListViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // If the list disappears, there is nothing left to show: go back.
    LaunchedEffect(state is ListUiState.Gone) {
        if (state is ListUiState.Gone) onBack()
    }

    ListScreen(
        state = state,
        onBack = onBack,
        onItemClick = viewModel::onItemToggled,
    )
}

/** Stateless: draws [state] and reports taps upward. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    state: ListUiState,
    onBack: () -> Unit,
    onItemClick: (ShoppingItem) -> Unit,
) {
    val content = state as? ListUiState.Content

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = content?.listName.orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.list_back),
                        )
                    }
                },
                actions = { ListMenu() },
            )
        },
        floatingActionButton = {
            // Not connected yet: it starts working in step 4b.
            FloatingActionButton(onClick = { }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.list_add_item))
            }
        },
    ) { innerPadding ->
        if (content == null) return@Scaffold

        if (content.unticked.isEmpty() && content.done.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.list_empty))
            }
        } else {
            val direction = LocalLayoutDirection.current
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = innerPadding.calculateStartPadding(direction),
                    top = innerPadding.calculateTopPadding(),
                    end = innerPadding.calculateEndPadding(direction),
                    bottom = innerPadding.calculateBottomPadding() + FabClearance,
                ),
            ) {
                items(content.unticked, key = { it.id }) { item ->
                    ItemRow(item = item, onClick = { onItemClick(item) })
                }
                // The separator only exists while at least one item is ticked.
                if (content.done.isNotEmpty()) {
                    item(key = "done-header") {
                        // "Clear done" is connected in step 4c.
                        DoneHeader(count = content.done.size, onClearDone = { })
                    }
                    items(content.done, key = { it.id }) { item ->
                        ItemRow(item = item, onClick = { onItemClick(item) })
                    }
                }
            }
        }
    }
}

/** The three-dot menu. The entries are shown now and connected in step 4c. */
@Composable
private fun ListMenu() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { expanded = true }) {
        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.list_more_options))
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.list_menu_rename)) },
            onClick = { expanded = false },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.list_menu_delete)) },
            onClick = { expanded = false },
        )
    }
}

@Composable
private fun ItemRow(item: ShoppingItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // At least 48dp tall, the minimum comfortable touch target.
            .defaultMinSize(minHeight = 48.dp)
            // The whole row is one checkbox for TalkBack ("Milk, checkbox, not checked").
            .toggleable(value = item.done, role = Role.Checkbox, onValueChange = { onClick() })
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Display only (onCheckedChange = null): the row above handles the tap.
        Checkbox(checked = item.done, onCheckedChange = null)
        Spacer(Modifier.width(16.dp))
        Text(
            text = item.text,
            // No maxLines: long item text wraps onto more lines.
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (item.done) TextDecoration.LineThrough else null,
            modifier = Modifier
                .weight(1f)
                .alpha(if (item.done) 0.6f else 1f),
        )
    }
}

@Composable
private fun DoneHeader(count: Int, onClearDone: () -> Unit) {
    Column {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.list_done_label, count),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onClearDone) {
                Text(stringResource(R.string.list_clear_done))
            }
        }
    }
}
