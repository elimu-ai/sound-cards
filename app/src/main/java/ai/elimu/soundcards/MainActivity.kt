package ai.elimu.soundcards

import ai.elimu.soundcards.task.OnsetSoundActivity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity

/**
 * Launcher activity. It has no UI of its own, and immediately opens [OnsetSoundActivity].
 */
class MainActivity : ComponentActivity() {

    private val TAG = "MainActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        Log.i(TAG, "onCreate")
        super.onCreate(savedInstanceState)
    }

    override fun onStart() {
        Log.i(TAG, "onStart")
        super.onStart()

        val intent = Intent(this, OnsetSoundActivity::class.java)
        startActivity(intent)

        finish()
    }
}
