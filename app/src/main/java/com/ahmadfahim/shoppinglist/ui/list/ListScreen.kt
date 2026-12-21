package com.ahmadfahim.shoppinglist.ui.list

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahmadfahim.shoppinglist.R
import com.ahmadfahim.shoppinglist.data.local.ShoppingItem

// Enough room for the last row to scroll clear of the FAB (56dp tall + 16dp margin, plus a bit).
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
        onItemLongClick = viewModel::onItemLongClicked,
        onAddClick = viewModel::onAddClicked,
        onPanelTextChange = viewModel::onPanelTextChanged,
        onPanelSubmit = viewModel::onPanelSubmitted,
        onPanelDismiss = viewModel::onPanelDismissed,
        onScrollHandled = viewModel::onScrollHandled,
    )
}

/** Stateless: draws [state] and reports taps upward. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    state: ListUiState,
    onBack: () -> Unit,
    onItemClick: (ShoppingItem) -> Unit,
    onItemLongClick: (ShoppingItem) -> Unit,
    onAddClick: () -> Unit,
    onPanelTextChange: () -> Unit,
    onPanelSubmit: (String) -> Unit,
    onPanelDismiss: () -> Unit,
    onScrollHandled: () -> Unit,
) {
    val content = state as? ListUiState.Content
    val listState = rememberLazyListState()

    // After an add, show the top of the list, where the new item is.
    // The ViewModel raises the flag; we act on it once and tell the ViewModel it is handled.
    LaunchedEffect(content?.scrollToTop) {
        if (content?.scrollToTop == true) {
            listState.scrollToItem(0)
            onScrollHandled()
        }
    }

    // While the panel is open, back closes the panel instead of leaving the screen.
    BackHandler(enabled = content?.panel != null) { onPanelDismiss() }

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
            // The panel replaces the button while it is open.
            if (content != null && content.panel == null) {
                FloatingActionButton(onClick = onAddClick) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.list_add_item))
                }
            }
        },
    ) { innerPadding ->
        if (content == null) return@Scaffold

        // Scaffold's padding covers the system bars. consumeWindowInsets tells imePadding that
        // the navigation bar is already accounted for, so when the keyboard opens this column
        // shrinks by the keyboard's height only, and the panel at its bottom sits just above it.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (content.unticked.isEmpty() && content.done.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.list_empty))
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = listState,
                        // Room for the FAB only while the FAB is showing.
                        contentPadding = PaddingValues(
                            bottom = if (content.panel == null) FabClearance else 8.dp,
                        ),
                    ) {
                        items(content.unticked, key = { it.id }) { item ->
                            ItemRow(
                                item = item,
                                onClick = { onItemClick(item) },
                                onLongClick = { onItemLongClick(item) },
                            )
                        }
                        // The separator only exists while at least one item is ticked.
                        if (content.done.isNotEmpty()) {
                            item(key = "done-header") {
                                // "Clear done" is connected in step 4c.
                                DoneHeader(count = content.done.size, onClearDone = { })
                            }
                            items(content.done, key = { it.id }) { item ->
                                ItemRow(
                                    item = item,
                                    onClick = { onItemClick(item) },
                                    onLongClick = { onItemLongClick(item) },
                                )
                            }
                        }
                    }
                }
            }

            content.panel?.let { panel ->
                ItemPanelBar(
                    panel = panel,
                    message = content.message,
                    inputResetKey = content.inputResetKey,
                    onTextChange = onPanelTextChange,
                    onSubmit = onPanelSubmit,
                    onDismiss = onPanelDismiss,
                )
            }
        }
    }
}

/** The panel above the keyboard, used both for adding and for editing an item. */
@Composable
private fun ItemPanelBar(
    panel: ItemPanel,
    message: PanelMessage?,
    inputResetKey: Int,
    onTextChange: () -> Unit,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val isEdit = panel is ItemPanel.Edit
    val panelKey = when (panel) {
        ItemPanel.Add -> "add"
        is ItemPanel.Edit -> "edit-${panel.itemId}"
    }
    val initialText = (panel as? ItemPanel.Edit)?.text.orEmpty()

    // The typed text lives here, not in the ViewModel: the ViewModel only needs it when the user
    // presses Add or Save. The keys make the box start fresh for a different panel, or empty
    // itself after a successful add. rememberSaveable keeps the text across rotation.
    var text by rememberSaveable(panelKey, inputResetKey, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
    }

    // Open with the keyboard already up.
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(panelKey) { focusRequester.requestFocus() }

    Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            if (message != null) {
                Text(
                    text = stringResource(
                        when (message) {
                            PanelMessage.Blank -> R.string.panel_blank
                            PanelMessage.AlreadyOnList -> R.string.panel_already_on_list
                            PanelMessage.MovedBack -> R.string.panel_moved_back
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    // "Moved back" is good news; the other two mean nothing was saved.
                    color = if (message == PanelMessage.MovedBack) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        // TalkBack reads the message out when it appears.
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.panel_close))
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { newValue ->
                        // Moving the cursor also calls this; only real typing clears the message.
                        if (newValue.text != text.text) onTextChange()
                        text = newValue
                    },
                    label = {
                        Text(
                            stringResource(
                                if (isEdit) R.string.panel_label_edit else R.string.panel_label_add,
                            ),
                        )
                    },
                    // One line while typing. A long item still wraps in the list itself.
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    // The keyboard's tick button does the same as Add / Save.
                    keyboardActions = KeyboardActions(onDone = { onSubmit(text.text) }),
                    modifier = Modifier.weight(1f).focusRequester(focusRequester),
                )
                TextButton(onClick = { onSubmit(text.text) }) {
                    Text(
                        stringResource(if (isEdit) R.string.panel_save else R.string.panel_add),
                    )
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemRow(item: ShoppingItem, onClick: () -> Unit, onLongClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // At least 48dp tall, the minimum comfortable touch target.
            .defaultMinSize(minHeight = 48.dp)
            .combinedClickable(
                role = Role.Checkbox,
                onClick = onClick,
                // TalkBack announces this as the action for "double tap and hold".
                onLongClickLabel = stringResource(R.string.item_edit_action),
                onLongClick = onLongClick,
            )
            // Tells TalkBack whether the checkbox is ticked ("Milk, checkbox, not checked").
            .semantics { toggleableState = ToggleableState(item.done) }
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
