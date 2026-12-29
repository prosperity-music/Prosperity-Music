// the library's albums, artists and playlists on the shared collection page, play and shuffle there reach every song across all of them gathered off the main thread so a big library never stalls

package com.mochyy.mochymusic.ui.screens.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.backend.CatalogBackend
import com.mochyy.mochymusic.db.entities.Song
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.playback.queues.ListQueue
import com.mochyy.mochymusic.social.SocialUserSearchHit
import com.mochyy.mochymusic.ui.component.LocalMenuState
import com.mochyy.mochymusic.ui.menu.AlbumMenu
import com.mochyy.mochymusic.ui.menu.ArtistMenu
import com.mochyy.mochymusic.ui.menu.PlaylistMenu
import com.mochyy.mochymusic.ui.theme.CircleShape
import com.mochyy.mochymusic.viewmodels.GitHubSocialViewModel
import com.mochyy.mochymusic.viewmodels.LibraryHomeViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// gathers the songs off the main thread and plays them as one queue; shuffled, it's every song mixed, not the lists in a new order
private fun CoroutineScope.playGathered(player: PlayerConnection?, title: String, shuffle: Boolean, gather: suspend () -> List<Song>) {
    if (player == null) return
    launch {
        val items = withContext(Dispatchers.IO) {
            val songs = gather().distinctBy { it.id }
            (if (shuffle) songs.shuffled() else songs).map { it.toMediaItem() }
        }
        if (items.isNotEmpty()) player.playQueue(ListQueue(title = title, items = items))
    }
}

@Composable
internal fun LibraryAlbumsPage(navController: NavController) {
    val viewModel: LibraryHomeViewModel = hiltViewModel()
    val albums by viewModel.albums.collectAsState()
    val songs by viewModel.songs.collectAsState()
    val database = LocalDatabase.current
    val player = LocalPlayerConnection.current
    val menuState = LocalMenuState.current
    val scope = rememberCoroutineScope()
    val title = stringResource(R.string.albums)

    LibraryCollectionPage(
        title = title,
        pageKey = "albums",
        items = albums,
        toEntry = { album ->
            CollectionEntry(
                id = album.id,
                title = album.title,
                subtitle = album.artists.joinToString { it.name }.ifBlank { null },
                thumbnailUrl = album.album.thumbnailUrl,
                sharedElementKey = "album-${album.id}",
            )
        },
        countText = { pluralStringResource(R.plurals.n_album, it, it) },
        searchPlaceholder = stringResource(R.string.library_albums_search),
        onOpen = { album, _ -> navController.navigate("album/${album.id}") },
        onMenu = { album ->
            menuState.show { AlbumMenu(originalAlbum = album, navController = navController, onDismiss = menuState::dismiss) }
        },
        onPlay = { ordered, shuffle ->
            // an album only knows its tracks once its page has been opened; before that, the library's songs from it stand in
            val library = songs
            scope.playGathered(player, title, shuffle) {
                val byAlbum = library.groupBy { it.song.albumId }
                ordered.flatMap { album -> database.albumSongs(album.id).first().ifEmpty { byAlbum[album.id].orEmpty() } }
            }
        },
        navController = navController,
    )
}

@Composable
internal fun LibraryArtistsPage(
    navController: NavController,
    initialTab: String? = null,
) {
    val viewModel: LibraryHomeViewModel = hiltViewModel()
    val socialVm: GitHubSocialViewModel = hiltViewModel()
    val artists by viewModel.bookmarkedArtists.collectAsState()
    val songs by viewModel.songs.collectAsState()
    val socialUi by socialVm.ui.collectAsState()
    val resources = LocalContext.current.resources
    val player = LocalPlayerConnection.current
    val menuState = LocalMenuState.current
    val scope = rememberCoroutineScope()

    // "following" = Followed Artists (default), "followers" = Followers
    var selectedTab by rememberSaveable(initialTab) {
        mutableStateOf(if (initialTab == "followers") "followers" else "following")
    }

    LaunchedEffect(Unit) {
        socialVm.loadConnections(followers = true)
    }

    val monthlyAudienceMap = remember { mutableStateMapOf<String, String?>() }
    LaunchedEffect(artists) {
        withContext(Dispatchers.IO) {
            artists.forEach { artist ->
                if (!monthlyAudienceMap.containsKey(artist.id)) {
                    val monthly = runCatching {
                        CatalogBackend.artist(artist.id).getOrNull()?.monthlyListenerCount
                    }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                    monthlyAudienceMap[artist.id] = monthly?.let {
                        if (it.count { ch -> ch.isLetter() } > 2) it else "$it monthly audience"
                    }
                }
            }
        }
    }

    val followerCount = socialUi.connections.size
    val topRightSelector: @Composable () -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                "following" to "Following (${artists.size})",
                "followers" to "Follower ($followerCount)",
            ).forEach { (key, label) ->
                val isSelected = selectedTab == key
                val bgAlpha by animateFloatAsState(if (isSelected) 0.22f else 0f, tween(200), label = "tabPillBg")
                val textAlpha by animateFloatAsState(if (isSelected) 1f else 0.62f, tween(200), label = "tabPillText")
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = bgAlpha))
                        .clickable { selectedTab = key }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = label,
                        color = Color.White.copy(alpha = textAlpha),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }

    // Single LibraryCollectionPage: switching Following | Follower stays on the exact same page and smoothly crossfades rows
    val isFollowers = selectedTab == "followers"
    val activeItems: List<Any> = if (isFollowers) socialUi.connections else artists
    val activeTitle = if (isFollowers) "Followers" else "Following"

    LibraryCollectionPage<Any>(
        title = activeTitle,
        pageKey = "artists",
        items = activeItems,
        toEntry = { item ->
            if (item is SocialUserSearchHit) {
                CollectionEntry(
                    id = "u_${item.username}",
                    title = item.displayName,
                    subtitle = "@${item.username}",
                    thumbnailUrl = item.avatarUrl,
                )
            } else {
                val artist = item as com.mochyy.mochymusic.db.entities.Artist
                CollectionEntry(
                    id = artist.id,
                    title = artist.artist.name,
                    subtitle = monthlyAudienceMap[artist.id],
                    thumbnailUrl = artist.artist.thumbnailUrl,
                )
            }
        },
        countText = { count ->
            if (isFollowers) "$count Followers" else pluralStringResource(R.plurals.n_artist, count, count)
        },
        searchPlaceholder = if (isFollowers) "Search Followers..." else stringResource(R.string.lib_artists_search),
        onOpen = { item, _ ->
            if (item is SocialUserSearchHit) {
                navController.previousBackStackEntry?.savedStateHandle?.set("open_social_user", item.username)
                navController.navigateUp()
            } else {
                val artist = item as com.mochyy.mochymusic.db.entities.Artist
                navController.navigate("artist/${artist.id}")
            }
        },
        onMenu = { item ->
            if (item is com.mochyy.mochymusic.db.entities.Artist) {
                menuState.show { ArtistMenu(originalArtist = item, coroutineScope = scope, onDismiss = menuState::dismiss) }
            }
        },
        onPlay = { ordered, shuffle ->
            if (!isFollowers) {
                val library = songs
                val artistItems = ordered.filterIsInstance<com.mochyy.mochymusic.db.entities.Artist>()
                scope.playGathered(player, activeTitle, shuffle) {
                    val byArtist = library.flatMap { song -> song.artists.map { it.id to song } }.groupBy({ it.first }, { it.second })
                    artistItems.flatMap { byArtist[it.id].orEmpty() }
                }
            }
        },
        navController = navController,
        roundCovers = true,
        topBarEnd = topRightSelector,
    )
}

@Composable
internal fun LibraryPlaylistsPage(navController: NavController) {
    val viewModel: LibraryHomeViewModel = hiltViewModel()
    val playlists by viewModel.playlists.collectAsState()
    val resources = LocalContext.current.resources
    val database = LocalDatabase.current
    val player = LocalPlayerConnection.current
    val menuState = LocalMenuState.current
    val scope = rememberCoroutineScope()
    val title = stringResource(R.string.playlists)

    LibraryCollectionPage(
        title = title,
        pageKey = "playlists",
        items = playlists,
        toEntry = { playlist ->
            CollectionEntry(
                id = playlist.id,
                title = playlist.playlist.name,
                subtitle = resources.getQuantityString(R.plurals.lib_song_count, playlist.songCount, playlist.songCount),
                thumbnailUrl = playlist.thumbnails.firstOrNull(),
                // the same key Home's cards use, so the playlist opens growing out of its cover
                sharedElementKey = "playlist-${playlist.id}",
            )
        },
        countText = { pluralStringResource(R.plurals.n_playlist, it, it) },
        searchPlaceholder = stringResource(R.string.lib_playlists_search),
        onOpen = { playlist, _ -> navController.navigate("local_playlist/${playlist.id}") },
        onMenu = { playlist ->
            menuState.show {
                PlaylistMenu(playlist = playlist, coroutineScope = scope, onDismiss = menuState::dismiss, navController = navController)
            }
        },
        onPlay = { ordered, shuffle ->
            scope.playGathered(player, title, shuffle) { ordered.flatMap { list -> database.playlistSongs(list.id).first().map { it.song } } }
        },
        navController = navController,
    )
}
