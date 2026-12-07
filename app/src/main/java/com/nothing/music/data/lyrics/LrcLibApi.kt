package com.nothing.music.data.lyrics

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class LrcLibResponse(
    val id: Long = 0L,
    val trackName: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    val duration: Double? = null,
    val instrumental: Boolean = false,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null
)

interface LrcLibApi {
    @GET("api/get")
    suspend fun getLyrics(
        @Query("track_name") trackName: String,
        @Query("artist_name") artistName: String,
        @Query("album_name") albumName: String,
        @Query("duration") durationSeconds: Int
    ): Response<LrcLibResponse>

    @GET("api/search")
    suspend fun searchLyrics(
        @Query("q") query: String
    ): Response<List<LrcLibResponse>>

    companion object {
        fun create(): LrcLibApi {
            val client = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .addInterceptor(Interceptor { chain ->
                    val req = chain.request().newBuilder()
                        .header("User-Agent", "Monotone/1.0.0 (https://github.com/monotone)")
                        .build()
                    chain.proceed(req)
                })
                .build()

            return Retrofit.Builder()
                .baseUrl("https://lrclib.net/")
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(LrcLibApi::class.java)
        }
    }
}
