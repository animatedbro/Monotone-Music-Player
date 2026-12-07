package com.nothing.music.ui.screens

import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerSheet(
    vm: MainViewModel,
    initialEnabled: Boolean,
    initialBands: List<Int>,
    audioSessionId: Int,
    onDismiss: () -> Unit
) {
    val colors = LocalNothingColors.current
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(initialEnabled) }
    var bands by remember { mutableStateOf(initialBands) }
    val labels = listOf("60HZ", "230HZ", "910HZ", "3.6KHZ", "14KHZ")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("EQUALIZER // 5-BAND", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary)
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        vm.applyEq(enabled, bands)
                    }
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val presets = listOf(
                    "FLAT" to listOf(0, 0, 0, 0, 0),
                    "BASS" to listOf(600, 400, 0, 0, 0),
                    "VOCAL" to listOf(-200, 100, 500, 400, 100),
                    "BRIGHT" to listOf(0, 0, 200, 450, 600)
                )
                presets.forEach { (name, vals) ->
                    Text(
                        text = name,
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        color = colors.textPrimary,
                        modifier = Modifier
                            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                            .clickable {
                                enabled = true
                                bands = vals
                                vm.applyEq(true, vals)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            NothingHairlineDivider(dotted = true)
            Spacer(Modifier.height(12.dp))

            bands.forEachIndexed { idx, valueMb ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        labels.getOrElse(idx) { "B$idx" },
                        fontFamily = SpaceMonoFont,
                        fontSize = 11.sp,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(0.24f)
                    )
                    Slider(
                        value = valueMb.toFloat(),
                        onValueChange = { nv ->
                            val updated = bands.toMutableList()
                            updated[idx] = nv.toInt()
                            bands = updated
                            vm.applyEq(enabled, updated)
                        },
                        valueRange = -1200f..1200f,
                        enabled = enabled,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.textPrimary,
                            activeTrackColor = colors.textPrimary,
                            inactiveTrackColor = colors.divider
                        ),
                        modifier = Modifier.weight(0.60f)
                    )
                    Text(
                        "${valueMb / 100}dB",
                        fontFamily = DotMatrixFont,
                        fontSize = 12.sp,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(0.16f)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_SESSION).apply {
                        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
                        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                    }
                    runCatching { context.startActivity(intent) }
                        .onFailure { vm.showMessage("SYSTEM EQUALIZER NOT AVAILABLE") }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("OPEN SYSTEM EQUALIZER", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
