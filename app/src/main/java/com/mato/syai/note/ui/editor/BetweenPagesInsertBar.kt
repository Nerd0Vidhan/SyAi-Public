package com.mato.syai.note.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.mato.syai.presentation.bottomnavigation.Circle
import com.mato.syai.presentation.bottomnavigation.getRenderEffect
import com.mato.syai.presentation.bottomnavigation.transform

@Composable
internal fun BetweenPagesInsertBar(
    expanded: Boolean,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    onAddA4: () -> Unit,
    onAddA3: () -> Unit,
    onAddCustom: () -> Unit
) {
    val progress by animateFloatAsState(if (expanded) 1f else 0f, tween(1000, easing = LinearEasing), label = "page sizes")
    val pulse by animateFloatAsState(if (expanded) 1f else 0f, tween(400, easing = LinearEasing), label = "page pulse")
    val morph = FastOutSlowInEasing.transform(0f, .45f, progress)
    val colors = MaterialTheme.colorScheme
    BackHandler(enabled = expanded, onBack = onDismiss)
    val requester = remember { BringIntoViewRequester() }
    val fullyExtended = expanded && morph == 1f
    LaunchedEffect(fullyExtended) { if (fullyExtended) requester.bringIntoView() }

    BoxWithConstraints(Modifier.fillMaxWidth().height(lerp(48.dp, 160.dp, morph)).bringIntoViewRequester(requester),
        contentAlignment = Alignment.BottomCenter) {
        val spread = minOf(maxWidth * .30f, 105.dp)
        val origin = 28.dp
        fun travel(index: Int) = FastOutSlowInEasing.transform(.1f * index, .8f + .1f * index, progress)
        fun x(index: Int) = spread * (index - 1) * travel(index)
        fun y(index: Int) = (if (index == 1) 88.dp else 72.dp) * travel(index)
        if (progress > 0f) {
            val effect = remember { getRenderEffect().asComposeRenderEffect() }
            val primary = colors.primary
            Canvas(Modifier.fillMaxSize().graphicsLayer { renderEffect = effect }) {
                for (i in 0..2) {
                    val dx = x(i).toPx() * if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) -1 else 1
                    drawCircle(primary, 28.dp.toPx(), Offset(center.x + dx, size.height - origin.toPx() - y(i).toPx()))
                }
            }
            for (i in 0..2) {
                val opacity = LinearEasing.transform(.2f + i * .1f, .7f + i * .1f, progress)
                val label = when (i) { 0 -> "A4"; 1 -> "A3"; else -> "Custom" }
                Box(
                    Modifier.offset(x = x(i), y = -y(i)).size(56.dp)
                        .graphicsLayer { alpha = opacity }
                        .clip(CircleShape).background(colors.primary)
                        .then(if (expanded && opacity > .5f) Modifier.clickable(role = Role.Button, onClick =
                            when (i) { 0 -> onAddA4; 1 -> onAddA3; else -> onAddCustom }) else Modifier),
                    contentAlignment = Alignment.Center
                ) { if (opacity > 0f) Text(label, color = colors.onPrimary, style = MaterialTheme.typography.labelMedium) }
            }
        }
        Box(Modifier.width(lerp(maxWidth * .82f, 56.dp, morph)).height(lerp(48.dp, 56.dp, morph))
            .clip(CircleShape).clickable(role = Role.Button, onClick = if (expanded) onDismiss else onExpand),
            contentAlignment = Alignment.Center) {
            Spacer(Modifier.fillMaxWidth().height(lerp(28.dp, 56.dp, morph)).clip(CircleShape)
                .background(colors.primaryContainer.copy(alpha = 1f - morph)))
            if (pulse > 0f && pulse < 1f) Circle(colors.primaryContainer, pulse)
            Icon(Icons.Default.Add, if (expanded) "Close page sizes" else "Insert page",
                Modifier.size(24.dp).rotate(225f * FastOutSlowInEasing.transform(.35f, .65f, progress)),
                tint = lerp(colors.onPrimaryContainer, colors.onSurface, morph))
        }
    }
}
