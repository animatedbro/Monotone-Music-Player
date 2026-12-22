package com.nothing.music.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.nothing.music.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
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
        val assetSizeBytes: Long,
        val expectedSha256: String? = null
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

    @Volatile
    private var lastExpectedSha256: String? = null

    suspend fun checkForUpdates() = withContext(Dispatchers.IO) {
        _state.value = UpdateState.Checking
        try {
            val release = fetchLatestRelease()
                ?: throw IllegalStateException("No GitHub release found. Publish a release with an .apk asset.")
            val apkAsset = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                ?: throw IllegalStateException("No APK attached to release ${release.tagName}")

            val sha256 = resolveExpectedSha256(release)
            lastExpectedSha256 = sha256

            val remoteVer = release.tagName.trim().removePrefix("v").removePrefix("V")
            val localVer = BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V")

            if (isNewerVersion(remoteVer, localVer)) {
                _state.value = UpdateState.Available(
                    version = release.tagName.ifBlank { remoteVer },
                    notes = release.body.trim().take(400),
                    downloadUrl = apkAsset.downloadUrl,
                    assetSizeBytes = apkAsset.size,
                    expectedSha256 = sha256
                )
            } else {
                _state.value = UpdateState.UpToDate("v$localVer")
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Exception) {
            _state.value = UpdateState.Error(err.message ?: "UPDATE CHECK FAILED")
        }
    }

    suspend fun downloadAndInstall(downloadUrl: String) = withContext(Dispatchers.IO) {
        _state.value = UpdateState.Downloading(0)
        try {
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

            // Verify SHA-256 checksum when provided by release notes or .sha256 asset
            val expected = lastExpectedSha256
            if (!expected.isNullOrBlank()) {
                val actual = computeSha256(dest)
                if (!actual.equals(expected.trim(), ignoreCase = true)) {
                    dest.delete()
                    throw IllegalStateException("SHA-256 verification failed. Aborting update for security.")
                }
            }

            _state.value = UpdateState.ReadyToInstall(dest)
            withContext(Dispatchers.Main) {
                launchInstaller(dest)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Exception) {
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
            val packageInstaller = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }
            val sessionId = packageInstaller.createSession(params)
            packageInstaller.openSession(sessionId).use { session ->
                apkFile.inputStream().use { inp ->
                    session.openWrite("monotone-update.apk", 0L, apkFile.length()).use { out ->
                        inp.copyTo(out)
                        session.fsync(out)
                    }
                }
                val callbackIntent = Intent(context, InstallReceiver::class.java)
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    callbackIntent,
                    flags
                )
                session.commit(pendingIntent.intentSender)
            }
        }.onFailure { err ->
            _state.value = UpdateState.Error("Install failed: ${err.message ?: "unknown error"}")
        }
    }

    private fun resolveExpectedSha256(release: GitHubReleaseResponse): String? {
        // 1. Look for a dedicated .sha256 sidecar asset
        val shaAsset = release.assets.firstOrNull {
            it.name.endsWith(".sha256", ignoreCase = true) ||
                it.name.endsWith(".sha256.txt", ignoreCase = true)
        }
        if (shaAsset != null) {
            runCatching {
                val req = Request.Builder()
                    .url(shaAsset.downloadUrl)
                    .header("User-Agent", "Monotone-Music-Player/${BuildConfig.VERSION_NAME}")
                    .build()
                client.newCall(req).execute().use { res ->
                    if (res.isSuccessful) {
                        val content = res.body?.string().orEmpty()
                        val match = SHA256_REGEX.find(content)
                        if (match != null) return match.value
                    }
                }
            }
        }
        // 2. Fallback: extract 64-hex SHA-256 hash mentioned in release notes
        return SHA256_REGEX.find(release.body)?.value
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

    companion object {
        private val SHA256_REGEX = Regex("\b[a-fA-F0-9]{64}\b")

        internal fun computeSha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { inp ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = inp.read(buf)
                    if (n <= 0) break
                    digest.update(buf, 0, n)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        internal fun normalizeVersion(raw: String): String =
            raw.trim().removePrefix("v").removePrefix("V")

        internal fun compareVersions(a: String, b: String): Int {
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

        internal fun isNewerVersion(remote: String, local: String): Boolean =
            compareVersions(normalizeVersion(remote), normalizeVersion(local)) > 0
    }
}
