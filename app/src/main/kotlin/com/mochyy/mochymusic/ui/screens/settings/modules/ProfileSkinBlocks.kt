package com.mochyy.mochymusic.ui.screens.settings.modules

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.importer.ImportProgress
import com.mochyy.mochymusic.modules.skin.PageBlock
import com.mochyy.mochymusic.ui.component.onChrome
import com.mochyy.mochymusic.ui.screens.library.LibraryImportBanner
import com.mochyy.mochymusic.ui.screens.library.showLibraryImportSheet
import com.mochyy.mochymusic.viewmodels.LibraryHomeViewModel
import com.mochyy.mochymusic.ui.screens.social.AlbumsCard
import com.mochyy.mochymusic.ui.screens.social.DownloadsCard
import com.mochyy.mochymusic.ui.screens.social.LikedSongsCard
import com.mochyy.mochymusic.ui.screens.social.LocalisedSoundtracksCard
import com.mochyy.mochymusic.ui.screens.social.MonthlyRecapBanner
import com.mochyy.mochymusic.ui.screens.social.PlaylistsCard
import com.mochyy.mochymusic.ui.screens.social.RecentlyPlayedCard
import com.mochyy.mochymusic.ui.screens.social.SongsCard
import com.mochyy.mochymusic.ui.theme.InterFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

/** Applies JSON-defined entrance animation, spatial transform, and optional drag-to-move for any PageBlock. */
@Composable
internal fun PageMotionWrapperBlock(
    block: PageBlock.MotionWrapper,
    page: PageContext,
    content: @Composable () -> Unit,
) {
    val enter = block.enter
    val transform = block.transform
    val density = LocalDensity.current
    val progress = remember(block.blockId) {
        Animatable(if (enter.type == "none") 1f else 0f)
    }

    LaunchedEffect(block.blockId, enter) {
        if (enter.type == "none") {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        if (enter.delayMs > 0) delay(enter.delayMs.toLong())
        when (enter.type) {
            "spring" -> progress.animateTo(
                1f,
                animationSpec = spring(dampingRatio = enter.dampingRatio, stiffness = enter.stiffness),
            )
            else -> {
                val easing = when (enter.easing) {
                    "linear" -> LinearEasing
                    "bounce" -> FastOutSlowInEasing
                    else -> FastOutSlowInEasing
                }
                progress.animateTo(1f, animationSpec = tween(enter.durationMs, easing = easing))
            }
        }
    }

    val savedX = page.entry.values["drag_${block.blockId}_x"]?.toFloatOrNull() ?: 0f
    val savedY = page.entry.values["drag_${block.blockId}_y"]?.toFloatOrNull() ?: 0f
    var dragX by remember(block.blockId, savedX) { mutableFloatStateOf(savedX) }
    var dragY by remember(block.blockId, savedY) { mutableFloatStateOf(savedY) }

    val dragMod = if (transform.movable) {
        Modifier.pointerInput(block.blockId) {
            detectDragGestures(
                onDragEnd = {
                    page.onField(page.entry.id, "drag_${block.blockId}_x", dragX.toString())
                    page.onField(page.entry.id, "drag_${block.blockId}_y", dragY.toString())
                },
            ) { change, dragAmount ->
                change.consume()
                dragX += dragAmount.x
                dragY += dragAmount.y
            }
        }
    } else Modifier

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(dragMod)
            .graphicsLayer {
                val p = progress.value
                val baseX = with(density) { transform.offsetX.dp.toPx() } + dragX
                val baseY = with(density) { transform.offsetY.dp.toPx() } + dragY
                val slideOffset = when (enter.type) {
                    "slide_up" -> (1f - p) * with(density) { 28.dp.toPx() }
                    "slide_left" -> (1f - p) * with(density) { 36.dp.toPx() }
                    "slide_right" -> -(1f - p) * with(density) { 36.dp.toPx() }
                    else -> 0f
                }
                translationX = baseX + if (enter.type == "slide_left" || enter.type == "slide_right") slideOffset else 0f
                translationY = baseY + if (enter.type == "slide_up") slideOffset else 0f
                val enterScale = if (enter.type == "scale" || enter.type == "spring") 0.92f + 0.08f * p else 1f
                scaleX = transform.scale * enterScale
                scaleY = transform.scale * enterScale
                rotationZ = transform.rotationZ
                alpha = transform.alpha * p
            },
    ) {
        content()
    }
}

@Composable
internal fun PageProfileHeroBlock(
    block: PageBlock.ProfileHero,
    page: PageContext,
) {
    val profile = page.subject.profile ?: return
    val accent = block.accent?.onChrome(MaterialTheme.colorScheme.primary, page.entry.values)
        ?: MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(block.corner)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(block.height)
            .clip(shape)
            .background(Color(0xFF0E1118)),
    ) {
        if (block.showBanner && !profile.bannerUrl.isNullOrBlank()) {
            AsyncImage(
                model = profile.bannerUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(accent.copy(alpha = 0.45f), Color(0xFF1E293B), Color(0xFF09090D)),
                        ),
                    ),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to Color.Black.copy(alpha = 0.42f),
                        1f to Color.Black.copy(alpha = 0.92f),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            if (block.showAvatar) {
                AsyncImage(
                    model = profile.avatarUrl,
                    contentDescription = profile.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                        .background(Color(0xFF1E293B)),
                )
                Spacer(Modifier.height(10.dp))
            }
            Text(
                text = profile.displayName,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 28.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (profile.username.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (block.showLockIcon) {
                        Icon(
                            imageVector = if (profile.isPrivate) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = if (profile.isPrivate) Color(0xFFFCD34D) else Color(0xFF6EE7B7),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = "@${profile.username}",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = profile.bio,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (block.showFeaturedPill && !profile.featuredTitle.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    if (!profile.featuredCover.isNullOrBlank()) {
                        AsyncImage(
                            model = profile.featuredCover,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(20.dp).clip(CircleShape),
                        )
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                    Text(
                        text = "${profile.featuredLabel ?: "Anthem"}: ${profile.featuredTitle}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun PageProfileStatsPillsBlock(
    block: PageBlock.ProfileStatsPills,
    page: PageContext,
) {
    val profile = page.subject.profile ?: return
    val shape = RoundedCornerShape(block.corner)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
                    .clickable { page.navController.navigate("library/artists?tab=following") }
                    .padding(horizontal = 13.dp, vertical = 6.dp),
            ) {
                Text("${profile.followingCount} Following", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
                    .clickable { page.navController.navigate("library/artists?tab=followers") }
                    .padding(horizontal = 13.dp, vertical = 6.dp),
            ) {
                Text("${profile.followerCount} Followers", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            if (block.showVisibility) {
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = profile.visibility.uppercase(),
                        color = if (profile.isPrivate) Color(0xFFFCD34D) else Color(0xFF6EE7B7),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        if (block.showDivider) {
            HorizontalDivider(
                thickness = 0.8.dp,
                color = Color.White.copy(alpha = 0.10f),
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

@Composable
internal fun PageProfileCarouselBlock(
    block: PageBlock.ProfileCarousel,
    page: PageContext,
) {
    val menuState = com.mochyy.mochymusic.ui.component.LocalMenuState.current
    val libVm: LibraryHomeViewModel = hiltViewModel()
    val importProgress by libVm.importProgress.collectAsState()
    val items = block.items
    val motion = block.carouselMotion
    val pagerState = rememberPagerState(initialPage = 1500, pageCount = { 3000 })

    LaunchedEffect(motion) {
        if (!motion.autoScroll || items.size <= 1) return@LaunchedEffect
        val step = if (motion.direction == "right") -1 else 1
        while (true) {
            delay(motion.intervalMs.toLong())
            if (pagerState.isScrollInProgress) {
                snapshotFlow { pagerState.isScrollInProgress }.first { !it }
                continue
            }
            pagerState.animateScrollToPage(
                page = pagerState.currentPage + step,
                animationSpec = tween(durationMillis = motion.scrollDurationMs, easing = FastOutSlowInEasing),
            )
        }
    }

    val today = remember { LocalDate.now() }
    val monthName = remember(today) { today.month.getDisplayName(JavaTextStyle.FULL, Locale.getDefault()) }
    val monthNumber = remember(today) { today.monthValue.toString().padStart(2, '0') }

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            key = { it },
            contentPadding = PaddingValues(horizontal = 0.dp),
            pageSpacing = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(block.height),
        ) { rawPage ->
            when (items[(rawPage % items.size + items.size) % items.size]) {
                "import" -> LibraryImportBanner(
                    progress = importProgress,
                    onOpenSheet = { menuState.showLibraryImportSheet() },
                    onOpenProgress = { page.navController.navigate("import_progress") },
                    modifier = Modifier.fillMaxSize(),
                )
                "recap" -> MonthlyRecapBanner(
                    label = "Monthly Recap",
                    monthName = monthName,
                    monthNumber = monthNumber,
                    modifier = Modifier.fillMaxSize(),
                    onClick = { page.navController.navigate("stats") },
                )
                else -> LocalisedSoundtracksCard(
                    modifier = Modifier.fillMaxSize(),
                    onCardClick = { page.navController.navigate("localised_soundtrack") },
                )
            }
        }
        if (items.size > 1) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            ) {
                val activeIndex = (pagerState.currentPage % items.size + items.size) % items.size
                repeat(items.size) { idx ->
                    val active = activeIndex == idx
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(if (active) 16.dp else 5.dp)
                            .clip(CircleShape)
                            .background(if (active) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.25f)),
                    )
                }
            }
        }
    }
}

@Composable
internal fun PageProfileBentoGridBlock(
    block: PageBlock.ProfileBentoGrid,
    page: PageContext,
) {
    val profile = page.subject.profile ?: return
    val rows = remember(block.cards, block.columns) { block.cards.chunked(block.columns) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        rows.forEach { rowCards ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                rowCards.forEach { key ->
                    Box(modifier = Modifier.weight(1f)) {
                        when (key) {
                            "liked" -> LikedSongsCard(
                                likedCount = profile.likedCount,
                                title = stringResource(R.string.liked),
                                onClick = { page.navController.navigate("auto_playlist/liked") },
                            )
                            "downloads" -> DownloadsCard(
                                downloadCount = profile.downloadedCount,
                                onClick = { page.navController.navigate("auto_playlist/downloaded") },
                            )
                            "playlists" -> PlaylistsCard(
                                playlistCount = profile.playlistCount,
                                onClick = { page.navController.navigate("library/playlists") },
                            )
                            "albums" -> AlbumsCard(
                                albumCount = profile.albumCount,
                                onClick = { page.navController.navigate("library/albums") },
                            )
                            "songs" -> SongsCard(
                                songCount = profile.likedCount,
                                onClick = { page.navController.navigate("library/songs") },
                            )
                            "recent" -> RecentlyPlayedCard(
                                onClick = { page.navController.navigate("history") },
                            )
                        }
                    }
                }
                repeat(block.columns - rowCards.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun PageProfileButtonBlock(
    block: PageBlock.ProfileButton,
    page: PageContext,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val menuState = com.mochyy.mochymusic.ui.component.LocalMenuState.current
    val profile = page.subject.profile
    val accent = block.colors.firstOrNull()?.onChrome(MaterialTheme.colorScheme.primary, page.entry.values)
        ?: MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(block.corner)
    val label = block.text?.let { page.subject.fill(it, page.entry.values) } ?: when (block.action) {
        "edit" -> "Edit Profile"
        "follow" -> "Follow"
        "anthem" -> profile?.featuredTitle?.let { "${profile.featuredLabel ?: "Anthem"}: $it" } ?: "Profile Anthem"
        "followers" -> "${profile?.followerCount ?: 0} Followers"
        "following" -> "${profile?.followingCount ?: 0} Following"
        "soundtracks" -> "Localised Soundtracks"
        "recap" -> "Monthly Recap"
        "import" -> "Import Music"
        "settings" -> "Settings"
        "search" -> "Search"
        "liked" -> "Liked (${profile?.likedCount ?: 0})"
        "downloads" -> "Downloads (${profile?.downloadedCount ?: 0})"
        "playlists" -> "Playlists (${profile?.playlistCount ?: 0})"
        "albums" -> "Albums (${profile?.albumCount ?: 0})"
        "songs" -> "Songs"
        "history" -> "Recently Played"
        else -> block.action.replaceFirstChar { it.uppercase() }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(shape)
            .background(if (block.filled) accent.copy(alpha = 0.22f) else Color.Transparent)
            .border(1.dp, if (block.filled) accent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.22f), shape)
            .clickable {
                when (block.action) {
                    "followers" -> page.navController.navigate("library/artists?tab=followers")
                    "following" -> page.navController.navigate("library/artists?tab=following")
                    "soundtracks" -> page.navController.navigate("localised_soundtrack")
                    "recap" -> page.navController.navigate("stats")
                    "import" -> menuState.showLibraryImportSheet()
                    "settings" -> page.navController.navigate("mochy_settings")
                    "search" -> page.navController.navigate("search_input")
                    "liked" -> page.navController.navigate("auto_playlist/liked")
                    "downloads" -> page.navController.navigate("auto_playlist/downloaded")
                    "playlists" -> page.navController.navigate("library/playlists")
                    "albums" -> page.navController.navigate("library/albums")
                    "songs" -> page.navController.navigate("library/songs")
                    "history" -> page.navController.navigate("history")
                    "x" -> profile?.xUrl?.takeIf { it.isNotBlank() }?.let { url ->
                        runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
                    }
                    "instagram" -> profile?.instagramUrl?.takeIf { it.isNotBlank() }?.let { url ->
                        runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
                    }
                    "github" -> profile?.username?.takeIf { it.isNotBlank() }?.let { user ->
                        runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/$user/prosperity-inbox"))) }
                    }
                    else -> page.onOriginal?.invoke()
                }
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun PageProfileCardBlock(
    block: PageBlock.ProfileCard,
    page: PageContext,
) {
    val profile = page.subject.profile ?: return
    val menuState = com.mochyy.mochymusic.ui.component.LocalMenuState.current
    val libVm: LibraryHomeViewModel = hiltViewModel()
    val importProgress by libVm.importProgress.collectAsState()
    val today = remember { LocalDate.now() }
    val monthName = remember(today) { today.month.getDisplayName(JavaTextStyle.FULL, Locale.getDefault()) }
    val monthNumber = remember(today) { today.monthValue.toString().padStart(2, '0') }

    Box(modifier = Modifier.fillMaxWidth()) {
        when (block.card) {
            "liked" -> LikedSongsCard(
                likedCount = profile.likedCount,
                title = block.title ?: stringResource(R.string.liked),
                onClick = { page.navController.navigate("auto_playlist/liked") },
            )
            "downloads" -> DownloadsCard(
                downloadCount = profile.downloadedCount,
                onClick = { page.navController.navigate("auto_playlist/downloaded") },
            )
            "playlists" -> PlaylistsCard(
                title = block.title ?: stringResource(R.string.playlists),
                playlistCount = profile.playlistCount,
                onClick = { page.navController.navigate("library/playlists") },
            )
            "albums" -> AlbumsCard(
                title = block.title ?: stringResource(R.string.albums),
                albumCount = profile.albumCount,
                onClick = { page.navController.navigate("library/albums") },
            )
            "songs" -> SongsCard(
                songCount = profile.likedCount,
                title = block.title ?: stringResource(R.string.songs),
                onClick = { page.navController.navigate("library/songs") },
            )
            "recent" -> RecentlyPlayedCard(
                onClick = { page.navController.navigate("history") },
            )
            "import" -> LibraryImportBanner(
                progress = importProgress,
                onOpenSheet = { menuState.showLibraryImportSheet() },
                onOpenProgress = { page.navController.navigate("import_progress") },
                modifier = Modifier.fillMaxWidth().height(block.height),
            )
            "recap" -> MonthlyRecapBanner(
                label = block.title ?: "Monthly Recap",
                monthName = monthName,
                monthNumber = monthNumber,
                modifier = Modifier.fillMaxWidth().height(block.height),
                onClick = { page.navController.navigate("stats") },
            )
            "soundtracks" -> LocalisedSoundtracksCard(
                modifier = Modifier.fillMaxWidth().height(block.height),
                onCardClick = { page.navController.navigate("localised_soundtrack") },
            )
        }
    }
}
