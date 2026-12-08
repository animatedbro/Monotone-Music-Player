package com.nothing.music.domain

import android.icu.text.Transliterator
import android.os.Build

object PronunciationHelper {
    private val transliterator by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { Transliterator.getInstance("Any-Latin; Latin-ASCII") }.getOrNull()
        } else null
    }

    fun hasNonLatin(text: String): Boolean {
        return text.any { ch ->
            val code = ch.code
            code > 0x024F && ch != '’' && ch != '—' && ch != '–' && ch != '…'
        }
    }

    fun romanize(text: String): String? {
        if (!hasNonLatin(text)) return null
        val t = transliterator ?: return null
        val out = runCatching { t.transliterate(text) }.getOrNull() ?: return null
        return out.takeIf { it.isNotBlank() && it != text }
    }
}
