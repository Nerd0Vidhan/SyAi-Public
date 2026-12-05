package com.mato.syai.ui.theme

import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import com.mato.syai.R
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer

/** Map the artwork's original shading to two palette colors, preserving its alpha channel. */
@Composable
internal fun artworkColors(): ColorFilter {
    val ink = MaterialTheme.colorScheme.primary
    val highlight = MaterialTheme.colorScheme.tertiaryContainer
    return remember(ink, highlight) {
        val matrix = ColorMatrix()
        val low = floatArrayOf(ink.red, ink.green, ink.blue)
        val high = floatArrayOf(highlight.red, highlight.green, highlight.blue)
        for (channel in 0..2) {
            val range = high[channel] - low[channel]
            matrix[channel, 0] = range * 0.2126f
            matrix[channel, 1] = range * 0.7152f
            matrix[channel, 2] = range * 0.0722f
            matrix[channel, 4] = low[channel] * 255f
        }
        ColorFilter.colorMatrix(matrix)
    }
}

@Composable
internal fun Modifier.themedArtwork(): Modifier {
    val filter = artworkColors()
    return graphicsLayer { colorFilter = filter }
}

@Composable
internal fun SyAiWordmark(modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    Icon(
        painter = painterResource(R.drawable.syai),
        contentDescription = "SyAi",
        modifier = modifier,
        tint = tint
    )
}
