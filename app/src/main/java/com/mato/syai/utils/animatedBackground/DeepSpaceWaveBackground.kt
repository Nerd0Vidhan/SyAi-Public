package com.mato.syai.utils.animatedBackground

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

@Composable
fun DeepSpaceWaveBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        OptimizedParticleCanvas(Modifier.fillMaxSize())
        content()
    }
}

@Composable
fun OptimizedParticleCanvas(modifier: Modifier) {
    val density = LocalDensity.current.density
    var drawItems by remember { mutableStateOf(emptyList<TrailDrawItem>()) }

    val colors = MaterialTheme.colorScheme
    val simulation = remember(density, colors) {
        ParticleSimulation(density, listOf(colors.primary to colors.primaryContainer,
            colors.secondary to colors.secondaryContainer, colors.tertiary to colors.tertiaryContainer))
    }

    LaunchedEffect(simulation) {
        withContext(Dispatchers.Default) {
            var frame = 0L
            while (isActive) {
                delay(16L)

                val snapshot = simulation.step(
                    width = 1080f,
                    height = 2400f,
                    frame = frame++
                )

                withContext(Dispatchers.Main) {
                    drawItems = snapshot
                }
            }
        }
    }

    Canvas(modifier = modifier) {
        for (item in drawItems) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        item.coreColor.copy(alpha = item.alpha),
                        item.edgeColor.copy(alpha = item.alpha),
                        item.edgeColor.copy(alpha = 0f)
                    ),
                    center = item.center,
                    radius = item.radius
                ),
                center = item.center,
                radius = item.radius
            )
        }
    }
}
