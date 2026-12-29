package com.mochyy.mochymusic.ui.screens.social

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.roundToInt
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.LocalAppContentObscured
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.backend.CatalogBackend
import com.mochyy.mochymusic.db.entities.Song
import com.mochyy.mochymusic.lyrics.LyricsUtils
import com.mochyy.mochymusic.module.catalog.SearchFilter
import com.mochyy.mochymusic.module.catalog.SongItem
import com.mochyy.mochymusic.social.SocialCommunityFeaturedItem
import com.mochyy.mochymusic.social.SocialFeaturedLyricLine
import com.mochyy.mochymusic.social.SocialFeaturedSong
import com.mochyy.mochymusic.social.SocialFeaturedWord
import com.mochyy.mochymusic.social.SocialProfile
import com.mochyy.mochymusic.ui.player.menu.MenuRowSurface
import com.mochyy.mochymusic.ui.theme.CircleShape
import com.mochyy.mochymusic.ui.theme.RoundedCornerShape
import com.mochyy.mochymusic.viewmodels.GitHubSocialViewModel
import com.mochyy.mochymusic.viewmodels.HomeViewModel
import com.mochyy.mochymusic.viewmodels.LibraryHomeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

private val FeaturedLabels = listOf(
    "Profile Anthem",
    "My Vibe",
    "Signature Track",
    "On Repeat",
    "Pinned Track",
    "Soundbite",
)

private data class FeaturedCandidate(
    val id: String,
    val title: String,
    val artist: String,
    val durationSec: Int,
    val thumbnailUrl: String?,
)

private fun Song.toCandidate() = FeaturedCandidate(
    id = id,
    title = song.title,
    artist = artists.joinToString(", ") { it.name }.ifBlank { "Unknown" },
    durationSec = song.duration.coerceAtLeast(30),
    thumbnailUrl = song.thumbnailUrl,
)

private fun SongItem.toCandidate() = FeaturedCandidate(
    id = id,
    title = title,
    artist = artists.joinToString(", ") { it.name }.ifBlank { "Unknown" },
    durationSec = (duration ?: 180).coerceAtLeast(30),
    thumbnailUrl = thumbnail,
)

private fun extractClipLyrics(
    rawLyrics: String?,
    startSec: Int,
    durationSec: Int = 30,
): List<SocialFeaturedLyricLine> {
    if (rawLyrics.isNullOrBlank()) return emptyList()
    val startMs = startSec * 1000L
    val endMs = startMs + durationSec * 1000L
    val entries = runCatching { LyricsUtils.parseLyricsCached(rawLyrics) }.getOrNull().orEmpty()
        .filter { it.text.isNotBlank() }
    if (entries.isEmpty()) return emptyList()

    // Include the line already active at startMs (if within 6s before startMs) so opening words aren't skipped
    val activeAtStart = entries.lastOrNull { it.time < startMs && (startMs - it.time) <= 6000L }
    val inRange = entries.filter { it.time in startMs..endMs }
    val combined = listOfNotNull(activeAtStart) + inRange

    return combined.map { entry ->
        SocialFeaturedLyricLine(
            offsetMs = (entry.time - startMs).coerceAtLeast(0L),
            text = entry.text,
            words = entry.words.orEmpty().map { w ->
                SocialFeaturedWord(
                    text = w.text,
                    startOffsetMs = ((w.startTime * 1000.0).toLong() - startMs).coerceAtLeast(0L),
                    endOffsetMs = ((w.endTime * 1000.0).toLong() - startMs).coerceAtLeast(0L),
                )
            },
        )
    }
}

@Composable
internal fun FeaturedSongSheetContent(
    activeProfile: SocialProfile,
    viewModel: GitHubSocialViewModel,
    onDismiss: () -> Unit,
    readOnly: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetUi by viewModel.ui.collectAsState()
    val playerConnection = LocalPlayerConnection.current
    val existing = activeProfile.featuredSong

    // Isolated sheet-only ExoPlayer: never alters main MusicService queue; releases immediately when sheet closes.
    val previewPlayer = remember { ExoPlayer.Builder(context).build() }
    var activePreviewId by remember { mutableStateOf<String?>(null) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var isPreviewBuffering by remember { mutableStateOf(false) }
    var previewPosMs by remember { mutableLongStateOf(0L) }
    var previewDurationMs by remember { mutableLongStateOf(0L) }
    var loopStartSec by remember { mutableIntStateOf(existing?.startSec ?: 0) }
    var loopDurationSec by remember { mutableIntStateOf(30) }

    DisposableEffect(previewPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                isPreviewPlaying = isPlaying
            }

            override fun onPlaybackStateChanged(state: Int) {
                isPreviewBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY && previewPlayer.duration > 0L) {
                    previewDurationMs = previewPlayer.duration
                }
            }
        }
        previewPlayer.addListener(listener)
        onDispose {
            previewPlayer.removeListener(listener)
            previewPlayer.release()
        }
    }

    LaunchedEffect(previewPlayer, activePreviewId, loopStartSec, loopDurationSec) {
        while (activePreviewId != null) {
            val pos = previewPlayer.currentPosition
            previewPosMs = pos
            if (previewPlayer.duration > 0L) {
                previewDurationMs = previewPlayer.duration
            }
            val endMs = (loopStartSec + loopDurationSec) * 1000L
            if (previewPlayer.isPlaying && pos >= endMs) {
                previewPlayer.seekTo(loopStartSec * 1000L)
            }
            delay(80L)
        }
    }

    fun playInSheet(songId: String, startSec: Int, durationSec: Int = 30) {
        loopStartSec = startSec
        loopDurationSec = durationSec
        if (activePreviewId == songId && previewPlayer.playbackState != Player.STATE_IDLE) {
            previewPlayer.seekTo(startSec * 1000L)
            previewPlayer.play()
            return
        }
        activePreviewId = songId
        isPreviewBuffering = true
        scope.launch {
            if (playerConnection?.player?.isPlaying == true) {
                playerConnection.player.pause()
            }
            val url = playerConnection?.service?.getStreamUrl(songId)
                ?: CatalogBackend.resolveAudioStream(
                    videoId = songId,
                    quality = "HIGH",
                    networkMetered = false,
                ).getOrNull()?.streamUrl
            if (url != null && activePreviewId == songId) {
                previewPlayer.setMediaItem(MediaItem.fromUri(url))
                previewPlayer.prepare()
                previewPlayer.seekTo(startSec * 1000L)
                previewPlayer.playWhenReady = true
            } else {
                isPreviewBuffering = false
            }
        }
    }

    fun togglePreview(songId: String, startSec: Int) {
        if (activePreviewId == songId) {
            if (previewPlayer.isPlaying) previewPlayer.pause() else previewPlayer.play()
        } else {
            playInSheet(songId, startSec)
        }
    }

    // 0 = Overview (when song exists), 1 = Picker, 2 = Waveform Trimmer
    var mode by remember(existing?.id) { mutableIntStateOf(if (existing != null) 0 else 1) }
    var selectedLabel by remember(existing?.label) {
        mutableStateOf(existing?.label?.takeIf { it.isNotBlank() } ?: FeaturedLabels.first())
    }
    var trimTarget by remember { mutableStateOf<FeaturedCandidate?>(null) }
    var trimStartSec by remember { mutableIntStateOf(existing?.startSec ?: 0) }
    var showConfirmRemove by remember { mutableStateOf(false) }

    // Auto-play inside sheet slightly after open animation so sheet transition stays butter-smooth
    LaunchedEffect(existing?.id, mode) {
        if (mode == 0 && existing != null && activePreviewId != existing.id) {
            delay(180L)
            playInSheet(existing.id, existing.startSec, existing.durationSec.coerceAtLeast(30))
        }
    }

    if (showConfirmRemove && existing != null) {
        Dialog(onDismissRequest = { showConfirmRemove = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF181C28))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Remove ${existing.label}?",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                )
                Text(
                    text = "\"${existing.title}\" will be removed from your profile on GitHub.",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 13.sp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = { showConfirmRemove = false }) {
                        Text("Cancel", color = Color.White.copy(alpha = 0.75f))
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            showConfirmRemove = false
                            viewModel.saveFeaturedSong(null)
                            onDismiss()
                        },
                    ) {
                        Text("Remove", color = Color(0xFFFB7185), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .animateContentSize(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)),
    ) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                (fadeIn(tween(200, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(160, easing = FastOutSlowInEasing)))
                    .using(SizeTransform(clip = false))
            },
            label = "featuredSheetMode",
        ) { currentMode ->
            when (currentMode) {
                0 if existing != null -> {
                    val localRawLyrics by viewModel.savedLyricsFor(existing.id).collectAsState(initial = null)
                    val displayLyrics = remember(existing.clipLyrics, localRawLyrics, existing.startSec) {
                        if (existing.clipLyrics.isNotEmpty()) existing.clipLyrics
                        else extractClipLyrics(localRawLyrics, existing.startSec, existing.durationSec.coerceAtLeast(30))
                    }
                    LaunchedEffect(Unit) { viewModel.refreshCommunityFeatured() }

                    val clipOffsetMs = (previewPosMs - existing.startSec * 1000L).coerceAtLeast(0L)
                    val clipProgress = (clipOffsetMs.toFloat() / (existing.durationSec.coerceAtLeast(1) * 1000f)).coerceIn(0f, 1f)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = existing.label,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        )

                        // Selected Song Card with Play/Pause + Live Clip Progress
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MenuRowSurface)
                                .clickable { togglePreview(existing.id, existing.startSec) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AsyncImage(
                                    model = existing.thumbnailUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = existing.title,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = existing.artist,
                                        color = Color.White.copy(alpha = 0.68f),
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isPreviewBuffering && activePreviewId == existing.id) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.Black,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (isPreviewPlaying && activePreviewId == existing.id) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = "Play/Pause",
                                            tint = Color.Black,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                            LinearProgressIndicator(
                                progress = { clipProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.5.dp),
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.12f),
                            )
                        }

                        // Single Active Synced Lyric Line (only shown if saved lyrics exist for this 30s range)
                        if (displayLyrics.isNotEmpty()) {
                            SingleActiveLyricLine(
                                lines = displayLyrics,
                                clipOffsetMs = clipOffsetMs,
                            )
                        }

                        // Edit & Remove Pills (owner only)
                        if (!readOnly) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .clickable { mode = 1 }
                                        .padding(vertical = 11.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Edit", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(Color(0xFF3E1820))
                                        .border(1.dp, Color(0xFFFB7185).copy(alpha = 0.35f), CircleShape)
                                        .clickable { showConfirmRemove = true }
                                        .padding(vertical = 11.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Color(0xFFFB7185), modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Remove", color = Color(0xFFFB7185), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }

                        // Community Circular Right-to-Left Marquee
                        if (sheetUi.communityFeatured.isNotEmpty()) {
                            Text(
                                text = "Community Vibes",
                                color = Color.White.copy(alpha = 0.65f),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                            )
                            CommunityFeaturedMarquee(
                                items = sheetUi.communityFeatured,
                                onUserClick = { item ->
                                    viewModel.openUserProfile(item.username)
                                    onDismiss()
                                },
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }

                2 if trimTarget != null -> {
                    val rawTarget = trimTarget!!
                    val effectiveDurationSec = if (activePreviewId == rawTarget.id && previewDurationMs > 30_000L) {
                        (previewDurationMs / 1000L).toInt()
                    } else {
                        rawTarget.durationSec
                    }
                    val target = rawTarget.copy(durationSec = effectiveDurationSec)
                    val maxStart = (target.durationSec - 30).coerceAtLeast(0)
                    val trimClipProgress = if (activePreviewId == target.id) {
                        ((previewPosMs - loopStartSec * 1000L).coerceAtLeast(0L) / 30_000f).coerceIn(0f, 1f)
                    } else 0f

                    WaveformTrimmerContent(
                        candidate = target,
                        startSec = trimStartSec.coerceIn(0, maxStart),
                        clipProgress = trimClipProgress,
                        selectedLabel = selectedLabel,
                        onSelectLabel = { selectedLabel = it },
                        busy = sheetUi.busy,
                        onStartSecChange = { sec -> trimStartSec = sec },
                        onSeekPreview = { sec -> playInSheet(target.id, sec) },
                        onBack = { mode = 1 },
                        onConfirm = {
                            scope.launch {
                                val rawLyrics = viewModel.savedLyricsFor(target.id).firstOrNull()
                                val clipped = extractClipLyrics(rawLyrics, trimStartSec.coerceIn(0, maxStart), 30)
                                viewModel.saveFeaturedSong(
                                    SocialFeaturedSong(
                                        id = target.id,
                                        title = target.title,
                                        artist = target.artist,
                                        thumbnailUrl = target.thumbnailUrl,
                                        startSec = trimStartSec.coerceIn(0, maxStart),
                                        durationSec = 30,
                                        label = selectedLabel,
                                        clipLyrics = clipped,
                                    )
                                )
                                onDismiss()
                            }
                        },
                    )
                }

                else -> {
                    val homeVm: HomeViewModel = hiltViewModel()
                    val libraryVm: LibraryHomeViewModel = hiltViewModel()

                    val userRecs by homeVm.userRecommendedSongs.collectAsState()
                    val quickPicks by homeVm.quickPicks.collectAsState()
                    val allTimeHits by homeVm.allTimeHits.collectAsState()
                    val localLiked by libraryVm.likedSongs.collectAsState()

                    // For You = only user's top recommendations
                    val forYouSongs = remember(userRecs, quickPicks) {
                        buildList {
                            addAll(userRecs.map { it.toCandidate() })
                            quickPicks.orEmpty().filterIsInstance<Song>().forEach { add(it.toCandidate()) }
                        }.distinctBy { it.id }.take(50)
                    }
                    val trendingSongs = remember(allTimeHits) {
                        allTimeHits.orEmpty().filterIsInstance<SongItem>().map { it.toCandidate() }.distinctBy { it.id }.take(50)
                    }
                    val likedCandidates = remember(localLiked) {
                        localLiked.map { it.toCandidate() }.distinctBy { it.id }
                    }

                    // 0 = For You, 1 = Trending, 2 = Liked
                    var activeTab by remember { mutableIntStateOf(if (forYouSongs.isNotEmpty()) 0 else 2) }
                    var query by remember { mutableStateOf("") }
                    var globalResults by remember { mutableStateOf<List<FeaturedCandidate>>(emptyList()) }
                    var searchingGlobal by remember { mutableStateOf(false) }

                    // Global YouTube Music song search when query is typed
                    LaunchedEffect(query) {
                        val q = query.trim()
                        if (q.length < 2) {
                            globalResults = emptyList()
                            searchingGlobal = false
                            return@LaunchedEffect
                        }
                        searchingGlobal = true
                        delay(320L)
                        val found = CatalogBackend.search(q, SearchFilter.FILTER_SONG)
                            .getOrNull()?.items.orEmpty()
                            .filterIsInstance<SongItem>()
                            .map { it.toCandidate() }
                            .distinctBy { it.id }
                        globalResults = found
                        searchingGlobal = false
                    }

                    val baseList = when (activeTab) {
                        0 -> forYouSongs
                        1 -> trendingSongs
                        else -> likedCandidates
                    }
                    val filtered = remember(baseList, query, globalResults) {
                        if (query.isBlank()) baseList
                        else {
                            val localMatches = baseList.filter {
                                it.title.contains(query, ignoreCase = true) || it.artist.contains(query, ignoreCase = true)
                            }
                            (localMatches + globalResults).distinctBy { it.id }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Choose a Song",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                            )
                            if (existing != null) {
                                TextButton(onClick = { mode = 0 }) { Text("Back") }
                            }
                        }

                        // Global Search input
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) {
                                    if (query.isEmpty()) {
                                        Text("Search any song globally...", color = Color.White.copy(alpha = 0.45f), fontSize = 13.sp)
                                    }
                                    BasicTextField(
                                        value = query,
                                        onValueChange = { query = it },
                                        singleLine = true,
                                        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                                        cursorBrush = SolidColor(Color.White),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                if (searchingGlobal) {
                                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.8.dp, color = Color.White)
                                }
                            }
                        }

                        // Tabs: For You | Trending | Liked
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("For You", "Trending", "Liked").forEachIndexed { index, title ->
                                val sel = activeTab == index
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (sel) Color(0xFF3B82F6) else MenuRowSurface)
                                        .clickable { activeTab = index }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                ) {
                                    Text(
                                        text = title,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.heightIn(min = 420.dp, max = 560.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(filtered, key = { "${activeTab}_${it.id}" }) { song ->
                                val isActiveRow = activePreviewId == song.id
                                val hookSec = when {
                                    song.durationSec >= 75 -> (song.durationSec * 0.30f).toInt()
                                    song.durationSec >= 40 -> 15
                                    else -> 0
                                }
                                val rowProgress = if (isActiveRow) {
                                    ((previewPosMs - loopStartSec * 1000L).coerceAtLeast(0L) / 30_000f).coerceIn(0f, 1f)
                                } else 0f

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MenuRowSurface)
                                        .clickable {
                                            if (isActiveRow) togglePreview(song.id, hookSec)
                                            else playInSheet(song.id, hookSec)
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            AsyncImage(
                                                model = song.thumbnailUrl,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.matchParentSize(),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .matchParentSize()
                                                    .background(Color.Black.copy(alpha = if (isActiveRow) 0.45f else 0.30f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (isActiveRow && isPreviewBuffering) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        strokeWidth = 2.dp,
                                                        color = Color.White,
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = if (isActiveRow && isPreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = song.title,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = song.artist,
                                                color = Color.White.copy(alpha = 0.6f),
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val safeHook = hookSec.coerceAtMost((song.durationSec - 30).coerceAtLeast(0))
                                                trimTarget = song
                                                trimStartSec = safeHook
                                                playInSheet(song.id, safeHook)
                                                mode = 2
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                contentDescription = "Trim clip",
                                                tint = Color.White,
                                            )
                                        }
                                    }
                                    if (isActiveRow) {
                                        LinearProgressIndicator(
                                            progress = { rowProgress },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(2.5.dp),
                                            color = Color(0xFF3B82F6),
                                            trackColor = Color.White.copy(alpha = 0.1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleActiveLyricLine(
    lines: List<SocialFeaturedLyricLine>,
    clipOffsetMs: Long,
) {
    val activeIdx = remember(lines, clipOffsetMs) {
        lines.indexOfLast { it.offsetMs <= clipOffsetMs }.coerceAtLeast(0)
    }
    val activeLine = lines.getOrNull(activeIdx) ?: return

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = activeIdx,
            transitionSpec = {
                (fadeIn(tween(180)) + slideInVertically { it / 3 }) togetherWith
                    (fadeOut(tween(140)) + slideOutVertically { -it / 3 })
            },
            label = "singleActiveLyric",
        ) { idx ->
            val line = lines.getOrNull(idx) ?: activeLine
            val startMs = line.offsetMs
            val endMs = lines.getOrNull(idx + 1)?.offsetMs ?: 30_000L

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds(),
            ) {
                val containerWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
                var textWidthPx by remember(idx) { mutableFloatStateOf(0f) }
                val overflow = (textWidthPx - containerWidthPx).coerceAtLeast(0f)

                val slidePx = if (overflow <= 0f) {
                    0f
                } else {
                    val dur = (endMs - startMs).coerceAtLeast(800L)
                    val rest = (dur * 0.14f).toLong().coerceAtMost(350L)
                    val span = (dur - rest * 2).coerceAtLeast(1L)
                    val through = ((clipOffsetMs - startMs - rest).toFloat() / span).coerceIn(0f, 1f)
                    overflow * through * through * (3f - 2f * through)
                }

                val textMod = Modifier
                    .align(if (overflow > 0f) Alignment.CenterStart else Alignment.Center)
                    .wrapContentWidth(unbounded = true)
                    .graphicsLayer { translationX = -slidePx }

                if (line.words.isNotEmpty()) {
                    val styled = buildAnnotatedString {
                        line.words.forEachIndexed { wIdx, word ->
                            val sung = clipOffsetMs >= word.startOffsetMs
                            withStyle(
                                SpanStyle(
                                    color = if (sung) Color.White else Color.White.copy(alpha = 0.45f),
                                    fontWeight = if (sung) FontWeight.Bold else FontWeight.Medium,
                                ),
                            ) {
                                append(word.text)
                            }
                            if (wIdx < line.words.lastIndex && !word.text.endsWith(" ")) {
                                append(" ")
                            }
                        }
                    }
                    Text(
                        text = styled,
                        fontSize = 14.sp,
                        maxLines = 1,
                        softWrap = false,
                        onTextLayout = { textWidthPx = it.size.width.toFloat() },
                        modifier = textMod,
                    )
                } else {
                    Text(
                        text = line.text,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        softWrap = false,
                        onTextLayout = { textWidthPx = it.size.width.toFloat() },
                        modifier = textMod,
                    )
                }
            }
        }
    }
}

@Composable
private fun WaveformTrimmerContent(
    candidate: FeaturedCandidate,
    startSec: Int,
    clipProgress: Float,
    selectedLabel: String,
    onSelectLabel: (String) -> Unit,
    busy: Boolean,
    onStartSecChange: (Int) -> Unit,
    onSeekPreview: (Int) -> Unit,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
) {
    val maxStart = (candidate.durationSec - 30).coerceAtLeast(0)
    val totalBars = (candidate.durationSec / 2).coerceIn(45, 160)
    val barHeights = remember(candidate.id, totalBars) {
        List(totalBars) { idx -> if (idx % 2 == 0) 14.dp else 32.dp }
    }
    // Start scrolled directly to the hook step in the fixed center selection box
    val initialHookIdx = remember(candidate.id) {
        if (maxStart <= 0) 0
        else ((startSec.toFloat() / maxStart) * (totalBars - 1)).roundToInt().coerceIn(0, totalBars - 1)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialHookIdx)
    val tagListState = rememberLazyListState()

    // Derive startSec from the bar currently under the fixed center selection box
    LaunchedEffect(listState, maxStart, totalBars) {
        snapshotFlow {
            val info = listState.layoutInfo
            val centerPx = (info.viewportStartOffset + info.viewportEndOffset) / 2f
            val centerItem = info.visibleItemsInfo.minByOrNull { item ->
                kotlin.math.abs((item.offset + item.size / 2f) - centerPx)
            }
            (centerItem?.index ?: initialHookIdx) to listState.isScrollInProgress
        }
            .distinctUntilChanged()
            .collect { (centerIdx, scrolling) ->
                val sec = if (totalBars <= 1) 0 else (centerIdx * maxStart) / (totalBars - 1).coerceAtLeast(1)
                val clamped = sec.coerceIn(0, maxStart)
                onStartSecChange(clamped)
                if (!scrolling) {
                    onSeekPreview(clamped)
                }
            }
    }

    // Scroll tag list to keep the selected label naturally visible (without forcing it to position 0)
    LaunchedEffect(Unit) {
        val idx = FeaturedLabels.indexOf(selectedLabel).coerceAtLeast(0)
        val visible = tagListState.layoutInfo.visibleItemsInfo.map { it.index }
        if (idx !in visible && idx > 0) {
            tagListState.animateScrollToItem((idx - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Top bar: only Back and Confirm
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = "${startSec}s – ${startSec + 30}s",
                color = Color(0xFF38BDF8),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
            Button(
                onClick = onConfirm,
                enabled = !busy,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = "Confirm", modifier = Modifier.size(18.dp))
            }
        }

        // 6 Label Selector Chips on Trim screen (default one selected, smart scroll)
        LazyRow(
            state = tagListState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(FeaturedLabels) { label ->
                val isSel = label == selectedLabel
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isSel) Color.White else Color.White.copy(alpha = 0.1f))
                        .clickable { onSelectLabel(label) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = label,
                        color = if (isSel) Color.Black else Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        // Song summary
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = candidate.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(candidate.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(candidate.artist, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Scrollable full-duration bars underneath a fixed center selection box
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            val boxWidthDp = 130.dp
            val sidePad = ((maxWidth - boxWidthDp) / 2).coerceAtLeast(16.dp)
            val density = LocalDensity.current
            val boxHalfPx = with(density) { (boxWidthDp / 2).toPx() }
            val boxWidthPx = boxHalfPx * 2f

            val visibleBarCenters by remember {
                derivedStateOf {
                    val info = listState.layoutInfo
                    val centerPx = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                    val leftEdge = centerPx - boxHalfPx
                    val rightEdge = centerPx + boxHalfPx
                    Triple(leftEdge, rightEdge, info.visibleItemsInfo.associate { it.index to (it.offset + it.size / 2f) })
                }
            }

            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = sidePad),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(totalBars) { i ->
                    val (leftEdge, rightEdge, centersMap) = visibleBarCenters
                    val barCenter = centersMap[i]
                    val inBox = barCenter != null && barCenter in leftEdge..rightEdge
                    val rel = if (inBox && barCenter != null) ((barCenter - leftEdge) / boxWidthPx).coerceIn(0f, 1f) else 1f
                    val isColored = inBox && rel <= clipProgress
                    val barColor = when {
                        isColored -> Color(0xFF38BDF8)
                        inBox -> Color.White.copy(alpha = 0.85f)
                        else -> Color.White.copy(alpha = 0.35f)
                    }
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(barHeights[i])
                            .clip(CircleShape)
                            .background(barColor),
                    )
                }
            }
            // Fixed center selection box
            Box(
                modifier = Modifier
                    .width(boxWidthDp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(2.dp, Color.White, RoundedCornerShape(14.dp)),
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun CommunityFeaturedMarquee(
    items: List<SocialCommunityFeaturedItem>,
    onUserClick: (SocialCommunityFeaturedItem) -> Unit,
) {
    val itemWidth = 100.dp
    val gap = 12.dp
    val setWidth = (itemWidth + gap) * items.size
    val setPx = with(LocalDensity.current) { setWidth.toPx() }.coerceAtLeast(1f)
    val obscured = LocalAppContentObscured.current
    val travel = if (obscured.value) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "communityFeaturedMarquee").animateFloat(
            initialValue = 0f,
            targetValue = setPx,
            animationSpec = infiniteRepeatable(tween(items.size * 2600, easing = LinearEasing)),
            label = "communityFeaturedTravel",
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds(),
    ) {
        Row(
            modifier = Modifier.graphicsLayer { translationX = -travel.value },
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            val doubled = items + items
            doubled.forEach { item ->
                Column(
                    modifier = Modifier
                        .width(itemWidth)
                        .clickable { onUserClick(item) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(modifier = Modifier.size(66.dp)) {
                        AsyncImage(
                            model = item.song.thumbnailUrl,
                            contentDescription = item.song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1E293B)),
                        )
                        AsyncImage(
                            model = item.userAvatarUrl,
                            contentDescription = item.username,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .border(2.dp, Color(0xFF141824), CircleShape)
                                .background(Color(0xFF0F172A)),
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = item.song.title,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = item.song.artist,
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "@${item.username}",
                        color = Color(0xFF60A5FA),
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
