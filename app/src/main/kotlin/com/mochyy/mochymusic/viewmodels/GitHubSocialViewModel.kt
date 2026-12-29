package com.mochyy.mochymusic.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.social.DeviceCodePrompt
import com.mochyy.mochymusic.social.GitHubSession
import com.mochyy.mochymusic.social.GitHubSocialAuth
import com.mochyy.mochymusic.social.GitHubSocialRepository
import com.mochyy.mochymusic.social.SocialCatalog
import com.mochyy.mochymusic.social.SocialCommunityFeaturedItem
import com.mochyy.mochymusic.social.SocialFeaturedSong
import com.mochyy.mochymusic.social.SocialFollowRequest
import com.mochyy.mochymusic.social.SocialLikesIndex
import com.mochyy.mochymusic.social.SocialProfile
import com.mochyy.mochymusic.social.SocialSongItem
import com.mochyy.mochymusic.social.SocialUserSearchHit
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GitHubSocialUiState(
    val busy: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val devicePrompt: DeviceCodePrompt? = null,
    val searchQuery: String = "",
    val searchResults: List<SocialUserSearchHit> = emptyList(),
    val incomingRequests: List<SocialFollowRequest> = emptyList(),
    val followSentTo: Set<String> = emptySet(),
    val viewedProfile: SocialProfile? = null,
    val viewedCatalog: SocialCatalog? = null,
    val viewedIndex: SocialLikesIndex? = null,
    val viewedSongs: List<SocialSongItem> = emptyList(),
    val isLockedPrivate: Boolean = false,
    val loadedPages: Int = 0,
    val loadingMoreSongs: Boolean = false,
    val connections: List<SocialUserSearchHit> = emptyList(),
    val connectionsTitle: String = "",
    val communityFeatured: List<SocialCommunityFeaturedItem> = emptyList(),
)

@HiltViewModel
class GitHubSocialViewModel @Inject constructor(
    private val auth: GitHubSocialAuth,
    private val repo: GitHubSocialRepository,
    private val database: MusicDatabase,
) : ViewModel() {

    val session: StateFlow<GitHubSession?> = auth.session
    private val _ui = MutableStateFlow(GitHubSocialUiState())
    val ui: StateFlow<GitHubSocialUiState> = _ui.asStateFlow()

    private var pollJob: Job? = null
    private var loadedRequestsFor: String? = null

    init {
        viewModelScope.launch {
            auth.refreshUserIfNeeded()
        }
    }

    fun defaultClientId(): String = auth.defaultClientId()

    fun isDeviceFlowConfigured(): Boolean = auth.isDeviceFlowConfigured()

    fun cancelDeviceLogin() {
        pollJob?.cancel()
        _ui.update { it.copy(busy = false, devicePrompt = null) }
    }

    fun startDeviceLogin(clientId: String) {
        pollJob?.cancel()
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, errorMessage = null, statusMessage = null) }
            auth.startDeviceFlow(clientId).onSuccess { prompt ->
                _ui.update { it.copy(busy = false, devicePrompt = prompt) }
                pollJob = viewModelScope.launch {
                    auth.pollDeviceToken(clientId, prompt)
                        .onSuccess { sess ->
                            _ui.update {
                                it.copy(
                                    devicePrompt = null,
                                    statusMessage = "Signed in as @${sess.username}",
                                )
                            }
                            refreshRequests()
                            openUserProfile(sess.username)
                        }
                        .onFailure { err ->
                            _ui.update { it.copy(devicePrompt = null, errorMessage = err.message) }
                        }
                }
            }.onFailure { err ->
                _ui.update { it.copy(busy = false, errorMessage = err.message) }
            }
        }
    }

    fun signInWithToken(token: String) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, errorMessage = null, statusMessage = null) }
            auth.signInWithToken(token)
                .onSuccess { sess ->
                    _ui.update { it.copy(busy = false, statusMessage = "Signed in as @${sess.username}") }
                    refreshRequests()
                    openUserProfile(sess.username)
                }
                .onFailure { err ->
                    _ui.update { it.copy(busy = false, errorMessage = err.message) }
                }
        }
    }

    fun signOut() {
        pollJob?.cancel()
        auth.signOut()
        _ui.value = GitHubSocialUiState(statusMessage = "Signed out from GitHub Social")
    }

    fun syncMyProfile(
        displayName: String,
        bio: String,
        isPrivate: Boolean,
        xUrl: String = "",
        instagramUrl: String = "",
    ) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, errorMessage = null, statusMessage = null) }
            repo.syncMyProfile(displayName, bio, isPrivate, xUrl, instagramUrl)
                .onSuccess { profile ->
                    _ui.update {
                        it.copy(
                            busy = false,
                            viewedProfile = profile,
                            statusMessage = "Synced @${profile.username} (${profile.likedCount} liked songs, ${profile.visibility})",
                        )
                    }
                    openUserProfile(profile.username)
                }
                .onFailure { err ->
                    _ui.update { it.copy(busy = false, errorMessage = err.message) }
                }
        }
    }

    fun uploadProfileImage(isBanner: Boolean, webpBytes: ByteArray) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, errorMessage = null, statusMessage = null) }
            repo.uploadProfileImage(isBanner, webpBytes)
                .onSuccess { url ->
                    val current = _ui.value.viewedProfile
                    val sess = session.value
                    val updated = repo.syncMyProfile(
                        displayName = current?.displayName ?: sess?.displayName.orEmpty(),
                        bio = current?.bio.orEmpty(),
                        isPrivate = (current?.visibility ?: "private") == "private",
                        xUrl = current?.xUrl.orEmpty(),
                        instagramUrl = current?.instagramUrl.orEmpty(),
                        avatarUrlOverride = if (!isBanner) url else current?.avatarUrl,
                        bannerUrlOverride = if (isBanner) url else current?.bannerUrl,
                    ).getOrNull()
                    if (!isBanner) auth.updateAvatarUrl(url)
                    _ui.update {
                        it.copy(
                            busy = false,
                            viewedProfile = updated ?: it.viewedProfile,
                            statusMessage = if (isBanner) "Banner updated!" else "Avatar updated!",
                        )
                    }
                }
                .onFailure { err ->
                    _ui.update { it.copy(busy = false, errorMessage = err.message) }
                }
        }
    }

    fun updateSearchQuery(query: String) {
        _ui.update { it.copy(searchQuery = query) }
    }

    fun searchUsers() {
        val q = _ui.value.searchQuery
        if (q.isBlank()) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, errorMessage = null) }
            repo.searchUsers(q)
                .onSuccess { hits ->
                    _ui.update { it.copy(busy = false, searchResults = hits) }
                }
                .onFailure { err ->
                    _ui.update { it.copy(busy = false, errorMessage = err.message) }
                }
        }
    }

    fun openUserProfile(username: String, force: Boolean = false) {
        if (!force && _ui.value.viewedProfile?.username.equals(username, ignoreCase = true) && !_ui.value.busy) {
            return
        }
        viewModelScope.launch {
            val cachedProfile = repo.cachedProfile(username)
            val cachedIndex = repo.cachedLikesIndex(username)
            val cachedCatalog = repo.cachedCatalog(username)
            val cachedFirstPage = if (cachedIndex != null && cachedIndex.pages > 0) {
                repo.cachedLikesPage(username, 0)
            } else emptyList()

            _ui.update {
                it.copy(
                    busy = cachedProfile == null,
                    errorMessage = null,
                    isLockedPrivate = false,
                    viewedProfile = cachedProfile ?: it.viewedProfile,
                    viewedIndex = cachedIndex ?: it.viewedIndex,
                    viewedCatalog = cachedCatalog ?: it.viewedCatalog,
                    viewedSongs = if (cachedFirstPage.isNotEmpty()) cachedFirstPage else it.viewedSongs,
                    loadedPages = if (cachedFirstPage.isNotEmpty()) 1 else it.loadedPages,
                )
            }

            auth.refreshUserIfNeeded(force = force)
            val (profileRes, indexRes, catalogRes, firstPageRes) = coroutineScope {
                val p = async { repo.loadProfile(username) }
                val idx = async { repo.loadLikesIndex(username) }
                val cat = async { repo.loadCatalog(username) }
                val pg = async { repo.loadLikesPage(username, 0) }
                listOf(p, idx, cat, pg)
            }
            @Suppress("UNCHECKED_CAST")
            val profile = (profileRes.await() as Result<SocialProfile>).getOrElse { err ->
                val sess = session.value
                val fallback = cachedProfile ?: if (sess != null && sess.username.equals(username, ignoreCase = true)) {
                    SocialProfile(
                        username = sess.username,
                        displayName = sess.displayName.ifBlank { sess.username },
                        avatarUrl = sess.avatarUrl,
                        visibility = "private",
                    )
                } else null
                val expiredHint = if (auth.authExpired.value && sess != null && sess.username.equals(username, ignoreCase = true)) {
                    "GitHub token expired — tap Sign Out and Sign In again."
                } else null
                _ui.update {
                    it.copy(
                        busy = false,
                        viewedProfile = fallback,
                        errorMessage = expiredHint ?: if (fallback == null) err.message else null,
                    )
                }
                return@launch
            }
            if (profile.username.equals(session.value?.username, ignoreCase = true)) {
                auth.updateAvatarUrl(profile.avatarUrl)
            }
            @Suppress("UNCHECKED_CAST")
            val index = (indexRes.await() as Result<SocialLikesIndex>).getOrNull() ?: cachedIndex
            @Suppress("UNCHECKED_CAST")
            val catalog = (catalogRes.await() as Result<SocialCatalog>).getOrNull() ?: cachedCatalog
            val locked = index == null && catalog == null && profile.visibility == "private" &&
                !profile.username.equals(session.value?.username, ignoreCase = true)
            @Suppress("UNCHECKED_CAST")
            val firstPage = if (index != null && index.pages > 0) {
                (firstPageRes.await() as Result<List<SocialSongItem>>).getOrDefault(cachedFirstPage)
            } else emptyList()
            _ui.update {
                it.copy(
                    busy = false,
                    viewedProfile = profile,
                    viewedIndex = index,
                    viewedCatalog = catalog,
                    viewedSongs = firstPage,
                    isLockedPrivate = locked,
                    loadedPages = if (firstPage.isNotEmpty()) 1 else 0,
                )
            }
        }
    }

    fun loadNextSongsPage() {
        val state = _ui.value
        val profile = state.viewedProfile ?: return
        val index = state.viewedIndex ?: return
        if (state.loadingMoreSongs || state.loadedPages >= index.pages) return
        viewModelScope.launch {
            _ui.update { it.copy(loadingMoreSongs = true) }
            val next = repo.loadLikesPage(profile.username, state.loadedPages).getOrDefault(emptyList())
            _ui.update {
                it.copy(
                    loadingMoreSongs = false,
                    viewedSongs = it.viewedSongs + next,
                    loadedPages = it.loadedPages + 1,
                )
            }
        }
    }

    fun sendFollowRequest(targetUsername: String) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, errorMessage = null, statusMessage = null) }
            repo.sendFollowRequest(targetUsername)
                .onSuccess {
                    _ui.update {
                        it.copy(
                            busy = false,
                            followSentTo = it.followSentTo + targetUsername.lowercase(),
                            statusMessage = "Follow request sent to @$targetUsername",
                        )
                    }
                }
                .onFailure { err ->
                    _ui.update { it.copy(busy = false, errorMessage = err.message) }
                }
        }
    }

    fun refreshRequests(force: Boolean = false) {
        val user = session.value?.username ?: return
        if (!force && loadedRequestsFor.equals(user, ignoreCase = true)) return
        loadedRequestsFor = user
        viewModelScope.launch {
            repo.loadIncomingRequests()
                .onSuccess { list -> _ui.update { it.copy(incomingRequests = list) } }
        }
    }

    fun refreshActiveProfile() {
        val target = _ui.value.viewedProfile?.username ?: session.value?.username ?: return
        refreshRequests(force = true)
        openUserProfile(target, force = true)
    }

    fun savedLyricsFor(songId: String): Flow<String?> =
        database.lyrics(songId).map { entity -> entity?.lyrics?.takeIf { it.isNotBlank() } }

    fun refreshCommunityFeatured() {
        viewModelScope.launch {
            repo.loadCommunityFeatured(session.value?.username)
                .onSuccess { list -> _ui.update { it.copy(communityFeatured = list) } }
        }
    }

    fun saveFeaturedSong(featured: SocialFeaturedSong?) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, errorMessage = null, statusMessage = null) }
            repo.saveFeaturedSong(featured)
                .onSuccess { updated ->
                    _ui.update {
                        it.copy(
                            busy = false,
                            viewedProfile = updated,
                            statusMessage = if (featured != null) "Featured 30s song saved to GitHub!" else "Featured song cleared.",
                        )
                    }
                }
                .onFailure { err ->
                    _ui.update { it.copy(busy = false, errorMessage = err.message) }
                }
        }
    }

    fun loadConnections(followers: Boolean) {
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    busy = true,
                    errorMessage = null,
                    connectionsTitle = if (followers) "Followers" else "Following",
                )
            }
            repo.loadConnections(followers)
                .onSuccess { list ->
                    _ui.update { it.copy(busy = false, connections = list) }
                }
                .onFailure { err ->
                    _ui.update { it.copy(busy = false, errorMessage = err.message) }
                }
        }
    }

    fun respondToRequest(req: SocialFollowRequest, accept: Boolean) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, errorMessage = null) }
            repo.respondToRequest(req, accept)
                .onSuccess {
                    _ui.update {
                        it.copy(
                            busy = false,
                            incomingRequests = it.incomingRequests.filterNot { r -> r.issueNumber == req.issueNumber },
                            statusMessage = if (accept) "Accepted @${req.fromUsername}" else "Declined @${req.fromUsername}",
                        )
                    }
                }
                .onFailure { err ->
                    _ui.update { it.copy(busy = false, errorMessage = err.message) }
                }
        }
    }
}
