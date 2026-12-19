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
                    val center = Offset(size.width / 2f, size.height / 2f)
                    repeat(20) { index ->
                        val angle = index * (2.0 * PI / 20.0)
                        val distance = size.minDimension * (0.06f + progress.value * 0.38f)
                        val point = Offset(center.x + cos(angle).toFloat() * distance, center.y + sin(angle).toFloat() * distance)
                        drawCircle(colors[index % colors.size], radius = SparkDimensions.dp4.toPx() * (1f - progress.value * 0.25f), center = point, alpha = 1f - progress.value * 0.35f)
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
