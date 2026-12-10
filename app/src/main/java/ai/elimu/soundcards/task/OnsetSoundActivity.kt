package ai.elimu.soundcards.task

import ai.elimu.soundcards.ui.theme.SoundCardsTheme
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch

/**
 * Initial sound identification: the student hears a sound and has to pick, out of two picture cards,
 * the one whose word starts with that sound.
 *
 * See [OnsetSoundViewModel] and [OnsetSoundScreen].
 */
class OnsetSoundActivity : ComponentActivity() {

    private val TAG = "OnsetSoundActivity"

    private val viewModel: OnsetSoundViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        Log.i(TAG, "onCreate")
        super.onCreate(savedInstanceState)

        setContent {
            SoundCardsTheme {
                OnsetSoundScreen(viewModel)
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        OnsetSoundEvent.NotEnoughWords -> {
                            Toast.makeText(
                                applicationContext,
                                "Not enough words with images",
                                Toast.LENGTH_LONG
                            ).show()
                            finish()
                        }

                        OnsetSoundEvent.Finished -> finish()
                    }
                }
            }
        }
    }
}
