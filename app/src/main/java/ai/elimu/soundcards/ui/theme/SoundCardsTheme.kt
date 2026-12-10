package ai.elimu.soundcards.ui.theme

import ai.elimu.soundcards.R
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.colorResource

/**
 * The purple elimu.ai color theme. The colors are shared with the XML theme (`AppTheme`).
 */
@Composable
fun SoundCardsTheme(content: @Composable () -> Unit) {
    val colorScheme = lightColorScheme(
        primary = colorResource(R.color.colorPrimary),
        secondary = colorResource(R.color.colorAccent),
        tertiary = colorResource(R.color.colorPrimaryDark)
    )
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
