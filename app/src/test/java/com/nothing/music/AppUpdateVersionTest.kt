package com.nothing.music

import com.nothing.music.data.update.AppUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppUpdateVersionTest {

    @Test
    fun compareVersions_handlesBetaAndStable() {
        assertTrue(AppUpdateManager.isNewerVersion("v6.2.0-beta", "v6.0.0-beta"))
        assertTrue(AppUpdateManager.isNewerVersion("6.2.0", "6.2.0-beta"))
        assertFalse(AppUpdateManager.isNewerVersion("v5.5.0-beta", "v6.0.0-beta"))
        assertFalse(AppUpdateManager.isNewerVersion("v6.0.0-beta", "6.0.0-beta"))
    }

    @Test
    fun computeSha256_matchesKnownDigest() {
        val temp = File.createTempFile("monotone-sha-test", ".bin")
        try {
            temp.writeText("monotone")
            val digest = AppUpdateManager.computeSha256(temp)
            assertEquals(64, digest.length)
            assertEquals(
                "74bc9fb5bd59aaedcea9bf3e86c5d6d90480c37028f181d91ee038fbbbff2742",
                digest
            )
        } finally {
            temp.delete()
        }
    }
}
