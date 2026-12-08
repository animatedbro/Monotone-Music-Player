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

private val betaFeatures = listOf(
    "NEW IN v2.1.0-BETA" to listOf(
        BetaItem("REWORKED NOW PLAYING & STANDBY", "Art-driven color backdrop, breathing animated cover art, tappable artist link, and StandBy Always-On Display mode."),
        BetaItem("DEEZER ARTIST ARTWORK & CACHE", "Local-first cover extraction paired with Deezer API artist photo lookup + LRU & offline Room/disk cache."),
        BetaItem("3 JETPACK GLANCE WIDGETS", "Monotone Compact (4x1), Square (2x2), and Expanded Player (4x2) home screen widgets.")
    ),
    "PLAYBACK & AUDIO" to listOf(
        BetaItem("SPATIAL AUDIO & LOSSLESS BADGES", "Uses Android Spatializer (Dolby Atmos on compatible headphones) + Virtualizer fallback and flags lossless tracks."),
        BetaItem("AUTOMIX & CROSSFADE TRANSITIONS", "Switch between Standard, Crossfade (1-12s), or DJ AutoMix with tempo-stretching & reverb (auto-off on albums)."),
        BetaItem("AUTOPLAY & STATIONS", "Automatically queues similar local tracks when a playlist ends, or start an instant station from any song/artist."),
        BetaItem("MUSIC HAPTICS", "Pulses your phone's vibration engine along with playback rhythm (toggle in Settings -> Lyrics & Haptics)."),
        BetaItem("UPGRADED QUEUE & CAST", "Quick Shuffle, Smart Shuffle, Repeat, and AutoPlay chips at the top of Queue, plus post-queue recommendations and Cast shortcut.")
    ),
    "LYRICS & VISUALS" to listOf(
        BetaItem("REAL-TIME LYRICS & PRONUNCIATION", "Fixed auto-centering synced LRC scroll plus offline romanization for non-Latin scripts (tap the Translate icon)."),
        BetaItem("LYRICS STUDIO", "Add, edit, reorder, and tap-timestamp lines in real time to build your own synced .lrc lyrics."),
        BetaItem("CANVAS LOOPING VISUALS", "Subtle dot-matrix orbital motion behind Now Playing and Lyrics (toggle in Settings).")
    ),
    "INSIGHTS & LIBRARY" to listOf(
        BetaItem("MONOTONE INSIGHTS (REPLAY)", "Monthly, Yearly Replay, and All-Time Top 5 Songs, Artists, Albums, Genres, milestones, and shareable PNG cards."),
        BetaItem("PIN FAVORITES (UP TO 6)", "Pin songs, albums, or artists to the top of Library with a custom default action (Play, Shuffle, or Open)."),
        BetaItem("REIMAGINED ARTIST PAGES", "Custom dot-matrix monogram logos, featured top picks, albums row, and one-tap Station launch.")
    ),
    "APPEARANCE & UPDATES" to listOf(
        BetaItem("AMOLED & MATERIAL YOU", "Pure black AMOLED theme, optional Material You dynamic colors, and Original Color Artwork toggle in Settings."),
        BetaItem("SWIPE GESTURES & WIDGET", "Swipe right/left on the Mini Player or Now Playing title to skip/go back, plus a home screen playback widget."),
        BetaItem("IN-PLACE UPDATES & AUTO-BACKUP", "Consistent APK signing for direct updates plus automatic snapshots in Documents/Monotone/ that survive uninstalls.")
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
                    Text("VERSION ${BuildConfig.VERSION_NAME.uppercase()}", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                }
                Text(
                    "BETA",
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
                modifier = Modifier.fillMaxWidth().height(440.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                betaFeatures.forEach { (section, itemsList) ->
                    item {
                        Text(
                            section,
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.4.sp,
                            color = colors.textSecondary
                        )
                    }
                    items(itemsList) { entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Text(entry.title, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = colors.textPrimary)
                            Spacer(Modifier.height(3.dp))
                            Text(entry.gist, fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary, lineHeight = 15.sp)
                        }
                    }
                }
            }
        }
    }
}
