package com.nothing.music.data.artwork

import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class DeezerArtistSearchResponse(
    val data: List<DeezerArtistItem> = emptyList()
)

data class DeezerArtistItem(
    val id: Long = 0L,
    val name: String = "",
    val picture_medium: String? = null,
    val picture_big: String? = null,
    val picture_xl: String? = null
)

data class DeezerAlbumSearchResponse(
    val data: List<DeezerAlbumItem> = emptyList()
)

data class DeezerAlbumItem(
    val id: Long = 0L,
    val title: String = "",
    val cover_medium: String? = null,
    val cover_big: String? = null,
    val cover_xl: String? = null
)

data class DeezerTrackSearchResponse(
    val data: List<DeezerTrackItem> = emptyList()
)

data class DeezerTrackItem(
    val id: Long = 0L,
    val title: String = "",
    val album: DeezerAlbumItem? = null
)

interface DeezerApi {
    @GET("search/artist")
    suspend fun searchArtist(
        @Query("q") query: String,
        @Query("limit") limit: Int = 1
    ): Response<DeezerArtistSearchResponse>

    @GET("search/album")
    suspend fun searchAlbum(
        @Query("q") query: String,
        @Query("limit") limit: Int = 1
    ): Response<DeezerAlbumSearchResponse>

    @GET("search/track")
    suspend fun searchTrack(
        @Query("q") query: String,
        @Query("limit") limit: Int = 1
    ): Response<DeezerTrackSearchResponse>

    companion object {
        fun create(): DeezerApi {
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .build()
            return Retrofit.Builder()
                .baseUrl("https://api.deezer.com/")
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(DeezerApi::class.java)
        }
    }
}
