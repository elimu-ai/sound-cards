package ai.elimu.soundcards

import android.app.Application
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeech.OnInitListener
import android.util.Log

class SoundCardApplication : Application() {

    private val TAG = "SoundCardApplication"
    var tts: TextToSpeech? = null
        private set

    /**
     * The TTS engine is bound asynchronously. Calling [TextToSpeech.speak] before
     * [OnInitListener.onInit] has reported success fails with "not bound to TTS engine".
     */
    private var isTtsReady = false

    /**
     * The latest speech requested before the TTS engine was ready. Only the latest request is kept,
     * since each new request would have replaced the previous one anyway ([TextToSpeech.QUEUE_FLUSH]).
     */
    private var pendingSpeech: (() -> Unit)? = null

    override fun onCreate() {
        Log.i(TAG, "onCreate")
        super.onCreate()

        // Initialize TTS
        tts = TextToSpeech(applicationContext, object : OnInitListener {
            override fun onInit(status: Int) {
                Log.i(TAG, "TextToSpeech onInit")
                Log.i(TAG, "TextToSpeech status: $status")

                if (status == TextToSpeech.SUCCESS) {
                    isTtsReady = true
                    pendingSpeech?.invoke()
                    pendingSpeech = null
                } else {
                    Log.e(TAG, "TextToSpeech failed to initialize")
                }
            }
        })
    }

    /**
     * Runs the given [speech] as soon as the TTS engine is ready, which is immediately if it
     * already is.
     */
    fun whenTtsReady(speech: () -> Unit) {
        if (isTtsReady) {
            speech()
        } else {
            Log.i(TAG, "TextToSpeech not ready yet. Waiting for onInit.")
            pendingSpeech = speech
        }
    }
}
