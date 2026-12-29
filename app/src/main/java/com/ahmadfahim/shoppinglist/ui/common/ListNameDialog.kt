package com.ahmadfahim.shoppinglist.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.ahmadfahim.shoppinglist.R
import com.ahmadfahim.shoppinglist.data.MAX_LIST_NAME_LENGTH
import com.ahmadfahim.shoppinglist.data.SUGGESTED_ICONS

/** How many icons fit on a row of the icon choices. */
private const val ICONS_PER_ROW = 4

/** Why the repository refused a list name. The dialog turns each into a message. */
enum class NameError { Blank, TooLong, Duplicate }

/**
 * The small box used to create a list and to edit one: a name, and an optional icon.
 *
 * The icon is chosen from a fixed row of emoji, like radio buttons: tap one to select it,
 * tap the selected one again to clear it. Choosing none is allowed, and the list's tile then
 * shows letters instead. (Free typing was left out on purpose, for a cleaner box.)
 *
 * It only holds what the user is choosing. It does NOT decide whether the name is valid:
 * that is the repository's job. The caller passes back the refusal as [error].
 */
@Composable
fun ListNameDialog(
    title: String,
    confirmLabel: String,
    error: NameError?,
    onNameChange: () -> Unit,
    onConfirm: (name: String, emoji: String?) -> Unit,
    onDismiss: () -> Unit,
    initialName: String = "",
    initialEmoji: String? = null,
) {
    // rememberSaveable keeps the typed text across rotation. The cursor starts at the end,
    // which matters for rename, where the box opens pre-filled.
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialName, TextRange(initialName.length)))
    }
    var emoji by rememberSaveable { mutableStateOf(initialEmoji.orEmpty()) }
    // Empty means no icon, which the caller receives as null.
    val confirm = { onConfirm(text.text, emoji.ifEmpty { null }) }
    // The presets. If the list already has an icon that is not one of them (it came from an
    // older version, or from the sample data), show it too, so it can be seen and cleared.
    val options = remember {
        listOfNotNull(initialEmoji?.takeIf { it.isNotEmpty() && it !in SUGGESTED_ICONS }) + SUGGESTED_ICONS
    }
    val focusRequester = remember { FocusRequester() }
    // Open with the keyboard already up, so the user can just type.
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            // Scrollable: in landscape, or with the keyboard up, the dialog is short, and without
            // this the bottom row of icons would be cut off and unreachable.
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // The name, then the icon choices underneath.
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        // Typing again clears the old error message.
                        onNameChange()
                    },
                    label = { Text(stringResource(R.string.name_dialog_label)) },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(errorMessage(it)) } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { confirm() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.name_dialog_icon_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                // Rows of equal-width cells, so the spare width is shared between the icons
                // instead of being left over on the right. selectableGroup tells TalkBack
                // that these radio buttons belong together.
                Column(
                    modifier = Modifier.selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    options.chunked(ICONS_PER_ROW).forEach { rowIcons ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            rowIcons.forEach { icon ->
                                val selected = icon == emoji
                                Box(
                                    contentAlignment = Alignment.Center,
                                    // heightIn / defaultMinSize (not a fixed size) so large text can make a cell taller.
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp) // the usual minimum touch size
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                            )
                                            // selectable + RadioButton tells TalkBack which one is chosen.
                                            .selectable(
                                                selected = selected,
                                                role = Role.RadioButton,
                                                onClick = { emoji = if (selected) "" else icon },
                                            ),
                                    ) {
                                        Text(icon, style = MaterialTheme.typography.titleLarge)
                                    }
                                }
                            }
                            // Empty cells complete the last row, so its icons line up with the rows above.
                            repeat(ICONS_PER_ROW - rowIcons.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { confirm() }) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.name_dialog_cancel)) }
        },
    )
}

@Composable
private fun errorMessage(error: NameError): String = when (error) {
    NameError.Blank -> stringResource(R.string.name_error_blank)
    NameError.TooLong -> stringResource(R.string.name_error_too_long, MAX_LIST_NAME_LENGTH)
    NameError.Duplicate -> stringResource(R.string.name_error_duplicate)
}
