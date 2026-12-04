package com.pixl.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixl.app.BuildConfig
import com.pixl.app.data.AppSettings
import com.pixl.app.data.AppThemeMode
import com.pixl.app.data.Prefs
import com.pixl.app.update.UpdateStatus
import com.pixl.app.update.Updater
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Others (button 3):
 * GitHub Releases auto-updater, current build number & short commit SHA,
 * Wi-Fi 24h auto-check toggle, manual Check for updates, Download and install,
 * Skip this version, About, and Report a bug.
 */
@Composable
fun OthersScreen(
    settings: AppSettings,
    prefs: Prefs,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateStatus by Updater.status.collectAsState()

    val bg = if (settings.themeMode == AppThemeMode.BLACK) Color.Black else Color(0xFF141416)
    val cardBg = if (settings.themeMode == AppThemeMode.BLACK) Color(0xFF0E1017) else Color(0xFF1D1F27)
    val accent = settings.accentColor()
    val onAccent = if (accent.luminance() > 0.36f) Color.Black else Color.White

    val shortSha = BuildConfig.COMMIT_SHA.take(7)
    val repoUrl = "https://github.com/${BuildConfig.REPO}"
    val issuesUrl = "$repoUrl/issues/new"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .systemBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Text(
                text = "Others",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (settings.showSpectrumLine) {
            SpectrumLine()
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Current Build & GitHub Updater Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cardBg,
                border = BorderStroke(1.dp, Color(0xFF252836)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "GitHub Auto-Updater",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "Build #${BuildConfig.BUILD} · SHA $shortSha · ${BuildConfig.REPO}",
                        color = Color(0xFFB3B8C8),
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace
                    )

                    HorizontalDivider(color = Color(0xFF232634))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Auto-check updates (Wi-Fi)",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Checks on startup and every 24 hours on unmetered Wi-Fi",
                                color = Color(0xFF9BA1B4),
                                fontSize = 12.sp
                            )
                        }
                        Switch(
                            checked = settings.autoCheckUpdatesWifi,
                            onCheckedChange = { enabled ->
                                prefs.update { it.copy(autoCheckUpdatesWifi = enabled) }
                                Updater.syncPeriodicWork(context, enabled)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = accent
                            )
                        )
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                Updater.checkForUpdates(prefs = prefs, manualTrigger = true)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = onAccent
                        )
                    ) {
                        Text(
                            text = if (updateStatus is UpdateStatus.Checking) "Checking GitHub…" else "Check for updates",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    when (val st = updateStatus) {
                        is UpdateStatus.Idle -> Unit
                        is UpdateStatus.Checking -> {
                            LinearProgressIndicator(
                                color = accent,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        is UpdateStatus.UpToDate -> {
                            Text(
                                text = "You are on the latest release (${st.checkedSha}).",
                                color = Color(0xFF4CF0E8),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        is UpdateStatus.Available -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF171226),
                                border = BorderStroke(1.dp, Color(0xFFFF5FA2)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Update available",
                                        color = Color(0xFFFF5FA2),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Build #${st.info.build} · SHA ${st.info.shortSha}" +
                                            if (st.info.builtAt.isNotBlank()) " · ${st.info.builtAt}" else "",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                Updater.downloadAndInstall(context, st.info)
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFFFF5FA2),
                                            contentColor = Color.Black
                                        )
                                    ) {
                                        Text("Download and install", fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(
                                        onClick = {
                                            prefs.update { it.copy(skippedUpdateSha = st.info.sha) }
                                            scope.launch {
                                                Updater.checkForUpdates(prefs = prefs, manualTrigger = false)
                                            }
                                        },
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Text("Skip this version", color = Color(0xFFB3B8C8))
                                    }
                                }
                            }
                        }
                        is UpdateStatus.Downloading -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Downloading Pixl.apk (${(st.progress * 100).roundToInt()}%)…",
                                    color = Color.White,
                                    fontSize = 13.sp
                                )
                                LinearProgressIndicator(
                                    progress = { st.progress },
                                    color = accent,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        is UpdateStatus.NeedsInstallPermission -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF231829),
                                border = BorderStroke(1.dp, Color(0xFFFF9A3C)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Allow \"Install unknown apps\" for Pixl in Android Settings, then tap below to install.",
                                        color = Color.White,
                                        fontSize = 13.sp
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                Updater.downloadAndInstall(context, st.info)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().height(46.dp),
                                        border = BorderStroke(1.dp, Color(0xFFFF9A3C)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF9A3C))
                                    ) {
                                        Text("Retry Install", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        is UpdateStatus.ReadyToInstall -> {
                            Text(
                                text = "Installer launched for Pixl #${st.info.build} (${st.info.shortSha}).",
                                color = accent,
                                fontSize = 13.sp
                            )
                        }
                        is UpdateStatus.Error -> {
                            Text(
                                text = st.message,
                                color = Color(0xFFFF7A9A),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            // 2. About & Issue Tracker Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cardBg,
                border = BorderStroke(1.dp, Color(0xFF252836)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "About Pixl",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "Version 1.0.${BuildConfig.BUILD} · MIT License",
                        color = Color(0xFFB3B8C8),
                        fontSize = 13.sp
                    )

                    Text(
                        text = "All photo processing runs locally on your device using AGSL shader acceleration (Android 13+) or single-pass CPU block sampling (Android 8–12). Photos are never uploaded anywhere.",
                        color = Color(0xFF9EA4B5),
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl)))
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFF353948)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Text("GitHub Repo", fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(issuesUrl)))
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFFFF5FA2)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF5FA2))
                        ) {
                            Text("Report a Bug", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
