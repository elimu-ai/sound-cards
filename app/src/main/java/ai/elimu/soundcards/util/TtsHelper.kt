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

        speak(context, text, DEFAULT_SPEECH_RATE)
    }

    /**
     * Sounds out an individual sound (not the name of the letter), based on its IPA value.
     *
     * See [IpaToTtsConverter].
     */
    fun speakSound(context: Context?, ipaValue: String?) {
        Log.i(TAG, "speakSound")

        Log.i(TAG, "ipaValue: $ipaValue")

        val spokenForm = IpaToTtsConverter.getSpokenForm(ipaValue)
        Log.i(TAG, "spokenForm: $spokenForm")

        speak(context, spokenForm, SOUND_SPEECH_RATE)
    }

    private fun speak(context: Context?, text: String?, speechRate: Float) {
        val application = context as SoundCardApplication
        application.whenTtsReady {
            val tts = application.tts!!
            tts.setSpeechRate(speechRate)
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
        }
    }
}
