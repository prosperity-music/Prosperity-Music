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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MonthlyRecapBanner(
    label: String = "Monthly Recap",
    monthName: String = "December",
    monthNumber: String = "12",
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val cardShape = RoundedCornerShape(20.dp)
    val infiniteTransition = rememberInfiniteTransition()

    // 1. Slow breathing tonal wash drift
    val meshDrift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
    )

    // 2. Metallic champagne-to-bronze sheen sweep
    val sheenOffset by infiniteTransition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5600, easing = LinearEasing),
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
            .height(124.dp)
            .shadow(16.dp, cardShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(cardShape)
            .background(Color(0xFF121214))
            .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .clickable(onClick = onClick)
            .clipToBounds(),
    ) {
        // Layer 1: Full-bleed drifting blurred tonal wash
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF9E4A2A).copy(alpha = 0.58f), Color.Transparent),
                    center = Offset(w * (0.78f - meshDrift * 0.08f), h * 0.42f),
                    radius = w * 0.55f,
                ),
                radius = w * 0.55f,
                center = Offset(w * (0.78f - meshDrift * 0.08f), h * 0.42f),
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF324C66).copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(w * (0.90f - meshDrift * 0.06f), h * 0.15f),
                    radius = w * 0.52f,
                ),
                radius = w * 0.52f,
                center = Offset(w * (0.90f - meshDrift * 0.06f), h * 0.15f),
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFC8AD82).copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(w * (0.36f + meshDrift * 0.07f), h * 0.92f),
                    radius = w * 0.48f,
                ),
                radius = w * 0.48f,
                center = Offset(w * (0.36f + meshDrift * 0.07f), h * 0.92f),
            )
        }

        // Layer 2: Soft left-to-right readability scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xFF0A0A0D).copy(alpha = 0.72f),
                        0.52f to Color(0xFF0A0A0D).copy(alpha = 0.32f),
                        1.0f to Color(0xFF0A0A0D).copy(alpha = 0.10f),
                    ),
                ),
        )

        // Layer 3: Cropped flush bottom-right editorial watermark
        val watermarkBrush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFE8DFD1).copy(alpha = 0.18f),
                Color(0xFFC8AD82).copy(alpha = 0.08f),
                Color(0xFFE8DFD1).copy(alpha = 0.22f),
            ),
            start = Offset(sheenOffset * 300f, 0f),
            end = Offset(sheenOffset * 300f + 180f, 220f),
        )

        Text(
            text = monthNumber,
            style = TextStyle(
                brush = watermarkBrush,
                fontSize = 120.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 100.sp,
                letterSpacing = (-6).sp,
                fontFeatureSettings = "tnum",
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 8.dp, y = 18.dp),
        )

        // Layer 4: Swiss-editorial grid layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = label,
                    color = Color(0xFFE8DFD1),
                    fontSize = 18.sp,
                    fontFamily = FontFamily.Cursive,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.4).sp,
                    modifier = Modifier.graphicsLayer {
                        rotationZ = -2f
                    },
                )
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(
                    thickness = 1.dp,
                    color = Color.White.copy(alpha = 0.10f),
                )
            }

            val titleBrush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFE8DFD1),
                    Color(0xFFB3946B),
                    Color(0xFFF5EFE6),
                    Color(0xFF7D664B),
                ),
                start = Offset(sheenOffset * 360f, 0f),
                end = Offset(sheenOffset * 360f + 220f, 80f),
            )

            Text(
                text = monthName,
                style = TextStyle(
                    brush = titleBrush,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.2).sp,
                ),
            )

            Column {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = Color.White.copy(alpha = 0.10f),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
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
    }
}
