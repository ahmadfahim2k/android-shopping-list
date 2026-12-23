package com.ahmadfahim.shoppinglist.ui.list

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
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
import com.ahmadfahim.shoppinglist.ui.common.ListNameDialog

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
        onRenameClick = viewModel::onRenameClicked,
        onDeleteListClick = viewModel::onDeleteListClicked,
        onItemDeleteClick = viewModel::onDeleteItemClicked,
        onClearDoneClick = viewModel::onClearDoneClicked,
        onRenameTextChange = viewModel::onRenameTextChanged,
        onRenameConfirm = viewModel::onRenameConfirmed,
        onDeleteListConfirm = viewModel::onDeleteListConfirmed,
        onDeleteItemConfirm = viewModel::onDeleteItemConfirmed,
        onClearDoneConfirm = viewModel::onClearDoneConfirmed,
        onDialogDismiss = viewModel::onDialogDismissed,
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
    onRenameClick: () -> Unit,
    onDeleteListClick: () -> Unit,
    onItemDeleteClick: (ShoppingItem) -> Unit,
    onClearDoneClick: () -> Unit,
    onRenameTextChange: () -> Unit,
    onRenameConfirm: (String) -> Unit,
    onDeleteListConfirm: () -> Unit,
    onDeleteItemConfirm: () -> Unit,
    onClearDoneConfirm: () -> Unit,
    onDialogDismiss: () -> Unit,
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
                actions = { ListMenu(onRename = onRenameClick, onDelete = onDeleteListClick) },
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
                        itemsIndexed(content.unticked, key = { _, item -> item.id }) { index, item ->
                            ItemRow(
                                item = item,
                                // Unticked items are numbered 1, 2, 3 ... from the top.
                                number = index + 1,
                                onClick = { onItemClick(item) },
                                onLongClick = { onItemLongClick(item) },
                                onDelete = { onItemDeleteClick(item) },
                            )
                        }
                        // The separator only exists while at least one item is ticked.
                        if (content.done.isNotEmpty()) {
                            item(key = "done-header") {
                                DoneHeader(count = content.done.size, onClearDone = onClearDoneClick)
                            }
                            items(content.done, key = { it.id }) { item ->
                                ItemRow(
                                    item = item,
                                    number = null,
                                    onClick = { onItemClick(item) },
                                    onLongClick = { onItemLongClick(item) },
                                    onDelete = { onItemDeleteClick(item) },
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

    if (content != null) {
        ListDialogs(
            content = content,
            onRenameTextChange = onRenameTextChange,
            onRenameConfirm = onRenameConfirm,
            onDeleteListConfirm = onDeleteListConfirm,
            onDeleteItemConfirm = onDeleteItemConfirm,
            onClearDoneConfirm = onClearDoneConfirm,
            onDismiss = onDialogDismiss,
        )
    }
}

/** Shows whichever pop-up box the ViewModel says is open. */
@Composable
private fun ListDialogs(
    content: ListUiState.Content,
    onRenameTextChange: () -> Unit,
    onRenameConfirm: (String) -> Unit,
    onDeleteListConfirm: () -> Unit,
    onDeleteItemConfirm: () -> Unit,
    onClearDoneConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (val dialog = content.dialog) {
        null -> Unit

        is ListDialog.Rename -> ListNameDialog(
            title = stringResource(R.string.rename_dialog_title),
            confirmLabel = stringResource(R.string.rename_dialog_confirm),
            // Pre-filled with the current name.
            initialName = content.listName,
            error = dialog.error,
            onNameChange = onRenameTextChange,
            onConfirm = onRenameConfirm,
            onDismiss = onDismiss,
        )

        ListDialog.DeleteList -> {
            val itemCount = content.unticked.size + content.done.size
            ConfirmDialog(
                title = stringResource(R.string.delete_list_title),
                message = if (itemCount == 0) {
                    stringResource(R.string.delete_list_message_empty, content.listName)
                } else {
                    // "Delete 'Weekly shop' and its 12 items?" with "item" for exactly one.
                    pluralStringResource(R.plurals.delete_list_message, itemCount, content.listName, itemCount)
                },
                confirmLabel = stringResource(R.string.dialog_delete),
                onConfirm = onDeleteListConfirm,
                onDismiss = onDismiss,
            )
        }

        is ListDialog.DeleteItem -> ConfirmDialog(
            title = stringResource(R.string.delete_item_title),
            message = stringResource(R.string.delete_item_message, dialog.text),
            confirmLabel = stringResource(R.string.dialog_delete),
            onConfirm = onDeleteItemConfirm,
            onDismiss = onDismiss,
        )

        ListDialog.ClearDone -> ConfirmDialog(
            title = stringResource(R.string.clear_done_title),
            message = pluralStringResource(R.plurals.clear_done_message, content.done.size, content.done.size),
            confirmLabel = stringResource(R.string.dialog_clear),
            onConfirm = onClearDoneConfirm,
            onDismiss = onDismiss,
        )
    }
}

/** A plain question with a confirm button and a Cancel button. */
@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.name_dialog_cancel)) }
        },
    )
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

/** The three-dot menu: rename or delete the list. */
@Composable
private fun ListMenu(onRename: () -> Unit, onDelete: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { expanded = true }) {
        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.list_more_options))
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.list_menu_rename)) },
            onClick = {
                expanded = false
                onRename()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.list_menu_delete)) },
            onClick = {
                expanded = false
                onDelete()
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemRow(
    item: ShoppingItem,
    // The item's place in the unticked list (1, 2, 3 ...), or null for a ticked item.
    number: Int?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The tickable part. The bin is outside it, so tapping the bin never ticks the item.
        Row(
            modifier = Modifier
                .weight(1f)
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
                .padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Leading marker: the item's number while unticked, a check mark once ticked.
            // Both sit in a box of the same minimum width so the text lines up on every row.
            // The state is still spoken as "checkbox, checked / not checked" by the row's
            // semantics above, so the check mark itself needs no description.
            Box(modifier = Modifier.widthIn(min = 28.dp), contentAlignment = Alignment.CenterStart) {
                if (number != null) {
                    Text(
                        text = stringResource(R.string.item_number, number),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = item.text,
                // No maxLines: long item text wraps onto more lines.
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
                // Ticked text uses the theme's secondary text colour instead of a 60% fade:
                // the fade measured 4.42:1 in Accessibility Scanner, just under WCAG AA (4.5:1).
                color = if (item.done) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.weight(1f),
            )
        }
        if (item.done) {
            // Only ticked items have a bin: unticked rows stay clean. To delete an unticked
            // item you tick it first. IconButton is 48dp square, and the spoken label names
            // the item so TalkBack users know which bin they are on. The quieter tint keeps
            // the icon from competing with the item text.
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.item_delete_description, item.text),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            // Keeps the same right-hand margin that the bin gives ticked rows.
            Spacer(Modifier.width(16.dp))
        }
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
                // Lets TalkBack users jump straight to this section.
                modifier = Modifier.semantics { heading() },
            )
            TextButton(onClick = onClearDone) {
                Text(stringResource(R.string.list_clear_done))
            }
        }
    }
}
