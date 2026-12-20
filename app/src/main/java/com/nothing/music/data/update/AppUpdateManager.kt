package com.nothing.music.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.nothing.music.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

data class GitHubReleaseAsset(
    val name: String = "",
    @SerializedName("browser_download_url") val downloadUrl: String = "",
    val size: Long = 0L
)

data class GitHubReleaseResponse(
    @SerializedName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubReleaseAsset> = emptyList()
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val currentVersion: String) : UpdateState
    data class Available(
        val version: String,
        val notes: String,
        val downloadUrl: String,
        val assetSizeBytes: Long
    ) : UpdateState
    data class Downloading(val progressPct: Int) : UpdateState
    data class ReadyToInstall(val apkFile: File) : UpdateState
    data class Error(val message: String) : UpdateState
}

class AppUpdateManager(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    private val gson = Gson()

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    suspend fun checkForUpdates() = withContext(Dispatchers.IO) {
        _state.value = UpdateState.Checking
        runCatching {
            val release = fetchLatestRelease()
                ?: throw IllegalStateException("No GitHub release found. Publish a release with an .apk asset.")
            val apkAsset = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                ?: throw IllegalStateException("No APK attached to release ${release.tagName}")

            val remoteVer = release.tagName.trim().removePrefix("v").removePrefix("V")
            val localVer = BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V")

            if (isNewerVersion(remoteVer, localVer)) {
                _state.value = UpdateState.Available(
                    version = release.tagName.ifBlank { remoteVer },
                    notes = release.body.trim().take(400),
                    downloadUrl = apkAsset.downloadUrl,
                    assetSizeBytes = apkAsset.size
                )
            } else {
                _state.value = UpdateState.UpToDate("v$localVer")
            }
        }.onFailure { err ->
            _state.value = UpdateState.Error(err.message ?: "UPDATE CHECK FAILED")
        }
    }

    suspend fun downloadAndInstall(downloadUrl: String) = withContext(Dispatchers.IO) {
        _state.value = UpdateState.Downloading(0)
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val dest = File(dir, "monotone-update.apk")
            if (dest.exists()) dest.delete()

            val req = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "Monotone-Music-Player/${BuildConfig.VERSION_NAME}")
                .header("Accept", "application/octet-stream")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) throw IllegalStateException("Download failed (HTTP ${res.code})")
                val body = res.body ?: throw IllegalStateException("Empty APK response")
                val total = body.contentLength()
                var readTotal = 0L
                val buf = ByteArray(16 * 1024)
                body.byteStream().use { inp ->
                    dest.outputStream().use { out ->
                        while (true) {
                            val n = inp.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            readTotal += n
                            if (total > 0L) {
                                val pct = ((readTotal * 100L) / total).toInt().coerceIn(0, 100)
                                _state.value = UpdateState.Downloading(pct)
                            }
                        }
                    }
                }
            }
            if (!dest.exists() || dest.length() < 1024L) {
                throw IllegalStateException("Downloaded APK is invalid or empty")
            }
            _state.value = UpdateState.ReadyToInstall(dest)
            withContext(Dispatchers.Main) {
                launchInstaller(dest)
            }
        }.onFailure { err ->
            _state.value = UpdateState.Error(err.message ?: "DOWNLOAD FAILED")
        }
    }

    fun launchInstaller(apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            runCatching {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(permIntent)
            }
            _state.value = UpdateState.ReadyToInstall(apkFile)
            return
        }

        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure { err ->
            _state.value = UpdateState.Error("Install failed: ${err.message ?: "unknown error"}")
        }
    }

    private fun fetchLatestRelease(): GitHubReleaseResponse? {
        val ua = "Monotone-Music-Player/${BuildConfig.VERSION_NAME}"
        val listReq = Request.Builder()
            .url("https://api.github.com/repos/animatedbro/Monotone-Music-Player/releases?per_page=30")
            .header("User-Agent", ua)
            .header("Accept", "application/vnd.github+json")
            .header("Cache-Control", "no-cache")
            .build()
        client.newCall(listReq).execute().use { res ->
            if (!res.isSuccessful) {
                throw IllegalStateException("GitHub API error (HTTP ${res.code})")
            }
            val json = res.body?.string().orEmpty()
            val arr = gson.fromJson(json, Array<GitHubReleaseResponse>::class.java) ?: emptyArray()
            val candidates = arr.filter { rel ->
                !rel.draft && rel.tagName.isNotBlank() &&
                    rel.assets.any { it.name.endsWith(".apk", ignoreCase = true) }
            }
            if (candidates.isNotEmpty()) {
                return candidates.maxWithOrNull { a, b ->
                    compareVersions(normalizeVersion(a.tagName), normalizeVersion(b.tagName))
                }
            }
            return arr.firstOrNull { !it.draft && it.tagName.isNotBlank() }
        }
    }

    private fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V")

    private fun compareVersions(a: String, b: String): Int {
        val aCore = a.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val bCore = b.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(aCore.size, bCore.size)
        for (i in 0 until maxLen) {
            val av = aCore.getOrElse(i) { 0 }
            val bv = bCore.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        val aIsPre = a.contains("-", ignoreCase = true)
        val bIsPre = b.contains("-", ignoreCase = true)
        if (!aIsPre && bIsPre) return 1
        if (aIsPre && !bIsPre) return -1
        return a.compareTo(b, ignoreCase = true)
    }

    private fun isNewerVersion(remote: String, local: String): Boolean =
        compareVersions(normalizeVersion(remote), normalizeVersion(local)) > 0
}
