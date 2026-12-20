package com.nothing.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.BuildConfig
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont

private data class BetaItem(val title: String, val gist: String)

private val betaFeatures: List<Pair<String, List<BetaItem>>> = listOf(
    "ADDED // v${BuildConfig.VERSION_NAME.uppercase()}" to listOf(
        BetaItem("NOW PLAYING STYLE OPTION", "Switch between Default and Immersive (full-bleed edge-to-edge artwork fading smoothly behind the title) in Settings -> Appearance & UI. Button layout stays identical."),
        BetaItem("ALBUM SCREEN STYLE OPTION", "Switch between Default and Immersive album pages in Settings -> Appearance & UI with full-bleed cover art, centered title, artist chip, Play button, and active track highlight."),
        BetaItem("EDIT LYRICS ACTIONS", "Tapping Edit Lyrics now lets you remove current lyrics, replace them with your own custom LRC (paste or edit), or search LRCLIB to replace them.")
    ),
    "FIXED // v${BuildConfig.VERSION_NAME.uppercase()}" to listOf(
        BetaItem("PLAYLISTS EMPTYING ON REOPEN", "Fixed Room database upsert behavior so library rescans update songs in place instead of triggering cascade deletes that wiped playlist songs."),
        BetaItem("IN-APP UPDATES", "Fixed GitHub API User-Agent headers, added Android 'Install unknown apps' permission flow, clear error reporting, and automatic GitHub Release publishing in CI."),
        BetaItem("BETA CHANGELOG SYNC", "Beta sheet now always reflects the current app version's Added, Fixed, Removed, and Reworked items dynamically.")
    ),
    "REMOVED // v${BuildConfig.VERSION_NAME.uppercase()}" to listOf(
        BetaItem("LUMIV APP ICON OPTION", "Removed the alternate Lumiv launcher icon and restored the single default Monotone icon directly on the launcher activity.")
    ),
    "REWORKED // v2.1.0-BETA" to listOf(
        BetaItem("ARTIST PAGE & DEEZER CACHE", "Swipeable crate-style album carousel, sticker artist photo, dynamic color mode, and LRU + Room caching for artist, album, and song artwork."),
        BetaItem("MOTION & COMPOSE PERFORMANCE", "Centralized Nothing OS motion curves, beat-synced dot visuals, tactile press feedback, reduced-motion support, and keyed lazy lists."),
        BetaItem("AUTOMIX & 10 GLANCE WIDGETS", "Offline BPM/key analysis, beat-matched blending, and 10 Nothing-style monochrome dot-matrix home screen widgets.")
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BetaChangelogSheet(onDismiss: () -> Unit) {
    val colors = LocalNothingColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("WHAT'S NEW // BETA", fontFamily = DotMatrixFont, fontSize = 20.sp, color = colors.textPrimary)
                    Text(
                        "VERSION ${BuildConfig.VERSION_NAME.uppercase()} · BUILD ${BuildConfig.VERSION_CODE}",
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        color = colors.textSecondary
                    )
                }
                Text(
                    "CURRENT",
                    fontFamily = SpaceMonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = colors.invertedText,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.invertedBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            NothingHairlineDivider(dotted = true)
            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(420.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                betaFeatures.forEach { (sectionTitle, items) ->
                    item {
                        Text(
                            text = sectionTitle,
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.4.sp,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(items) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceElevated)
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = item.title,
                                fontFamily = DotMatrixFont,
                                fontSize = 13.sp,
                                color = colors.textPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = item.gist,
                                fontFamily = SpaceMonoFont,
                                fontSize = 10.sp,
                                lineHeight = 15.sp,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
