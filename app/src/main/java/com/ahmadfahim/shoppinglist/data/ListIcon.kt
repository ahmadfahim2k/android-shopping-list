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

/**
 * The 24 ready-made icons offered in the name box. These are the only ones a user can pick
 * (there is no free typing), so the box stays simple. Written as escapes so the file does not
 * depend on its encoding; the name after each one says what it is.
 */
val SUGGESTED_ICONS: List<String> = listOf(
    "\uD83D\uDED2", // shopping cart
    "\uD83E\uDD66", // broccoli
    "\uD83C\uDF4E", // apple
    "\uD83E\uDD69", // meat
    "\uD83E\uDDC0", // cheese
    "\uD83E\uDD56", // bread
    "\uD83E\uDD5B", // milk
    "\uD83E\uDDF4", // toiletries
    "\uD83C\uDF82", // cake
    "\uD83C\uDF77", // wine
    "\uD83C\uDFE0", // home
    "\uD83C\uDF81", // gift
    "\uD83E\uDD55", // carrot
    "\uD83D\uDC1F", // fish
    "\uD83C\uDF55", // pizza
    "\uD83C\uDF6B", // chocolate
    "\u2615", // coffee
    "\uD83E\uDDF9", // cleaning
    "\uD83D\uDC36", // pet
    "\uD83D\uDC76", // baby
    "\uD83D\uDC8A", // pharmacy
    "\uD83D\uDE97", // car
    "\uD83C\uDF84", // christmas
    "\uD83D\uDD27", // tools
)
