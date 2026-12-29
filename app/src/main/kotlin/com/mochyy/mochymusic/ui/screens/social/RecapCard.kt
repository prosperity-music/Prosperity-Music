package com.mochyy.mochymusic.ui.screens.social

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class TimelineBarSpec(
    val color: Color,
    val baseWidthFraction: Float,
    val topFraction: Float,
    val heightDp: Float,
    val durationMs: Int,
    val minScale: Float,
    val maxScale: Float,
    val delayMs: Int,
)

private val timelineBars = listOf(
    TimelineBarSpec(Color(0xFFB35A38), 0.72f, 0.24f, 6f, 4200, 0.72f, 1.00f, 0),
    TimelineBarSpec(Color(0xFF4F6D8A), 0.58f, 0.42f, 5f, 3600, 0.65f, 1.04f, 600),
    TimelineBarSpec(Color(0xFFC8AD82), 0.80f, 0.58f, 6f, 4800, 0.76f, 1.00f, 1200),
    TimelineBarSpec(Color(0xFF517061), 0.64f, 0.74f, 5f, 4000, 0.68f, 1.02f, 300),
)

@Composable
fun RecapCard(
    yearTop: String = "20",
    yearBottom: String = "26",
    title: String = "Recap",
    subtitle: String = "2026 · Your year in sound",
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val cardShape = RoundedCornerShape(18.dp)
    val infiniteTransition = rememberInfiniteTransition()

    // 1. Breathing ambient color mesh progress
    val meshDrift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
    )

    // 2. Metallic sheen sweep for 20 / 26 typography
    val sheenOffset by infiniteTransition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
    )

    // 3. Gently gliding arrow cue
    val arrowShiftX by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(170.dp)
            .shadow(18.dp, cardShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(cardShape)
            .background(Color(0xFF121214))
            .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .clickable(onClick = onClick)
            .clipToBounds(),
    ) {
        // Layer 1: Full-bleed blurred ambient color mesh (4 overlapping radial orbs)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFB35A38).copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(w * (0.18f + meshDrift * 0.08f), h * 0.25f),
                    radius = w * 0.62f,
                ),
                radius = w * 0.62f,
                center = Offset(w * (0.18f + meshDrift * 0.08f), h * 0.25f),
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF3D5F80).copy(alpha = 0.68f), Color.Transparent),
                    center = Offset(w * (0.82f - meshDrift * 0.06f), h * 0.20f),
                    radius = w * 0.58f,
                ),
                radius = w * 0.58f,
                center = Offset(w * (0.82f - meshDrift * 0.06f), h * 0.20f),
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFC8AD82).copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(w * 0.72f, h * (0.88f - meshDrift * 0.10f)),
                    radius = w * 0.55f,
                ),
                radius = w * 0.55f,
                center = Offset(w * 0.72f, h * (0.88f - meshDrift * 0.10f)),
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF3F6654).copy(alpha = 0.60f), Color.Transparent),
                    center = Offset(w * (0.30f + meshDrift * 0.06f), h * 0.90f),
                    radius = w * 0.56f,
                ),
                radius = w * 0.56f,
                center = Offset(w * (0.30f + meshDrift * 0.06f), h * 0.90f),
            )
        }

        // Layer 2: 4 Left-edge-anchored animated matte timeline bars (scaleX only, no X shift)
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val containerHeight = maxHeight
            val containerWidth = maxWidth

            timelineBars.forEach { bar ->
                val scaleX by infiniteTransition.animateFloat(
                    initialValue = bar.minScale,
                    targetValue = bar.maxScale,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = bar.durationMs,
                            delayMillis = bar.delayMs,
                            easing = FastOutSlowInEasing,
                        ),
                        repeatMode = RepeatMode.Reverse,
                    ),
                )
                val barAlpha by infiniteTransition.animateFloat(
                    initialValue = 0.62f,
                    targetValue = 0.92f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = bar.durationMs,
                            delayMillis = bar.delayMs,
                            easing = FastOutSlowInEasing,
                        ),
                        repeatMode = RepeatMode.Reverse,
                    ),
                )
                val barSheen by infiniteTransition.animateFloat(
                    initialValue = -0.4f,
                    targetValue = 1.4f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = bar.durationMs + 800,
                            delayMillis = bar.delayMs,
                            easing = LinearEasing,
                        ),
                        repeatMode = RepeatMode.Restart,
                    ),
                )

                val barShape = RoundedCornerShape(topEnd = 999.dp, bottomEnd = 999.dp)

                Box(
                    modifier = Modifier
                        .offset(y = containerHeight * bar.topFraction)
                        .width(containerWidth * bar.baseWidthFraction)
                        .height(bar.heightDp.dp)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            this.scaleX = scaleX
                            this.alpha = barAlpha
                        }
                        .clip(barShape)
                        .background(bar.color),
                )
            }
        }

        // Layer 3: Dark left-to-right readability scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xFF0A0A0E).copy(alpha = 0.68f),
                        0.55f to Color(0xFF0A0A0E).copy(alpha = 0.32f),
                        1.0f to Color(0xFF0A0A0E).copy(alpha = 0.12f),
                    ),
                ),
        )

        // Layer 4: Flush bottom-right tilted stacked 20 / 26 poster numerals
        val yearBrush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFE8DFD1),
                Color(0xFF8C775C),
                Color(0xFFE8DFD1),
                Color(0xFF2C2825),
            ),
            start = Offset(sheenOffset * 320f, 0f),
            end = Offset(sheenOffset * 320f + 220f, 260f),
        )

        Text(
            text = "$yearTop\n$yearBottom",
            textAlign = TextAlign.End,
            style = TextStyle(
                brush = yearBrush,
                fontSize = 86.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 68.sp,
                letterSpacing = (-4.2).sp,
                fontFeatureSettings = "tnum",
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 2.dp, y = 2.dp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(1f, 1f)
                    rotationZ = -5f
                },
        )

        // Layer 5: Crisp left-aligned typography & gliding arrow cue
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "→",
                color = Color(0xFFE8DFD1),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.graphicsLayer {
                    translationX = arrowShiftX.dp.toPx()
                },
            )
        }
    }
}
