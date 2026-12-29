package com.mochyy.mochymusic.ui.screens

import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.LocalSyncUtils
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.backend.CatalogBackend
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.db.entities.ArtistEntity
import com.mochyy.mochymusic.db.entities.SongEntity
import com.mochyy.mochymusic.models.toMediaMetadata
import com.mochyy.mochymusic.module.catalog.ArtistPage
import com.mochyy.mochymusic.module.catalog.BackendAudioStream
import com.mochyy.mochymusic.module.catalog.CanvasArtwork
import com.mochyy.mochymusic.module.catalog.SearchFilter
import com.mochyy.mochymusic.module.catalog.SongItem
import com.mochyy.mochymusic.module.catalog.WatchEndpoint
import com.mochyy.mochymusic.playback.queues.YouTubeQueue
import com.mochyy.mochymusic.ui.player.CanvasArtworkPlayer
import com.mochyy.mochymusic.ui.player.findCanvas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(UnstableApi::class)
private object DiscoverAudioCache {
    @Volatile
    private var cache: SimpleCache? = null

    fun get(context: Context): SimpleCache =
        cache ?: synchronized(this) {
            cache ?: SimpleCache(
                File(context.cacheDir, "discover_audio_cache"),
                LeastRecentlyUsedCacheEvictor(80L * 1024L * 1024L),
                StandaloneDatabaseProvider(context.applicationContext),
            ).also { cache = it }
        }
}

@Composable
fun DiscoverReelsScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val syncUtils = LocalSyncUtils.current
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()

    var tracks by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var refreshNonce by remember { mutableIntStateOf(0) }
    val seenIds = remember { mutableSetOf<String>() }

    // Pause main player while Discover hook audio is active
    LaunchedEffect(playerConnection) {
        playerConnection?.player?.pause()
    }

    LaunchedEffect(refreshNonce) {
        isLoading = true
        val activeSongId = playerConnection?.mediaMetadata?.value?.id
        val batch = withContext(Dispatchers.IO) {
            fetchDiscoverBatch(
                database = database,
                activeSongId = activeSongId,
                existingTracks = emptyList(),
                blockedIds = seenIds,
            )
        }
        tracks = batch
        isLoading = false
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        if (isLoading && tracks.isEmpty()) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp).align(Alignment.Center),
            )
        } else if (tracks.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("No tracks found", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Tap to retry",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { refreshNonce += 1 }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { tracks.size })

            LaunchedEffect(pagerState, tracks.size) {
                snapshotFlow { pagerState.currentPage }.collect { page ->
                    tracks.getOrNull(page)?.id?.let { seenIds.add(it) }
                    if (page >= tracks.size - 4 && !isLoadingMore) {
                        isLoadingMore = true
                        scope.launch {
                            val activeSongId = playerConnection?.mediaMetadata?.value?.id
                            val more = withContext(Dispatchers.IO) {
                                fetchDiscoverBatch(
                                    database = database,
                                    activeSongId = activeSongId,
                                    existingTracks = tracks,
                                    blockedIds = seenIds,
                                )
                            }
                            if (more.isNotEmpty()) {
                                tracks = (tracks + more).distinctBy { it.id }
                            }
                            isLoadingMore = false
                        }
                    }
                }
            }

            LaunchedEffect(refreshNonce) {
                if (refreshNonce > 0 && pagerState.currentPage != 0) {
                    pagerState.scrollToPage(0)
                }
            }

            VerticalPager(
                state = pagerState,
                beyondViewportPageCount = 2,
                key = { idx -> tracks.getOrNull(idx)?.id ?: idx },
                modifier = Modifier.fillMaxSize().background(Color.Black),
            ) { page ->
                val song = tracks[page]
                val isCurrentPage = page == pagerState.currentPage
                val isNearUpcoming = page in pagerState.currentPage..(pagerState.currentPage + 2)
                val primaryRef = song.artists.firstOrNull()
                val artistName = primaryRef?.name?.ifBlank { null }
                    ?: song.artists.joinToString(", ") { it.name }.ifBlank { "Artist" }

                var resolvedStream by remember(song.id) { mutableStateOf<BackendAudioStream?>(null) }
                var canvasArtwork by remember(song.id) { mutableStateOf<CanvasArtwork?>(null) }
                var resolvedArtistPage by remember(song.id) { mutableStateOf<ArtistPage?>(null) }
                var resolvedArtistId by remember(song.id) { mutableStateOf(primaryRef?.id.orEmpty()) }

                LaunchedEffect(song.id, isNearUpcoming) {
                    if (!isNearUpcoming) return@LaunchedEffect
                    if (resolvedStream == null) {
                        resolvedStream = withContext(Dispatchers.IO) {
                            CatalogBackend.resolveAudioStream(videoId = song.id).getOrNull()
                        }
                    }
                    if (canvasArtwork == null) {
                        canvasArtwork = findCanvas(
                            context = context,
                            title = song.title,
                            artist = artistName,
                            album = song.album?.name,
                            durationSec = song.duration ?: resolvedStream?.durationSec,
                        )
                    }
                    if (resolvedArtistPage == null) {
                        withContext(Dispatchers.IO) {
                            val bid = resolvedArtistId.ifBlank {
                                CatalogBackend.search(artistName, SearchFilter.FILTER_ARTIST)
                                    .getOrNull()?.items
                                    ?.filterIsInstance<com.mochyy.mochymusic.module.catalog.ArtistItem>()
                                    ?.firstOrNull()?.id.orEmpty()
                            }
                            if (bid.isNotEmpty()) {
                                resolvedArtistId = bid
                                resolvedArtistPage = CatalogBackend.artist(bid).getOrNull()
                            }
                        }
                    }
                }

                val stream = resolvedStream
                if (stream != null) {
                    val durMs = ((resolvedStream?.durationSec ?: song.duration ?: 0) * 1000L)
                    if (isCurrentPage) {
                        val hookStartMs = computeDiscoverHookStartMs(durMs)
                        val hookEndMs = if (durMs > 45_000L) {
                            (hookStartMs + 45_000L).coerceAtMost(durMs)
                        } else 0L
                        key(song.id, stream.streamUrl) {
                            DiscoverHookAudioPlayer(
                                url = stream.streamUrl,
                                headers = stream.headers,
                                clipStartMs = hookStartMs,
                                clipEndMs = hookEndMs,
                                isPlaying = true,
                            )
                        }
                    } else if (page in (pagerState.currentPage + 1)..(pagerState.currentPage + 2)) {
                        DiscoverHookAudioPrefetch(
                            url = stream.streamUrl,
                            headers = stream.headers,
                        )
                    }
                }

                val dbSong by remember(database, song.id) { database.song(song.id) }.collectAsState(initial = null)
                val isLiked = dbSong?.song?.liked == true
                val dbArtist by remember(database, resolvedArtistId) {
                    database.artist(resolvedArtistId)
                }.collectAsState(initial = null)
                val isFollowed = dbArtist?.artist?.bookmarkedAt != null

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .background(Color.Black),
                ) {
                    // Blurred cover background
                    AsyncImage(
                        model = song.thumbnail,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(46.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.52f)),
                    )

                    val canvas = canvasArtwork
                    val canvasUrl = canvas?.preferredAnimationUrl
                    if (canvas != null && !canvasUrl.isNullOrBlank() && isCurrentPage) {
                        key(song.id, canvasUrl) {
                            CanvasArtworkPlayer(
                                primaryUrl = canvas.animated ?: canvas.videoUrl,
                                fallbackUrl = canvas.videoUrl ?: canvas.animated,
                                isPlaying = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else {
                        AsyncImage(
                            model = song.thumbnail,
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth(0.62f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(18.dp)),
                        )
                    }

                    // Bottom artist row + glass song card
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(
                                start = 18.dp,
                                end = 18.dp,
                                top = 16.dp,
                                bottom = com.mochyy.mochymusic.constants.NavigationBarHeight + 14.dp,
                            ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val artistThumb = resolvedArtistPage?.artist?.thumbnail ?: song.thumbnail
                            val displayArtistName = resolvedArtistPage?.artist?.title ?: artistName
                            val artistSubtitle = resolvedArtistPage?.monthlyListenerCount
                                ?: resolvedArtistPage?.subscriberCountText
                                ?: "Artist"

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable(enabled = resolvedArtistId.isNotEmpty()) {
                                        navController.navigate("artist/$resolvedArtistId")
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AsyncImage(
                                    model = artistThumb,
                                    contentDescription = displayArtistName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.12f)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = displayArtistName,
                                        color = Color.White,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = artistSubtitle,
                                        color = Color.White.copy(alpha = 0.70f),
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isFollowed) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f) else Color.White,
                                    )
                                    .then(
                                        if (isFollowed) {
                                            Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), CircleShape)
                                        } else Modifier,
                                    )
                                    .clickable(enabled = resolvedArtistId.isNotEmpty()) {
                                        val bid = resolvedArtistId
                                        if (bid.isNotEmpty()) {
                                            database.transaction {
                                                val existing = dbArtist?.artist
                                                if (existing == null) {
                                                    insert(
                                                        ArtistEntity(
                                                            id = bid,
                                                            name = displayArtistName,
                                                            thumbnailUrl = artistThumb,
                                                            channelId = resolvedArtistPage?.artist?.channelId,
                                                        ).toggleLike(),
                                                    )
                                                } else {
                                                    update(existing.toggleLike())
                                                }
                                            }
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (isFollowed) "Following" else "Follow",
                                    color = if (isFollowed) MaterialTheme.colorScheme.primary else Color.Black,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        val shareUrl = song.shareLink.ifBlank { "https://music.youtube.com/watch?v=${song.id}" }
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "$shareUrl")
                                        }
                                        context.startActivity(Intent.createChooser(intent, null))
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.share),
                                    contentDescription = "Share",
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                                .clickable {
                                    playerConnection?.playQueue(
                                        YouTubeQueue(
                                            endpoint = WatchEndpoint(videoId = song.id),
                                            preloadItem = song.toMediaMetadata(),
                                        ),
                                    )
                                    navController.navigateUp()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AsyncImage(
                                model = song.thumbnail,
                                contentDescription = song.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = artistName,
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                    .clickable {
                                        database.transaction {
                                            val current = dbSong
                                            val updated: SongEntity = if (current == null) {
                                                insert(song.toMediaMetadata(), SongEntity::toggleLike)
                                                song.toMediaMetadata().toSongEntity().let(SongEntity::toggleLike)
                                            } else {
                                                current.song.toggleLike().also { update(it) }
                                            }
                                            syncUtils.likeSong(updated)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(if (isLiked) R.drawable.favorite else R.drawable.favorite_border),
                                    contentDescription = "Like",
                                    tint = if (isLiked) MaterialTheme.colorScheme.primary else Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top overlay header: App Icon (back) + Explore (tap to refresh)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { navController.navigateUp() },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mochy_mark),
                    contentDescription = stringResource(R.string.back_button_desc),
                    tint = Color.Unspecified,
                    modifier = Modifier.size(26.dp, 28.dp),
                )
            }
            Text(
                text = "Explore",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { refreshNonce += 1 }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            IconButton(onClick = { refreshNonce += 1 }) {
                Icon(
                    painter = painterResource(R.drawable.refresh),
                    contentDescription = "Refresh",
                    tint = Color.White,
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun DiscoverHookAudioPlayer(
    url: String,
    headers: Map<String, String>,
    clipStartMs: Long,
    clipEndMs: Long,
    isPlaying: Boolean,
) {
    val context = LocalContext.current
    val exoPlayer = remember(url, headers, clipStartMs, clipEndMs) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .apply { if (headers.isNotEmpty()) setDefaultRequestProperties(headers) }
        val cacheFactory = CacheDataSource.Factory()
            .setCache(DiscoverAudioCache.get(context))
            .setUpstreamDataSourceFactory(httpFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(1_000, 15_000, 200, 400)
            .build()
        val mediaItemBuilder = MediaItem.Builder().setUri(url.toUri())
        if (clipEndMs > clipStartMs && clipEndMs > 0L) {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clipStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(clipEndMs)
                    .build(),
            )
        }
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(cacheFactory))
            .setLoadControl(loadControl)
            .build()
            .apply {
                setAudioAttributes(attrs, true)
                repeatMode = Player.REPEAT_MODE_ALL
                volume = 1f
                setMediaItem(mediaItemBuilder.build())
                prepare()
            }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var isForeground by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isForeground = true
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY -> {
                    isForeground = false
                    exoPlayer.pause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(exoPlayer, isPlaying, isForeground) {
        exoPlayer.playWhenReady = isPlaying && isForeground
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.stop()
            exoPlayer.release()
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun DiscoverHookAudioPrefetch(
    url: String,
    headers: Map<String, String>,
) {
    val context = LocalContext.current
    LaunchedEffect(url, headers) {
        withContext(Dispatchers.IO) {
            runCatching {
                val httpFactory = DefaultHttpDataSource.Factory()
                    .setAllowCrossProtocolRedirects(true)
                    .apply { if (headers.isNotEmpty()) setDefaultRequestProperties(headers) }
                val cacheFactory = CacheDataSource.Factory()
                    .setCache(DiscoverAudioCache.get(context))
                    .setUpstreamDataSourceFactory(httpFactory)
                    .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                val dataSpec = DataSpec.Builder()
                    .setUri(url.toUri())
                    .setPosition(0L)
                    .setLength(768L * 1024L)
                    .build()
                CacheWriter(cacheFactory.createDataSource(), dataSpec, null, null).cache()
            }
        }
    }
}

private fun computeDiscoverHookStartMs(durationMs: Long): Long {
    if (durationMs <= 45_000L) return 0L
    return (durationMs * 0.35).toLong().coerceIn(0L, (durationMs - 45_000L).coerceAtLeast(0L))
}

private val discoverVideoKeywords = listOf(
    "official video", "music video", "full video", "video song",
    "lyrical video", "lyric video", "4k video", "hd video",
    "teaser", "trailer", "jukebox", "full movie", "making of",
    "behind the scenes", "live performance", "concert",
    "whatsapp status", "status video", "lyrical", "choreography",
    "reaction", "podcast", "episode", "audiobook", "interview", "full album",
)

private fun isVideoOrNonMusic(song: SongItem): Boolean {
    if (song.isVideoSong) return true
    val t = song.title.lowercase()
    return discoverVideoKeywords.any { t.contains(it) } ||
        t.contains("(video") || t.contains("[video")
}

private val titleBracketRegex = Regex("""[\(\[].*?[\)\]]""")
private val titleNonWordRegex = Regex("""[^\p{L}\p{N}\s]""")
private val multiSpaceRegex = Regex("""\s+""")

private fun canonicalDiscoverKey(title: String): String {
    val base = title.replace(titleBracketRegex, " ")
        .split(" - ", " | ", " / ", limit = 2)
        .firstOrNull().orEmpty()
    return base.lowercase()
        .replace(titleNonWordRegex, " ")
        .replace(multiSpaceRegex, " ")
        .trim()
        .ifEmpty { title.trim().lowercase() }
}

private fun scoreSongByTaste(song: SongItem, tasteArtists: Map<String, Int>): Int {
    if (tasteArtists.isEmpty()) return 0
    return song.artists.sumOf { ref -> tasteArtists[ref.name.trim().lowercase()] ?: 0 }
}

private fun primaryArtistKey(song: SongItem): String =
    song.artists.firstOrNull()?.name?.trim()?.lowercase().orEmpty()

private fun diversifyDiscoverSongs(
    songs: List<SongItem>,
    tasteArtists: Map<String, Int>,
): List<SongItem> {
    val deduped = songs.distinctBy { canonicalDiscoverKey(it.title) }
    if (deduped.size <= 2) return deduped.shuffled()
    val remaining = deduped
        .shuffled()
        .map { it to (scoreSongByTaste(it, tasteArtists) + (0..3).random()) }
        .sortedByDescending { it.second }
        .map { it.first }
        .toMutableList()
    val result = ArrayList<SongItem>(remaining.size)
    val recentArtists = ArrayDeque<String>()
    val artistCounts = HashMap<String, Int>()
    while (remaining.isNotEmpty()) {
        val pickIdx = remaining.indexOfFirst { cand ->
            val a = primaryArtistKey(cand)
            a.isEmpty() || (a !in recentArtists && (artistCounts[a] ?: 0) < 2)
        }.let { first ->
            if (first >= 0) first
            else remaining.indexOfFirst { cand ->
                val a = primaryArtistKey(cand)
                a.isEmpty() || a !in recentArtists
            }.let { fallback -> if (fallback >= 0) fallback else 0 }
        }
        val chosen = remaining.removeAt(pickIdx)
        result.add(chosen)
        val key = primaryArtistKey(chosen)
        if (key.isNotEmpty()) {
            artistCounts[key] = (artistCounts[key] ?: 0) + 1
            recentArtists.addLast(key)
            if (recentArtists.size > 4) recentArtists.removeFirst()
        }
    }
    return result
}

private suspend fun fetchDiscoverBatch(
    database: MusicDatabase,
    activeSongId: String?,
    existingTracks: List<SongItem>,
    blockedIds: Set<String>,
): List<SongItem> {
    val recentEvents = runCatching { database.events().first() }.getOrDefault(emptyList())
    val recentIds = recentEvents.map { it.song.id }.toSet()
    val likedSongs = runCatching { database.likedSongsByCreateDateAsc().first() }.getOrDefault(emptyList())
    val likedIds = likedSongs.map { it.id }.toSet()
    val topArtistsWithStats = runCatching { database.allArtistsByPlayTime().first() }.getOrDefault(emptyList())
    val savedAlbums = runCatching { database.albumsByPlayTimeAsc().first() }.getOrDefault(emptyList())
    val savedPlaylists = runCatching { database.playlistsByUpdatedDateAsc().first() }.getOrDefault(emptyList())

    // Build taste weights from play-time artists, bookmarked artists, liked songs, and recent plays
    val tasteArtists = HashMap<String, Int>()
    topArtistsWithStats.forEachIndexed { idx, artist ->
        val name = artist.artist.name.trim().lowercase()
        if (name.length >= 2) {
            val weight = (20 - idx).coerceAtLeast(1) + if (artist.artist.bookmarkedAt != null) 6 else 0
            tasteArtists[name] = (tasteArtists[name] ?: 0) + weight
        }
    }
    recentEvents.take(40).forEach { ev ->
        ev.song.unorderedArtists.forEach { artist ->
            val key = artist.name.trim().lowercase()
            if (key.length >= 2) tasteArtists[key] = (tasteArtists[key] ?: 0) + 2
        }
    }

    val seedIds = buildList {
        if (!activeSongId.isNullOrBlank()) add(activeSongId)
        addAll(existingTracks.shuffled().take(2).map { it.id })
        addAll(recentIds.shuffled().take(2))
        addAll(likedIds.shuffled().take(2))
    }.distinct().take(4)

    val artistQueries = tasteArtists.entries
        .sortedByDescending { it.value }
        .take(12)
        .map { it.key }
        .shuffled()
        .take(2)
        .map { "$it songs" }

    val collectionQueries = (
        savedAlbums.map { it.album.title.trim() } +
            savedPlaylists.map { it.playlist.name.trim() }
        )
        .filter { it.length >= 3 }
        .distinctBy { it.lowercase() }
        .shuffled()
        .take(2)
        .map { "$it similar songs" }

    val footprintQueries = (artistQueries + collectionQueries).shuffled().take(3)

    val fetched = coroutineScope {
        val nextJobs = seedIds.map { id ->
            async { CatalogBackend.next(WatchEndpoint(videoId = id)).getOrNull()?.items.orEmpty() }
        }
        val searchJobs = footprintQueries.map { q ->
            async {
                CatalogBackend.search(q, SearchFilter.FILTER_SONG).getOrNull()?.items
                    ?.filterIsInstance<SongItem>().orEmpty()
            }
        }
        val homeFallback = if (seedIds.isEmpty() && footprintQueries.isEmpty()) {
            listOf(
                async {
                    CatalogBackend.home().getOrNull()?.sections.orEmpty()
                        .flatMap { it.items }.filterIsInstance<SongItem>()
                },
            )
        } else emptyList()
        (nextJobs + searchJobs + homeFallback).awaitAll().flatten()
    }

    val existingTitles = existingTracks.map { canonicalDiscoverKey(it.title) }.toSet()
    val excludeIds = blockedIds + recentIds + likedIds + existingTracks.map { it.id }.toSet() + setOfNotNull(activeSongId)

    val fresh = fetched
        .distinctBy { it.id }
        .filter {
            it.id.isNotBlank() &&
                !isVideoOrNonMusic(it) &&
                it.id !in excludeIds &&
                canonicalDiscoverKey(it.title) !in existingTitles
        }

    val ranked = diversifyDiscoverSongs(fresh, tasteArtists).toMutableList()

    // Inject ~5% forgotten liked songs not recently played or already shown
    val forgottenLiked = likedSongs
        .filter { it.id !in recentIds && it.id != activeSongId && it.id !in blockedIds && it.id.length >= 6 }
        .shuffled()
    val forgottenQuota = if (forgottenLiked.isNotEmpty() && ranked.size >= 10) {
        maxOf(1, (ranked.size * 0.05f).toInt())
    } else 0
    forgottenLiked.take(forgottenQuota).forEachIndexed { idx, likedSong ->
        val insertAt = ((idx + 1) * (ranked.size / (forgottenQuota + 1))).coerceIn(0, ranked.size)
        ranked.add(
            insertAt,
            SongItem(
                id = likedSong.id,
                title = likedSong.title,
                artists = likedSong.unorderedArtists.map {
                    com.mochyy.mochymusic.module.catalog.CatalogArtistRef(name = it.name, id = it.id)
                },
                duration = likedSong.song.duration,
                thumbnail = likedSong.thumbnailUrl.orEmpty(),
            ),
        )
    }

    return ranked
}
