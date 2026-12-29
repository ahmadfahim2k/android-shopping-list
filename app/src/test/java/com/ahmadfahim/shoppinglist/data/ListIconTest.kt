package com.ahmadfahim.shoppinglist.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The emoji below are written as escapes so the file does not depend on how an editor saves
 * them. Each comment says what the symbol is and how it is stored.
 */
class ListIconTest {

    private val cart = "\uD83D\uDED2" // one code point, two Chars
    private val flag = "\uD83C\uDDEC\uD83C\uDDE7" // two regional-indicator letters make a flag
    private val thumbsUpMedium = "\uD83D\uDC4D\uD83C\uDFFD" // thumbs up + skin tone
    private val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67" // three joined with ZWJ
    private val keycapOne = "1\uFE0F\u20E3" // "1" + variation selector + keycap

    @Test
    fun nothingOrBlank_meansNoIcon() {
        assertNull(normalizeIcon(null))
        assertNull(normalizeIcon(""))
        assertNull(normalizeIcon("   "))
    }

    @Test
    fun spacesAroundAnIconAreRemoved() {
        assertEquals(cart, normalizeIcon("  $cart  "))
    }

    @Test
    fun aSingleLetterIsAllowed() {
        assertEquals("a", normalizeIcon("a"))
    }

    @Test
    fun moreThanOneCharacter_keepsOnlyTheFirst() {
        assertEquals("a", normalizeIcon("abc"))
        assertEquals(cart, normalizeIcon("${cart}abc"))
        assertEquals(cart, normalizeIcon("$cart$cart"))
    }

    @Test
    fun aSymbolMadeOfSeveralParts_isNeverCutInHalf() {
        assertEquals(flag, normalizeIcon(flag))
        assertEquals(thumbsUpMedium, normalizeIcon(thumbsUpMedium))
        assertEquals(family, normalizeIcon(family))
        assertEquals(keycapOne, normalizeIcon(keycapOne))
        // A letter with a separate accent is still one visible character.
        assertEquals("e\u0301", normalizeIcon("e\u0301x"))
    }

    @Test
    fun aSymbolMadeOfSeveralParts_followedByAnotherSymbol_keepsOnlyTheFirstSymbol() {
        assertEquals(flag, normalizeIcon("$flag$cart"))
        assertEquals(family, normalizeIcon("${family}a"))
    }

    // ---- the ready-made icons ---------------------------------------------------

    @Test
    fun everySuggestedIcon_isExactlyOneSymbol() {
        // normalizeIcon keeps one symbol, so an icon that survives it unchanged is only one.
        SUGGESTED_ICONS.forEach { assertEquals(it, normalizeIcon(it)) }
    }

    @Test
    fun suggestedIcons_haveNoDuplicates() {
        assertEquals(SUGGESTED_ICONS.size, SUGGESTED_ICONS.toSet().size)
    }
}
