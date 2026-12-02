package ai.elimu.soundcards.util

import ai.elimu.model.v2.enums.content.sound.Viseme
import ai.elimu.soundcards.R

/**
 * The animated mouth (`animated_emoji_u1f603_mouth_*`) that is shown for a [Viseme].
 *
 * The visemes of a sound come with the sound itself, from the elimu.ai Content Provider. Sounds that
 * look the same when spoken share one viseme, and therefore also share one mouth animation.
 *
 * There is no dedicated animation for [Viseme.DENTAL] yet, so it uses the same mouth as
 * [Viseme.ALVEOLAR].
 */
val Viseme.mouthDrawableResId: Int
    get() = when (this) {
        // Consonants
        Viseme.BILABIAL -> R.drawable.animated_emoji_u1f603_mouth_b
        Viseme.LABIODENTAL -> R.drawable.animated_emoji_u1f603_mouth_f
        Viseme.DENTAL -> R.drawable.animated_emoji_u1f603_mouth_t
        Viseme.ALVEOLAR -> R.drawable.animated_emoji_u1f603_mouth_t
        Viseme.SIBILANT -> R.drawable.animated_emoji_u1f603_mouth_s
        Viseme.POSTALVEOLAR -> R.drawable.animated_emoji_u1f603_mouth_s2
        Viseme.PALATAL -> R.drawable.animated_emoji_u1f603_mouth_j
        Viseme.VELAR -> R.drawable.animated_emoji_u1f603_mouth_k
        Viseme.GLOTTAL -> R.drawable.animated_emoji_u1f603_mouth_h
        Viseme.RHOTIC -> R.drawable.animated_emoji_u1f603_mouth_r_rfx
        Viseme.LABIAL_VELAR -> R.drawable.animated_emoji_u1f603_mouth_w

        // Vowels
        Viseme.OPEN_BACK -> R.drawable.animated_emoji_u1f603_mouth_a2
        Viseme.NEAR_OPEN_FRONT -> R.drawable.animated_emoji_u1f603_mouth_ae
        Viseme.MID_FRONT -> R.drawable.animated_emoji_u1f603_mouth_e2
        Viseme.CLOSE_FRONT -> R.drawable.animated_emoji_u1f603_mouth_i
        Viseme.MID_CENTRAL -> R.drawable.animated_emoji_u1f603_mouth_schwa
        Viseme.MID_BACK_ROUNDED -> R.drawable.animated_emoji_u1f603_mouth_o2
        Viseme.CLOSE_BACK_ROUNDED -> R.drawable.animated_emoji_u1f603_mouth_u
    }
