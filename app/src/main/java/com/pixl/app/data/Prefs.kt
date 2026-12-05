package com.pixl.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class AppThemeMode(val label: String) {
    BLACK("Black"),
    DARK_GRAY("Dark Gray")
}

enum class AnimationStyle(val label: String) {
    FLUID("Fluid"),
    SOFT("Soft"),
    SHARP("Sharp"),
    BOUNCE("Bounce")
}

enum class LoadingStyle(val label: String) {
    GRID_FILL("Grid Fill"),
    DISSOLVE("Dissolve"),
    WIPE("Wipe")
}

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    PNG("PNG", "png", "image/png"),
    JPEG("JPEG", "jpg", "image/jpeg"),
    WEBP("WebP", "webp", "image/webp")
}

data class CustomPalette(
    val id: String,
    val name: String,
    val colors: List<Int>
)

data class AppSettings(
    val firstLaunchCompleted: Boolean = false,
    val accentHue: Float = 177f,          // Neon cyan default (#4CF0E8)
    val accentSaturation: Float = 0.85f,
    val showSpectrumLine: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.BLACK,
    val animationStyle: AnimationStyle = AnimationStyle.SHARP,
    val animationIntensity: Float = 0.8f, // 0.2f .. 1.0f
    val reducedMotion: Boolean = false,
    val loadingStyle: LoadingStyle = LoadingStyle.GRID_FILL,
    val pixelUiTouches: Boolean = true,
    val defaultPresetId: String = "neon_city",
    val defaultExportFormat: ExportFormat = ExportFormat.PNG,
    val defaultUpscale: Int = 2,          // 1, 2, 4, 8
    val lightweightMode: Boolean = false,
    val autoCheckUpdatesWifi: Boolean = true,
    val skippedUpdateSha: String = "",
    val customPalettes: List<CustomPalette> = emptyList()
) {
    fun accentColor(): Color {
        return Color.hsv(
            hue = accentHue.coerceIn(0f, 360f),
            saturation = accentSaturation.coerceIn(0.15f, 1f),
            value = 0.95f
        )
    }
}

class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("pixl_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readFromPrefs())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun readFromPrefs(): AppSettings {
        val customJson = sp.getString("custom_palettes", "[]") ?: "[]"
        val parsedCustom = runCatching {
            val arr = JSONArray(customJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id")
                    val name = obj.optString("name")
                    val cArr = obj.optJSONArray("colors") ?: JSONArray()
                    val colors = buildList {
                        for (j in 0 until cArr.length()) {
                            add(cArr.getInt(j))
                        }
                    }
                    if (id.isNotBlank() && name.isNotBlank() && colors.size >= 2) {
                        add(CustomPalette(id = id, name = name, colors = colors))
                    }
                }
            }
        }.getOrDefault(emptyList())

        return AppSettings(
            firstLaunchCompleted = sp.getBoolean("first_launch_completed", false),
            accentHue = sp.getFloat("accent_hue", 177f),
            accentSaturation = sp.getFloat("accent_saturation", 0.85f),
            showSpectrumLine = sp.getBoolean("show_spectrum_line", true),
            themeMode = runCatching {
                AppThemeMode.valueOf(sp.getString("theme_mode", AppThemeMode.BLACK.name)!!)
            }.getOrDefault(AppThemeMode.BLACK),
            animationStyle = runCatching {
                AnimationStyle.valueOf(sp.getString("animation_style", AnimationStyle.SHARP.name)!!)
            }.getOrDefault(AnimationStyle.SHARP),
            animationIntensity = sp.getFloat("animation_intensity", 0.8f).coerceIn(0.2f, 1f),
            reducedMotion = sp.getBoolean("reduced_motion", false),
            loadingStyle = runCatching {
                LoadingStyle.valueOf(sp.getString("loading_style", LoadingStyle.GRID_FILL.name)!!)
            }.getOrDefault(LoadingStyle.GRID_FILL),
            pixelUiTouches = sp.getBoolean("pixel_ui_touches", true),
            defaultPresetId = sp.getString("default_preset_id", "neon_city") ?: "neon_city",
            defaultExportFormat = runCatching {
                ExportFormat.valueOf(sp.getString("default_export_format", ExportFormat.PNG.name)!!)
            }.getOrDefault(ExportFormat.PNG),
            defaultUpscale = sp.getInt("default_upscale", 2).let {
                if (it in listOf(1, 2, 4, 8)) it else 2
            },
            lightweightMode = sp.getBoolean("lightweight_mode", false),
            autoCheckUpdatesWifi = sp.getBoolean("auto_check_updates_wifi", true),
            skippedUpdateSha = sp.getString("skipped_update_sha", "") ?: "",
            customPalettes = parsedCustom
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        persist(next)
        _settings.value = next
    }

    private fun persist(s: AppSettings) {
        val customArr = JSONArray()
        for (palette in s.customPalettes) {
            val obj = JSONObject()
            obj.put("id", palette.id)
            obj.put("name", palette.name)
            val cArr = JSONArray()
            palette.colors.forEach { cArr.put(it) }
            obj.put("colors", cArr)
            customArr.put(obj)
        }

        sp.edit()
            .putBoolean("first_launch_completed", s.firstLaunchCompleted)
            .putFloat("accent_hue", s.accentHue)
            .putFloat("accent_saturation", s.accentSaturation)
            .putBoolean("show_spectrum_line", s.showSpectrumLine)
            .putString("theme_mode", s.themeMode.name)
            .putString("animation_style", s.animationStyle.name)
            .putFloat("animation_intensity", s.animationIntensity)
            .putBoolean("reduced_motion", s.reducedMotion)
            .putString("loading_style", s.loadingStyle.name)
            .putBoolean("pixel_ui_touches", s.pixelUiTouches)
            .putString("default_preset_id", s.defaultPresetId)
            .putString("default_export_format", s.defaultExportFormat.name)
            .putInt("default_upscale", s.defaultUpscale)
            .putBoolean("lightweight_mode", s.lightweightMode)
            .putBoolean("auto_check_updates_wifi", s.autoCheckUpdatesWifi)
            .putString("skipped_update_sha", s.skippedUpdateSha)
            .putString("custom_palettes", customArr.toString())
            .apply()
    }

    fun exportJson(): String {
        val s = _settings.value
        val root = JSONObject()
        root.put("app", "Pixl")
        root.put("version", 1)
        root.put("accent_hue", s.accentHue.toDouble())
        root.put("accent_saturation", s.accentSaturation.toDouble())
        root.put("show_spectrum_line", s.showSpectrumLine)
        root.put("theme_mode", s.themeMode.name)
        root.put("animation_style", s.animationStyle.name)
        root.put("animation_intensity", s.animationIntensity.toDouble())
        root.put("reduced_motion", s.reducedMotion)
        root.put("loading_style", s.loadingStyle.name)
        root.put("pixel_ui_touches", s.pixelUiTouches)
        root.put("default_preset_id", s.defaultPresetId)
        root.put("default_export_format", s.defaultExportFormat.name)
        root.put("default_upscale", s.defaultUpscale)
        root.put("lightweight_mode", s.lightweightMode)
        root.put("auto_check_updates_wifi", s.autoCheckUpdatesWifi)

        val customArr = JSONArray()
        for (p in s.customPalettes) {
            val pObj = JSONObject()
            pObj.put("id", p.id)
            pObj.put("name", p.name)
            val hexArr = JSONArray()
            p.colors.forEach { argb ->
                hexArr.put(String.format("#%06X", argb and 0xFFFFFF))
            }
            pObj.put("colors", hexArr)
            customArr.put(pObj)
        }
        root.put("custom_palettes", customArr)
        return root.toString(2)
    }

    fun importJson(rawJson: String): Result<Unit> = runCatching {
        val obj = JSONObject(rawJson.trim())
        val current = _settings.value
        val parsedCustom = buildList {
            val arr = obj.optJSONArray("custom_palettes") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val pObj = arr.getJSONObject(i)
                val id = pObj.optString("id", "custom_$i")
                val name = pObj.optString("name", "Custom ${i + 1}")
                val cArr = pObj.optJSONArray("colors") ?: JSONArray()
                val colors = buildList {
                    for (j in 0 until cArr.length()) {
                        val item = cArr.get(j)
                        val colorInt = when (item) {
                            is Number -> item.toInt() or 0xFF000000.toInt()
                            is String -> android.graphics.Color.parseColor(item.trim())
                            else -> null
                        }
                        if (colorInt != null) add(colorInt)
                    }
                }
                if (colors.size >= 2) {
                    add(CustomPalette(id = id, name = name, colors = colors.take(32)))
                }
            }
        }

        val updated = current.copy(
            accentHue = obj.optDouble("accent_hue", current.accentHue.toDouble()).toFloat().coerceIn(0f, 360f),
            accentSaturation = obj.optDouble("accent_saturation", current.accentSaturation.toDouble()).toFloat().coerceIn(0.15f, 1f),
            showSpectrumLine = obj.optBoolean("show_spectrum_line", current.showSpectrumLine),
            themeMode = runCatching {
                AppThemeMode.valueOf(obj.optString("theme_mode", current.themeMode.name))
            }.getOrDefault(current.themeMode),
            animationStyle = runCatching {
                AnimationStyle.valueOf(obj.optString("animation_style", current.animationStyle.name))
            }.getOrDefault(current.animationStyle),
            animationIntensity = obj.optDouble("animation_intensity", current.animationIntensity.toDouble()).toFloat().coerceIn(0.2f, 1f),
            reducedMotion = obj.optBoolean("reduced_motion", current.reducedMotion),
            loadingStyle = runCatching {
                LoadingStyle.valueOf(obj.optString("loading_style", current.loadingStyle.name))
            }.getOrDefault(current.loadingStyle),
            pixelUiTouches = obj.optBoolean("pixel_ui_touches", current.pixelUiTouches),
            defaultPresetId = obj.optString("default_preset_id", current.defaultPresetId),
            defaultExportFormat = runCatching {
                ExportFormat.valueOf(obj.optString("default_export_format", current.defaultExportFormat.name))
            }.getOrDefault(current.defaultExportFormat),
            defaultUpscale = obj.optInt("default_upscale", current.defaultUpscale).let {
                if (it in listOf(1, 2, 4, 8)) it else current.defaultUpscale
            },
            lightweightMode = obj.optBoolean("lightweight_mode", current.lightweightMode),
            autoCheckUpdatesWifi = obj.optBoolean("auto_check_updates_wifi", current.autoCheckUpdatesWifi),
            customPalettes = if (obj.has("custom_palettes")) parsedCustom else current.customPalettes
        )
        persist(updated)
        _settings.value = updated
    }
}
