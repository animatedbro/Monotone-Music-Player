package com.nothing.music.data.artwork

import android.content.Context
import android.util.LruCache
import com.nothing.music.data.db.ArtistCacheDao
import com.nothing.music.data.db.ArtistCacheEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

class ArtworkRepository(
    private val context: Context,
    private val artistCacheDao: ArtistCacheDao,
    private val deezerApi: DeezerApi
) {
    private val memoryLru = LruCache<String, String>(256)
    private val downloadClient = OkHttpClient()

    private fun upgradeDeezerUrl(url: String?): String? {
        if (url.isNullOrBlank()) return url
        return url
            .replace("/250x250-", "/1000x1000-")
            .replace("/500x500-", "/1000x1000-")
            .replace("250x250.jpg", "1000x1000.jpg")
            .replace("500x500.jpg", "1000x1000.jpg")
    }

    private fun isLowResDeezerUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.contains("250x250") || url.contains("500x500")
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        memoryLru.evictAll()
        artistCacheDao.clearAll()
        File(context.cacheDir, "artist_art").deleteRecursively()
        File(context.cacheDir, "album_art").deleteRecursively()
        File(context.cacheDir, "song_art").deleteRecursively()
    }

    suspend fun getArtistImagePath(artistName: String, allowNetwork: Boolean): String? =
        withContext(Dispatchers.IO) {
            val clean = artistName.trim().lowercase()
            if (clean.isBlank() || clean == "unknown artist") return@withContext null
            val cacheKey = "artist:$clean"

            val dbEntry = artistCacheDao.getArtist(cacheKey) ?: artistCacheDao.getArtist(clean)
            val cachedIsLowRes = isLowResDeezerUrl(dbEntry?.imageUrl)

            if (!cachedIsLowRes) {
                memoryLru.get(cacheKey)?.let { path ->
                    if (File(path).exists()) return@withContext path
                }
                if (dbEntry?.localPath != null && File(dbEntry.localPath).exists()) {
                    memoryLru.put(cacheKey, dbEntry.localPath)
                    return@withContext dbEntry.localPath
                }
            }

            if (!allowNetwork) {
                if (dbEntry?.localPath != null && File(dbEntry.localPath).exists()) {
                    return@withContext dbEntry.localPath
                }
                return@withContext upgradeDeezerUrl(dbEntry?.imageUrl)
            }

            // Upgrade cached low-res URL directly first
            if (cachedIsLowRes && dbEntry?.imageUrl != null) {
                val upgradedUrl = upgradeDeezerUrl(dbEntry.imageUrl)
                if (!upgradedUrl.isNullOrBlank()) {
                    val upgraded = runCatching {
                        downloadAndCache(cacheKey, artistName, "artist_art", upgradedUrl)
                    }.getOrNull()
                    if (upgraded != null) return@withContext upgraded
                }
            }

            runCatching {
                val resp = deezerApi.searchArtist(artistName)
                val item = if (resp.isSuccessful) resp.body()?.data?.firstOrNull() else null
                val remoteUrl = upgradeDeezerUrl(item?.picture_xl ?: item?.picture_big ?: item?.picture_medium)
                if (remoteUrl.isNullOrBlank()) return@runCatching null
                downloadAndCache(
                    cacheKey = cacheKey,
                    displayName = artistName,
                    folder = "artist_art",
                    remoteUrl = remoteUrl
                )
            }.getOrNull() ?: dbEntry?.localPath?.takeIf { File(it).exists() }
        }

    suspend fun getAlbumImagePath(artistName: String, albumName: String, allowNetwork: Boolean): String? =
        withContext(Dispatchers.IO) {
            val cleanAlbum = albumName.trim().lowercase()
            val cleanArtist = artistName.trim().lowercase()
            if (cleanAlbum.isBlank() || cleanAlbum == "unknown album") return@withContext null
            val cacheKey = "album:$cleanArtist|$cleanAlbum"

            val dbEntry = artistCacheDao.getArtist(cacheKey)
            val cachedIsLowRes = isLowResDeezerUrl(dbEntry?.imageUrl)

            if (!cachedIsLowRes) {
                memoryLru.get(cacheKey)?.let { path ->
                    if (File(path).exists()) return@withContext path
                }
                if (dbEntry?.localPath != null && File(dbEntry.localPath).exists()) {
                    memoryLru.put(cacheKey, dbEntry.localPath)
                    return@withContext dbEntry.localPath
                }
            }

            if (!allowNetwork) {
                if (dbEntry?.localPath != null && File(dbEntry.localPath).exists()) {
                    return@withContext dbEntry.localPath
                }
                return@withContext upgradeDeezerUrl(dbEntry?.imageUrl)
            }

            if (cachedIsLowRes && dbEntry?.imageUrl != null) {
                val upgradedUrl = upgradeDeezerUrl(dbEntry.imageUrl)
                if (!upgradedUrl.isNullOrBlank()) {
                    val upgraded = runCatching {
                        downloadAndCache(cacheKey, "$artistName - $albumName", "album_art", upgradedUrl)
                    }.getOrNull()
                    if (upgraded != null) return@withContext upgraded
                }
            }

            runCatching {
                val query = if (cleanArtist.isNotBlank() && cleanArtist != "unknown artist") {
                    "$artistName $albumName"
                } else albumName
                val resp = deezerApi.searchAlbum(query)
                val item = if (resp.isSuccessful) resp.body()?.data?.firstOrNull() else null
                val remoteUrl = upgradeDeezerUrl(item?.cover_xl ?: item?.cover_big ?: item?.cover_medium)
                if (remoteUrl.isNullOrBlank()) return@runCatching null
                downloadAndCache(
                    cacheKey = cacheKey,
                    displayName = "$artistName - $albumName",
                    folder = "album_art",
                    remoteUrl = remoteUrl
                )
            }.getOrNull() ?: dbEntry?.localPath?.takeIf { File(it).exists() }
        }

    suspend fun getSongImagePath(artistName: String, title: String, allowNetwork: Boolean): String? =
        withContext(Dispatchers.IO) {
            val cleanTitle = title.trim().lowercase()
            val cleanArtist = artistName.trim().lowercase()
            if (cleanTitle.isBlank()) return@withContext null
            val cacheKey = "song:$cleanArtist|$cleanTitle"

            val dbEntry = artistCacheDao.getArtist(cacheKey)
            val cachedIsLowRes = isLowResDeezerUrl(dbEntry?.imageUrl)

            if (!cachedIsLowRes) {
                memoryLru.get(cacheKey)?.let { path ->
                    if (File(path).exists()) return@withContext path
                }
                if (dbEntry?.localPath != null && File(dbEntry.localPath).exists()) {
                    memoryLru.put(cacheKey, dbEntry.localPath)
                    return@withContext dbEntry.localPath
                }
            }

            if (!allowNetwork) {
                if (dbEntry?.localPath != null && File(dbEntry.localPath).exists()) {
                    return@withContext dbEntry.localPath
                }
                return@withContext upgradeDeezerUrl(dbEntry?.imageUrl)
            }

            if (cachedIsLowRes && dbEntry?.imageUrl != null) {
                val upgradedUrl = upgradeDeezerUrl(dbEntry.imageUrl)
                if (!upgradedUrl.isNullOrBlank()) {
                    val upgraded = runCatching {
                        downloadAndCache(cacheKey, "$artistName - $title", "song_art", upgradedUrl)
                    }.getOrNull()
                    if (upgraded != null) return@withContext upgraded
                }
            }

            runCatching {
                val query = if (cleanArtist.isNotBlank() && cleanArtist != "unknown artist") {
                    "$artistName $title"
                } else title
                val resp = deezerApi.searchTrack(query)
                val item = if (resp.isSuccessful) resp.body()?.data?.firstOrNull() else null
                val remoteUrl = upgradeDeezerUrl(
                    item?.album?.cover_xl ?: item?.album?.cover_big ?: item?.album?.cover_medium
                )
                if (remoteUrl.isNullOrBlank()) return@runCatching null
                downloadAndCache(
                    cacheKey = cacheKey,
                    displayName = "$artistName - $title",
                    folder = "song_art",
                    remoteUrl = remoteUrl
                )
            }.getOrNull() ?: dbEntry?.localPath?.takeIf { File(it).exists() }
        }

    private suspend fun downloadAndCache(
        cacheKey: String,
        displayName: String,
        folder: String,
        remoteUrl: String
    ): String {
        val dir = File(context.cacheDir, folder).apply { mkdirs() }
        val dest = File(dir, "${cacheKey.hashCode()}.jpg")
        val req = Request.Builder().url(remoteUrl).build()
        var downloaded = false
        downloadClient.newCall(req).execute().use { res ->
            if (res.isSuccessful) {
                val tmp = File(dir, "${cacheKey.hashCode()}.tmp")
                res.body?.byteStream()?.use { inp ->
                    tmp.outputStream().use { out -> inp.copyTo(out) }
                }
                if (tmp.exists() && tmp.length() > 1024L) {
                    if (dest.exists()) dest.delete()
                    downloaded = tmp.renameTo(dest)
                } else if (tmp.exists()) {
                    tmp.delete()
                }
            }
        }
        val finalLocal = if (downloaded && dest.exists() && dest.length() > 0L) dest.absolutePath else null
        if (finalLocal != null) {
            artistCacheDao.upsert(
                ArtistCacheEntity(
                    artistNameKey = cacheKey,
                    displayName = displayName,
                    imageUrl = remoteUrl,
                    localPath = finalLocal,
                    fetchedAt = System.currentTimeMillis()
                )
            )
            memoryLru.put(cacheKey, finalLocal)
        }
        return finalLocal ?: remoteUrl
    }
}
