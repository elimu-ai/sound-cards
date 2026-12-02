package ai.elimu.soundcards.util

import org.junit.Assert.assertEquals
import org.junit.Test

class IpaToTtsConverterTest {

    @Test
    fun heldConsonants_areStretchedWithoutVowel() {
        assertEquals("sss", IpaToTtsConverter.getSpokenForm("s"))
        assertEquals("mmm", IpaToTtsConverter.getSpokenForm("m"))
    }

    @Test
    fun stopConsonants_getShortVowel() {
        assertEquals("kuh", IpaToTtsConverter.getSpokenForm("k"))
        assertEquals("tuh", IpaToTtsConverter.getSpokenForm("t"))
    }

    @Test
    fun vowels_areSpelledAsSounds() {
        assertEquals("ee", IpaToTtsConverter.getSpokenForm("i"))
        assertEquals("aw", IpaToTtsConverter.getSpokenForm("ɔ"))
    }

    @Test
    fun unknownIpaValue_isReturnedUnchanged() {
        assertEquals("ʘ", IpaToTtsConverter.getSpokenForm("ʘ"))
    }

    @Test
    fun emptyIpaValue_givesEmptyString() {
        assertEquals("", IpaToTtsConverter.getSpokenForm(null))
        assertEquals("", IpaToTtsConverter.getSpokenForm(""))
    }
}
