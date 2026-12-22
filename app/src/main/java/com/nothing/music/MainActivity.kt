package com.nothing.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.screens.MainScreen
import com.nothing.music.ui.screens.PermissionScreen
import com.nothing.music.ui.theme.NothingTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private val pendingRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        pendingRoute.value = resolveRouteFromIntent(intent)
        enableEdgeToEdge()
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            var hasPermission by remember { mutableStateOf(checkAudioPermission()) }
            val route by pendingRoute

            NothingTheme(themeMode = settings.themeMode, dynamicColor = settings.dynamicColor) {
                if (hasPermission) {
                    LaunchedEffect(Unit) {
                        if (vm.allSongs.value.isEmpty()) {
                            vm.scanLibrary()
                        }
                    }
                    MainScreen(
                        vm = vm,
                        openRoute = route,
                        onRouteHandled = { pendingRoute.value = null }
                    )
                } else {
                    PermissionScreen(
                        onPermissionGranted = {
                            hasPermission = true
                            vm.scanLibrary()
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingRoute.value = resolveRouteFromIntent(intent)
    }

    private fun checkAudioPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun resolveRouteFromIntent(intent: Intent?): String? {
        intent?.getStringExtra(EXTRA_OPEN_ROUTE)?.takeIf { it.isNotBlank() }?.let { return it }
        val data = intent?.data ?: return null
        if (data.scheme == "monotone") {
            return data.lastPathSegment ?: data.host
        }
        return null
    }

    companion object {
        const val EXTRA_OPEN_ROUTE = "open_route"
    }
}
