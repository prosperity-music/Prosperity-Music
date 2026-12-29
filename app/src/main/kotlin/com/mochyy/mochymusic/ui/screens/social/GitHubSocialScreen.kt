package com.mochyy.mochymusic.ui.screens.social

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.social.SocialProfile
import com.mochyy.mochymusic.ui.component.LocalMenuState
import com.mochyy.mochymusic.ui.component.SubSettingsScaffold
import com.mochyy.mochymusic.ui.player.menu.MenuRowSurface
import com.mochyy.mochymusic.ui.screens.settings.importsync.ImportProgressRoute
import com.mochyy.mochymusic.ui.theme.CircleShape
import com.mochyy.mochymusic.ui.theme.RoundedCornerShape
import com.mochyy.mochymusic.viewmodels.GitHubSocialViewModel
import java.io.ByteArrayOutputStream

const val GitHubSocialRoute = "github_social"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitHubSocialScreen(
    navController: NavController,
    viewModel: GitHubSocialViewModel = (LocalContext.current as? androidx.activity.ComponentActivity)?.let {
        hiltViewModel(it)
    } ?: hiltViewModel(),
    onHomeClick: (() -> Unit)? = null,
    onOpenSearchClick: (() -> Unit)? = null,
    onOpenSettingsClick: (() -> Unit)? = null,
    hideAvatarDuringMorph: Boolean = false,
    onAvatarBoundsChanged: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
) {
    val session by viewModel.session.collectAsState()
    val ui by viewModel.ui.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val menuState = LocalMenuState.current

    val overlayState = com.mochyy.mochymusic.LocalHomeOverlayState.current
    // 0 = Profile Hero, 2 = Search Users, 3 = Follow Requests, 4 = Settings ("What do you want to do?")
    var overlayMode by remember { mutableIntStateOf(0) }
    LaunchedEffect(overlayState?.profileSubTab) {
        val sub = overlayState?.profileSubTab ?: return@LaunchedEffect
        val targetMode = when (sub) {
            1 -> 2
            2 -> 3
            3 -> 4
            else -> 0
        }
        if (overlayMode != targetMode) overlayMode = targetMode
    }
    LaunchedEffect(overlayMode) {
        val sub = when (overlayMode) {
            2 -> 1
            3 -> 2
            4 -> 3
            else -> 0
        }
        if (overlayState != null && overlayState.profileSubTab != sub) {
            overlayState.profileSubTab = sub
        }
    }
    var showAdvancedToken by remember { mutableStateOf(false) }
    var tokenInput by remember { mutableStateOf("") }

    var displayName by remember(session) { mutableStateOf(session?.displayName.orEmpty()) }
    var bio by remember(ui.viewedProfile?.bio) { mutableStateOf(ui.viewedProfile?.bio.orEmpty()) }
    var xUrl by remember(ui.viewedProfile?.xUrl) { mutableStateOf(ui.viewedProfile?.xUrl.orEmpty()) }
    var instagramUrl by remember(ui.viewedProfile?.instagramUrl) { mutableStateOf(ui.viewedProfile?.instagramUrl.orEmpty()) }
    var isPrivate by remember(ui.viewedProfile?.visibility) {
        mutableStateOf((ui.viewedProfile?.visibility ?: "private") == "private")
    }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            compressUriToWebp(context, uri, maxDim = 400)?.let { viewModel.uploadProfileImage(false, it) }
        }
    }
    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            compressUriToWebp(context, uri, maxDim = 1080)?.let { viewModel.uploadProfileImage(true, it) }
        }
    }

    LaunchedEffect(session?.username) {
        val s = session ?: return@LaunchedEffect
        viewModel.refreshRequests()
        viewModel.openUserProfile(s.username)
    }

    val pendingOpenUser = navController.currentBackStackEntry?.savedStateHandle?.get<String>("open_social_user")
    LaunchedEffect(pendingOpenUser) {
        if (!pendingOpenUser.isNullOrBlank()) {
            navController.currentBackStackEntry?.savedStateHandle?.remove<String>("open_social_user")
            viewModel.openUserProfile(pendingOpenUser)
        }
    }

    LaunchedEffect(ui.devicePrompt?.deviceCode) {
        val prompt = ui.devicePrompt ?: return@LaunchedEffect
        clipboard.setText(AnnotatedString(prompt.userCode))
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(prompt.verificationUri)))
        }
    }

    if (session == null) {
        SubSettingsScaffold(
            title = "Profile",
            onBack = { navController.navigateUp() },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusBanners(ui.statusMessage, ui.errorMessage)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MenuRowSurface)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Connect with GitHub", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(
                        "Create your Prosperity Music profile, share your library as Public or Private, and connect with friends.",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                    )
                    ui.devicePrompt?.let { prompt ->
                        Text("Code copied: ${prompt.userCode}", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                clipboard.setText(AnnotatedString(prompt.userCode))
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(prompt.verificationUri)))
                            }) { Text("Open GitHub Again") }
                            OutlinedButton(onClick = { viewModel.cancelDeviceLogin() }) { Text("Cancel") }
                        }
                    } ?: run {
                        if (viewModel.isDeviceFlowConfigured()) {
                            Button(
                                onClick = { viewModel.startDeviceLogin(viewModel.defaultClientId()) },
                                enabled = !ui.busy,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (ui.busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                else Text("Connect with GitHub")
                            }
                        }
                        Text(
                            text = if (showAdvancedToken) "Hide Advanced Token Login" else "Advanced: Use Personal Access Token",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp,
                            modifier = Modifier.clickable { showAdvancedToken = !showAdvancedToken },
                        )
                        if (showAdvancedToken) {
                            DarkInputField(
                                value = tokenInput,
                                onValueChange = { tokenInput = it },
                                placeholder = "GitHub Personal Access Token (repo + read:user)",
                            )
                            OutlinedButton(
                                onClick = { viewModel.signInWithToken(tokenInput) },
                                enabled = !ui.busy && tokenInput.isNotBlank(),
                            ) { Text("Connect with Token") }
                        }
                    }
                }
            }
        }
        return
    }

    val s = session!!
    val activeProfile = ui.viewedProfile ?: SocialProfile(
        username = s.username,
        displayName = s.displayName.ifBlank { s.username },
        avatarUrl = s.avatarUrl,
    )
    val isOwn = activeProfile.username.equals(s.username, ignoreCase = true)

    val subProgress = animateFloatAsState(
        targetValue = if (overlayMode == 0) 0f else 1f,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "profileSubProgress",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Keep SocialProfileView mounted so switching between Message/Notification/Setting/Profile never rebuilds the LazyColumn
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = subProgress.value
                    if (p > 0.001f) {
                        translationX = -size.width * 0.14f * p
                        alpha = (1f - 0.35f * p).coerceIn(0f, 1f)
                    }
                },
        ) {
            val pullRefreshState = rememberPullToRefreshState()
            Box(
                Modifier
                    .fillMaxSize()
                    .pullToRefresh(
                        state = pullRefreshState,
                        isRefreshing = ui.busy,
                        onRefresh = { viewModel.refreshActiveProfile() },
                    ),
            ) {
                SocialProfileView(
                    navController = navController,
                    profile = activeProfile,
                    catalog = ui.viewedCatalog,
                    likesIndex = ui.viewedIndex,
                    songs = ui.viewedSongs,
                    isOwnProfile = isOwn,
                    isLockedPrivate = ui.isLockedPrivate,
                    followSent = ui.followSentTo.contains(activeProfile.username.lowercase()),
                    loadingMoreSongs = ui.loadingMoreSongs,
                    pendingRequestsCount = ui.incomingRequests.size,
                    onOpenSearch = {
                        onOpenSearchClick?.invoke()
                            ?: navController.navigate(com.mochyy.mochymusic.ui.screens.Screens.Search.route)
                    },
                    onHomeClick = onHomeClick,
                    onOpenSettings = onOpenSettingsClick,
                    hideAvatarDuringMorph = hideAvatarDuringMorph,
                    onAvatarBoundsChanged = onAvatarBoundsChanged,
                    onOpenRequests = {
                        viewModel.refreshRequests(force = true)
                        overlayMode = 3
                    },
                    onOpenEdit = {
                        menuState.show(tag = "social_edit_profile") {
                            val sheetUi by viewModel.ui.collectAsState()
                            var sheetName by remember(s.username) { mutableStateOf(displayName) }
                            var sheetBio by remember(activeProfile.bio) { mutableStateOf(bio) }
                            var sheetX by remember(activeProfile.xUrl) { mutableStateOf(xUrl) }
                            var sheetIg by remember(activeProfile.instagramUrl) { mutableStateOf(instagramUrl) }
                            var sheetPrivate by remember(activeProfile.visibility) { mutableStateOf(isPrivate) }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    "Edit & Sync Profile",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                )
                                StatusBanners(sheetUi.statusMessage, sheetUi.errorMessage)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                        enabled = !sheetUi.busy,
                                        modifier = Modifier.weight(1f),
                                    ) { Text("Change Avatar") }
                                    OutlinedButton(
                                        onClick = { bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                        enabled = !sheetUi.busy,
                                        modifier = Modifier.weight(1f),
                                    ) { Text("Change Banner") }
                                }
                                DarkInputField(value = sheetName, onValueChange = { sheetName = it }, placeholder = "Display Name")
                                DarkInputField(value = sheetBio, onValueChange = { sheetBio = it }, placeholder = "Bio")
                                DarkInputField(value = sheetX, onValueChange = { sheetX = it }, placeholder = "X / Twitter URL (optional)")
                                DarkInputField(value = sheetIg, onValueChange = { sheetIg = it }, placeholder = "Instagram URL (optional)")
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Private Account", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Text("Only accepted followers can view your library", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                                    }
                                    Switch(checked = sheetPrivate, onCheckedChange = { sheetPrivate = it })
                                }
                                Button(
                                    onClick = {
                                        displayName = sheetName
                                        bio = sheetBio
                                        xUrl = sheetX
                                        instagramUrl = sheetIg
                                        isPrivate = sheetPrivate
                                        viewModel.syncMyProfile(sheetName, sheetBio, sheetPrivate, sheetX, sheetIg)
                                        menuState.dismiss()
                                    },
                                    enabled = !sheetUi.busy,
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text(if (sheetUi.busy) "Syncing..." else "Save & Sync to GitHub") }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.signOut()
                                        menuState.dismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("Sign Out (@${s.username})") }
                            }
                        }
                    },
                    onOpenFeaturedPicker = {
                        menuState.show(tag = "social_featured_song") {
                            FeaturedSongSheetContent(
                                activeProfile = activeProfile,
                                viewModel = viewModel,
                                onDismiss = menuState::dismiss,
                                readOnly = !isOwn,
                            )
                        }
                    },
                    onFollowClick = { viewModel.sendFollowRequest(activeProfile.username) },
                    onOpenImport = { navController.navigate(ImportProgressRoute) },
                    onLoadMoreSongs = { viewModel.loadNextSongsPage() },
                    onBackToMyProfile = if (!isOwn) {
                        { viewModel.openUserProfile(s.username) }
                    } else null,
                )
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullRefreshState,
                    isRefreshing = ui.busy,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding(),
                )
            }
        }

        AnimatedContent(
            targetState = overlayMode,
            transitionSpec = {
                fun tabOrder(mode: Int) = when (mode) {
                    2 -> 1
                    3 -> 2
                    4 -> 3
                    else -> 4
                }
                val forward = tabOrder(targetState) >= tabOrder(initialState)
                val enterSlide = slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { if (forward) it / 5 else -it / 5 }
                val exitSlide = slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { if (forward) -it / 6 else it / 6 }
                (enterSlide + fadeIn(tween(220))) togetherWith (exitSlide + fadeOut(tween(160)))
            },
            label = "profileSubPanelTransition",
            modifier = Modifier.fillMaxSize(),
        ) { mode ->
            when (mode) {
                0 -> Unit
                2 -> {
            SubSettingsScaffold(
                title = "Search Users",
                onBack = { overlayMode = 0 },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatusBanners(ui.statusMessage, ui.errorMessage)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            DarkInputField(
                                value = ui.searchQuery,
                                onValueChange = { viewModel.updateSearchQuery(it) },
                                placeholder = "Search @username or name (e.g. paj, rohn)",
                            )
                        }
                        Button(onClick = { viewModel.searchUsers() }, enabled = !ui.busy) { Text("Search") }
                    }
                    ui.searchResults.forEach { hit ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MenuRowSurface)
                                .clickable {
                                    viewModel.openUserProfile(hit.username)
                                    overlayMode = 0
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(model = hit.avatarUrl, contentDescription = null, modifier = Modifier.size(40.dp).clip(CircleShape))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(hit.displayName, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text("@${hit.username}", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                            }
                            if (!hit.username.equals(s.username, ignoreCase = true)) {
                                OutlinedButton(onClick = { viewModel.sendFollowRequest(hit.username) }) { Text("Follow") }
                            }
                        }
                    }
                }
            }
        }

        3 -> {
            SubSettingsScaffold(
                title = "Follow Requests",
                onBack = { overlayMode = 0 },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatusBanners(ui.statusMessage, ui.errorMessage)
                    OutlinedButton(onClick = { viewModel.refreshRequests() }) { Text("Refresh Requests") }
                    if (ui.incomingRequests.isEmpty()) {
                        Text("No pending follow requests.", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
                    } else {
                        ui.incomingRequests.forEach { req ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MenuRowSurface)
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AsyncImage(model = req.fromAvatarUrl, contentDescription = null, modifier = Modifier.size(38.dp).clip(CircleShape))
                                Spacer(Modifier.width(10.dp))
                                Text("@${req.fromUsername}", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Button(onClick = { viewModel.respondToRequest(req, true) }) { Text("Accept") }
                                Spacer(Modifier.width(6.dp))
                                OutlinedButton(onClick = { viewModel.respondToRequest(req, false) }) { Text("Decline") }
                            }
                        }
                    }
                }
            }
        }

        4 -> {
            com.mochyy.mochymusic.ui.screens.settings.ProfileScreen(
                navController = navController,
                onHomeClick = { overlayMode = 0 },
            )
        }
        }
        }
    }
}

@Composable
private fun StatusBanners(status: String?, error: String?) {
    status?.let { msg ->
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF163A2A))
                .padding(12.dp),
        ) {
            Text(msg, color = Color(0xFF6EE7B7), fontSize = 13.sp)
        }
    }
    error?.let { err ->
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF3E1820))
                .padding(12.dp),
        ) {
            Text(err, color = Color(0xFFFCA5A5), fontSize = 13.sp)
        }
    }
}

@Composable
private fun DarkInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = Color.White.copy(alpha = 0.45f), fontSize = 13.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
            cursorBrush = SolidColor(Color.White),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Suppress("DEPRECATION")
private fun compressUriToWebp(context: android.content.Context, uri: Uri, maxDim: Int): ByteArray? = runCatching {
    val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
    val scale = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height, 1f)
    val bmp = if (scale < 1f) {
        Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt().coerceAtLeast(1), (raw.height * scale).toInt().coerceAtLeast(1), true)
    } else raw
    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.WEBP, 82, out)
    out.toByteArray()
}.getOrNull()
