package com.mochyy.mochymusic.social

import android.content.Context
import com.mochyy.mochymusic.BuildConfig
import com.mochyy.mochymusic.utils.AppProxy
import com.mochyy.mochymusic.utils.SecretVault
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import timber.log.Timber
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class GitHubSession(
    val accessToken: String,
    val username: String,
    val displayName: String = "",
    val avatarUrl: String? = null,
    val refreshToken: String? = null,
    val expiresAtMs: Long? = null,
    val clientId: String? = null,
)

data class DeviceCodePrompt(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val intervalSeconds: Int,
    val expiresInSeconds: Int,
)

@Singleton
class GitHubSocialAuth @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val sessionFile get() = File(context.noBackupFilesDir, "github_social_session.dat")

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
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val _session = MutableStateFlow<GitHubSession?>(null)
    val session: StateFlow<GitHubSession?> = _session.asStateFlow()

    private val _authExpired = MutableStateFlow(false)
    val authExpired: StateFlow<Boolean> = _authExpired.asStateFlow()

    private val refreshMutex = Mutex()
    private var lastUserRefreshMs = 0L

    init {
        _session.value = loadSession()
    }

    fun defaultClientId(): String = BuildConfig.GITHUB_CLIENT_ID

    fun isDeviceFlowConfigured(): Boolean = BuildConfig.GITHUB_CLIENT_ID.isNotBlank()

    suspend fun startDeviceFlow(clientId: String): Result<DeviceCodePrompt> = withContext(Dispatchers.IO) {
        runCatching {
            val id = clientId.trim().ifBlank { defaultClientId() }
            require(id.isNotBlank()) { "GitHub OAuth Client ID is required for Device Flow." }
            val body = FormBody.Builder()
                .add("client_id", id)
                .add("scope", "repo read:user")
                .build()
            val req = Request.Builder()
                .url("https://github.com/login/device/code")
                .header("Accept", "application/json")
                .post(body)
                .build()
            val raw = client.newCall(req).execute().use { resp ->
                val text = resp.body.string()
                if (resp.code == 403 || resp.code == 404) {
                    error("GitHub ${resp.code}: Enable 'Device Flow' under Optional features in your GitHub OAuth App settings, or use a token below.")
                }
                if (!resp.isSuccessful) error("GitHub Device Flow failed (${resp.code}): $text")
                text
            }
            val o = JSONObject(raw)
            DeviceCodePrompt(
                deviceCode = o.getString("device_code"),
                userCode = o.getString("user_code"),
                verificationUri = o.optString("verification_uri", "https://github.com/login/device"),
                intervalSeconds = o.optInt("interval", 5).coerceAtLeast(5),
                expiresInSeconds = o.optInt("expires_in", 900),
            )
        }
    }

    suspend fun pollDeviceToken(clientId: String, prompt: DeviceCodePrompt): Result<GitHubSession> = withContext(Dispatchers.IO) {
        runCatching {
            val id = clientId.trim().ifBlank { defaultClientId() }
            var intervalMs = prompt.intervalSeconds * 1000L
            val deadline = System.currentTimeMillis() + prompt.expiresInSeconds * 1000L
            while (System.currentTimeMillis() < deadline) {
                delay(intervalMs)
                val body = FormBody.Builder()
                    .add("client_id", id)
                    .add("device_code", prompt.deviceCode)
                    .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                    .build()
                val req = Request.Builder()
                    .url("https://github.com/login/oauth/access_token")
                    .header("Accept", "application/json")
                    .post(body)
                    .build()
                val raw = client.newCall(req).execute().use { it.body.string() }
                val o = JSONObject(raw)
                val token = o.optString("access_token")
                if (token.isNotBlank()) {
                    val refreshToken = o.optString("refresh_token").takeIf { it.isNotBlank() }
                    val expiresInSec = o.optLong("expires_in", 0L)
                    val expiresAtMs = if (expiresInSec > 0L) System.currentTimeMillis() + expiresInSec * 1000L else null
                    return@runCatching signInWithToken(
                        token = token,
                        refreshToken = refreshToken,
                        expiresAtMs = expiresAtMs,
                        clientId = id,
                    ).getOrThrow()
                }
                when (o.optString("error")) {
                    "authorization_pending" -> continue
                    "slow_down" -> intervalMs += 5000L
                    "expired_token" -> error("Device code expired. Please try again.")
                    "access_denied" -> error("GitHub authorization was cancelled.")
                    else -> error(o.optString("error_description").ifBlank { "GitHub login failed." })
                }
            }
            error("Device code timed out.")
        }
    }

    suspend fun signInWithToken(
        token: String,
        refreshToken: String? = null,
        expiresAtMs: Long? = null,
        clientId: String? = null,
    ): Result<GitHubSession> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = token.trim()
            require(clean.isNotBlank()) { "Token cannot be empty." }
            val req = Request.Builder()
                .url("https://api.github.com/user")
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer $clean")
                .build()
            val raw = client.newCall(req).execute().use { resp ->
                val text = resp.body.string()
                if (!resp.isSuccessful) error("Invalid GitHub token (${resp.code})")
                text
            }
            val o = JSONObject(raw)
            val login = o.getString("login")
            val rawName = if (o.isNull("name")) "" else o.optString("name")
            val rawAvatar = if (o.isNull("avatar_url")) "" else o.optString("avatar_url")
            val session = GitHubSession(
                accessToken = clean,
                username = login,
                displayName = rawName.ifBlank { login },
                avatarUrl = rawAvatar.takeIf { it.startsWith("https://") },
                refreshToken = refreshToken,
                expiresAtMs = expiresAtMs,
                clientId = clientId?.takeIf { it.isNotBlank() },
            )
            saveSession(session)
            _session.value = session
            _authExpired.value = false
            lastUserRefreshMs = System.currentTimeMillis()
            session
        }
    }

    /** Returns a valid access token, refreshing via refresh_token if expired or near expiry. */
    suspend fun ensureValidToken(forceRefresh: Boolean = false): String? = withContext(Dispatchers.IO) {
        refreshMutex.withLock {
            val current = _session.value ?: return@withLock null
            val nearExpiry = current.expiresAtMs != null && System.currentTimeMillis() >= current.expiresAtMs - 120_000L
            if (!forceRefresh && !nearExpiry && !_authExpired.value) {
                return@withLock current.accessToken
            }
            val refresh = current.refreshToken?.takeIf { it.isNotBlank() }
            if (refresh == null) {
                if (forceRefresh) _authExpired.value = true
                return@withLock if (forceRefresh) null else current.accessToken
            }
            val id = current.clientId?.takeIf { it.isNotBlank() } ?: defaultClientId()
            if (id.isBlank()) {
                if (forceRefresh) _authExpired.value = true
                return@withLock null
            }
            val body = FormBody.Builder()
                .add("client_id", id)
                .add("grant_type", "refresh_token")
                .add("refresh_token", refresh)
                .build()
            val req = Request.Builder()
                .url("https://github.com/login/oauth/access_token")
                .header("Accept", "application/json")
                .post(body)
                .build()
            val refreshed = runCatching {
                val raw = client.newCall(req).execute().use { it.body.string() }
                val o = JSONObject(raw)
                val newToken = o.optString("access_token").takeIf { it.isNotBlank() }
                    ?: error(o.optString("error_description").ifBlank { o.optString("error", "Token refresh failed") })
                val newRefresh = o.optString("refresh_token").takeIf { it.isNotBlank() } ?: refresh
                val expiresIn = o.optLong("expires_in", 0L)
                val newExpiresAt = if (expiresIn > 0L) System.currentTimeMillis() + expiresIn * 1000L else current.expiresAtMs
                current.copy(
                    accessToken = newToken,
                    refreshToken = newRefresh,
                    expiresAtMs = newExpiresAt,
                )
            }.onFailure {
                Timber.w(it, "Failed to refresh GitHub token")
            }.getOrNull()

            if (refreshed != null) {
                saveSession(refreshed)
                _session.value = refreshed
                _authExpired.value = false
                refreshed.accessToken
            } else {
                _authExpired.value = true
                null
            }
        }
    }

    /** Refreshes /user metadata (displayName, avatarUrl) and validates the token on startup/profile open. */
    suspend fun refreshUserIfNeeded(force: Boolean = false) = withContext(Dispatchers.IO) {
        val current = _session.value ?: return@withContext
        val now = System.currentTimeMillis()
        if (!force && now - lastUserRefreshMs < 5 * 60_000L && !_authExpired.value) return@withContext
        var token = ensureValidToken() ?: return@withContext
        repeat(2) { attempt ->
            val req = Request.Builder()
                .url("https://api.github.com/user")
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer $token")
                .build()
            val code = runCatching {
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val o = JSONObject(resp.body.string())
                        val rawName = if (o.isNull("name")) "" else o.optString("name")
                        val rawAvatar = if (o.isNull("avatar_url")) "" else o.optString("avatar_url")
                        val updated = (_session.value ?: current).copy(
                            displayName = rawName.ifBlank { current.displayName.ifBlank { current.username } },
                            avatarUrl = rawAvatar.takeIf { it.startsWith("https://") } ?: current.avatarUrl,
                        )
                        saveSession(updated)
                        _session.value = updated
                        _authExpired.value = false
                        lastUserRefreshMs = System.currentTimeMillis()
                    }
                    resp.code
                }
            }.getOrDefault(0)
            if (code != 401 || attempt > 0) return@withContext
            token = ensureValidToken(forceRefresh = true) ?: return@withContext
        }
    }

    fun updateAvatarUrl(url: String?) {
        val current = _session.value ?: return
        val clean = url?.takeIf { it.isNotBlank() } ?: return
        if (current.avatarUrl == clean) return
        val updated = current.copy(avatarUrl = clean)
        saveSession(updated)
        _session.value = updated
    }

    fun signOut() {
        runCatching { sessionFile.delete() }
        _session.value = null
        _authExpired.value = false
    }

    private fun saveSession(session: GitHubSession) {
        val sealed = SecretVault.seal(json.encodeToString(session), SecretVault.SettingsDomain)
        sessionFile.writeText(sealed)
    }

    private fun loadSession(): GitHubSession? = runCatching {
        if (!sessionFile.exists()) return null
        val plain = SecretVault.open(sessionFile.readText(), SecretVault.SettingsDomain) ?: return null
        json.decodeFromString<GitHubSession>(plain)
    }.onFailure {
        if (it is CancellationException) throw it
        Timber.w(it, "Failed to load GitHub social session")
    }.getOrNull()
}
