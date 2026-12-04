package com.pixl.app

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.lifecycleScope
import com.pixl.app.data.AppSettings
import com.pixl.app.data.Prefs
import com.pixl.app.effects.EditParams
import com.pixl.app.effects.Palettes
import com.pixl.app.effects.PixelEffect
import com.pixl.app.ui.DownloadScreen
import com.pixl.app.ui.EditorScreen
import com.pixl.app.ui.IntroScreen
import com.pixl.app.ui.LoadingScreen
import com.pixl.app.ui.MainScreen
import com.pixl.app.ui.OthersScreen
import com.pixl.app.ui.PickScreen
import com.pixl.app.ui.SettingsScreen
import com.pixl.app.update.UpdateStatus
import com.pixl.app.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface PixlScreen {
    data object Intro : PixlScreen
    data object Main : PixlScreen
    data object Settings : PixlScreen
    data object Others : PixlScreen
    data object Loading : PixlScreen
    data class Pick(val error: String? = null) : PixlScreen
    data class Editor(val source: Bitmap, val params: EditParams) : PixlScreen
    data class Download(
        val source: Bitmap,
        val params: EditParams,
        val finalBitmap: Bitmap
    ) : PixlScreen
}

class MainActivity : ComponentActivity() {

    private lateinit var prefs: Prefs
    private var currentScreen by mutableStateOf<PixlScreen>(PixlScreen.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        super.onCreate(savedInstanceState)

        prefs = Prefs(applicationContext)
        val initialSettings = prefs.settings.value

        // Schedule 24h Wi-Fi WorkManager check according to user setting
        Updater.syncPeriodicWork(applicationContext, initialSettings.autoCheckUpdatesWifi)

        currentScreen = if (!initialSettings.firstLaunchCompleted) {
            PixlScreen.Intro
        } else {
            PixlScreen.Main
        }

        // Handle incoming ACTION_SEND image/* share intent if launched via Share Sheet
        handleIncomingShareIntent(intent)

        setContent {
            val settings by prefs.settings.collectAsState()
            val updateStatus by Updater.status.collectAsState()

            // Auto-check ~2 seconds after app opens if enabled
            LaunchedEffect(Unit) {
                delay(2_000)
                if (prefs.settings.value.autoCheckUpdatesWifi) {
                    Updater.checkForUpdates(prefs = prefs, manualTrigger = false)
                }
            }

            PixlTheme(settings = settings) {
                // Back always returns cleanly toward the Main UI
                BackHandler(enabled = currentScreen !is PixlScreen.Main && currentScreen !is PixlScreen.Intro) {
                    currentScreen = when (val scr = currentScreen) {
                        is PixlScreen.Download -> PixlScreen.Editor(scr.source, scr.params)
                        is PixlScreen.Editor -> PixlScreen.Pick()
                        is PixlScreen.Pick,
                        is PixlScreen.Loading,
                        is PixlScreen.Settings,
                        is PixlScreen.Others -> PixlScreen.Main
                        else -> PixlScreen.Main
                    }
                }

                when (val scr = currentScreen) {
                    is PixlScreen.Intro -> {
                        IntroScreen(
                            settings = settings,
                            onFinished = {
                                prefs.update { it.copy(firstLaunchCompleted = true) }
                                currentScreen = PixlScreen.Main
                            }
                        )
                    }

                    is PixlScreen.Main -> {
                        MainScreen(
                            settings = settings,
                            hasUpdateBadge = updateStatus is UpdateStatus.Available,
                            onOpenSettings = { currentScreen = PixlScreen.Settings },
                            onStartPixel = { currentScreen = PixlScreen.Loading },
                            onOpenOthers = { currentScreen = PixlScreen.Others }
                        )
                    }

                    is PixlScreen.Loading -> {
                        LoadingScreen(
                            settings = settings,
                            onReady = { currentScreen = PixlScreen.Pick() }
                        )
                    }

                    is PixlScreen.Pick -> {
                        PickScreen(
                            settings = settings,
                            externalError = scr.error,
                            onBack = { currentScreen = PixlScreen.Main },
                            onImageDecoded = { bmp ->
                                currentScreen = PixlScreen.Editor(
                                    source = bmp,
                                    params = buildDefaultParams(settings)
                                )
                            }
                        )
                    }

                    is PixlScreen.Editor -> {
                        EditorScreen(
                            sourceBitmap = scr.source,
                            settings = settings,
                            initialParams = scr.params,
                            onBack = { currentScreen = PixlScreen.Pick() },
                            onSaveCustomPalette = { created ->
                                prefs.update {
                                    it.copy(customPalettes = it.customPalettes + created)
                                }
                            },
                            onProceedToDownload = { finalParams, rendered ->
                                currentScreen = PixlScreen.Download(
                                    source = scr.source,
                                    params = finalParams,
                                    finalBitmap = rendered
                                )
                            }
                        )
                    }

                    is PixlScreen.Download -> {
                        DownloadScreen(
                            finalBitmap = scr.finalBitmap,
                            settings = settings,
                            onBackToEditor = {
                                currentScreen = PixlScreen.Editor(scr.source, scr.params)
                            },
                            onPixlMore = {
                                // Clear previous edit and return directly to Step 3 (Pick)
                                currentScreen = PixlScreen.Pick()
                            }
                        )
                    }

                    is PixlScreen.Settings -> {
                        SettingsScreen(
                            settings = settings,
                            prefs = prefs,
                            onBack = { currentScreen = PixlScreen.Main }
                        )
                    }

                    is PixlScreen.Others -> {
                        OthersScreen(
                            settings = settings,
                            prefs = prefs,
                            onBack = { currentScreen = PixlScreen.Main }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val type = intent.type ?: return
        if (!type.startsWith("image/")) return

        val sharedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }

        if (sharedUri != null) {
            lifecycleScope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    PixelEffect.decodeUriSafely(applicationContext, sharedUri)
                }
                decoded.fold(
                    onSuccess = { bmp ->
                        prefs.update { it.copy(firstLaunchCompleted = true) }
                        currentScreen = PixlScreen.Editor(
                            source = bmp,
                            params = buildDefaultParams(prefs.settings.value)
                        )
                    },
                    onFailure = { err ->
                        currentScreen = PixlScreen.Pick(
                            error = err.message ?: "Shared image format could not be decoded."
                        )
                    }
                )
            }
        }
    }

    private fun buildDefaultParams(settings: AppSettings): EditParams {
        val preset = Palettes.allPresets(settings.customPalettes)
            .find { it.id == settings.defaultPresetId }
            ?: Palettes.NEON_CITY

        return EditParams(
            blockSize = preset.defaultBlockSize,
            presetId = preset.id,
            paletteSize = preset.defaultPaletteSize,
            ditherMode = preset.defaultDither,
            outline = preset.defaultOutline,
            boostContrastSaturation = true,
            neonGlow = preset.defaultGlow,
            scanlines = preset.defaultScanlines
        )
    }
}

@Composable
private fun PixlTheme(
    settings: AppSettings,
    content: @Composable () -> Unit
) {
    val accent = settings.accentColor()
    val scheme = darkColorScheme(
        primary = accent,
        secondary = Color(0xFFFF5FA2),
        background = Color.Black,
        surface = Color(0xFF0E1017),
        onPrimary = Color.Black,
        onSecondary = Color.Black,
        onBackground = Color.White,
        onSurface = Color.White
    )
    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}
