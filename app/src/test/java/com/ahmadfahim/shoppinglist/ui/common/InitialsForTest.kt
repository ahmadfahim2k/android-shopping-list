package com.ahmadfahim.shoppinglist.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class InitialsForTest {

    @Test
    fun takesTheFirstTwoLetters_inCapitals() {
        assertEquals("CO", initialsFor("cocoa snaps"))
        assertEquals("MI", initialsFor("Milk"))
    }

    @Test
    fun aOneLetterItem_givesOneLetter() {
        assertEquals("A", initialsFor("a"))
    }

    @Test
    fun spacesAreSkipped() {
        assertEquals("MI", initialsFor("  milk"))
        assertEquals("AB", initialsFor("a b"))
        assertEquals("IC", initialsFor("ice cream"))
    }

    @Test
    fun digitsAndSymbolsAreKept() {
        assertEquals("2L", initialsFor("2 litres milk"))
    }

    @Test
    fun accentedLettersAreCapitalisedProperly() {
        assertEquals("\u00C9L", initialsFor("\u00E9lan"))
    }

    @Test
    fun anEmoji_isTreatedAsOneCharacter_notCutInHalf() {
        val apple = "\uD83C\uDF4E" // an apple emoji, stored as two Chars
        assertEquals(apple + "A", initialsFor("$apple apples"))
    }

    @Test
    fun emptyOrBlankText_givesNothing() {
        assertEquals("", initialsFor(""))
        assertEquals("", initialsFor("   "))
    }
}
