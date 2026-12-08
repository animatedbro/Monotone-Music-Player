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

interface DeezerApi {
    @GET("search/artist")
    suspend fun searchArtist(
        @Query("q") query: String,
        @Query("limit") limit: Int = 1
    ): Response<DeezerArtistSearchResponse>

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
