package com.mochyy.mochymusic.social

import kotlinx.serialization.Serializable
import kotlin.math.min

@Serializable
data class SocialSongItem(
    val id: String,
    val title: String,
    val artist: String,
    val durationMs: Long = 0L,
    val thumbnailUrl: String? = null,
)

@Serializable
data class SocialAlbumItem(
    val id: String,
    val title: String,
    val artist: String,
    val year: Int? = null,
    val songCount: Int = 0,
    val thumbnailUrl: String? = null,
)

@Serializable
data class SocialPlaylistItem(
    val id: String,
    val title: String,
    val songCount: Int = 0,
    val coverUrl: String? = null,
)

@Serializable
data class SocialPodcastItem(
    val id: String,
    val title: String,
    val host: String = "",
    val episodeCount: Int = 0,
    val thumbnailUrl: String? = null,
)

@Serializable
data class SocialCatalog(
    val albums: List<SocialAlbumItem> = emptyList(),
    val playlists: List<SocialPlaylistItem> = emptyList(),
    val recentSongs: List<SocialSongItem> = emptyList(),
    val downloadedSongs: List<SocialSongItem> = emptyList(),
    val podcasts: List<SocialPodcastItem> = emptyList(),
)

@Serializable
data class SocialLikesIndex(
    val total: Int,
    val pages: Int,
    val pageSize: Int = 100,
    val updatedAt: Long = 0L,
)

@Serializable
data class SocialFeaturedWord(
    val text: String,
    val startOffsetMs: Long,
    val endOffsetMs: Long,
)

@Serializable
data class SocialFeaturedLyricLine(
    val offsetMs: Long,
    val text: String,
    val words: List<SocialFeaturedWord> = emptyList(),
)

@Serializable
data class SocialFeaturedSong(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String? = null,
    val startSec: Int = 0,
    val durationSec: Int = 30,
    val label: String = "Profile Anthem",
    val clipLyrics: List<SocialFeaturedLyricLine> = emptyList(),
)

data class SocialCommunityFeaturedItem(
    val username: String,
    val userAvatarUrl: String?,
    val song: SocialFeaturedSong,
)

@Serializable
data class SocialProfile(
    val username: String,
    val displayName: String,
    val bio: String = "",
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val xUrl: String = "",
    val instagramUrl: String = "",
    val visibility: String = "private", // "public" | "private"
    val likedCount: Int = 0,
    val followerCount: Int = 0,
    val followingCount: Int = 0,
    val featuredSong: SocialFeaturedSong? = null,
    val updatedAt: Long = 0L,
)

data class SocialFollowRequest(
    val issueNumber: Int,
    val fromUsername: String,
    val fromAvatarUrl: String?,
    val createdAt: String,
)

data class SocialUserSearchHit(
    val username: String,
    val displayName: String,
    val description: String,
    val avatarUrl: String?,
    val score: Int = 0,
)

/** Builds a consonant skeleton so typo/phonetic variants (e.g. rohan/rohaan/rohn) share the same search token. */
object PhoneticSkeleton {
    private val vowels = setOf('a', 'e', 'i', 'o', 'u')

    fun of(input: String): String {
        val clean = input.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }
        if (clean.isEmpty()) return ""
        val sb = StringBuilder(clean.length)
        var prev: Char? = null
        for ((idx, ch) in clean.withIndex()) {
            val keep = idx == 0 || ch !in vowels
            if (keep && ch != prev) {
                sb.append(ch)
                prev = ch
            }
        }
        return sb.toString()
    }

    fun similarityScore(query: String, candidate: String): Int {
        val q = query.lowercase().trim()
        val c = candidate.lowercase().trim()
        if (q.isEmpty() || c.isEmpty()) return 0
        if (c == q) return 100
        if (c.startsWith(q)) return 90
        if (c.contains(q)) return 75
        if (of(q) == of(c) && of(q).length >= 2) return 70
        val dist = levenshtein(q, c)
        return (60 - dist * 10).coerceAtLeast(0)
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val cur = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                prev = cur
            }
        }
        return dp[b.length]
    }
}
