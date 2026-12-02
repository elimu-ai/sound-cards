package ai.elimu.soundcards.util

import ai.elimu.soundcards.SoundCardApplication
import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log

object TtsHelper {

    private const val TAG = "TtsHelper"

    /**
     * Speaking a single sound slowly makes it easier to hear, e.g. "sss" instead of "s".
     */
    private const val SOUND_SPEECH_RATE = 0.7f
    private const val DEFAULT_SPEECH_RATE = 1.0f

    fun speak(context: Context?, text: String?) {
        Log.i(TAG, "speak")

        Log.i(TAG, "text: $text")

        val application = context as SoundCardApplication
        val tts = application.tts
        tts!!.setSpeechRate(DEFAULT_SPEECH_RATE)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
    }

    /**
     * Sounds out an individual sound (not the name of the letter), based on its IPA value.
     *
     * See [IpaToTtsConverter].
     */
    fun speakSound(context: Context?, ipaValue: String?) {
        Log.i(TAG, "speakSound")

        Log.i(TAG, "ipaValue: $ipaValue")

        val application = context as SoundCardApplication
        val tts = application.tts
        val spokenForm = IpaToTtsConverter.getSpokenForm(ipaValue)
        Log.i(TAG, "spokenForm: $spokenForm")
        tts!!.setSpeechRate(SOUND_SPEECH_RATE)
        tts.speak(spokenForm, TextToSpeech.QUEUE_FLUSH, null, null)
    }
}
