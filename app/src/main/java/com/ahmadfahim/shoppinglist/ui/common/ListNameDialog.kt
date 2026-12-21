package com.ahmadfahim.shoppinglist.ui.common

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import com.ahmadfahim.shoppinglist.R
import com.ahmadfahim.shoppinglist.data.MAX_LIST_NAME_LENGTH

/** Why the repository refused a list name. The dialog turns each into a message. */
enum class NameError { Blank, TooLong, Duplicate }

/**
 * The small name box, used to create a list and (in a later step) to rename one.
 *
 * It only holds what the user is typing. It does NOT decide whether the name is valid:
 * that is the repository's job. The caller passes back the refusal as [error].
 */
@Composable
fun ListNameDialog(
    title: String,
    confirmLabel: String,
    error: NameError?,
    onNameChange: () -> Unit,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    initialName: String = "",
) {
    // rememberSaveable keeps the typed text across rotation. The cursor starts at the end,
    // which matters for rename, where the box opens pre-filled.
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialName, TextRange(initialName.length)))
    }
    val focusRequester = remember { FocusRequester() }
    // Open with the keyboard already up, so the user can just type.
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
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
                keyboardActions = KeyboardActions(onDone = { onConfirm(text.text) }),
                modifier = Modifier.focusRequester(focusRequester),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.text) }) { Text(confirmLabel) }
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
