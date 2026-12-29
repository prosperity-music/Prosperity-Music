package com.mochyy.mochymusic.social

import android.content.Context
import com.mochyy.mochymusic.constants.SongSortType
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.db.entities.Song
import com.mochyy.mochymusic.utils.AppProxy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GitHubSocialRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: GitHubSocialAuth,
    private val database: MusicDatabase,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val etagCache = ConcurrentHashMap<String, Pair<String, String>>()
    private val diskCache by lazy { context.getSharedPreferences("github_social_cache", Context.MODE_PRIVATE) }

    private fun readDiskCache(url: String): Pair<String, String>? {
        val body = diskCache.getString("body:$url", null) ?: return null
        val etag = diskCache.getString("etag:$url", "").orEmpty()
        return etag to body
    }

    private fun writeDiskCache(url: String, etag: String, body: String) {
        diskCache.edit()
            .putString("etag:$url", etag)
            .putString("body:$url", body)
            .apply()
    }

    private fun clearDiskCache(url: String) {
        diskCache.edit()
            .remove("etag:$url")
            .remove("body:$url")
            .apply()
    }

    private val client by lazy {
        OkHttpClient.Builder()
            .dispatcher(AppProxy.dispatcher)
            .connectionPool(AppProxy.connectionPool)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", "Prosperity-Music-Android")
                        .build()
                )
            }
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private suspend fun requireValidSession(): GitHubSession {
        val current = auth.session.value ?: error("Sign in with GitHub first.")
        val token = auth.ensureValidToken()
            ?: error("GitHub session expired. Please Sign Out and Sign In again.")
        return if (token == current.accessToken) current else current.copy(accessToken = token)
    }

    private fun requireSession(): GitHubSession =
        auth.session.value ?: error("Sign in with GitHub first.")

    private fun Song.toSocialItem() = SocialSongItem(
        id = id,
        title = song.title,
        artist = artists.joinToString(", ") { it.name }.ifBlank { "Unknown" },
        durationMs = song.duration.toLong() * 1000L,
        thumbnailUrl = song.thumbnailUrl,
    )

    /** Ensures prosperity-inbox (public) and prosperity-data (public/private) repos exist, then syncs profile + catalog + chunked likes. */
    suspend fun syncMyProfile(
        displayName: String,
        bio: String,
        isPrivate: Boolean,
        xUrl: String = "",
        instagramUrl: String = "",
        avatarUrlOverride: String? = null,
        bannerUrlOverride: String? = null,
        featuredSongOverride: SocialFeaturedSong? = null,
        clearFeaturedSong: Boolean = false,
    ): Result<SocialProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val s = requireValidSession()
            val cleanName = displayName.takeIf { it.isNotBlank() && it != "null" }
                ?: s.displayName.takeIf { it.isNotBlank() && it != "null" }
                ?: s.username
            val nameSkeleton = PhoneticSkeleton.of(cleanName)
            val userSkeleton = PhoneticSkeleton.of(s.username)
            val skeletons = listOf(nameSkeleton, userSkeleton).filter { it.isNotBlank() }.distinct().joinToString(" ")
            val inboxDesc = "$cleanName (@${s.username}) · $skeletons · Prosperity Music"

            ensureRepo(s.accessToken, s.username, InboxRepo, private = false, description = inboxDesc)
            setRepoTopics(s.accessToken, s.username, InboxRepo, listOf(ProfileTopic))
            ensureRepo(s.accessToken, s.username, DataRepo, private = isPrivate, description = "Prosperity Music library data")

            val liked = database.likedSongs(SongSortType.CREATE_DATE, descending = true).first().map { it.toSocialItem() }
            val albums = database.albumsByCreateDateAsc().first().take(100).map {
                SocialAlbumItem(
                    id = it.id,
                    title = it.album.title,
                    artist = it.artists.joinToString(", ") { a -> a.name }.ifBlank { "Unknown" },
                    year = it.album.year,
                    songCount = it.album.songCount,
                    thumbnailUrl = it.album.thumbnailUrl,
                )
            }
            val playlists = database.playlistsByCreateDateAsc().first().take(100).map {
                SocialPlaylistItem(
                    id = it.id,
                    title = it.playlist.name,
                    songCount = it.songCount,
                    coverUrl = it.thumbnails.firstOrNull(),
                )
            }
            val recentSongs = database.events().first().take(50).map { it.song.toSocialItem() }.distinctBy { it.id }
            val downloadedSongs = database.downloadedSongsByCreateDateAsc().first().take(100).map { it.toSocialItem() }

            val existingProfile = loadProfile(s.username).getOrNull()
            val followerCount = countCollaborators(s.username, s.accessToken)
            val followedArtistsCount = database.artistsBookmarked(com.mochyy.mochymusic.constants.ArtistSortType.CREATE_DATE, true).first().size
            val followingCount = countFollowingRepos(s.accessToken) + followedArtistsCount

            val profile = SocialProfile(
                username = s.username,
                displayName = cleanName,
                bio = bio.trim(),
                avatarUrl = avatarUrlOverride ?: existingProfile?.avatarUrl ?: s.avatarUrl,
                bannerUrl = bannerUrlOverride ?: existingProfile?.bannerUrl,
                xUrl = xUrl.trim(),
                instagramUrl = instagramUrl.trim(),
                visibility = if (isPrivate) "private" else "public",
                likedCount = liked.size,
                followerCount = followerCount,
                followingCount = followingCount,
                featuredSong = if (clearFeaturedSong) null else (featuredSongOverride ?: existingProfile?.featuredSong),
                updatedAt = System.currentTimeMillis(),
            )
            putBytes(
                token = s.accessToken,
                owner = s.username,
                repo = InboxRepo,
                path = "profile.json",
                bytes = json.encodeToString(profile).toByteArray(Charsets.UTF_8),
                message = "Update Prosperity profile",
            )

            // Store liked songs in 100-song chunks so 10k+ songs never freeze the UI
            val chunks = liked.chunked(PageSize)
            val index = SocialLikesIndex(
                total = liked.size,
                pages = chunks.size,
                pageSize = PageSize,
                updatedAt = profile.updatedAt,
            )
            putBytes(
                token = s.accessToken,
                owner = s.username,
                repo = DataRepo,
                path = "likes/index.json",
                bytes = json.encodeToString(index).toByteArray(Charsets.UTF_8),
                message = "Update likes index (${liked.size} songs)",
            )
            chunks.forEachIndexed { page, slice ->
                putBytes(
                    token = s.accessToken,
                    owner = s.username,
                    repo = DataRepo,
                    path = "likes/page_$page.json",
                    bytes = json.encodeToString(slice).toByteArray(Charsets.UTF_8),
                    message = "Update likes page $page",
                )
            }

            val catalog = SocialCatalog(
                albums = albums,
                playlists = playlists,
                recentSongs = recentSongs,
                downloadedSongs = downloadedSongs,
                podcasts = emptyList(),
            )
            putBytes(
                token = s.accessToken,
                owner = s.username,
                repo = DataRepo,
                path = "library/catalog.json",
                bytes = json.encodeToString(catalog).toByteArray(Charsets.UTF_8),
                message = "Update library catalog",
            )
            profile
        }
    }

    /** Uploads avatar.webp or banner.webp directly to prosperity-inbox and returns its raw URL. */
    suspend fun uploadProfileImage(isBanner: Boolean, webpBytes: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val s = requireValidSession()
            val fileName = if (isBanner) "banner.webp" else "avatar.webp"
            putBytes(
                token = s.accessToken,
                owner = s.username,
                repo = InboxRepo,
                path = fileName,
                bytes = webpBytes,
                message = "Update $fileName",
            )
            "https://raw.githubusercontent.com/${s.username}/$InboxRepo/main/$fileName?t=${System.currentTimeMillis()}"
        }
    }

    /** Global phonetic + partial username search using GitHub Search API. */
    suspend fun searchUsers(rawQuery: String): Result<List<SocialUserSearchHit>> = withContext(Dispatchers.IO) {
        runCatching {
            val q = rawQuery.trim().removePrefix("@")
            if (q.isBlank()) return@runCatching emptyList()
            val token = auth.session.value?.accessToken
            val skeleton = PhoneticSkeleton.of(q)
            val topicRepos = fetchSearchRepos("topic:$ProfileTopic", token, perPage = 100)
            val queryExpr = if (skeleton.length >= 2 && skeleton != q.lowercase()) {
                "topic:$ProfileTopic ($q OR $skeleton)"
            } else {
                "topic:$ProfileTopic $q"
            }
            val directRepos = if (topicRepos.size >= 100) fetchSearchRepos(queryExpr, token, perPage = 25) else emptyList()
            val allRepos = (topicRepos + directRepos)
            val hits = buildList {
                for (repo in allRepos) {
                    val owner = repo.optJSONObject("owner") ?: continue
                    val login = owner.optString("login")
                    val desc = if (repo.isNull("description")) "" else repo.optString("description")
                    val rawDisplay = desc.substringBefore(" (@").trim()
                    val displayName = if (rawDisplay.isBlank() || rawDisplay == "null") login else rawDisplay
                    val score = maxOf(
                        PhoneticSkeleton.similarityScore(q, login),
                        PhoneticSkeleton.similarityScore(q, displayName),
                    )
                    if (score > 0 || login.contains(q, ignoreCase = true) || displayName.contains(q, ignoreCase = true)) {
                        add(
                            SocialUserSearchHit(
                                username = login,
                                displayName = displayName,
                                description = desc,
                                avatarUrl = owner.optString("avatar_url").takeIf { it.startsWith("https://") },
                                score = maxOf(score, 50),
                            )
                        )
                    }
                }
            }.distinctBy { it.username.lowercase() }.sortedByDescending { it.score }
            if (hits.isNotEmpty() || q.contains(" ")) return@runCatching hits
            val exact = loadProfile(q).getOrNull() ?: return@runCatching emptyList()
            listOf(
                SocialUserSearchHit(
                    username = exact.username,
                    displayName = exact.displayName,
                    description = exact.bio,
                    avatarUrl = exact.avatarUrl,
                    score = 100,
                )
            )
        }
    }

    private fun fetchSearchRepos(queryExpr: String, token: String?, perPage: Int): List<JSONObject> {
        val encoded = URLEncoder.encode(queryExpr, "UTF-8")
        val req = Request.Builder()
            .url("https://api.github.com/search/repositories?q=$encoded&per_page=$perPage")
            .header("Accept", "application/vnd.github+json")
            .apply { if (token != null) header("Authorization", "Bearer $token") }
            .build()
        val raw = client.newCall(req).execute().use { resp ->
            val text = resp.body.string()
            if (!resp.isSuccessful) error("Search failed (${resp.code})")
            text
        }
        val items = JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(items.length()) { i -> items.optJSONObject(i) }.filterNotNull()
    }

    /** Loads featured songs from other Prosperity Music profiles for the circular community marquee. */
    suspend fun loadCommunityFeatured(excludeUsername: String?): Result<List<SocialCommunityFeaturedItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = auth.session.value?.accessToken
            val repos = fetchSearchRepos("topic:$ProfileTopic sort:updated", token, perPage = 20)
            buildList {
                for (repo in repos) {
                    val owner = repo.optJSONObject("owner")?.optString("login")?.takeIf { it.isNotBlank() } ?: continue
                    if (excludeUsername != null && owner.equals(excludeUsername, ignoreCase = true)) continue
                    val profile = loadProfile(owner).getOrNull() ?: continue
                    val featured = profile.featuredSong ?: continue
                    add(
                        SocialCommunityFeaturedItem(
                            username = profile.username,
                            userAvatarUrl = profile.avatarUrl
                                ?: repo.optJSONObject("owner")?.optString("avatar_url")?.takeIf { it.startsWith("https://") },
                            song = featured,
                        )
                    )
                    if (size >= 12) break
                }
            }
        }
    }

    fun cachedProfile(username: String): SocialProfile? = runCatching {
        val url = "https://api.github.com/repos/$username/$InboxRepo/contents/profile.json"
        val raw = etagCache[url]?.second ?: readDiskCache(url)?.second ?: return null
        json.decodeFromString<SocialProfile>(raw)
    }.getOrNull()

    fun cachedCatalog(username: String): SocialCatalog? = runCatching {
        val url = "https://api.github.com/repos/$username/$DataRepo/contents/library/catalog.json"
        val raw = etagCache[url]?.second ?: readDiskCache(url)?.second ?: return null
        json.decodeFromString<SocialCatalog>(raw)
    }.getOrNull()

    fun cachedLikesIndex(username: String): SocialLikesIndex? = runCatching {
        val url = "https://api.github.com/repos/$username/$DataRepo/contents/likes/index.json"
        val raw = etagCache[url]?.second ?: readDiskCache(url)?.second ?: return null
        json.decodeFromString<SocialLikesIndex>(raw)
    }.getOrNull()

    fun cachedLikesPage(username: String, page: Int): List<SocialSongItem> = runCatching {
        val url = "https://api.github.com/repos/$username/$DataRepo/contents/likes/page_$page.json"
        val raw = etagCache[url]?.second ?: readDiskCache(url)?.second ?: return emptyList()
        json.decodeFromString<List<SocialSongItem>>(raw)
    }.getOrDefault(emptyList())

    suspend fun loadProfile(username: String): Result<SocialProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = getRawContent(username, InboxRepo, "profile.json")
                ?: error("No Prosperity Music profile found for @$username.")
            json.decodeFromString<SocialProfile>(raw)
        }
    }

    suspend fun loadCatalog(username: String): Result<SocialCatalog> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = getRawContent(username, DataRepo, "library/catalog.json")
                ?: error("Private or not synced yet.")
            json.decodeFromString<SocialCatalog>(raw)
        }
    }

    suspend fun loadLikesIndex(username: String): Result<SocialLikesIndex> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = getRawContent(username, DataRepo, "likes/index.json")
                ?: error("This profile's liked songs are private or not synced yet.")
            json.decodeFromString<SocialLikesIndex>(raw)
        }
    }

    suspend fun loadLikesPage(username: String, page: Int): Result<List<SocialSongItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = getRawContent(username, DataRepo, "likes/page_$page.json")
                ?: return@runCatching emptyList()
            json.decodeFromString<List<SocialSongItem>>(raw)
        }
    }

    suspend fun sendFollowRequest(targetUsername: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val s = requireValidSession()
            require(!targetUsername.equals(s.username, ignoreCase = true)) { "You cannot follow yourself." }
            val existing = listOpenFollowIssues(targetUsername, s.accessToken)
            if (existing.any { it.fromUsername.equals(s.username, ignoreCase = true) }) {
                return@runCatching
            }
            val payload = JSONObject()
                .put("title", "$FollowPrefix${s.username}")
                .put("body", "Prosperity Music follow request from @${s.username}.")
                .toString()
            val req = Request.Builder()
                .url("https://api.github.com/repos/$targetUsername/$InboxRepo/issues")
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer ${s.accessToken}")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Could not send follow request (${resp.code})")
            }
        }
    }

    suspend fun loadIncomingRequests(): Result<List<SocialFollowRequest>> = withContext(Dispatchers.IO) {
        runCatching {
            val s = requireValidSession()
            acceptPendingRepoInvitations(s.accessToken)
            listOpenFollowIssues(s.username, s.accessToken)
                .distinctBy { it.fromUsername.lowercase() }
        }
    }

    suspend fun respondToRequest(request: SocialFollowRequest, accept: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val s = requireValidSession()
            if (accept) {
                val body = JSONObject().put("permission", "pull").toString()
                val collabReq = Request.Builder()
                    .url("https://api.github.com/repos/${s.username}/$DataRepo/collaborators/${request.fromUsername}")
                    .header("Accept", "application/vnd.github+json")
                    .header("Authorization", "Bearer ${s.accessToken}")
                    .put(body.toRequestBody(jsonMedia))
                    .build()
                client.newCall(collabReq).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 204) {
                        error("Failed to grant access (${resp.code})")
                    }
                }
            }
            val closeBody = JSONObject()
                .put("state", "closed")
                .put("labels", JSONArray().put(if (accept) "accepted" else "declined"))
                .toString()
            val closeReq = Request.Builder()
                .url("https://api.github.com/repos/${s.username}/$InboxRepo/issues/${request.issueNumber}")
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer ${s.accessToken}")
                .patch(closeBody.toRequestBody(jsonMedia))
                .build()
            client.newCall(closeReq).execute().use { resp ->
                if (!resp.isSuccessful) error("Failed to update request (${resp.code})")
            }
        }
    }

    /** Saves or clears the user's 30s featured song directly in profile.json on GitHub. */
    suspend fun saveFeaturedSong(featured: SocialFeaturedSong?): Result<SocialProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val s = requireValidSession()
            val existing = loadProfile(s.username).getOrNull()
            if (existing == null) {
                return@runCatching syncMyProfile(
                    displayName = s.displayName.ifBlank { s.username },
                    bio = "",
                    isPrivate = true,
                    featuredSongOverride = featured,
                    clearFeaturedSong = featured == null,
                ).getOrThrow()
            }
            val updated = existing.copy(
                featuredSong = featured,
                updatedAt = System.currentTimeMillis(),
            )
            putBytes(
                token = s.accessToken,
                owner = s.username,
                repo = InboxRepo,
                path = "profile.json",
                bytes = json.encodeToString(updated).toByteArray(Charsets.UTF_8),
                message = if (featured != null) "Set featured song: ${featured.title}" else "Clear featured song",
            )
            updated
        }
    }

    /** Loads Followers (outside collaborators on prosperity-data) or Following (prosperity-data repos user collaborates on). */
    suspend fun loadConnections(followers: Boolean): Result<List<SocialUserSearchHit>> = withContext(Dispatchers.IO) {
        runCatching {
            val s = requireValidSession()
            val url = if (followers) {
                "https://api.github.com/repos/${s.username}/$DataRepo/collaborators?affiliation=outside&per_page=100"
            } else {
                "https://api.github.com/user/repos?affiliation=collaborator&per_page=100"
            }
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer ${s.accessToken}")
                .build()
            val raw = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                resp.body.string()
            }
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val userObj = if (followers) {
                        obj
                    } else {
                        if (obj.optString("name") != DataRepo) continue
                        obj.optJSONObject("owner") ?: continue
                    }
                    val login = userObj.optString("login")
                    if (login.isBlank()) continue
                    add(
                        SocialUserSearchHit(
                            username = login,
                            displayName = login,
                            description = if (followers) "Follower" else "Following",
                            avatarUrl = userObj.optString("avatar_url").takeIf { it.startsWith("https://") },
                        )
                    )
                }
            }
        }
    }

    private fun countCollaborators(owner: String, token: String): Int = runCatching {
        val req = Request.Builder()
            .url("https://api.github.com/repos/$owner/$DataRepo/collaborators?affiliation=outside&per_page=100")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) 0 else JSONArray(resp.body.string()).length()
        }
    }.getOrDefault(0)

    private fun countFollowingRepos(token: String): Int = runCatching {
        val req = Request.Builder()
            .url("https://api.github.com/user/repos?affiliation=collaborator&per_page=100")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching 0
            val arr = JSONArray(resp.body.string())
            (0 until arr.length()).count { arr.optJSONObject(it)?.optString("name") == DataRepo }
        }
    }.getOrDefault(0)

    private fun listOpenFollowIssues(owner: String, token: String): List<SocialFollowRequest> {
        val req = Request.Builder()
            .url("https://api.github.com/repos/$owner/$InboxRepo/issues?state=open&per_page=50")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .build()
        val raw = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            resp.body.string()
        }
        val arr = JSONArray(raw)
        return buildList {
            for (i in 0 until arr.length()) {
                val issue = arr.optJSONObject(i) ?: continue
                val title = issue.optString("title")
                if (!title.startsWith(FollowPrefix)) continue
                val user = issue.optJSONObject("user") ?: continue
                val login = user.optString("login")
                if (login.isBlank()) continue
                add(
                    SocialFollowRequest(
                        issueNumber = issue.optInt("number"),
                        fromUsername = login,
                        fromAvatarUrl = user.optString("avatar_url").takeIf { it.startsWith("https://") },
                        createdAt = issue.optString("created_at"),
                    )
                )
            }
        }
    }

    private fun acceptPendingRepoInvitations(token: String) {
        val req = Request.Builder()
            .url("https://api.github.com/user/repository_invitations")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .build()
        val raw = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return
            resp.body.string()
        }
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            val inv = arr.optJSONObject(i) ?: continue
            val repoName = inv.optJSONObject("repository")?.optString("name") ?: continue
            if (repoName != DataRepo) continue
            val id = inv.optLong("id", -1L)
            if (id <= 0L) continue
            val acceptReq = Request.Builder()
                .url("https://api.github.com/user/repository_invitations/$id")
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer $token")
                .patch("{}".toRequestBody(jsonMedia))
                .build()
            runCatching { client.newCall(acceptReq).execute().close() }
        }
    }

    private suspend fun getRawContent(owner: String, repo: String, path: String): String? {
        val url = "https://api.github.com/repos/$owner/$repo/contents/$path"
        val cached = etagCache[url] ?: readDiskCache(url)?.also { etagCache[url] = it }
        val initialToken = auth.ensureValidToken()

        fun execute(token: String?): Pair<Int, String?> {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github.raw+json")
                .apply {
                    if (!token.isNullOrBlank()) header("Authorization", "Bearer $token")
                    if (cached != null && cached.first.isNotBlank()) header("If-None-Match", cached.first)
                }
                .build()
            return client.newCall(req).execute().use { resp ->
                when {
                    resp.code == 304 && cached != null -> 304 to cached.second
                    resp.isSuccessful -> {
                        val body = resp.body.string()
                        val etag = resp.header("ETag").orEmpty()
                        etagCache[url] = etag to body
                        writeDiskCache(url, etag, body)
                        resp.code to body
                    }
                    else -> resp.code to null
                }
            }
        }

        val (code, body) = execute(initialToken)
        if (code != 401) return body

        // Token expired/rejected: try refreshing once, then fall back to unauthenticated for public repos
        val refreshedToken = auth.ensureValidToken(forceRefresh = true)
        if (!refreshedToken.isNullOrBlank() && refreshedToken != initialToken) {
            val (retryCode, retryBody) = execute(refreshedToken)
            if (retryCode != 401) return retryBody
        }
        return if (!initialToken.isNullOrBlank()) execute(null).second else null
    }

    private fun ensureRepo(token: String, owner: String, repo: String, private: Boolean, description: String) {
        val check = Request.Builder()
            .url("https://api.github.com/repos/$owner/$repo")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .build()
        val exists = client.newCall(check).execute().use { it.isSuccessful }
        if (exists) {
            val patch = JSONObject()
                .put("private", private)
                .put("description", description)
                .toString()
            val patchReq = Request.Builder()
                .url("https://api.github.com/repos/$owner/$repo")
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer $token")
                .patch(patch.toRequestBody(jsonMedia))
                .build()
            client.newCall(patchReq).execute().use { resp ->
                if (!resp.isSuccessful) error("Failed to update $repo (${resp.code})")
            }
        } else {
            val create = JSONObject()
                .put("name", repo)
                .put("private", private)
                .put("description", description)
                .put("has_issues", repo == InboxRepo)
                .toString()
            val createReq = Request.Builder()
                .url("https://api.github.com/user/repos")
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer $token")
                .post(create.toRequestBody(jsonMedia))
                .build()
            client.newCall(createReq).execute().use { resp ->
                if (!resp.isSuccessful) error("Failed to create $repo (${resp.code})")
            }
        }
    }

    private fun setRepoTopics(token: String, owner: String, repo: String, topics: List<String>) {
        val body = JSONObject().put("names", JSONArray(topics)).toString()
        val req = Request.Builder()
            .url("https://api.github.com/repos/$owner/$repo/topics")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .put(body.toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().close()
    }

    private fun putBytes(token: String, owner: String, repo: String, path: String, bytes: ByteArray, message: String) {
        val url = "https://api.github.com/repos/$owner/$repo/contents/$path"
        val shaReq = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .build()
        val existingSha = client.newCall(shaReq).execute().use { resp ->
            if (resp.isSuccessful) JSONObject(resp.body.string()).optString("sha").takeIf { it.isNotBlank() } else null
        }
        val encoded = Base64.getEncoder().encodeToString(bytes)
        val body = JSONObject()
            .put("message", message)
            .put("content", encoded)
            .apply { if (existingSha != null) put("sha", existingSha) }
            .toString()
        val putReq = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .put(body.toRequestBody(jsonMedia))
            .build()
        client.newCall(putReq).execute().use { resp ->
            if (!resp.isSuccessful) error("Failed to write $path (${resp.code})")
        }
        etagCache.remove(url)
        clearDiskCache(url)
    }

    private companion object {
        const val InboxRepo = "prosperity-inbox"
        const val DataRepo = "prosperity-data"
        const val ProfileTopic = "prosperity-music-profile"
        const val FollowPrefix = "FOLLOW:@"
        const val PageSize = 100
    }
}
