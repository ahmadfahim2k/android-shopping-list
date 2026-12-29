package com.ahmadfahim.shoppinglist.data

import java.text.BreakIterator

/**
 * Cleans up what the user typed as a list icon: at most ONE visible character, or null for none.
 *
 *  - Spaces at the ends are removed, and nothing (or only spaces) means "no icon" (null).
 *  - If more was typed or pasted, only the first character is kept.
 *
 * "One visible character" is not the same as one `Char`. An emoji can be two `Char`s (a
 * surrogate pair), and some are several joined together: a flag, a thumbs-up with a skin tone,
 * a family. Cutting those at the wrong place would leave a broken symbol. [BreakIterator]
 * knows where one user-perceived character ends and the next begins, so we ask it.
 *
 * This lives in the data layer so the rule applies however the icon arrives, not only from
 * the one screen that happens to filter its input.
 */
fun normalizeIcon(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val breaks = BreakIterator.getCharacterInstance()
    breaks.setText(trimmed)
    val firstEnd = breaks.next()
    return if (firstEnd == BreakIterator.DONE) trimmed else trimmed.substring(0, firstEnd)
}
