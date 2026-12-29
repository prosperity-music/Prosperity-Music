package com.mochyy.mochymusic.ui.screens.social

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class FloatingHeartSpec(
    val startXFraction: Float,
    val sizeDp: Float,
    val phaseOffset: Float,
    val driftDp: Float,
)

private val floatingHearts = listOf(
    FloatingHeartSpec(0.56f, 10f, 0.00f, -8f),
    FloatingHeartSpec(0.68f, 13f, 0.25f, 10f),
    FloatingHeartSpec(0.78f, 9f, 0.50f, -6f),
    FloatingHeartSpec(0.86f, 11f, 0.75f, 8f),
)

@Composable
private fun BentoCardHeader(
    title: String,
    subtitle: String,
    hasData: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = subtitle,
            color = Color.White.copy(alpha = if (hasData) 0.65f else 0.40f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun LikedSongsCard(
    likedCount: Int = 0,
    title: String = "Liked",
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val hasData = likedCount > 0
    val roseAccent = Color(0xFFF43F5E)
    val pinkGlow = Color(0xFFFB7185)
    val cardShape = RoundedCornerShape(16.dp)

    val reveal = remember { Animatable(0f) }
    LaunchedEffect(hasData) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
    }

    val infiniteTransition = rememberInfiniteTransition()
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    )
    val floatProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
    )
    val breatheScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(124.dp)
            .shadow(14.dp, cardShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(cardShape)
            .background(Color(0xFF101014))
            .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .clickable(onClick = onClick)
            .clipToBounds(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            roseAccent.copy(alpha = if (hasData) pulseAlpha else 0.06f),
                            Color.Transparent,
                        ),
                        center = Offset(Float.POSITIVE_INFINITY, 260f),
                        radius = 360f,
                    ),
                ),
        )

        if (hasData) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = reveal.value },
            ) {
                val widthPx = constraints.maxWidth.toFloat()
                val heightPx = constraints.maxHeight.toFloat()
                floatingHearts.forEach { spec ->
                    val t = (floatProgress + spec.phaseOffset) % 1f
                    val yPx = heightPx * (1.05f - t * 1.10f)
                    val xPx = widthPx * spec.startXFraction + (spec.driftDp * t * 1.5f)
                    val alpha = when {
                        t < 0.2f -> t / 0.2f
                        t > 0.75f -> (1f - t) / 0.25f
                        else -> 1f
                    }
                    HeartShapeCanvas(
                        color = pinkGlow.copy(alpha = alpha * 0.85f),
                        modifier = Modifier
                            .size(spec.sizeDp.dp)
                            .graphicsLayer {
                                translationX = xPx
                                translationY = yPx
                                rotationZ = -10f + (t * 20f)
                            },
                    )
                }
            }
        }

        HeartShapeCanvas(
            color = if (hasData) roseAccent else Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 10.dp)
                .size(58.dp)
                .graphicsLayer {
                    val s = if (hasData) (0.85f + 0.15f * reveal.value) * breatheScale else 0.9f
                    scaleX = s
                    scaleY = s
                    rotationZ = if (hasData) -8f else -12f
                    alpha = if (hasData) 0.36f * reveal.value else 0.10f
                },
        )

        BentoCardHeader(
            title = title,
            subtitle = if (hasData) "$likedCount tracks" else "No liked songs",
            hasData = hasData,
        )
    }
}

@Composable
private fun HeartShapeCanvas(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.88f)
            cubicTo(w * 0.45f, h * 0.84f, w * 0.06f, h * 0.58f, w * 0.06f, h * 0.32f)
            cubicTo(w * 0.06f, h * 0.15f, w * 0.20f, h * 0.08f, w * 0.34f, h * 0.08f)
            cubicTo(w * 0.43f, h * 0.08f, w * 0.48f, h * 0.14f, w * 0.50f, h * 0.21f)
            cubicTo(w * 0.52f, h * 0.14f, w * 0.57f, h * 0.08f, w * 0.66f, h * 0.08f)
            cubicTo(w * 0.80f, h * 0.08f, w * 0.94f, h * 0.15f, w * 0.94f, h * 0.32f)
            cubicTo(w * 0.94f, h * 0.58f, w * 0.55f, h * 0.84f, w * 0.50f, h * 0.88f)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
fun DownloadsCard(
    downloadCount: Int = 0,
    title: String = "Downloads",
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val hasData = downloadCount > 0
    val cyanAccent = Color(0xFF22D3EE)
    val cardShape = RoundedCornerShape(16.dp)

    val reveal = remember { Animatable(0f) }
    LaunchedEffect(hasData) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
    }

    val infiniteTransition = rememberInfiniteTransition()
    val arrowBounce by infiniteTransition.animateFloat(
        initialValue = -3f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.26f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(124.dp)
            .shadow(14.dp, cardShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(cardShape)
            .background(Color(0xFF101014))
            .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .clickable(onClick = onClick)
            .clipToBounds(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            cyanAccent.copy(alpha = if (hasData) glowAlpha else 0.06f),
                            Color.Transparent,
                        ),
                        center = Offset(Float.POSITIVE_INFINITY, 260f),
                        radius = 360f,
                    ),
                ),
        )

        Canvas(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 12.dp)
                .size(54.dp)
                .graphicsLayer {
                    val s = if (hasData) (0.85f + 0.15f * reveal.value) else 0.9f
                    scaleX = s
                    scaleY = s
                    alpha = if (hasData) 0.42f * reveal.value else 0.14f
                },
        ) {
            val w = size.width
            val h = size.height
            val color = if (hasData) cyanAccent else Color.White
            val stroke = 4.5.dp.toPx()
            val yOff = if (hasData) arrowBounce.dp.toPx() else 0f

            // Bouncing downward arrow
            drawLine(
                color = color,
                start = Offset(w * 0.50f, h * 0.16f + yOff),
                end = Offset(w * 0.50f, h * 0.60f + yOff),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            val arrowHead = Path().apply {
                moveTo(w * 0.30f, h * 0.44f + yOff)
                lineTo(w * 0.50f, h * 0.64f + yOff)
                lineTo(w * 0.70f, h * 0.44f + yOff)
            }
            drawPath(
                path = arrowHead,
                color = color,
                style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // Tray at bottom
            val tray = Path().apply {
                moveTo(w * 0.16f, h * 0.72f)
                lineTo(w * 0.16f, h * 0.86f)
                lineTo(w * 0.84f, h * 0.86f)
                lineTo(w * 0.84f, h * 0.72f)
            }
            drawPath(
                path = tray,
                color = color,
                style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        BentoCardHeader(
            title = title,
            subtitle = if (hasData) "$downloadCount offline" else "No downloads",
            hasData = hasData,
        )
    }
}

@Composable
fun PlaylistsCard(
    title: String = "Playlists",
    playlistCount: Int = 0,
    coverUrls: List<String> = emptyList(),
    accentColor: Color = Color(0xFF8B5CF6),
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val hasData = playlistCount > 0
    val cardShape = RoundedCornerShape(16.dp)

    val reveal = remember { Animatable(0f) }
    LaunchedEffect(hasData) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessLow))
    }

    val infiniteTransition = rememberInfiniteTransition()
    val sway by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    )

    val p = reveal.value
    val swayDeg = if (hasData) sway * 2.5f else 0f
    val leftRot = (-8f - 10f * p) + swayDeg
    val midRot = (-2f * p) - swayDeg * 0.5f
    val rightRot = (10f + 7f * p) - swayDeg
    val leftX = (-10f - 14f * p).dp
    val rightX = (8f + 10f * p).dp
    val topLift = (-4f * p).dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(124.dp)
            .shadow(14.dp, cardShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(cardShape)
            .background(Color(0xFF101014))
            .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .clickable(onClick = onClick)
            .clipToBounds(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = if (hasData) 0.22f else 0.06f), Color.Transparent),
                        center = Offset(Float.POSITIVE_INFINITY, 260f),
                        radius = 360f,
                    ),
                ),
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 24.dp, bottom = 10.dp)
                .graphicsLayer { alpha = if (hasData) 1f else 0.35f },
            contentAlignment = Alignment.Center,
        ) {
            FanCoverTile(
                coverUrl = coverUrls.getOrNull(1),
                label = "PL",
                colors = listOf(Color(0xFF312E81), Color(0xFF6366F1)),
                modifier = Modifier
                    .offset(x = leftX, y = 4.dp)
                    .graphicsLayer { rotationZ = leftRot },
            )
            FanCoverTile(
                coverUrl = coverUrls.getOrNull(2),
                label = "MX",
                colors = listOf(Color(0xFF831843), Color(0xFFEC4899)),
                modifier = Modifier
                    .offset(x = rightX, y = 4.dp)
                    .graphicsLayer { rotationZ = rightRot },
            )
            FanCoverTile(
                coverUrl = coverUrls.getOrNull(0),
                label = "♪",
                colors = listOf(Color(0xFF4C1D95), Color(0xFF8B5CF6)),
                modifier = Modifier
                    .offset(y = topLift)
                    .graphicsLayer { rotationZ = midRot },
            )
        }

        BentoCardHeader(
            title = title,
            subtitle = if (hasData) "$playlistCount playlists" else "No playlists",
            hasData = hasData,
        )
    }
}

@Composable
private fun FanCoverTile(
    coverUrl: String?,
    label: String,
    colors: List<Color>,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(46.dp)
            .shadow(8.dp, RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.linearGradient(colors))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.BottomStart,
    ) {
        if (!coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(5.dp),
            )
        }
    }
}

@Composable
fun AlbumsCard(
    title: String = "Albums",
    albumCount: Int = 0,
    coverUrl: String? = null,
    accentColor: Color = Color(0xFFF59E0B),
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val hasData = albumCount > 0
    val cardShape = RoundedCornerShape(16.dp)

    val reveal = remember { Animatable(0f) }
    LaunchedEffect(hasData) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessLow))
    }

    val infiniteTransition = rememberInfiniteTransition()
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4800, easing = LinearEasing), RepeatMode.Restart),
    )

    val p = reveal.value
    val discPeekX = if (hasData) (8f + 16f * p).dp else 6.dp
    val sleeveTilt = if (hasData) (-4f * p) else 0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(124.dp)
            .shadow(14.dp, cardShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(cardShape)
            .background(Color(0xFF101014))
            .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .clickable(onClick = onClick)
            .clipToBounds(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = if (hasData) 0.22f else 0.06f), Color.Transparent),
                        center = Offset(Float.POSITIVE_INFINITY, 260f),
                        radius = 360f,
                    ),
                ),
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 28.dp, bottom = 10.dp)
                .graphicsLayer { alpha = if (hasData) 1f else 0.35f },
            contentAlignment = Alignment.Center,
        ) {
            MiniVinylCanvas(
                labelColor = accentColor,
                modifier = Modifier
                    .offset(x = discPeekX)
                    .size(50.dp)
                    .graphicsLayer { rotationZ = if (hasData) spinAngle else 0f },
            )

            Box(
                modifier = Modifier
                    .size(52.dp)
                    .graphicsLayer { rotationZ = sleeveTilt }
                    .shadow(10.dp, RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF78350F), Color(0xFFD97706))))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.BottomStart,
            ) {
                if (!coverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = "LP",
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(6.dp),
                    )
                }
            }
        }

        BentoCardHeader(
            title = title,
            subtitle = if (hasData) "$albumCount albums" else "No albums",
            hasData = hasData,
        )
    }
}

@Composable
private fun MiniVinylCanvas(
    labelColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(Color(0xFF1A1A20), radius, center)
        listOf(0.84f, 0.68f, 0.52f).forEach { frac ->
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = radius * frac,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        drawCircle(labelColor.copy(alpha = 0.9f), radius * 0.34f, center)
        drawCircle(Color(0xFF101014), radius * 0.10f, center)
    }
}

@Composable
fun SongsCard(
    songCount: Int = 0,
    title: String = "Songs",
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val hasData = songCount > 0
    val blueAccent = Color(0xFF60A5FA)
    val cardShape = RoundedCornerShape(16.dp)

    val reveal = remember { Animatable(0f) }
    LaunchedEffect(hasData) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
    }

    val infiniteTransition = rememberInfiniteTransition()
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(124.dp)
            .shadow(14.dp, cardShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(cardShape)
            .background(Color(0xFF101014))
            .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .clickable(onClick = onClick)
            .clipToBounds(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(blueAccent.copy(alpha = if (hasData) 0.22f else 0.06f), Color.Transparent),
                        center = Offset(Float.POSITIVE_INFINITY, 260f),
                        radius = 360f,
                    ),
                ),
        )

        Canvas(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 12.dp)
                .size(width = 56.dp, height = 46.dp)
                .graphicsLayer { alpha = if (hasData) 0.48f * reveal.value else 0.14f },
        ) {
            val barCount = 5
            val gap = size.width * 0.10f
            val barW = (size.width - gap * (barCount - 1)) / barCount
            val corner = CornerRadius(barW / 2f, barW / 2f)
            val color = if (hasData) blueAccent else Color.White

            for (i in 0 until barCount) {
                val ratio = if (hasData) {
                    0.35f + 0.60f * ((sin(wavePhase + i * 1.1f) + 1f) / 2f)
                } else {
                    0.30f + 0.15f * (i % 2)
                }
                val h = size.height * ratio
                val x = i * (barW + gap)
                val y = size.height - h
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, y),
                    size = Size(barW, h),
                    cornerRadius = corner,
                )
            }
        }

        BentoCardHeader(
            title = title,
            subtitle = if (hasData) "$songCount tracks" else "No songs",
            hasData = hasData,
        )
    }
}

@Composable
fun RecentlyPlayedCard(
    playedCount: Int = 0,
    title: String = "Recently Played",
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val hasData = playedCount > 0
    val orangeAccent = Color(0xFFFB923C)
    val cardShape = RoundedCornerShape(16.dp)

    val reveal = remember { Animatable(0f) }
    LaunchedEffect(hasData) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
    }

    val infiniteTransition = rememberInfiniteTransition()
    val handDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(124.dp)
            .shadow(14.dp, cardShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(cardShape)
            .background(Color(0xFF101014))
            .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .clickable(onClick = onClick)
            .clipToBounds(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(orangeAccent.copy(alpha = if (hasData) 0.22f else 0.06f), Color.Transparent),
                        center = Offset(Float.POSITIVE_INFINITY, 260f),
                        radius = 360f,
                    ),
                ),
        )

        Canvas(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 12.dp)
                .size(52.dp)
                .graphicsLayer { alpha = if (hasData) 0.46f * reveal.value else 0.14f },
        ) {
            val color = if (hasData) orangeAccent else Color.White
            val stroke = 4.dp.toPx()
            val radius = size.minDimension * 0.40f
            val c = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                color = color,
                radius = radius,
                center = c,
                style = Stroke(width = stroke),
            )
            // Sweeping minute hand + static hour hand
            val angleRad = ((if (hasData) handDeg else 45f) - 90f) * PI / 180.0
            drawLine(
                color = color,
                start = c,
                end = Offset(
                    c.x + (radius * 0.62f * cos(angleRad)).toFloat(),
                    c.y + (radius * 0.62f * sin(angleRad)).toFloat(),
                ),
                strokeWidth = stroke * 0.85f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = c,
                end = Offset(c.x + radius * 0.36f, c.y + radius * 0.18f),
                strokeWidth = stroke * 0.85f,
                cap = StrokeCap.Round,
            )
        }

        BentoCardHeader(
            title = title,
            subtitle = if (hasData) "$playedCount plays" else "No history",
            hasData = hasData,
        )
    }
}
