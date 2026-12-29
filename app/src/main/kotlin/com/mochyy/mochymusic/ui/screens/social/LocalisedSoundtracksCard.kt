package com.mochyy.mochymusic.ui.screens.social

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.prosperity.soundtrack.data.SoundtrackApi
import com.prosperity.soundtrack.ui.SoundtrackLaunchTransition

private data class CoverWallItem(
    val movieSlug: String,
    val coverUrl: String,
)

private const val WALL_ITEMS_PER_SET = 10

private fun buildShuffledCoverItems(movies: List<com.prosperity.soundtrack.model.MovieEntry>): List<CoverWallItem> =
    movies
        .mapNotNull { movie ->
            val raw = movie.artwork?.phoneCoverUrl?.takeIf { it.isNotBlank() }
                ?: movie.artwork?.phoneCoversByLang?.values?.firstOrNull { it.isNotBlank() }
            raw?.let { CoverWallItem(movie.movieSlug, toThumbUrl(it)) }
        }
        .distinctBy { it.movieSlug }
        .shuffled()

private fun toThumbUrl(url: String): String =
    url.replace("/t/p/original/", "/t/p/w342/")

data class SoundtrackTheme(
    val name: String,
    val accent: Color,
    val tileColors: List<Pair<Color, Color>>,
    val initials: List<String>,
)

private val defaultThemes = listOf(
    SoundtrackTheme(
        name = "Marathi",
        accent = Color(0xFFFF7A30),
        tileColors = listOf(
            Color(0xFFC2410C) to Color(0xFFEA580C),
            Color(0xFFD97706) to Color(0xFFB45309),
            Color(0xFF9A3412) to Color(0xFFF97316),
            Color(0xFF7C2D12) to Color(0xFFDC2626),
        ),
        initials = listOf("MH", "PN", "♪", "SR", "LV", "♫"),
    ),
    SoundtrackTheme(
        name = "Hindi",
        accent = Color(0xFFF43F5E),
        tileColors = listOf(
            Color(0xFFBE123C) to Color(0xFFE11D48),
            Color(0xFF9F1239) to Color(0xFFF43F5E),
            Color(0xFF881337) to Color(0xFFDB2777),
            Color(0xFFBE185D) to Color(0xFFEC4899),
        ),
        initials = listOf("MB", "DL", "♪", "SR", "BG", "♫"),
    ),
    SoundtrackTheme(
        name = "Punjabi",
        accent = Color(0xFFFACC15),
        tileColors = listOf(
            Color(0xFFA16207) to Color(0xFFEAB308),
            Color(0xFF854D0E) to Color(0xFFF59E0B),
            Color(0xFFB45309) to Color(0xFFFBBF24),
            Color(0xFF713F12) to Color(0xFFD97706),
        ),
        initials = listOf("PB", "CH", "♪", "BR", "GT", "♫"),
    ),
    SoundtrackTheme(
        name = "Tamil",
        accent = Color(0xFF2DD4BF),
        tileColors = listOf(
            Color(0xFF0F766E) to Color(0xFF14B8A6),
            Color(0xFF115E59) to Color(0xFF2DD4BF),
            Color(0xFF0E7490) to Color(0xFF06B6D4),
            Color(0xFF134E4A) to Color(0xFF0D9488),
        ),
        initials = listOf("TN", "CH", "♪", "MD", "KL", "♫"),
    ),
    SoundtrackTheme(
        name = "Bengali",
        accent = Color(0xFFA78BFA),
        tileColors = listOf(
            Color(0xFF5B21B6) to Color(0xFF7C3AED),
            Color(0xFF4C1D95) to Color(0xFF8B5CF6),
            Color(0xFF6D28D9) to Color(0xFFA78BFA),
            Color(0xFF4338CA) to Color(0xFF6366F1),
        ),
        initials = listOf("WB", "KL", "♪", "RB", "SH", "♫"),
    ),
)

@Composable
fun LocalisedSoundtracksCard(
    modifier: Modifier = Modifier,
    title: String = "Localised Soundtracks",
    themes: List<SoundtrackTheme> = defaultThemes,
    onCardClick: ((SoundtrackTheme) -> Unit)? = null,
) {
    var themeIndex by remember { mutableIntStateOf(0) }
    var coverItems by remember {
        mutableStateOf(buildShuffledCoverItems(SoundtrackLaunchTransition.cachedMovies))
    }

    LaunchedEffect(Unit) {
        if (SoundtrackLaunchTransition.cachedMovies.isEmpty()) {
            val diskCached = runCatching { SoundtrackApi.loadCachedDb() }.getOrDefault(emptyList())
            if (diskCached.isNotEmpty()) {
                SoundtrackLaunchTransition.cachedMovies = diskCached
                coverItems = buildShuffledCoverItems(diskCached)
            }
            val fresh = runCatching { SoundtrackApi.loadDb() }.getOrDefault(emptyList())
            if (fresh.isNotEmpty()) {
                SoundtrackLaunchTransition.cachedMovies = fresh
                if (coverItems.isEmpty()) {
                    coverItems = buildShuffledCoverItems(fresh)
                }
            }
        }
    }

    val currentTheme = themes[themeIndex % themes.size]
    val accentColor by animateColorAsState(
        targetValue = currentTheme.accent,
        animationSpec = tween(durationMillis = 400),
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val isActive = isHovered || isPressed

    // Hover / press slide-up animations for logo & non-overlapping title shift
    val logoOffsetY by animateDpAsState(
        targetValue = if (isActive) 0.dp else 80.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (isActive) 0.92f else 0f,
        animationSpec = tween(durationMillis = 260),
    )
    val titleOffsetX by animateDpAsState(
        targetValue = if (isActive) 54.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
    )

    // Continuous upward scroll
    val infiniteTransition = rememberInfiniteTransition()
    val scrollProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
    )

    val cardShape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(124.dp)
            .shadow(elevation = 16.dp, shape = cardShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(cardShape)
            .background(Color(0xFF0E0E12))
            .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .hoverable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                themeIndex = (themeIndex + 1) % themes.size
                onCardClick?.invoke(themes[themeIndex % themes.size])
            }
            .clipToBounds(),
    ) {
        // 1. Tilted 6-column scrolling 2:3 movie cover wall (unbounded so columns never clip)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .requiredWidth(460.dp)
                .requiredHeight(360.dp)
                .graphicsLayer {
                    rotationZ = -16f
                    scaleX = 1.15f
                    scaleY = 1.15f
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                repeat(6) { colIndex ->
                    ScrollingAlbumColumn(
                        theme = currentTheme,
                        coverItems = coverItems,
                        columnIndex = colIndex,
                        progressProvider = { scrollProgress },
                    )
                }
            }
        }

        // 2. Full-card dark shadow overlay (rich contrast while keeping covers visible)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF08080C).copy(alpha = 0.32f))
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xFF08080C).copy(alpha = 0.78f),
                        0.55f to Color(0xFF08080C).copy(alpha = 0.30f),
                        1.0f to Color(0xFF08080C).copy(alpha = 0.12f),
                    ),
                ),
        )

        // 3. Tilted Sound-Bar Logo (slides up on the left on hover/press without overlapping title)
        SoundBarWatermark(
            color = accentColor,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 20.dp)
                .size(42.dp)
                .offset(y = logoOffsetY)
                .graphicsLayer {
                    rotationZ = -10f
                    alpha = logoAlpha
                },
        )

        // 4. Clean Bold Title (shifts right smoothly when left icon appears)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                style = TextStyle(
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.75f),
                        offset = Offset(0f, 2f),
                        blurRadius = 10f,
                    ),
                ),
                modifier = Modifier.offset(x = titleOffsetX),
            )
        }
    }
}

@Composable
private fun ScrollingAlbumColumn(
    theme: SoundtrackTheme,
    coverItems: List<CoverWallItem>,
    columnIndex: Int,
    progressProvider: () -> Float,
) {
    // 2:3 portrait cover ratio (64dp x 96dp)
    val tileWidthDp = 64.dp
    val tileHeightDp = 96.dp
    val gapDp = 8.dp
    val stepDp = tileHeightDp + gapDp
    val itemsPerSet = WALL_ITEMS_PER_SET
    val totalSetHeight = stepDp * itemsPerSet

    Column(
        verticalArrangement = Arrangement.spacedBy(gapDp),
        modifier = Modifier
            .width(tileWidthDp)
            .wrapContentHeight(align = Alignment.Top, unbounded = true)
            .graphicsLayer {
                val colOffset = ((progressProvider() + (columnIndex * 0.17f)) % 1f) * totalSetHeight.toPx()
                translationY = -colOffset
            },
    ) {
        repeat(itemsPerSet * 2) { index ->
            val logicalIndex = index % itemsPerSet
            val colorPair = theme.tileColors[(logicalIndex + columnIndex) % theme.tileColors.size]
            val label = theme.initials[(logicalIndex + columnIndex * 2) % theme.initials.size]
            val coverUrl = if (coverItems.isNotEmpty()) {
                coverItems[(columnIndex * itemsPerSet + logicalIndex) % coverItems.size].coverUrl
            } else {
                null
            }

            Box(
                modifier = Modifier
                    .width(tileWidthDp)
                    .height(tileHeightDp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(colorPair.first, colorPair.second),
                        ),
                    ),
                contentAlignment = Alignment.BottomStart,
            ) {
                if (coverUrl != null) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = label,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SoundBarWatermark(
    color: Color,
    modifier: Modifier = Modifier,
) {
    val barHeights = listOf(0.38f, 0.72f, 1.0f, 0.62f, 0.44f)

    Canvas(modifier = modifier) {
        val barCount = barHeights.size
        val spacing = size.width * 0.08f
        val barWidth = (size.width - spacing * (barCount - 1)) / barCount
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

        barHeights.forEachIndexed { index, ratio ->
            val h = size.height * ratio
            val x = index * (barWidth + spacing)
            val y = (size.height - h) / 2f
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = corner,
            )
        }
    }
}
