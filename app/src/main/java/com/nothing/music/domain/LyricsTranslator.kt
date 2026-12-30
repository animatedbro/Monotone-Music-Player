package com.nothing.music.domain

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object LyricsTranslator {

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    // Simple bounded in-memory cache: originalLine -> translatedEnglishLine
    private val lineCache = object : LinkedHashMap<String, String>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean {
            return size > 600
        }
    }

    /**
     * Translates a list of lyric lines into English (auto-detecting source language).
     * Returns a map of `originalTrimmedLine -> englishTranslation` (omitting lines
     * whose translation is blank or identical to the original).
     */
    suspend fun translateLinesToEnglish(lines: List<String>): Map<String, String> =
        withContext(Dispatchers.IO) {
            val unique = lines.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (unique.isEmpty()) return@withContext emptyMap()

            val result = mutableMapOf<String, String>()
            val pending = mutableListOf<String>()

            synchronized(lineCache) {
                for (line in unique) {
                    val cached = lineCache[line]
                    if (cached != null) {
                        if (isMeaningfulTranslation(line, cached)) {
                            result[line] = cached
                        }
                    } else {
                        pending.add(line)
                    }
                }
            }

            if (pending.isEmpty()) return@withContext result

            // Batch lines joined by newline so an entire song completes in 1-2 requests
            val batches = mutableListOf<List<String>>()
            var currentBatch = mutableListOf<String>()
            var currentLen = 0
            for (line in pending) {
                val addLen = line.length + 1
                if (currentBatch.isNotEmpty() && (currentLen + addLen > 1200 || currentBatch.size >= 25)) {
                    batches.add(currentBatch)
                    currentBatch = mutableListOf()
                    currentLen = 0
                }
                currentBatch.add(line)
                currentLen += addLen
            }
            if (currentBatch.isNotEmpty()) batches.add(currentBatch)

            for (batch in batches) {
                val translatedBatch = fetchBatchTranslation(batch)
                synchronized(lineCache) {
                    for (i in batch.indices) {
                        val orig = batch[i]
                        val trans = translatedBatch.getOrNull(i)?.trim().orEmpty()
                        if (trans.isNotEmpty()) {
                            lineCache[orig] = trans
                            if (isMeaningfulTranslation(orig, trans)) {
                                result[orig] = trans
                            }
                        }
                    }
                }
            }

            result
        }

    private fun fetchBatchTranslation(batch: List<String>): List<String> {
        // Use a delimiter unlikely to be altered by translation
        val joined = batch.joinToString("\n")
        val encoded = URLEncoder.encode(joined, "UTF-8")
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=en&dt=t&q=$encoded"
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .get()
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use emptyList()

                val root = JSONArray(body)
                val sentences = root.optJSONArray(0) ?: return@use emptyList()
                val combined = StringBuilder()
                for (i in 0 until sentences.length()) {
                    val seg = sentences.optJSONArray(i) ?: continue
                    val piece = seg.optString(0, "")
                    combined.append(piece)
                }
                val split = combined.toString().split("\n")
                if (split.size == batch.size) {
                    split
                } else {
                    // Fallback: translate lines individually if batch newline count shifted
                    batch.map { single -> fetchSingleLine(single).orEmpty() }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchSingleLine(line: String): String? {
        val encoded = URLEncoder.encode(line, "UTF-8")
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=en&dt=t&q=$encoded"
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .get()
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val root = JSONArray(body)
                val sentences = root.optJSONArray(0) ?: return@use null
                val combined = StringBuilder()
                for (i in 0 until sentences.length()) {
                    val seg = sentences.optJSONArray(i) ?: continue
                    combined.append(seg.optString(0, ""))
                }
                combined.toString().trim().takeIf { it.isNotEmpty() }
            }
        }.getOrNull()
    }

    private fun isMeaningfulTranslation(original: String, translated: String): Boolean {
        val normOrig = original.trim().lowercase().replace(Regex("[\\p{Punct}\\s]+"), "")
        val normTrans = translated.trim().lowercase().replace(Regex("[\\p{Punct}\\s]+"), "")
        return normTrans.isNotEmpty() && normOrig != normTrans
    }
}
