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

            memoryLru.get(cacheKey)?.let { path ->
                if (File(path).exists()) return@withContext path
            }

            // Support both prefixed and legacy artist keys in Room
            val dbEntry = artistCacheDao.getArtist(cacheKey) ?: artistCacheDao.getArtist(clean)
            if (dbEntry?.localPath != null && File(dbEntry.localPath).exists()) {
                memoryLru.put(cacheKey, dbEntry.localPath)
                return@withContext dbEntry.localPath
            }

            if (!allowNetwork) return@withContext dbEntry?.imageUrl

            runCatching {
                val resp = deezerApi.searchArtist(artistName)
                val item = if (resp.isSuccessful) resp.body()?.data?.firstOrNull() else null
                val remoteUrl = item?.picture_big ?: item?.picture_medium ?: item?.picture_xl
                if (remoteUrl.isNullOrBlank()) return@runCatching null
                downloadAndCache(
                    cacheKey = cacheKey,
                    displayName = artistName,
                    folder = "artist_art",
                    remoteUrl = remoteUrl
                )
            }.getOrNull()
        }

    suspend fun getAlbumImagePath(artistName: String, albumName: String, allowNetwork: Boolean): String? =
        withContext(Dispatchers.IO) {
            val cleanAlbum = albumName.trim().lowercase()
            val cleanArtist = artistName.trim().lowercase()
            if (cleanAlbum.isBlank() || cleanAlbum == "unknown album") return@withContext null
            val cacheKey = "album:$cleanArtist|$cleanAlbum"

            memoryLru.get(cacheKey)?.let { path ->
                if (File(path).exists()) return@withContext path
            }

            val dbEntry = artistCacheDao.getArtist(cacheKey)
            if (dbEntry?.localPath != null && File(dbEntry.localPath).exists()) {
                memoryLru.put(cacheKey, dbEntry.localPath)
                return@withContext dbEntry.localPath
            }

            if (!allowNetwork) return@withContext dbEntry?.imageUrl

            runCatching {
                val query = if (cleanArtist.isNotBlank() && cleanArtist != "unknown artist") {
                    "$artistName $albumName"
                } else albumName
                val resp = deezerApi.searchAlbum(query)
                val item = if (resp.isSuccessful) resp.body()?.data?.firstOrNull() else null
                val remoteUrl = item?.cover_big ?: item?.cover_medium ?: item?.cover_xl
                if (remoteUrl.isNullOrBlank()) return@runCatching null
                downloadAndCache(
                    cacheKey = cacheKey,
                    displayName = "$artistName - $albumName",
                    folder = "album_art",
                    remoteUrl = remoteUrl
                )
            }.getOrNull()
        }

    suspend fun getSongImagePath(artistName: String, title: String, allowNetwork: Boolean): String? =
        withContext(Dispatchers.IO) {
            val cleanTitle = title.trim().lowercase()
            val cleanArtist = artistName.trim().lowercase()
            if (cleanTitle.isBlank()) return@withContext null
            val cacheKey = "song:$cleanArtist|$cleanTitle"

            memoryLru.get(cacheKey)?.let { path ->
                if (File(path).exists()) return@withContext path
            }

            val dbEntry = artistCacheDao.getArtist(cacheKey)
            if (dbEntry?.localPath != null && File(dbEntry.localPath).exists()) {
                memoryLru.put(cacheKey, dbEntry.localPath)
                return@withContext dbEntry.localPath
            }

            if (!allowNetwork) return@withContext dbEntry?.imageUrl

            runCatching {
                val query = if (cleanArtist.isNotBlank() && cleanArtist != "unknown artist") {
                    "$artistName $title"
                } else title
                val resp = deezerApi.searchTrack(query)
                val item = if (resp.isSuccessful) resp.body()?.data?.firstOrNull() else null
                val remoteUrl = item?.album?.cover_big ?: item?.album?.cover_medium ?: item?.album?.cover_xl
                if (remoteUrl.isNullOrBlank()) return@runCatching null
                downloadAndCache(
                    cacheKey = cacheKey,
                    displayName = "$artistName - $title",
                    folder = "song_art",
                    remoteUrl = remoteUrl
                )
            }.getOrNull()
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
        downloadClient.newCall(req).execute().use { res ->
            if (res.isSuccessful) {
                res.body?.byteStream()?.use { inp ->
                    dest.outputStream().use { out -> inp.copyTo(out) }
                }
            }
        }
        val finalLocal = if (dest.exists() && dest.length() > 0L) dest.absolutePath else null
        artistCacheDao.upsert(
            ArtistCacheEntity(
                artistNameKey = cacheKey,
                displayName = displayName,
                imageUrl = remoteUrl,
                localPath = finalLocal,
                fetchedAt = System.currentTimeMillis()
            )
        )
        if (finalLocal != null) memoryLru.put(cacheKey, finalLocal)
        return finalLocal ?: remoteUrl
    }
}
