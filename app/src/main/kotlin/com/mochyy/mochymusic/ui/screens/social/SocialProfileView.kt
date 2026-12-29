package com.mochyy.mochymusic.ui.screens.social

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.mochyy.mochymusic.ui.utils.stableSystemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.models.MediaMetadata
import com.mochyy.mochymusic.playback.queues.YouTubeQueue
import com.mochyy.mochymusic.social.SocialCatalog
import com.mochyy.mochymusic.social.SocialFeaturedSong
import com.mochyy.mochymusic.social.SocialLikesIndex
import com.mochyy.mochymusic.social.SocialProfile
import com.mochyy.mochymusic.social.SocialSongItem
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.constants.ProfileCardNumberKey
import com.mochyy.mochymusic.constants.ProfileJoinedEpochDayKey
import com.mochyy.mochymusic.ui.component.LocalMenuState
import com.mochyy.mochymusic.ui.player.menu.MenuRowSurface
import com.mochyy.mochymusic.ui.screens.recap.RecapAnchors
import com.mochyy.mochymusic.ui.screens.recap.RecapAvailability
import com.mochyy.mochymusic.ui.screens.recap.RecapRepository
import com.mochyy.mochymusic.ui.screens.recap.RecapStoryData
import com.mochyy.mochymusic.ui.screens.recap.RecapStoryHost
import com.mochyy.mochymusic.ui.screens.recap.recapBarcodeCaption
import com.mochyy.mochymusic.ui.screens.recap.recapBarcodePayload
import com.mochyy.mochymusic.utils.rememberPreference
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import com.mochyy.mochymusic.ui.screens.library.LibraryImportBanner
import com.mochyy.mochymusic.ui.screens.library.showLibraryImportSheet
import com.mochyy.mochymusic.ui.screens.search.SearchHorizontalPadding
import com.mochyy.mochymusic.ui.theme.CircleShape
import com.mochyy.mochymusic.ui.theme.InterFontFamily
import com.mochyy.mochymusic.ui.theme.RoundedCornerShape
import androidx.compose.ui.layout.onPlaced
import com.mochyy.mochymusic.ui.screens.profile.ProfileMorphHost
import com.mochyy.mochymusic.ui.screens.profile.ProfileNameStyle
import com.mochyy.mochymusic.ui.screens.profile.ProfileTagStyle
import com.mochyy.mochymusic.ui.screens.profile.rememberProfileMorphState
import com.mochyy.mochymusic.ui.screens.profile.zoomsAwayFor
import com.mochyy.mochymusic.viewmodels.HistoryViewModel
import com.mochyy.mochymusic.viewmodels.LibraryHomeViewModel
import com.mochyy.mochymusic.viewmodels.UserProfileViewModel

private val DarkBg = Color.Black
private val AccentBlue = Color(0xFF3B82F6)

@Composable
fun SocialProfileView(
    navController: NavController,
    profile: SocialProfile,
    catalog: SocialCatalog?,
    likesIndex: SocialLikesIndex?,
    songs: List<SocialSongItem>,
    isOwnProfile: Boolean,
    isLockedPrivate: Boolean,
    followSent: Boolean,
    loadingMoreSongs: Boolean,
    pendingRequestsCount: Int,
    onOpenSearch: () -> Unit,
    onOpenRequests: () -> Unit,
    onOpenEdit: () -> Unit,
    onOpenFeaturedPicker: () -> Unit,
    onFollowClick: () -> Unit,
    onOpenImport: () -> Unit,
    onLoadMoreSongs: () -> Unit,
    onBackToMyProfile: (() -> Unit)? = null,
    onHomeClick: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    hideAvatarDuringMorph: Boolean = false,
    onAvatarBoundsChanged: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current
    val menuState = LocalMenuState.current
    val (cardNumberPref) = rememberPreference(ProfileCardNumberKey, "")
    val (joinedEpochDay) = rememberPreference(ProfileJoinedEpochDayKey, -1L)
    val totalListeningMs by remember(database) { database.totalListeningTimeMs() }.collectAsState(initial = 0L)
    var monthlyRecapStory by remember { mutableStateOf<Pair<RecapStoryData, RecapAnchors>?>(null) }
    var monthlyBannerBounds by remember { mutableStateOf(Rect.Zero) }
    val libraryViewModel: LibraryHomeViewModel = hiltViewModel()
    val historyViewModel: HistoryViewModel = hiltViewModel()
    val userProfileViewModel: UserProfileViewModel = hiltViewModel()
    val profileMorph = rememberProfileMorphState()

    val localSongs by libraryViewModel.songs.collectAsState()
    val localFollowedArtists by libraryViewModel.bookmarkedArtists.collectAsState()
    val localHistory by historyViewModel.events.collectAsState()
    val localAlbums by libraryViewModel.albums.collectAsState()
    val localPlaylists by libraryViewModel.playlists.collectAsState()
    val localLiked by libraryViewModel.likedSongs.collectAsState()
    val importProgress by libraryViewModel.importProgress.collectAsState()

    // For viewing another user's cards: 0 = Liked Songs, 1 = Playlists, 2 = Albums, 3 = Recently Played
    var friendSection by remember(profile.username) { mutableIntStateOf(0) }
    val statusTop = WindowInsets.stableSystemBars.asPaddingValues().calculateTopPadding()
    val today = remember { LocalDate.now() }
    val monthName = remember(today) {
        today.month.getDisplayName(JavaTextStyle.FULL, Locale.getDefault())
    }
    val monthNumber = remember(today) {
        today.monthValue.toString().padStart(2, '0')
    }
    val downloadedCount = remember(localSongs) { localSongs.count { it.song.isDownloaded } }

    fun playSong(item: SocialSongItem) {
        val meta = MediaMetadata(
            id = item.id,
            title = item.title,
            artists = listOf(MediaMetadata.Artist(id = null, name = item.artist)),
            duration = (item.durationMs / 1000L).toInt(),
            thumbnailUrl = item.thumbnailUrl,
        )
        playerConnection?.playQueue(YouTubeQueue.radio(meta))
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zoomsAwayFor(profileMorph),
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .onPlaced {
                profileMorph.cardSlot = it
                profileMorph.card.root = it
            }
            .background(DarkBg),
        contentPadding = PaddingValues(bottom = 140.dp),
    ) {
        fun playFeatured(item: SocialFeaturedSong) {
            val meta = MediaMetadata(
                id = item.id,
                title = item.title,
                artists = listOf(MediaMetadata.Artist(id = null, name = item.artist)),
                duration = item.durationSec,
                thumbnailUrl = item.thumbnailUrl,
            )
            playerConnection?.playQueue(YouTubeQueue.radio(meta))
            if (item.startSec > 0) {
                playerConnection?.seekTo(item.startSec * 1000L)
            }
        }

        // Full-bleed Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(370.dp + statusTop),
            ) {
                if (!profile.bannerUrl.isNullOrBlank()) {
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
                                    listOf(Color(0xFF1E3A8A), Color(0xFF312E81), Color(0xFF0F172A)),
                                )
                            ),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.25f),
                                0.45f to Color.Black.copy(alpha = 0.45f),
                                0.85f to DarkBg.copy(alpha = 0.92f),
                                1.0f to DarkBg,
                            )
                        ),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = statusTop + 14.dp, start = 20.dp, end = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Top-left app icon at exact Home position & size
                    Icon(
                        painter = painterResource(R.drawable.ic_mochy_mark),
                        contentDescription = "Prosperity Music",
                        tint = com.mochyy.mochymusic.ui.theme.LookTheme.ink ?: Color.Unspecified,
                        modifier = Modifier
                            .size(31.dp, 34.dp)
                            .then(
                                if (onHomeClick != null) {
                                    Modifier.clickable(
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                        indication = null,
                                        onClick = onHomeClick,
                                    )
                                } else Modifier
                            ),
                    )

                    val showNavBar by com.mochyy.mochymusic.utils.rememberPreference(com.mochyy.mochymusic.constants.ShowNavBarKey, defaultValue = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (onBackToMyProfile != null) {
                            HeaderCircleButton(label = "Me", onClick = onBackToMyProfile)
                        }
                        if (!showNavBar) {
                            HeaderCircleIcon(icon = Icons.Rounded.Search, onClick = onOpenSearch)
                        }
                        if (isOwnProfile) {
                            HeaderCircleIcon(
                                icon = Icons.Rounded.Settings,
                                onClick = {
                                    onOpenSettings?.invoke()
                                        ?: navController.navigate(com.mochyy.mochymusic.ui.screens.Screens.Settings.route)
                                },
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    AsyncImage(
                        model = profile.avatarUrl,
                        contentDescription = profile.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .onGloballyPositioned { coords -> onAvatarBoundsChanged?.invoke(coords.boundsInRoot()) }
                            .onPlaced { profileMorph.card.photo = it }
                            .graphicsLayer { alpha = if (hideAvatarDuringMorph || profileMorph.coversCard) 0f else 1f }
                            .size(68.dp)
                            .clip(CircleShape)
                            .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                            .background(Color(0xFF1E293B))
                            .then(
                                if (isOwnProfile) Modifier.clickable { profileMorph.open() }
                                else Modifier
                            ),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "Hey, I\u2019m ",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 34.sp,
                            lineHeight = 38.sp,
                            letterSpacing = (-0.04).em,
                            color = Color.White,
                            maxLines = 1,
                        )
                        Text(
                            text = profile.displayName.ifBlank { profile.username },
                            style = ProfileNameStyle.copy(fontSize = 34.sp, lineHeight = 38.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { profileMorph.card.nameLayout = it },
                            modifier = Modifier
                                .onPlaced { profileMorph.card.name = it }
                                .graphicsLayer { alpha = if (profileMorph.coversCard) 0f else 1f },
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    val isPrivateProfile = profile.visibility.equals("private", ignoreCase = true)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (isPrivateProfile) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = if (isPrivateProfile) "Private profile" else "Public profile",
                            tint = if (isPrivateProfile) Color(0xFFFCD34D) else Color(0xFF6EE7B7),
                            modifier = Modifier
                                .size(13.dp)
                                .graphicsLayer { alpha = if (profileMorph.coversCard) 0f else 0.9f },
                        )
                        Text(
                            text = "@${profile.username}",
                            style = ProfileTagStyle.copy(fontSize = 13.5.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { profileMorph.card.numberLayout = it },
                            modifier = Modifier
                                .onPlaced { profileMorph.card.number = it }
                                .graphicsLayer { alpha = if (profileMorph.coversCard) 0f else 1f },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = profile.bio.ifBlank {
                            "A little space for my music, playlists, and favorite artists."
                        },
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (!isOwnProfile) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable { onFollowClick() }
                                    .padding(horizontal = 20.dp, vertical = 11.dp),
                            ) {
                                Text(
                                    text = if (followSent) "Requested" else "Follow",
                                    color = Color.Black,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                )
                            }
                        }

                        // Featured Song (30s) pill next to Edit / Follow
                        val featured = profile.featuredSong
                        if (isOwnProfile || featured != null) {
                            val hasCover = !featured?.thumbnailUrl.isNullOrBlank()
                            Row(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                    .clickable {
                                        if (isOwnProfile || featured != null) {
                                            onOpenFeaturedPicker()
                                        }
                                    }
                                    .padding(
                                        start = if (hasCover) 7.dp else 14.dp,
                                        end = 14.dp,
                                        top = if (hasCover) 7.dp else 10.dp,
                                        bottom = if (hasCover) 7.dp else 10.dp,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (hasCover) {
                                    AsyncImage(
                                        model = featured?.thumbnailUrl,
                                        contentDescription = featured?.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF1E293B)),
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isOwnProfile) Icons.Rounded.MusicNote else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    text = if (featured != null) "${featured.label}: ${featured.title}" else "Profile Anthem",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (profile.xUrl.isNotBlank()) {
                            WhiteCircleSocialText("𝕏") {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(profile.xUrl))) }
                            }
                        }
                        if (profile.instagramUrl.isNotBlank()) {
                            WhiteCircleSocialText("IG") {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(profile.instagramUrl))) }
                            }
                        }
                        WhiteCircleSocialIcon(R.drawable.github) {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/${profile.username}/prosperity-inbox"))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Followers / Following Pills Strip + subtle divider
        item {
            val displayFollowers = profile.followerCount
            val displayFollowing = if (isOwnProfile) {
                localFollowedArtists.size + profile.followingCount
            } else {
                profile.followingCount
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                            .clickable { navController.navigate("library/artists?tab=following") }
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "$displayFollowing Following",
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                            .clickable { navController.navigate("library/artists?tab=followers") }
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "$displayFollowers Followers",
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = profile.visibility.uppercase(),
                            color = if (profile.visibility == "public") Color(0xFF6EE7B7) else Color(0xFFFCD34D),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = Color.White.copy(alpha = 0.10f),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
            }
        }

        if (isOwnProfile) {
            item {
                val pagerState = rememberPagerState(initialPage = 1500, pageCount = { 3000 })
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(2600L)
                        if (pagerState.isScrollInProgress) {
                            snapshotFlow { pagerState.isScrollInProgress }.first { !it }
                            continue
                        }
                        pagerState.animateScrollToPage(
                            page = pagerState.currentPage + 1,
                            animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
                        )
                    }
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(6.dp))
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        key = { it },
                        contentPadding = PaddingValues(horizontal = SearchHorizontalPadding),
                        pageSpacing = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(124.dp),
                    ) { page ->
                        when (page % 3) {
                            0 -> LibraryImportBanner(
                                progress = importProgress,
                                onOpenSheet = { menuState.showLibraryImportSheet() },
                                onOpenProgress = onOpenImport,
                                modifier = Modifier.fillMaxSize(),
                            )
                            1 -> MonthlyRecapBanner(
                                label = "Monthly Recap",
                                monthName = monthName,
                                monthNumber = monthNumber,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onGloballyPositioned { monthlyBannerBounds = it.boundsInRoot() },
                                onClick = {
                                    scope.launch {
                                        val r = RecapRepository.recapFor(database, today, force = true)
                                        if (r is RecapAvailability.Ready) {
                                            val joinedDate = if (joinedEpochDay >= 0L) LocalDate.ofEpochDay(joinedEpochDay) else today
                                            val joinedText = joinedDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
                                            val rect = if (monthlyBannerBounds.width > 0f) monthlyBannerBounds else Rect(0f, 0f, 360f, 185f)
                                            monthlyRecapStory = RecapStoryData(
                                                stats = r.stats,
                                                monthProgress = r.monthProgressPercent,
                                                username = profile.displayName.ifBlank { profile.username },
                                                photo = profile.avatarUrl?.ifBlank { null },
                                                cardNumber = cardNumberPref.ifBlank { "00000000000" },
                                                joinedText = "Joined $joinedText",
                                                joinedDate = joinedDate,
                                                allTimeMs = totalListeningMs,
                                            ) to RecapAnchors(
                                                expandedCard = rect,
                                                headerCard = rect,
                                                headerHeight = rect.bottom,
                                                topInset = with(density) { statusTop.toPx() },
                                            )
                                        } else {
                                            android.widget.Toast.makeText(
                                                context,
                                                "Play a song first to unlock your Monthly Recap",
                                                android.widget.Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    }
                                },
                            )
                            else -> LocalisedSoundtracksCard(
                                modifier = Modifier.fillMaxSize(),
                                onCardClick = { navController.navigate("localised_soundtrack") },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(3) { idx ->
                            val active = (pagerState.currentPage % 3) == idx
                            Box(
                                modifier = Modifier
                                    .height(4.dp)
                                    .width(if (active) 16.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) Color.White.copy(alpha = 0.85f)
                                        else Color.White.copy(alpha = 0.25f),
                                    ),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }

            item {
                Column(
                    modifier = Modifier.padding(horizontal = SearchHorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LikedSongsCard(
                            likedCount = localLiked.size,
                            title = stringResource(R.string.liked),
                            modifier = Modifier.weight(1f),
                            onClick = { navController.navigate("auto_playlist/liked") },
                        )
                        DownloadsCard(
                            downloadCount = downloadedCount,
                            modifier = Modifier.weight(1f),
                            onClick = { navController.navigate("auto_playlist/downloaded") },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PlaylistsCard(
                            title = stringResource(R.string.playlists),
                            playlistCount = localPlaylists.size,
                            coverUrls = localPlaylists.flatMap { it.thumbnails }.distinct().take(3),
                            modifier = Modifier.weight(1f),
                            onClick = { navController.navigate("library/playlists") },
                        )
                        AlbumsCard(
                            title = stringResource(R.string.albums),
                            albumCount = localAlbums.size,
                            coverUrl = localAlbums.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl,
                            modifier = Modifier.weight(1f),
                            onClick = { navController.navigate("library/albums") },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SongsCard(
                            songCount = localSongs.size,
                            title = stringResource(R.string.songs),
                            modifier = Modifier.weight(1f),
                            onClick = { navController.navigate("library/songs") },
                        )
                        RecentlyPlayedCard(
                            playedCount = localHistory?.values?.sumOf { it.size } ?: 0,
                            modifier = Modifier.weight(1f),
                            onClick = { navController.navigate("history") },
                        )
                    }
                }
            }
        } else if (isLockedPrivate) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF1E1B2E))
                        .padding(18.dp),
                ) {
                    Text(
                        "🔒 This account is Private. Send a Follow Request to view their songs, playlists, and albums.",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                    )
                }
            }
        } else {
            // Friend's profile using the same Settings-style Bento cards
            val playlists = catalog?.playlists.orEmpty()
            val albums = catalog?.albums.orEmpty()
            val recent = catalog?.recentSongs.orEmpty()
            item {
                Spacer(Modifier.height(14.dp))
                Column(
                    modifier = Modifier.padding(horizontal = SearchHorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SettingsStyleBentoCard(
                            title = stringResource(R.string.songs),
                            count = likesIndex?.total ?: songs.size,
                            icon = Icons.Rounded.MusicNote,
                            accentColor = Color(0xFF60A5FA),
                            onClick = { friendSection = 0 },
                            modifier = Modifier.weight(1f),
                        )
                        SettingsStyleBentoCard(
                            title = stringResource(R.string.playlists),
                            count = playlists.size,
                            icon = Icons.Rounded.QueueMusic,
                            accentColor = Color(0xFF34D399),
                            onClick = { friendSection = 1 },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SettingsStyleBentoCard(
                            title = stringResource(R.string.albums),
                            count = albums.size,
                            icon = Icons.Rounded.Album,
                            accentColor = Color(0xFFA78BFA),
                            onClick = { friendSection = 2 },
                            modifier = Modifier.weight(1f),
                        )
                        SettingsStyleBentoCard(
                            title = "Recent",
                            count = recent.size,
                            icon = Icons.Rounded.History,
                            accentColor = Color(0xFFFB923C),
                            onClick = { friendSection = 3 },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            when (friendSection) {
                0 -> {
                    items(songs, key = { it.id }) { song ->
                        SimpleMediaRow(song.title, song.artist, song.thumbnailUrl) { playSong(song) }
                    }
                    if (likesIndex != null && songs.size < likesIndex.total) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                                OutlinedButton(
                                    onClick = onLoadMoreSongs,
                                    enabled = !loadingMoreSongs,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(if (loadingMoreSongs) "Loading next 100..." else "Load More (${songs.size}/${likesIndex.total})")
                                }
                            }
                        }
                    }
                }
                1 -> items(playlists, key = { "pl_${it.id}" }) { pl ->
                    SimpleMediaRow(pl.title, "${pl.songCount} songs", pl.coverUrl)
                }
                2 -> items(albums, key = { "alb_${it.id}" }) { alb ->
                    SimpleMediaRow(alb.title, alb.artist, alb.thumbnailUrl)
                }
                3 -> items(recent, key = { "rec_${it.id}" }) { song ->
                    SimpleMediaRow(song.title, song.artist, song.thumbnailUrl) { playSong(song) }
                }
            }
        }
    }
    }
    if (isOwnProfile) {
        ProfileMorphHost(
            state = profileMorph,
            username = profile.displayName.ifBlank { profile.username },
            photo = profile.avatarUrl?.ifBlank { null },
            cardNumber = profile.username,
            navController = navController,
            viewModel = userProfileViewModel,
            onOpenEdit = onOpenEdit,
        )
    }
    monthlyRecapStory?.let { (data, anchors) ->
        val payload = recapBarcodePayload(data.stats.range)
        val caption = recapBarcodeCaption(payload, data.cardNumber)
        RecapStoryHost(
            data = data,
            anchors = anchors,
            payload = payload,
            caption = caption,
            directFromBanner = true,
            onCovered = {},
            onReturned = {},
            onClosed = { monthlyRecapStory = null },
        )
    }
    }
}

@Composable
private fun HeaderCircleIcon(icon: ImageVector, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun HeaderCircleButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
    }
}

@Composable
private fun WhiteCircleSocialText(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    }
}

@Composable
private fun WhiteCircleSocialIcon(icon: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SettingsStyleBentoCard(
    title: String,
    count: Int,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 122.dp,
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(Color(0xFF121215))
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .clickable(onClick = onClick),
    ) {
        // Large corner watermark icon slightly cropped outside the right edge
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor.copy(alpha = 0.22f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 18.dp, y = (-4).dp)
                .size(96.dp)
                .rotate(-14f),
        )
        // Bottom-start plain white icon, title, and count with clean padding
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 15.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "$count",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.72f),
            )
        }
    }
}

@Composable
private fun SimpleMediaRow(
    title: String,
    subtitle: String,
    thumbUrl: String?,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MenuRowSurface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = thumbUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1E293B)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
