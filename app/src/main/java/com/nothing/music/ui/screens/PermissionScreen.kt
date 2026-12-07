package com.nothing.music.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.ui.components.DotGridBackground
import com.nothing.music.ui.components.DotMatrixPatternCover
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont

@Composable
fun PermissionScreen(
    onPermissionGranted: () -> Unit
) {
    val colors = LocalNothingColors.current
    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            result[Manifest.permission.READ_MEDIA_AUDIO] == true
        } else {
            result[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        }
        if (audioPerm) onPermissionGranted()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        DotGridBackground()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DotMatrixPatternCover(
                seed = 777,
                modifier = Modifier
                    .size(120.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, colors.border, RoundedCornerShape(24.dp))
            )
            Spacer(Modifier.height(28.dp))
            Text(
                text = "MONOTONE",
                fontFamily = DotMatrixFont,
                fontSize = 30.sp,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "OFFLINE MONOCHROME MUSIC PLAYER",
                fontFamily = SpaceMonoFont,
                fontSize = 11.sp,
                letterSpacing = 1.4.sp,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(24.dp))
            NothingHairlineDivider(dotted = true)
            Spacer(Modifier.height(24.dp))
            Text(
                text = "AUDIO STORAGE ACCESS IS REQUIRED TO SCAN YOUR LOCAL MUSIC LIBRARY, PLAY FILES, AND EDIT TAGS.",
                fontFamily = SpaceMonoFont,
                fontSize = 12.sp,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(32.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.invertedBg)
                    .clickable { launcher.launch(permissions) }
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "GRANT AUDIO ACCESS",
                    fontFamily = SpaceMonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 1.4.sp,
                    color = colors.invertedText
                )
            }
        }
    }
}
