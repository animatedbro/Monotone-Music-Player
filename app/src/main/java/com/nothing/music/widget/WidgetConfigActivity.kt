package com.nothing.music.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.SpaceMonoFont

class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val initialTheme = WidgetStateStore.getWidgetTheme(this, appWidgetId)

        setContent {
            var selected by remember { mutableStateOf(initialTheme) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFD71921))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "WIDGET APPEARANCE",
                            fontFamily = DotMatrixFont,
                            fontSize = 22.sp,
                            color = Color.White
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "CHOOSE THE MONOCHROME LOOK FOR THIS HOME SCREEN WIDGET.",
                        fontFamily = SpaceMonoFont,
                        fontSize = 11.sp,
                        color = Color(0xFF8A8A8A)
                    )
                    Spacer(Modifier.height(24.dp))

                    val options = listOf(
                        WidgetThemeOption.SYSTEM to "FOLLOWS SYSTEM LIGHT / DARK MODE (DEFAULT)",
                        WidgetThemeOption.BLACK to "PURE #000000 MONOCHROME WITH WHITE DOTS",
                        WidgetThemeOption.WHITE to "INVERTED #FFFFFF CARD WITH BLACK DOTS",
                        WidgetThemeOption.TRANSPARENT to "DOTS ONLY OVER YOUR WALLPAPER",
                        WidgetThemeOption.ADAPTIVE to "EXPRESSIVE DARK TINTED BY ALBUM ARTWORK"
                    )

                    options.forEach { (opt, desc) ->
                        val isSel = selected == opt
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (isSel) Color(0xFF141414) else Color(0xFF080808))
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) Color.White else Color(0xFF282828),
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable { selected = opt }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (isSel) Color(0xFFD71921) else Color(0xFF3A3A3A))
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = opt.label,
                                    fontFamily = DotMatrixFont,
                                    fontSize = 16.sp,
                                    color = Color.White
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = desc,
                                    fontFamily = SpaceMonoFont,
                                    fontSize = 10.sp,
                                    color = Color(0xFF8A8A8A)
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        WidgetStateStore.setWidgetTheme(this@WidgetConfigActivity, appWidgetId, selected)
                        WidgetUpdater.refreshAll(this@WidgetConfigActivity)
                        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        setResult(Activity.RESULT_OK, result)
                        finish()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text("APPLY WIDGET LOOK", fontFamily = DotMatrixFont, fontSize = 16.sp)
                }
            }
        }
    }
}
