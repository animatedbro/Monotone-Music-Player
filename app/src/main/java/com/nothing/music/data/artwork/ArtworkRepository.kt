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
    private val memoryLru = LruCache<String, String>(128)
    private val downloadClient = OkHttpClient()

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        memoryLru.evictAll()
        artistCacheDao.clearAll()
        File(context.cacheDir, "artist_art").deleteRecursively()
    }

    suspend fun getArtistImagePath(artistName: String, allowNetwork: Boolean): String? =
        withContext(Dispatchers.IO) {
            val key = artistName.trim().lowercase()
            if (key.isBlank() || key == "unknown artist") return@withContext null

            // 1. Memory LRU
            memoryLru.get(key)?.let { cachedPath ->
                if (File(cachedPath).exists()) return@withContext cachedPath
            }

            // 2. Room + Local Disk Cache
            val dbEntry = artistCacheDao.getArtist(key)
            if (dbEntry?.localPath != null && File(dbEntry.localPath).exists()) {
                memoryLru.put(key, dbEntry.localPath)
                return@withContext dbEntry.localPath
            }

            if (!allowNetwork) return@withContext dbEntry?.imageUrl

            // 3. Deezer API fetch + download to local disk cache
            runCatching {
                val resp = deezerApi.searchArtist(artistName)
                val item = if (resp.isSuccessful) resp.body()?.data?.firstOrNull() else null
                val remoteUrl = item?.picture_big ?: item?.picture_medium ?: item?.picture_xl
                if (remoteUrl.isNullOrBlank()) return@runCatching null

                val dir = File(context.cacheDir, "artist_art").apply { mkdirs() }
                val dest = File(dir, "${key.hashCode()}.jpg")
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
                        artistNameKey = key,
                        displayName = artistName,
                        imageUrl = remoteUrl,
                        localPath = finalLocal,
                        fetchedAt = System.currentTimeMillis()
                    )
                )
                if (finalLocal != null) memoryLru.put(key, finalLocal)
                finalLocal ?: remoteUrl
            }.getOrNull()
        }
}
