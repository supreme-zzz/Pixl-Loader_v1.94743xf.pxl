package com.pixl.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixl.app.data.AnimationStyle
import com.pixl.app.data.AppSettings
import com.pixl.app.data.AppThemeMode
import com.pixl.app.data.ExportFormat
import com.pixl.app.data.LoadingStyle
import com.pixl.app.data.Prefs
import com.pixl.app.effects.Palettes
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    prefs: Prefs,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var clipboardFeedback by remember { mutableStateOf<String?>(null) }

    val bg = if (settings.themeMode == AppThemeMode.BLACK) Color.Black else Color(0xFF141416)
    val cardBg = if (settings.themeMode == AppThemeMode.BLACK) Color(0xFF0E1017) else Color(0xFF1D1F27)
    val accent = settings.accentColor()
    val allPresets = remember(settings.customPalettes) {
        Palettes.allPresets(settings.customPalettes)
    }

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
                text = "Settings",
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
            // 1. Appearance & Accent
            SettingsSectionCard(title = "Appearance & Accent", cardBg = cardBg) {
                Text(
                    text = "Accent Hue (${settings.accentHue.roundToInt()}°)",
                    color = Color.White,
                    fontSize = 14.sp
                )
                Slider(
                    value = settings.accentHue,
                    onValueChange = { hue -> prefs.update { it.copy(accentHue = hue) } },
                    valueRange = 0f..360f,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                )

                Text(
                    text = "Accent Saturation (${(settings.accentSaturation * 100).roundToInt()}%)",
                    color = Color.White,
                    fontSize = 14.sp
                )
                Slider(
                    value = settings.accentSaturation,
                    onValueChange = { sat -> prefs.update { it.copy(accentSaturation = sat) } },
                    valueRange = 0.15f..1f,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                )

                Text("Background Theme", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        val selected = settings.themeMode == mode
                        OutlinedButton(
                            onClick = { prefs.update { it.copy(themeMode = mode) } },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) accent else Color(0xFF323645)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
                                contentColor = if (selected) accent else Color.White
                            )
                        ) {
                            Text(mode.label, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                SettingsSwitchRow(
                    label = "Spectrum Line",
                    subtitle = "Thin red-yellow-green-cyan-violet divider",
                    checked = settings.showSpectrumLine,
                    accent = accent,
                    onCheckedChange = { v -> prefs.update { it.copy(showSpectrumLine = v) } }
                )

                SettingsSwitchRow(
                    label = "Pixel UI Touches",
                    subtitle = "Show chunky pixel star emblem and pixel dividers",
                    checked = settings.pixelUiTouches,
                    accent = accent,
                    onCheckedChange = { v -> prefs.update { it.copy(pixelUiTouches = v) } }
                )
            }

            // 2. Motion & Pixel Loading Screen
            SettingsSectionCard(title = "Motion & Loading", cardBg = cardBg) {
                Text("Animation Style", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimationStyle.entries.forEach { style ->
                        val selected = settings.animationStyle == style
                        OutlinedButton(
                            onClick = { prefs.update { it.copy(animationStyle = style) } },
                            modifier = Modifier.height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) accent else Color(0xFF323645)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
                                contentColor = if (selected) accent else Color.White
                            )
                        ) {
                            Text(style.label, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Text(
                    text = "Animation Intensity (${(settings.animationIntensity * 100).roundToInt()}%)",
                    color = Color.White,
                    fontSize = 14.sp
                )
                Slider(
                    value = settings.animationIntensity,
                    onValueChange = { v -> prefs.update { it.copy(animationIntensity = v) } },
                    valueRange = 0.2f..1f,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                )

                Text("Pixel Loading Screen Style", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LoadingStyle.entries.forEach { ls ->
                        val selected = settings.loadingStyle == ls
                        OutlinedButton(
                            onClick = { prefs.update { it.copy(loadingStyle = ls) } },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) accent else Color(0xFF323645)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
                                contentColor = if (selected) accent else Color.White
                            )
                        ) {
                            Text(ls.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                SettingsSwitchRow(
                    label = "Reduced Motion",
                    subtitle = "Skip block transitions and settle immediately",
                    checked = settings.reducedMotion,
                    accent = accent,
                    onCheckedChange = { v -> prefs.update { it.copy(reducedMotion = v) } }
                )

                SettingsSwitchRow(
                    label = "Lightweight Mode",
                    subtitle = "Lower live preview resolution and shortest animations",
                    checked = settings.lightweightMode,
                    accent = accent,
                    onCheckedChange = { v -> prefs.update { it.copy(lightweightMode = v) } }
                )
            }

            // 3. Defaults
            SettingsSectionCard(title = "Editor & Export Defaults", cardBg = cardBg) {
                Text("Default Preset", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    allPresets.forEach { p ->
                        val selected = settings.defaultPresetId == p.id
                        OutlinedButton(
                            onClick = { prefs.update { it.copy(defaultPresetId = p.id) } },
                            modifier = Modifier.height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) accent else Color(0xFF323645)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
                                contentColor = if (selected) accent else Color.White
                            )
                        ) {
                            Text(p.name, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Text("Default Export Format", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFormat.entries.forEach { fmt ->
                        val selected = settings.defaultExportFormat == fmt
                        OutlinedButton(
                            onClick = { prefs.update { it.copy(defaultExportFormat = fmt) } },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) accent else Color(0xFF323645)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
                                contentColor = if (selected) accent else Color.White
                            )
                        ) {
                            Text(fmt.label, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Text("Default Integer Upscale", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 4, 8).forEach { factor ->
                        val selected = settings.defaultUpscale == factor
                        OutlinedButton(
                            onClick = { prefs.update { it.copy(defaultUpscale = factor) } },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) accent else Color(0xFF323645)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
                                contentColor = if (selected) accent else Color.White
                            )
                        ) {
                            Text("${factor}x", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 4. Backup / Restore JSON via Clipboard
            SettingsSectionCard(title = "Backup & Restore (Clipboard JSON)", cardBg = cardBg) {
                Text(
                    text = "Copy all preferences and custom palettes as JSON, or paste a backup from your clipboard.",
                    color = Color(0xFFA7ADBE),
                    fontSize = 13.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val json = prefs.exportJson()
                            cm.setPrimaryClip(ClipData.newPlainText("Pixl Settings JSON", json))
                            clipboardFeedback = "Settings JSON copied to clipboard."
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accent)
                    ) {
                        Text("Copy Backup", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val text = cm.primaryClip
                                ?.takeIf { it.itemCount > 0 }
                                ?.getItemAt(0)
                                ?.coerceToText(context)
                                ?.toString()
                            if (text.isNullOrBlank()) {
                                clipboardFeedback = "Clipboard is empty."
                            } else {
                                prefs.importJson(text).fold(
                                    onSuccess = { clipboardFeedback = "Settings restored from clipboard JSON." },
                                    onFailure = { clipboardFeedback = "Invalid settings JSON in clipboard." }
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFF353948)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text("Paste Restore", fontWeight = FontWeight.SemiBold)
                    }
                }

                if (clipboardFeedback != null) {
                    Text(
                        text = clipboardFeedback ?: "",
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    cardBg: Color,
    content: @Composable () -> Unit
) {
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
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            HorizontalDivider(color = Color(0xFF232634))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color(0xFF9EA4B5), fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = accent
            )
        )
    }
}
