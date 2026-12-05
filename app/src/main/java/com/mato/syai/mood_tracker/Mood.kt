package com.mato.syai.mood_tracker

import com.mato.syai.ui.theme.themedArtwork
import com.mato.syai.ui.theme.artworkColors
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.mato.syai.R

// Existing Room entries contain the old release drawable IDs. Keep these keys stable.
internal enum class Mood(val storageId: Int, @RawRes val animation: Int, @DrawableRes val preview: Int) {
    Happy(0x7f08007e, R.raw.happy, R.drawable.happy),
    Sad(0x7f0800a1, R.raw.sad, R.drawable.sad),
    Abuse(0x7f080052, R.raw.abuse, R.drawable.abuse),
    Angry(0x7f080053, R.raw.angry, R.drawable.angry),
    Cry(0x7f080074, R.raw.cry, R.drawable.cry),
    Kissy(0x7f08008c, R.raw.kissy, R.drawable.kissy),
    Love(0x7f08008d, R.raw.love, R.drawable.love),
    Wink(0x7f0800b1, R.raw.wink, R.drawable.wink),
    Surprised(0x7f0800a6, R.raw.surprised, R.drawable.surprised),
    Worry(0x7f0800b2, R.raw.worry, R.drawable.worry),
    Vomit(0x7f0800af, R.raw.vomit, R.drawable.vomit),
    Sick(0x7f0800a2, R.raw.sick, R.drawable.sick),
    Sleep(0x7f0800a3, R.raw.sleep, R.drawable.sleep),
    Party(0x7f08009e, R.raw.party, R.drawable.party);

    companion object {
        fun fromStorageId(id: Int) = entries.find { it.storageId == id }
    }
}

@Composable
internal fun MoodAnimation(mood: Mood, modifier: Modifier = Modifier) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(mood.animation))
    if (composition == null) {
        Image(painterResource(mood.preview), mood.name, modifier, colorFilter = artworkColors())
    } else {
        LottieAnimation(
            composition = composition,
            iterations = LottieConstants.IterateForever,
            modifier = modifier.themedArtwork().semantics { contentDescription = mood.name }
        )
    }
}

@Composable
internal fun MoodPreview(storageId: Int, modifier: Modifier = Modifier) {
    val mood = Mood.fromStorageId(storageId) ?: return
    Image(painterResource(mood.preview), mood.name, modifier, colorFilter = artworkColors())
}
