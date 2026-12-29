package com.ahmadfahim.shoppinglist.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * The text shown in a tile: the first two visible characters of [text], in capitals.
 *
 * Spaces are skipped, so " milk" gives "MI" and "a b" gives "AB". It walks the text one
 * code point at a time, not one `Char` at a time, because an emoji is stored as two `Char`s
 * and cutting between them would leave a broken character. Empty or blank text gives "".
 */
fun initialsFor(text: String): String {
    val result = StringBuilder()
    var index = 0
    var taken = 0
    while (index < text.length && taken < 2) {
        val codePoint = text.codePointAt(index)
        index += Character.charCount(codePoint)
        if (Character.isWhitespace(codePoint)) continue
        result.appendCodePoint(codePoint)
        taken++
    }
    return result.toString().uppercase()
}

/**
 * A small rounded tile with the first two characters of [text], in capitals, so a long list
 * can be scanned by eye. With [done] set it gets a quieter grey tile.
 *
 * It is decoration: `clearAndSetSemantics {}` hides it from TalkBack, which would otherwise
 * read "MI, Milk". The row it sits in already says what the row is. The tile grows with large
 * text instead of clipping, so it only has a minimum size.
 */
@Composable
fun InitialsTile(text: String, done: Boolean = false) {
    val background = if (done) {
        MaterialTheme.colorScheme.surfaceVariant
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val foreground = if (done) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    Box(
        modifier = Modifier
            .clearAndSetSemantics { }
            .defaultMinSize(minWidth = 40.dp, minHeight = 40.dp)
            .background(background, RoundedCornerShape(10.dp))
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initialsFor(text),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = foreground,
            maxLines = 1,
        )
    }
}
