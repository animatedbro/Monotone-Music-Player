package com.nothing.music

import com.nothing.music.data.canvas.CanvasRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CanvasMatcherTest {

    @Test
    fun isSupportedVideo_acceptsMp4AndWebmOnly() {
        assertTrue(CanvasRepository.isSupportedVideo("Artist - Song.mp4"))
        assertTrue(CanvasRepository.isSupportedVideo("song.WEBM"))
        assertFalse(CanvasRepository.isSupportedVideo("cover.jpg"))
        assertFalse(CanvasRepository.isSupportedVideo("clip.mov"))
    }

    @Test
    fun matchVideoUri_prefersArtistTitleThenTitleThenAlbum() {
        val index = mapOf(
            CanvasRepository.normalizeKey("Daft Punk - Instant Crush") to "content://1",
            CanvasRepository.normalizeKey("Midnight City") to "content://2",
            CanvasRepository.normalizeKey("Random Access Memories") to "content://3"
        )
        assertEquals(
            "content://1",
            CanvasRepository.matchVideoUri("Instant Crush", "Daft Punk", "Random Access Memories", index)
        )
        assertEquals(
            "content://2",
            CanvasRepository.matchVideoUri("Midnight City", "M83", "Hurry Up", index)
        )
        assertEquals(
            "content://3",
            CanvasRepository.matchVideoUri("Lose Yourself", "Daft Punk", "Random Access Memories", index)
        )
        assertNull(
            CanvasRepository.matchVideoUri("Unknown", "Nobody", "No Album", index)
        )
    }
}
