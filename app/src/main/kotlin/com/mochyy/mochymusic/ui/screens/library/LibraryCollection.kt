// the page behind all songs, albums, artists and playlists, the title with how much is there and how long it runs, play, shuffle and search, a list or grid switch and the a to z rail down the side, and everything the list needs like sorting thousands of titles into letters is worked out off the main thread

package com.mochyy.mochymusic.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.LocalPlayerAwareWindowInsets
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.models.MediaMetadata
import com.mochyy.mochymusic.ui.component.BoneColor
import com.mochyy.mochymusic.ui.component.HomeCardHighlight
import com.mochyy.mochymusic.ui.component.containerTransformSource
import com.mochyy.mochymusic.ui.component.detail.PlaylistDetailScaffold
import com.mochyy.mochymusic.ui.component.detail.PlaylistHeader
import com.mochyy.mochymusic.ui.component.detail.PlaylistTrackBones
import com.mochyy.mochymusic.ui.component.detail.PlaylistTrackRow
import com.mochyy.mochymusic.ui.component.detail.TrackShape
import com.mochyy.mochymusic.ui.component.detail.playlistCompactHeaderHeight
import com.mochyy.mochymusic.ui.screens.playlist.GeneratedGroupHeader
import com.mochyy.mochymusic.ui.screens.playlist.GeneratedNoResults
import com.mochyy.mochymusic.ui.screens.playlist.GeneratedSearchCapsule
import com.mochyy.mochymusic.ui.theme.CircleShape
import com.mochyy.mochymusic.ui.theme.RoundedCornerShape
import com.mochyy.mochymusic.ui.theme.squarable
import com.mochyy.mochymusic.ui.utils.backToMain
import com.mochyy.mochymusic.ui.utils.resize
import com.mochyy.mochymusic.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** one entry on a library page, as both the list and the grid draw it */
@Immutable
data class CollectionEntry(
    val id: String,
    val title: String,
    val subtitle: String?,
    val thumbnailUrl: String?,
    // songs only: marks the row while it plays and when it's on the phone
    val songId: String? = null,
    // albums and playlists open growing out of their cover
    val sharedElementKey: String? = null,
)

private const val GridColumns = 3
private val TileShape by squarable { RoundedCornerShape(14.dp) }

private sealed interface CollectionRow<out T> {
    val key: String

    class Letter(val section: IndexSection) : CollectionRow<Nothing> {
        override val key = "h_${section.key}"
    }

    class Single<T>(val item: T, val entry: CollectionEntry) : CollectionRow<T> {
        override val key = "i_${entry.id}"
    }

    class Tiles<T>(override val key: String, val tiles: List<Pair<T, CollectionEntry>>) : CollectionRow<T>
}

// what the page shows, worked out off the main thread: rows in index order, the letters on the rail and where each starts
private class CollectionLayout<T>(
    val rows: List<CollectionRow<T>>,
    val ordered: List<T>,
    val sections: List<IndexSection>,
    val firstRowOf: Map<String, Int>,
    val count: Int,
    val totalSeconds: Int,
    // tints the page and sits in the collapsed pill, like the other pages without a cover of their own
    val coverUrl: String?,
)

private fun <T> layoutOf(
    items: List<T>,
    toEntry: (T) -> CollectionEntry,
    query: String,
    grid: Boolean,
    secondsOf: ((T) -> Int)?,
): CollectionLayout<T> {
    val pairs = items.map { it to toEntry(it) }
    val q = query.trim()
    val visible = if (q.isEmpty()) {
        pairs
    } else {
        pairs.filter { (_, e) -> e.title.contains(q, ignoreCase = true) || e.subtitle?.contains(q, ignoreCase = true) == true }
    }
    val sections = indexSections(visible) { it.second.title }
    val rows = ArrayList<CollectionRow<T>>(visible.size + sections.size)
    val firstRowOf = HashMap<String, Int>()
    sections.forEach { (section, entries) ->
        firstRowOf[section.key] = rows.size
        rows += CollectionRow.Letter(section)
        // Always chunk into groups of 3 so Grid <-> List keeps the exact same LazyColumn keys and morphs smoothly
        entries.chunked(GridColumns).forEachIndexed { i, chunk -> rows += CollectionRow.Tiles("t_${section.key}_$i", chunk) }
    }
    return CollectionLayout(
        rows = rows,
        ordered = sections.flatMap { (_, entries) -> entries.map { it.first } },
        sections = sections.map { it.first },
        firstRowOf = firstRowOf,
        count = items.size,
        totalSeconds = secondsOf?.let { seconds -> items.sumOf(seconds) } ?: 0,
        coverUrl = pairs.firstNotNullOfOrNull { it.second.thumbnailUrl?.takeIf(String::isNotEmpty) },
    )
}

// the page itself, open and play get the items in the order shown so a tap or play queues what's on screen, and the page key remembers this page's list or grid choice on its own
@Composable
fun <T> LibraryCollectionPage(
    title: String,
    pageKey: String,
    items: List<T>,
    toEntry: (T) -> CollectionEntry,
    countText: @Composable (Int) -> String,
    searchPlaceholder: String,
    onOpen: (item: T, ordered: List<T>) -> Unit,
    onMenu: (T) -> Unit,
    onPlay: (ordered: List<T>, shuffle: Boolean) -> Unit,
    navController: NavController,
    roundCovers: Boolean = false,
    secondsOf: ((T) -> Int)? = null,
    topBarEnd: (@Composable () -> Unit)? = null,
    rowWrapper: @Composable (item: T, row: @Composable () -> Unit) -> Unit = { _, row -> row() },
) {
    val playerConnection = LocalPlayerConnection.current
    val idle = remember { MutableStateFlow<MediaMetadata?>(null) }
    // states, read inside the rows and the header only, so a play or pause never recomposes the page
    val nowPlaying = (playerConnection?.mediaMetadata ?: idle).collectAsState()
    val isPlaying = (playerConnection?.isEffectivelyPlaying ?: remember { MutableStateFlow(false) }).collectAsState()
    val queueTitle = (playerConnection?.queueTitle ?: remember { MutableStateFlow<String?>(null) }).collectAsState()

    var grid by rememberPreference(booleanPreferencesKey("libraryGrid_$pageKey"), defaultValue = false)
    // True staged Grid (0f) <-> List (1f) morph: blur-vanish titles -> smoothly shrink/stack covers -> blur-in titles
    val morph = remember { Animatable(if (grid) 0f else 1f) }
    val gridTitlePhase = remember { Animatable(if (grid) 1f else 0f) }
    val listTitlePhase = remember { Animatable(if (grid) 0f else 1f) }
    var firstRender by remember { mutableStateOf(true) }

    LaunchedEffect(grid) {
        if (firstRender) {
            firstRender = false
            morph.snapTo(if (grid) 0f else 1f)
            gridTitlePhase.snapTo(if (grid) 1f else 0f)
            listTitlePhase.snapTo(if (grid) 0f else 1f)
            return@LaunchedEffect
        }
        if (!grid) {
            // Grid -> List: blur-vanish grid titles right-to-left, morph covers into stacked list, blur-in list titles left-to-right
            gridTitlePhase.animateTo(0f, tween(140, easing = FastOutSlowInEasing))
            morph.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 280f))
            listTitlePhase.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
        } else {
            // List -> Grid: blur-vanish list titles, morph covers out to 3-col grid, blur-in grid titles
            listTitlePhase.animateTo(0f, tween(140, easing = FastOutSlowInEasing))
            morph.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 280f))
            gridTitlePhase.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
        }
    }

    var searching by rememberSaveable { mutableStateOf(false) }
    var query by remember { mutableStateOf(TextFieldValue()) }
    val searchFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // a letter picked on the rail glides in just under the collapsed bar instead of hiding behind it
    val glide = rememberIndexGlide(listState, landing = indexLandingUnderBar())

    val layout by produceState<CollectionLayout<T>?>(null, items, query.text) {
        value = withContext(Dispatchers.Default) { layoutOf(items, toEntry, query.text, true, secondsOf) }
    }

    if (searching) {
        BackHandler {
            searching = false
            query = TextFieldValue()
        }
    }

    val shown = layout
    val stats = shown?.let {
        val count = countText(it.count)
        if (it.totalSeconds > 0) {
            stringResource(R.string.lib_stats_in_library_time, count, listeningTime(it.totalSeconds))
        } else {
            stringResource(R.string.lib_stats_in_library, count)
        }
    }.orEmpty()

    PlaylistDetailScaffold(
        sharedElementKey = null,
        coverUrl = shown?.coverUrl,
        lazyListState = listState,
        onBackClick = { navController.navigateUp() },
        onBackLongClick = { navController.backToMain() },
        contentPadding = LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
            .union(WindowInsets.ime).asPaddingValues(),
        showCover = false,
        roundCapsule = true,
        headerHeight = playlistCompactHeaderHeight(),
        overlay = {
            if (shown != null && shown.sections.size > 1 && query.text.isBlank()) {
                LibraryIndexRail(
                    sections = shown.sections,
                    onSectionSelected = { key ->
                        // +1 for the header above the rows
                        shown.firstRowOf[key]?.let { row -> glide.glideTo(row + 1) }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (topBarEnd != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 10.dp, end = 16.dp),
                ) {
                    topBarEnd()
                }
            }
        },
    ) {
        item(key = "collection_header", contentType = "header") {
            val thisQueue = queueTitle.value == title
            PlaylistHeader(
                title = title,
                creators = emptyList(),
                stats = stats,
                isPlaying = thisQueue && isPlaying.value,
                onPlayClick = {
                    if (thisQueue) playerConnection?.togglePlayPause() else shown?.let { onPlay(it.ordered, false) }
                },
                onShuffleClick = { shown?.let { onPlay(it.ordered, true) } },
                onSearchClick = {
                    searching = true
                    scope.launch {
                        listState.animateScrollToItem(0)
                        runCatching { searchFocus.requestFocus() }
                    }
                },
                actionsEnd = { ViewSwitch(grid = grid, onChange = { grid = it }) },
                below = if (searching) {
                    {
                        GeneratedSearchCapsule(
                            query = query,
                            onQueryChange = { query = it },
                            placeholder = searchPlaceholder,
                            focusRequester = searchFocus,
                        )
                    }
                } else {
                    null
                },
            )
        }

        if (shown == null) {
            item(key = "loading", contentType = "loading") { PlaylistTrackBones() }
            return@PlaylistDetailScaffold
        }
        if (shown.rows.isEmpty()) {
            item(key = "empty", contentType = "empty") {
                if (query.text.isNotBlank()) GeneratedNoResults(query.text) else LibraryEmptyState()
            }
        }

        items(
            items = shown.rows,
            key = { it.key },
            contentType = { row ->
                when (row) {
                    is CollectionRow.Letter -> "letter"
                    is CollectionRow.Single -> "row"
                    is CollectionRow.Tiles -> "tiles"
                }
            },
        ) { row ->
            when (row) {
                is CollectionRow.Letter -> GeneratedGroupHeader(row.section.label)
                is CollectionRow.Single -> Unit
                is CollectionRow.Tiles -> MorphingCollectionChunk(
                    tiles = row.tiles,
                    ordered = shown.ordered,
                    roundCovers = roundCovers,
                    morph = morph.value,
                    gridTitlePhase = gridTitlePhase.value,
                    listTitlePhase = listTitlePhase.value,
                    onOpen = onOpen,
                    onMenu = onMenu,
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(220),
                        fadeOutSpec = tween(150),
                        placementSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                    ),
                )
            }
        }

        item(key = "bottom_spacer", contentType = "spacer") { Spacer(Modifier.height(60.dp)) }
    }
}

/** "152h 42m" or "42m" */
@Composable
internal fun listeningTime(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    return if (hours > 0) {
        stringResource(R.string.lib_time_hours_minutes, hours, minutes)
    } else {
        stringResource(R.string.lib_time_minutes, minutes)
    }
}

// the grid and list switch at the end of the buttons, the one showing a step brighter
@Composable
private fun ViewSwitch(grid: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).padding(3.dp),
    ) {
        ViewSwitchButton(R.drawable.grid_view, stringResource(R.string.lib_view_grid), selected = grid) { onChange(true) }
        ViewSwitchButton(R.drawable.list, stringResource(R.string.lib_view_list), selected = !grid) { onChange(false) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun <T> MorphingCollectionChunk(
    tiles: List<Pair<T, CollectionEntry>>,
    ordered: List<T>,
    roundCovers: Boolean,
    morph: Float,
    gridTitlePhase: Float,
    listTitlePhase: Float,
    onOpen: (item: T, ordered: List<T>) -> Unit,
    onMenu: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val containerWidth = maxWidth
        val gap = 12.dp
        val colW = ((containerWidth - 60.dp - gap * (GridColumns - 1)) / GridColumns).coerceAtLeast(64.dp)
        val gridRowH = colW + 52.dp
        val listRowH = 64.dp
        val totalH = lerp(gridRowH, listRowH * tiles.size, morph)
        val shape = if (roundCovers) CircleShape else TileShape

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalH),
        ) {
            tiles.forEachIndexed { idx, (item, entry) ->
                val coverSize = lerp(colW, 48.dp, morph)
                val coverX = lerp(30.dp + (colW + gap) * idx, 20.dp, morph)
                val coverY = lerp(0.dp, listRowH * idx + 8.dp, morph)

                // Smoothly shrinking/moving cover
                Box(
                    modifier = Modifier
                        .offset(x = coverX, y = coverY)
                        .size(coverSize)
                        .then(entry.sharedElementKey?.let { Modifier.containerTransformSource(it, cornerRadius = 14.dp) } ?: Modifier)
                        .clip(shape)
                        .background(BoneColor)
                        .combinedClickable(
                            interactionSource = null,
                            indication = HomeCardHighlight,
                            onClick = { onOpen(item, ordered) },
                            onLongClick = { onMenu(item) },
                        ),
                ) {
                    AsyncImage(
                        model = entry.thumbnailUrl?.resize(300, 300),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Grid title below cover (blur-vanishes right-to-left)
                if (gridTitlePhase > 0.01f) {
                    val blurDp = ((1f - gridTitlePhase) * 8f).dp
                    Column(
                        horizontalAlignment = if (roundCovers) Alignment.CenterHorizontally else Alignment.Start,
                        modifier = Modifier
                            .offset(x = coverX, y = coverY + coverSize + 6.dp)
                            .width(colW)
                            .graphicsLayer {
                                alpha = gridTitlePhase
                                translationX = -(1f - gridTitlePhase) * 26f
                            }
                            .then(if (blurDp > 0.5.dp) Modifier.blur(blurDp) else Modifier),
                    ) {
                        Text(
                            text = entry.title,
                            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.94f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = if (roundCovers) TextAlign.Center else TextAlign.Start,
                        )
                        entry.subtitle?.let {
                            Text(
                                text = it,
                                style = TextStyle(fontSize = 11.sp),
                                color = Color.White.copy(alpha = 0.55f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = if (roundCovers) TextAlign.Center else TextAlign.Start,
                            )
                        }
                    }
                }

                // List title + menu to the right of cover (blur-appears left-to-right)
                if (listTitlePhase > 0.01f) {
                    val blurDp = ((1f - listTitlePhase) * 8f).dp
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .offset(x = 20.dp + 48.dp + 14.dp, y = listRowH * idx)
                            .width((containerWidth - 20.dp - 48.dp - 14.dp - 12.dp).coerceAtLeast(80.dp))
                            .height(listRowH)
                            .combinedClickable(
                                interactionSource = null,
                                indication = HomeCardHighlight,
                                onClick = { onOpen(item, ordered) },
                                onLongClick = { onMenu(item) },
                            )
                            .graphicsLayer {
                                alpha = listTitlePhase
                                translationX = -(1f - listTitlePhase) * 26f
                            }
                            .then(if (blurDp > 0.5.dp) Modifier.blur(blurDp) else Modifier),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = entry.title,
                                style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                                color = Color.White.copy(alpha = 0.94f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            entry.subtitle?.let {
                                Text(
                                    text = it,
                                    style = TextStyle(fontSize = 12.sp),
                                    color = Color.White.copy(alpha = 0.55f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(onClick = { onMenu(item) }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.65f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ViewSwitchButton(icon: Int, description: String, selected: Boolean, onClick: () -> Unit) {
    val bgAlpha by animateFloatAsState(if (selected) 0.22f else 0f, tween(200), label = "viewSwitchBg")
    val tintAlpha by animateFloatAsState(if (selected) 1f else 0.55f, tween(200), label = "viewSwitchTint")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = bgAlpha))
            .combinedClickable(onClick = onClick),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = Color.White.copy(alpha = tintAlpha),
            modifier = Modifier.size(15.dp),
        )
    }
}

// a cover with its name under it, three to a row in the grid
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CollectionTile(
    entry: CollectionEntry,
    round: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    titleAlpha: Float = 1f,
    titleOffsetX: Float = 0f,
) {
    val shape = if (round) CircleShape else TileShape
    Column(
        horizontalAlignment = if (round) Alignment.CenterHorizontally else Alignment.Start,
        modifier = modifier.combinedClickable(
            interactionSource = null,
            indication = HomeCardHighlight,
            onClick = onClick,
            onLongClick = onLongClick,
        ),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .then(entry.sharedElementKey?.let { Modifier.containerTransformSource(it, cornerRadius = 14.dp) } ?: Modifier)
                .clip(shape)
                .background(BoneColor),
        ) {
            AsyncImage(
                model = entry.thumbnailUrl?.resize(300, 300),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(6.dp))
        Column(
            horizontalAlignment = if (round) Alignment.CenterHorizontally else Alignment.Start,
            modifier = Modifier.graphicsLayer {
                alpha = titleAlpha
                translationX = titleOffsetX
            },
        ) {
            Text(
                text = entry.title,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.94f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            entry.subtitle?.let {
                Text(
                    text = it,
                    style = TextStyle(fontSize = 11.sp),
                    color = Color.White.copy(alpha = 0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
