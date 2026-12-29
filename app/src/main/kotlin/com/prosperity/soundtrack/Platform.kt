package com.prosperity.soundtrack

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.text.font.FontFamily
import com.prosperity.soundtrack.data.SoundtrackApi
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
val isWebPlatform: Boolean = false

@Volatile
private var appContext: Context? = null

fun initSoundtrackPlatform(context: Context) {
    appContext = context.applicationContext
}

fun currentTimeMillis(): Long = System.currentTimeMillis()

fun urlEncode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name())

fun sha256Hex(input: String): String =
    MessageDigest.getInstance("SHA-256").digest(input.toByteArray()).joinToString("") { "%02x".format(it) }

private fun authFile(): File? {
    val ctx = appContext ?: return null
    return File(ctx.filesDir, "localised_soundtrack/auth.json")
}

fun loadSavedAuthPlatform(): Pair<String, String> = try {
    val f = authFile()
    if (f == null || !f.exists()) "" to ""
    else {
        val obj = SoundtrackApi.json.parseToJsonElement(f.readText()).jsonObject
        (obj["token"]?.jsonPrimitive?.content ?: "") to (obj["user"]?.jsonPrimitive?.content ?: "")
    }
} catch (_: Exception) {
    "" to ""
}

fun saveAuthPlatform(token: String, user: String) {
    try {
        val f = authFile() ?: return
        f.parentFile?.mkdirs()
        val obj = buildJsonObject {
            put("token", token)
            put("user", user)
        }
        f.writeText(SoundtrackApi.json.encodeToString(obj))
    } catch (_: Exception) {}
}

fun clearAuthPlatform() {
    try {
        val f = authFile() ?: return
        if (f.exists()) f.delete()
    } catch (_: Exception) {}
}

private fun dbCacheFile(): File? {
    val ctx = appContext ?: return null
    return File(ctx.filesDir, "localised_soundtrack/db_cache.json")
}

fun loadCachedDbText(): String? = try {
    val f = dbCacheFile()
    if (f != null && f.exists()) f.readText() else null
} catch (_: Exception) {
    null
}

fun saveCachedDbText(text: String) {
    try {
        val f = dbCacheFile() ?: return
        f.parentFile?.mkdirs()
        f.writeText(text)
    } catch (_: Exception) {}
}

fun openExternalUrl(url: String) {
    try {
        val ctx = appContext ?: return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    } catch (_: Exception) {}
}

fun copyTextToClipboard(text: String) {
    try {
        val ctx = appContext ?: return
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("Localised Soundtrack", text))
    } catch (_: Exception) {}
}

fun startOAuthLoginPlatform(oauthWorker: String, onToken: (String) -> Unit) {
    Thread {
        try {
            val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
            val port = server.localPort
            val redir = URLEncoder.encode("http://127.0.0.1:$port/callback", StandardCharsets.UTF_8.name())
            openExternalUrl("$oauthWorker/login?redirect=$redir")

            val deadline = System.currentTimeMillis() + 180_000L
            while (System.currentTimeMillis() < deadline && !server.isClosed) {
                val sock = server.accept()
                try {
                    val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                    val reqLine = reader.readLine().orEmpty()
                    val path = reqLine.split(" ").getOrNull(1).orEmpty()
                    val out = sock.getOutputStream()
                    if (path.startsWith("/token")) {
                        val q = path.substringAfter("?", "")
                        val tok = q.split("&").firstOrNull { it.startsWith("t=") }?.substringAfter("t=")
                            ?.let { URLDecoder.decode(it, StandardCharsets.UTF_8.name()) } ?: ""
                        val ok = "HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nContent-Length: 2\r\n\r\nOK".toByteArray()
                        out.write(ok)
                        out.flush()
                        sock.close()
                        if (tok.isNotBlank()) {
                            onToken(tok)
                            break
                        }
                    } else {
                        val html = """
                            <!doctype html><html><body style="font-family:sans-serif;background:#0B0C14;color:#fff;padding:40px;text-align:center;">
                            <h3>Completing GitHub Login...</h3>
                            <script>
                              const m = location.hash.match(/gh_token=([^&]+)/) || location.search.match(/gh_token=([^&]+)/);
                              if (m) {
                                fetch('/token?t=' + encodeURIComponent(decodeURIComponent(m[1])))
                                  .then(() => { document.body.innerHTML = '<h3>Logged in! Return to Prosperity Music.</h3>'; });
                              } else {
                                document.body.innerHTML = '<h3>No token received. Please try again.</h3>';
                              }
                            </script></body></html>
                        """.trimIndent().toByteArray()
                        val hdr = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${html.size}\r\n\r\n".toByteArray()
                        out.write(hdr)
                        out.write(html)
                        out.flush()
                        sock.close()
                    }
                } catch (_: Exception) {
                    try { sock.close() } catch (_: Exception) {}
                }
            }
            try { server.close() } catch (_: Exception) {}
        } catch (_: Exception) {}
    }.start()
}

fun createKtorHttpClient(): HttpClient = HttpClient(OkHttp)

fun loadDisplayFontFamily(): FontFamily = FontFamily.Default

fun loadLocalTextFile(paths: List<String>): String? = null

fun registerWebBackHandler(onBack: () -> Boolean): () -> Unit = {}

fun pushWebHistoryOverlay() {}
