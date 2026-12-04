package com.hamed.hamedos.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.hamed.hamedos.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Updates HamedOS from the newest GitHub Actions build (release hamedos-latest).
 * This closes the loop for development from inside Linux: Claude Code pushes a
 * change → GitHub builds the APK → the app downloads it, checks its SHA-256 and
 * opens Android's installer (Android always asks you to confirm).
 */
class AppUpdater(private val context: Context) {

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data object UpToDate : State
        data class Available(val info: Info) : State
        data class Downloading(val info: Info, val progress: Float) : State
        data class ReadyToInstall(val info: Info) : State
        data class Failed(val message: String) : State
    }

    data class Info(val versionCode: Int, val versionName: String, val apk: String, val sha256: String, val commit: String)

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private val dir = File(context.cacheDir, "updates")

    suspend fun check(): State = withContext(Dispatchers.IO) {
        _state.value = State.Checking
        val result = try {
            val json = JSONObject(fetchText(BuildConfig.UPDATE_URL + "version.json"))
            val info = Info(
                versionCode = json.getInt("versionCode"),
                versionName = json.optString("versionName"),
                apk = json.getString("apk"),
                sha256 = json.getString("sha256"),
                commit = json.optString("commit"),
            )
            if (info.versionCode > BuildConfig.VERSION_CODE) State.Available(info) else State.UpToDate
        } catch (e: Exception) {
            State.Failed(e.message ?: e.javaClass.simpleName)
        }
        _state.value = result
        result
    }

    /** Downloads the new APK, verifies it, then opens the Android installer. */
    suspend fun downloadAndInstall(info: Info) = withContext(Dispatchers.IO) {
        try {
            dir.mkdirs()
            dir.listFiles()?.forEach { it.delete() }
            val target = File(dir, "HamedOS-update.apk")
            _state.value = State.Downloading(info, 0f)
            val conn = open(BuildConfig.UPDATE_URL + info.apk)
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                target.outputStream().use { out ->
                    val buf = ByteArray(128 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) _state.value = State.Downloading(info, done.toFloat() / total)
                    }
                }
            }
            conn.disconnect()
            if (!sha256(target).equals(info.sha256, ignoreCase = true)) {
                target.delete()
                throw IOException("checksum mismatch")
            }
            _state.value = State.ReadyToInstall(info)
            withContext(Dispatchers.Main) { install(target) }
        } catch (e: Exception) {
            _state.value = State.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    fun installDownloaded() {
        val f = File(dir, "HamedOS-update.apk")
        if (f.isFile) install(f)
    }

    private fun install(apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun open(url: String): HttpURLConnection {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Cache-Control", "no-cache")
        }
        if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${conn.responseCode}")
        return conn
    }

    private fun fetchText(url: String): String {
        val conn = open(url)
        return try { conn.inputStream.bufferedReader().readText() } finally { conn.disconnect() }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
