package com.nothing.music.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.nothing.music.BuildConfig
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private data class ChangelogReleaseDto(
    @SerializedName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerializedName("published_at") val publishedAt: String = ""
)

private data class ParsedSection(
    val heading: String,
    val bullets: List<String>
)

private data class ReleaseEntry(
    val tag: String,
    val title: String,
    val date: String,
    val sections: List<ParsedSection>,
    val isCurrent: Boolean
)

private fun normalizeReleaseTag(raw: String): String =
    raw.trim().removePrefix("v").removePrefix("V").lowercase()

private fun cleanInlineMarkdown(text: String): String =
    text.replace("`", "")
        .replace(Regex("\\[([^\\]]+)\\]\\([^)]+\\)"), "$1")
        .trim()

private fun parseReleaseBody(body: String): List<ParsedSection> {
    if (body.isBlank()) return emptyList()
    val sections = mutableListOf<ParsedSection>()
    var currentHeading = "HIGHLIGHTS"
    val currentBullets = mutableListOf<String>()

    fun flush() {
        if (currentBullets.isNotEmpty()) {
            sections += ParsedSection(currentHeading, currentBullets.toList())
            currentBullets.clear()
        }
    }

    body.lineSequence().forEach { rawLine ->
        val line = rawLine.trim()
        when {
            line.isEmpty() -> Unit
            line.startsWith("### ") -> {
                flush()
                currentHeading = cleanInlineMarkdown(line.removePrefix("### ")).uppercase()
            }
            line.startsWith("## ") -> {
                val h = cleanInlineMarkdown(line.removePrefix("## ")).uppercase()
                if (!h.startsWith("WHAT'S CHANGED") && !h.startsWith("FULL CHANGELOG")) {
                    flush()
                    currentHeading = h
                }
            }
            line.startsWith("- ") || line.startsWith("* ") -> {
                val item = cleanInlineMarkdown(line.substring(2))
                if (item.isNotBlank() && !item.startsWith("http")) {
                    currentBullets += item
                }
            }
            line.startsWith("**Full Changelog**") -> Unit
            else -> {
                // Skip raw markdown tables/links or hash boilerplate lines
                if (!line.startsWith("|") && !line.startsWith("SHA") && !line.startsWith(">")) {
                    val cleaned = cleanInlineMarkdown(line)
                    if (cleaned.isNotBlank()) currentBullets += cleaned
                }
            }
        }
    }
    flush()
    return sections
}

private suspend fun fetchGitHubReleases(): List<ReleaseEntry> = withContext(Dispatchers.IO) {
    val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
    val req = Request.Builder()
        .url("https://api.github.com/repos/animatedbro/Monotone-Music-Player/releases?per_page=25")
        .header("User-Agent", "Monotone-Music-Player/${BuildConfig.VERSION_NAME}")
        .header("Accept", "application/vnd.github+json")
        .header("Cache-Control", "no-cache")
        .build()

    client.newCall(req).execute().use { res ->
        if (!res.isSuccessful) {
            throw IllegalStateException("GitHub API error (HTTP ${res.code})")
        }
        val json = res.body?.string().orEmpty()
        val arr = Gson().fromJson(json, Array<ChangelogReleaseDto>::class.java) ?: emptyArray()
        val currentNorm = normalizeReleaseTag(BuildConfig.VERSION_NAME)

        arr.filter { !it.draft && it.tagName.isNotBlank() }
            .map { dto ->
                val datePart = dto.publishedAt.take(10)
                val isCurrentBuild = normalizeReleaseTag(dto.tagName) == currentNorm
                val parsed = parseReleaseBody(dto.body).ifEmpty {
                    if (isCurrentBuild) {
                        fallbackOfflineReleases().first().sections
                    } else {
                        listOf(
                            ParsedSection(
                                "NOTES",
                                listOf("Release notes were not attached to this older build.")
                            )
                        )
                    }
                }
                ReleaseEntry(
                    tag = dto.tagName,
                    title = dto.name.ifBlank { dto.tagName },
                    date = datePart,
                    sections = parsed,
                    isCurrent = isCurrentBuild
                )
            }
    }
}

private fun fallbackOfflineReleases(): List<ReleaseEntry> = listOf(
    ReleaseEntry(
        tag = "v${BuildConfig.VERSION_NAME}",
        title = "Monotone v${BuildConfig.VERSION_NAME}",
        date = "",
        isCurrent = true,
        sections = listOf(
            ParsedSection(
                "ADDED",
                listOf(
                    "**Glass Now Playing Style:** Blurred album backdrop, breathing artwork, frosted pills, live volume slider, and full Canvas video loop support.",
                    "**Immersive Home & Landscape 2-Column Mode:** Scalloped Starburst hero, Your orbit pager, and unclipped horizontal controls with inline synced lyrics."
                )
            ),
            ParsedSection(
                "REWORKED",
                listOf(
                    "**Artist Page:** Parallax hero fading into a sticky header, Latest release card, 4-row Popular tracks pager, and Albums / Singles carousels opening the full-screen Album page.",
                    "**Screen Styles Settings:** Clean category cards opening rounded bottom-sheet pickers with descriptions and checkmarks.",
                    "**Pixel Control Dock:** Replaced thumbs-up with the Loop / Repeat toggle."
                )
            ),
            ParsedSection(
                "FIXED",
                listOf(
                    "**Live Beta Changelog:** This tab now fetches real release notes per version directly from GitHub Releases.",
                    "**Clipped Labels & Canvas Menus:** Eliminated truncated settings pills and added Canvas video menu parity in Glass and landscape modes."
                )
            )
        )
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BetaChangelogSheet(onDismiss: () -> Unit) {
    val colors = LocalNothingColors.current
    var reloadKey by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var isOfflineFallback by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var releases by remember { mutableStateOf<List<ReleaseEntry>>(emptyList()) }
    var expandedTags by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(reloadKey) {
        isLoading = true
        errorMessage = null
        isOfflineFallback = false
        try {
            val live = fetchGitHubReleases()
            if (live.isNotEmpty()) {
                releases = live
                // Expand the current installed version if present, otherwise the newest release
                val defaultTag = live.firstOrNull { it.isCurrent }?.tag ?: live.first().tag
                expandedTags = setOf(defaultTag)
            } else {
                releases = fallbackOfflineReleases()
                isOfflineFallback = true
                expandedTags = setOf(releases.first().tag)
            }
        } catch (e: Exception) {
            releases = fallbackOfflineReleases()
            isOfflineFallback = true
            errorMessage = "Could not reach GitHub Releases (${e.message ?: "offline"})."
            expandedTags = setOf(releases.first().tag)
        } finally {
            isLoading = false
        }
    }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "WHAT'S NEW // BETA",
                        fontFamily = DotMatrixFont,
                        fontSize = 20.sp,
                        color = colors.textPrimary
                    )
                    Text(
                        "VERSION ${BuildConfig.VERSION_NAME.uppercase()} · BUILD ${BuildConfig.VERSION_CODE}",
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        color = colors.textSecondary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { if (!isLoading) reloadKey++ },
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceElevated)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh release notes",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = if (isOfflineFallback) "OFFLINE" else "LIVE",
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
            }

            if (errorMessage != null) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                        .clickable { reloadKey++ }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errorMessage ?: "",
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "RETRY",
                        fontFamily = SpaceMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = colors.textPrimary
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            NothingHairlineDivider(dotted = true)
            Spacer(Modifier.height(10.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            color = colors.textPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "FETCHING RELEASE HISTORY...",
                            fontFamily = SpaceMonoFont,
                            fontSize = 10.sp,
                            color = colors.textSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(releases, key = { _, rel -> rel.tag }) { _, rel ->
                        val isExpanded = rel.tag in expandedTags
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surfaceElevated)
                                .border(
                                    width = if (rel.isCurrent) 1.5.dp else 1.dp,
                                    color = if (rel.isCurrent) colors.textPrimary else colors.border,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .animateContentSize(animationSpec = tween(220))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedTags = if (isExpanded) expandedTags - rel.tag else expandedTags + rel.tag
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = rel.tag.uppercase(),
                                            fontFamily = DotMatrixFont,
                                            fontSize = 15.sp,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (rel.isCurrent) {
                                            Text(
                                                text = "INSTALLED",
                                                fontFamily = SpaceMonoFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 8.sp,
                                                color = colors.invertedText,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(colors.invertedBg)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (rel.date.isNotBlank()) {
                                        Text(
                                            text = rel.date,
                                            fontFamily = SpaceMonoFont,
                                            fontSize = 9.sp,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            if (isExpanded) {
                                NothingHairlineDivider(dotted = false)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rel.sections.forEach { section ->
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = section.heading,
                                                fontFamily = SpaceMonoFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                letterSpacing = 1.2.sp,
                                                color = colors.textSecondary
                                            )
                                            section.bullets.forEach { bullet ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = "•",
                                                        fontFamily = SpaceMonoFont,
                                                        fontSize = 10.sp,
                                                        color = colors.textSecondary
                                                    )
                                                    MarkdownBoldText(
                                                        text = bullet,
                                                        primaryColor = colors.textPrimary,
                                                        secondaryColor = colors.textSecondary,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownBoldText(
    text: String,
    primaryColor: androidx.compose.ui.graphics.Color,
    secondaryColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val annotated = remember(text, primaryColor, secondaryColor) {
        buildAnnotatedString {
            val regex = Regex("\\*\\*([^*]+)\\*\\*")
            var lastIdx = 0
            for (match in regex.findAll(text)) {
                if (match.range.first > lastIdx) {
                    withStyle(SpanStyle(color = secondaryColor)) {
                        append(text.substring(lastIdx, match.range.first))
                    }
                }
                withStyle(SpanStyle(color = primaryColor, fontWeight = FontWeight.Bold)) {
                    append(match.groupValues[1])
                }
                lastIdx = match.range.last + 1
            }
            if (lastIdx < text.length) {
                withStyle(SpanStyle(color = secondaryColor)) {
                    append(text.substring(lastIdx))
                }
            }
        }
    }
    Text(
        text = annotated,
        fontFamily = SpaceMonoFont,
        fontSize = 10.sp,
        lineHeight = 15.sp,
        modifier = modifier
    )
}
