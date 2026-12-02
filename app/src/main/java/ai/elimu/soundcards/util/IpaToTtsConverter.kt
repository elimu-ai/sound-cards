package ai.elimu.soundcards.util

/**
 * Text-to-Speech engines read text, not IPA symbols. Given the IPA value "k" they say the name of
 * the letter ("kay"), not the sound.
 *
 * This helper converts an IPA value into a short respelling that a TTS engine reads aloud as the
 * sound itself:
 *
 *  - Consonants that can be held ("s", "m", "f") are stretched ("sss", "mmm", "fff"), so that no
 *    vowel is added to them.
 *  - Consonants that cannot be held ("k", "t", "p") get the shortest possible "uh" after them
 *    ("kuh", "tuh", "puh").
 *  - Vowels are spelled the way English spells the sound on its own ("ee", "aw", "oo").
 *
 * IPA values that are not in the table are returned unchanged, so that the TTS engine can still
 * make its best attempt at them.
 */
object IpaToTtsConverter {

    private val spokenForms: Map<String, String> = mapOf(
        // Stops
        "p" to "puh",
        "b" to "buh",
        "t" to "tuh",
        "d" to "duh",
        "k" to "kuh",
        "c" to "kuh",
        "g" to "guh",
        "ɡ" to "guh",
        "pʰ" to "puh",
        "tʰ" to "tuh",
        "kʰ" to "kuh",
        "bʱ" to "buh",
        "dʱ" to "duh",
        "ɡʱ" to "guh",
        "ʈ" to "tuh",
        "ʈʰ" to "tuh",
        "ɖ" to "duh",
        "ɖʱ" to "duh",

        // Affricates and consonant clusters
        "dʒ" to "juh",
        "ks" to "kss",
        "kw" to "kwuh",

        // Fricatives
        "f" to "fff",
        "v" to "vvv",
        "ʋ" to "vvv",
        "s" to "sss",
        "z" to "zzz",
        "ʃ" to "shh",
        "ʃʰ" to "shh",
        "ʂ" to "shh",
        "ʒ" to "zhh",
        "x" to "khh",
        "ɣ" to "ghh",
        "h" to "huh",
        "ɦ" to "huh",

        // Nasals, liquids and glides
        "m" to "mmm",
        "n" to "nnn",
        "ɳ" to "nnn",
        "l" to "lll",
        "r" to "rrr",
        "ɾ" to "rrr",
        "ɽ" to "rrr",
        "w" to "wuh",
        "j" to "yuh",
        "y" to "yuh",

        // Vowels
        "a" to "ah",
        "aː" to "aaah",
        "æ" to "aah",
        "ɛ" to "eh",
        "ɛː" to "ehh",
        "e" to "eh",
        "eː" to "ehh",
        "i" to "ee",
        "iː" to "eee",
        "ɪ" to "ih",
        "ɔ" to "aw",
        "ɔː" to "awww",
        "o" to "oh",
        "oː" to "ohh",
        "u" to "oo",
        "uː" to "ooo",
        "ʊ" to "uh",
        "ʌ" to "uh",
        "ə" to "uh"
    )

    /**
     * Returns the text that makes a TTS engine pronounce the sound of the given [ipaValue].
     */
    fun getSpokenForm(ipaValue: String?): String {
        if (ipaValue.isNullOrEmpty()) {
            return ""
        }
        return spokenForms[ipaValue] ?: ipaValue
    }
}
