package com.spark.habittracker

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.spark.habittracker.ui.theme.LocalSparkPalette
import com.spark.habittracker.ui.theme.LocalSparkMotionEnabled
import com.spark.habittracker.ui.theme.SparkCorners
import com.spark.habittracker.ui.theme.SparkDimensions
import com.spark.habittracker.ui.theme.SparkMotion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SparkCelebrationOverlay(heading: String, title: String, onDismiss: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val palette = LocalSparkPalette.current
    val motionEnabled = LocalSparkMotionEnabled.current
    val colors = listOf(palette.accent, palette.secondary, palette.success, palette.accentLight)
    LaunchedEffect(heading, title) {
        progress.snapTo(0f)
        if (motionEnabled) progress.animateTo(1f, animationSpec = tween(SparkMotion.celebrationMillis, easing = FastOutSlowInEasing)) else progress.snapTo(1f)
        delay(700)
        onDismiss()
    }
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = SparkCorners.large,
            colors = CardDefaults.cardColors(containerColor = palette.surface)
        ) {
            Box(Modifier.fillMaxWidth().height(SparkDimensions.dp220), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxWidth().height(SparkDimensions.dp220)) {
                    // Lightweight falling confetti: deterministic particles avoid per-frame allocations.
                    if (motionEnabled) {
                        val travel = size.height + SparkDimensions.dp16.toPx()
                        repeat(28) { index ->
                            val seed = index.toFloat()
                            val startX = ((index * 47) % 101) / 100f * size.width
                            val startY = -((index * 29) % 80).toFloat() / 100f * size.height
                            val drift = ((index % 5) - 2) * SparkDimensions.dp18.toPx()
                            val y = startY + progress.value * travel
                            val x = (startX + drift * progress.value + size.width) % size.width
                            val particleWidth = SparkDimensions.dp4.toPx() + (index % 3) * SparkDimensions.dp1.toPx()
                            val particleHeight = SparkDimensions.dp8.toPx() + (index % 4) * SparkDimensions.dp2.toPx()
                            drawRoundRect(
                                color = colors[index % colors.size],
                                topLeft = Offset(x, y),
                                size = Size(particleWidth, particleHeight),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(particleWidth / 3f),
                                alpha = 1f - progress.value * 0.15f
                            )
                        }
                    }
                }
                Column(
                    Modifier.padding(SparkDimensions.dp24),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)
                ) {
                    Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = palette.secondary)
                    Text(heading, color = palette.foreground, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp18)
                    Text(title, color = palette.accentLight, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_continue)) }
                }
            }
        }
    }
}
