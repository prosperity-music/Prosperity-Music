package com.prosperity.soundtrack.data

import com.prosperity.soundtrack.model.BeatMatchResult
import com.prosperity.soundtrack.model.BeatMatchStatus
import com.prosperity.soundtrack.model.FetchedSong

object BeatMatcher {
    fun findYtDlp(): String? = null
    fun findFfmpeg(): String? = null

    fun pickSegmentStarts(durationSec: Int, attempt: Int): List<Int> =
        BeatMath.pickSegmentStarts(durationSec, attempt)

    fun scoreFingerprints(
        fpA: SongBeatFingerprint,
        fpB: SongBeatFingerprint,
        durA: Int,
        durB: Int,
    ): Triple<Int, Int, Int> = BeatMath.scoreFingerprints(fpA, fpB, durA, durB)

    suspend fun getOrExtractFingerprint(song: FetchedSong, attempt: Int = 0): SongBeatFingerprint? = null

    suspend fun compareSongs(
        groupId: Long,
        refLang: String,
        refSong: FetchedSong,
        targetLang: String,
        targetSong: FetchedSong,
        attempt: Int = 0,
    ): BeatMatchResult {
        val durDiff = kotlin.math.abs(refSong.durationSec - targetSong.durationSec)
        return BeatMatchResult(
            groupId = groupId,
            lang = targetLang,
            referenceLang = refLang,
            matchPercent = if (durDiff <= 3) 85 else 40,
            status = if (durDiff <= 3) BeatMatchStatus.APPROVED else BeatMatchStatus.FAILED,
            attempt = attempt,
            detail = if (durDiff <= 3) "Duration match (±${durDiff}s); server verifies audio beats" else "Duration diff ${durDiff}s",
        )
    }

    fun prefetchYtUrls(ytIds: List<String>) {}
    fun stopPlayback() {}
    fun playHook(
        song: FetchedSong,
        startSec: Int,
        onState: (loading: Boolean, playing: Boolean, error: String?) -> Unit,
    ) {
        onState(false, false, "Preview available on GitHub Beat Check")
    }
}
