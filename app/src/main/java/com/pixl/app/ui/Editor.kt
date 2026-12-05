package com.pixl.app.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixl.app.data.AppSettings
import com.pixl.app.data.AppThemeMode
import com.pixl.app.data.CustomPalette
import com.pixl.app.effects.AutoPalette
import com.pixl.app.effects.CropAspect
import com.pixl.app.effects.DitherMode
import com.pixl.app.effects.EditParams
import com.pixl.app.effects.NormalizedRect
import com.pixl.app.effects.Palettes
import com.pixl.app.effects.PixelEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    sourceBitmap: Bitmap,
    settings: AppSettings,
    initialParams: EditParams,
    onBack: () -> Unit,
    onSaveCustomPalette: (CustomPalette) -> Unit,
    onProceedToDownload: (EditParams, Bitmap) -> Unit
) {
    val scope = rememberCoroutineScope()
    val scaffoldState = rememberBottomSheetScaffoldState()

    val allPresets = remember(settings.customPalettes) {
        Palettes.allPresets(settings.customPalettes)
    }

    var params by remember { mutableStateOf(initialParams) }
    var showingOriginal by remember { mutableStateOf(false) }
    var renderingFinal by remember { mutableStateOf(false) }

    var previewOriginal by remember { mutableStateOf<Bitmap?>(null) }
    var previewPixelated by remember { mutableStateOf<Bitmap?>(null) }

    // Cache k-means Auto palette once per image (base 24 centroids resized on demand, or per K)
    val baseAutoCentroids = remember(sourceBitmap) { mutableStateOf<List<Int>?>(null) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("Cyber Custom") }
    var customHexInput by remember {
        mutableStateOf("#120A24, #3B1E6D, #FF5FA2, #FF9A3C, #4CF0E8, #E8FFFB")
    }

    val bg = if (settings.themeMode == AppThemeMode.BLACK) Color.Black else Color(0xFF141416)
    val sheetBg = if (settings.themeMode == AppThemeMode.BLACK) Color(0xFF0E1017) else Color(0xFF1B1D24)
    val accent = settings.accentColor()
    val onAccent = if (accent.luminance() > 0.36f) Color.Black else Color.White

    // Compute reduced-resolution live preview whenever parameters change
    LaunchedEffect(
        sourceBitmap,
        params,
        settings.lightweightMode,
        settings.customPalettes
    ) {
        val previewCap = if (settings.lightweightMode) 480 else 860
        val (origBmp, pixBmp) = withContext(Dispatchers.Default) {
            val cropped = PixelEffect.applyGeometry(sourceBitmap, params, maxEdgeCap = previewCap)
            val preset = allPresets.find { it.id == params.presetId } ?: Palettes.NEON_CITY
            val activePalette = if (preset.isAuto) {
                val base = baseAutoCentroids.value ?: AutoPalette.extract(sourceBitmap, 24).toList().also {
                    baseAutoCentroids.value = it
                }
                Palettes.resizePalette(base, params.paletteSize)
            } else {
                Palettes.resizePalette(preset.colors, params.paletteSize)
            }

            // Scale block size proportionally so reduced preview matches full-res block grid density
            val fullSample = PixelEffect.applyGeometry(sourceBitmap, params, maxEdgeCap = null)
            val ratio = cropped.width.toFloat() / fullSample.width.coerceAtLeast(1).toFloat()
            if (fullSample !== sourceBitmap && fullSample !== cropped) {
                fullSample.recycle()
            }
            val scaledBlock = (params.blockSize * ratio).roundToInt().coerceIn(2, 64)
            val previewParams = params.copy(blockSize = scaledBlock)
            val rendered = PixelEffect.render(cropped, previewParams, activePalette)
            Pair(cropped, rendered)
        }
        previewOriginal = origBmp
        previewPixelated = pixBmp
    }

    val activePreset = allPresets.find { it.id == params.presetId } ?: Palettes.NEON_CITY
    val activeColorsPreview = remember(activePreset, params.paletteSize, baseAutoCentroids.value) {
        if (activePreset.isAuto) {
            val base = baseAutoCentroids.value ?: Palettes.NEON_CITY.colors
            Palettes.resizePalette(base, params.paletteSize).toList()
        } else {
            Palettes.resizePalette(activePreset.colors, params.paletteSize).toList()
        }
    }

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        sheetPeekHeight = 310.dp,
        sheetContainerColor = sheetBg,
        sheetContentColor = Color.White,
        sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = bg,
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(470.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Geometry: Crop, Rotate 90, Flip
                Text(
                    text = "Crop & Orientation",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CropAspect.entries.forEach { aspect ->
                        val selected = params.cropAspect == aspect
                        OutlinedButton(
                            onClick = { params = params.copy(cropAspect = aspect) },
                            modifier = Modifier.height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) accent else Color(0xFF303442)
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
                                contentColor = if (selected) accent else Color.White
                            )
                        ) {
                            Text(text = aspect.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (params.cropAspect == CropAspect.FREE) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Free crop trim (Horizontal ${(params.freeCropRect.left * 100).roundToInt()}%–${(params.freeCropRect.right * 100).roundToInt()}% · Vertical ${(params.freeCropRect.top * 100).roundToInt()}%–${(params.freeCropRect.bottom * 100).roundToInt()}%)",
                            color = Color(0xFFAAB0C0),
                            fontSize = 12.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Slider(
                                value = params.freeCropRect.left,
                                onValueChange = { v ->
                                    val clamped = v.coerceIn(0f, 0.42f)
                                    params = params.copy(
                                        freeCropRect = NormalizedRect(
                                            left = clamped,
                                            right = 1f - clamped,
                                            top = params.freeCropRect.top,
                                            bottom = params.freeCropRect.bottom
                                        )
                                    )
                                },
                                valueRange = 0f..0.42f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                            )
                            Slider(
                                value = params.freeCropRect.top,
                                onValueChange = { v ->
                                    val clamped = v.coerceIn(0f, 0.42f)
                                    params = params.copy(
                                        freeCropRect = NormalizedRect(
                                            left = params.freeCropRect.left,
                                            right = params.freeCropRect.right,
                                            top = clamped,
                                            bottom = 1f - clamped
                                        )
                                    )
                                },
                                valueRange = 0f..0.42f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            params = params.copy(rotationDegrees = (params.rotationDegrees + 90) % 360)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF303442)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Icon(Icons.Outlined.Rotate90DegreesCw, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rotate 90°", fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            params = params.copy(flipHorizontal = !params.flipHorizontal)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (params.flipHorizontal) accent else Color(0xFF303442)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Icon(Icons.Outlined.Flip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Flip H", fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            params = params.copy(flipVertical = !params.flipVertical)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (params.flipVertical) accent else Color(0xFF303442)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text("Flip V", fontSize = 13.sp)
                    }
                }

                HorizontalDivider(color = Color(0xFF232632))

                // Pixel Block Size (4-64 px)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Pixel Block Size", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("${params.blockSize} px", color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = params.blockSize.toFloat(),
                        onValueChange = { params = params.copy(blockSize = it.roundToInt().coerceIn(4, 64)) },
                        valueRange = 4f..64f,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                    )
                }

                // Palette Presets + Custom
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Palette Preset", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        TextButton(
                            onClick = { showCustomDialog = true },
                            modifier = Modifier.height(44.dp)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Custom Palette", color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allPresets.forEach { preset ->
                            val selected = params.presetId == preset.id
                            OutlinedButton(
                                onClick = {
                                    params = params.copy(
                                        presetId = preset.id,
                                        blockSize = preset.defaultBlockSize,
                                        ditherMode = preset.defaultDither,
                                        outline = preset.defaultOutline,
                                        neonGlow = preset.defaultGlow,
                                        scanlines = preset.defaultScanlines,
                                        paletteSize = preset.defaultPaletteSize
                                    )
                                },
                                modifier = Modifier.height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) accent else Color(0xFF303442)
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
                                    contentColor = if (selected) accent else Color.White
                                )
                            ) {
                                Text(preset.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    // Active color swatches strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, Color(0xFF2B2E3B), RoundedCornerShape(6.dp))
                    ) {
                        activeColorsPreview.forEach { cInt ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .background(Color(cInt or 0xFF000000.toInt()))
                            )
                        }
                    }
                }

                // Palette Size (4-32 colors)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Palette Size", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("${params.paletteSize} colors", color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = params.paletteSize.toFloat(),
                        onValueChange = { params = params.copy(paletteSize = it.roundToInt().coerceIn(4, 32)) },
                        valueRange = 4f..32f,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                    )
                }

                // Ordered Bayer Dithering
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ordered Dithering", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DitherMode.entries.forEach { mode ->
                            val selected = params.ditherMode == mode
                            OutlinedButton(
                                onClick = { params = params.copy(ditherMode = mode) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) accent else Color(0xFF303442)
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
                                    contentColor = if (selected) accent else Color.White
                                )
                            ) {
                                Text(mode.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF232632))

                // Optional Effect Switches
                EffectToggleRow(
                    title = "1-px Dark Outline",
                    subtitle = "Crisp edge contour between contrasting pixel blocks",
                    checked = params.outline,
                    accent = accent,
                    onCheckedChange = { params = params.copy(outline = it) }
                )

                EffectToggleRow(
                    title = "Contrast & Saturation Boost",
                    subtitle = "Punchier neon highlights before palette matching",
                    checked = params.boostContrastSaturation,
                    accent = accent,
                    onCheckedChange = { params = params.copy(boostContrastSaturation = it) }
                )

                EffectToggleRow(
                    title = "Neon Glow",
                    subtitle = "Subtle bloom on bright cyan and pink pixel clusters",
                    checked = params.neonGlow,
                    accent = accent,
                    onCheckedChange = { params = params.copy(neonGlow = it) }
                )

                EffectToggleRow(
                    title = "CRT Scanlines",
                    subtitle = "Crisp alternating horizontal scanline shading",
                    checked = params.scanlines,
                    accent = accent,
                    onCheckedChange = { params = params.copy(scanlines = it) }
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
                .systemBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // Top App Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Column {
                        Text(
                            text = "Edit Pixel Art",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (showingOriginal) "Showing Original" else "Hold preview for original",
                            color = if (showingOriginal) Color(0xFFFF5FA2) else Color(0xFF9EA4B5),
                            fontSize = 12.sp
                        )
                    }
                }

                Button(
                    onClick = {
                        if (renderingFinal) return@Button
                        renderingFinal = true
                        scope.launch {
                            val finalBmp = withContext(Dispatchers.Default) {
                                val croppedFull = PixelEffect.applyGeometry(sourceBitmap, params, maxEdgeCap = null)
                                val preset = allPresets.find { it.id == params.presetId } ?: Palettes.NEON_CITY
                                val activePal = if (preset.isAuto) {
                                    val base = baseAutoCentroids.value ?: AutoPalette.extract(sourceBitmap, 24).toList()
                                    Palettes.resizePalette(base, params.paletteSize)
                                } else {
                                    Palettes.resizePalette(preset.colors, params.paletteSize)
                                }
                                val rendered = PixelEffect.render(croppedFull, params, activePal)
                                if (croppedFull !== sourceBitmap && croppedFull !== rendered) {
                                    croppedFull.recycle()
                                }
                                rendered
                            }
                            renderingFinal = false
                            onProceedToDownload(params, finalBmp)
                        }
                    },
                    modifier = Modifier.height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = onAccent
                    )
                ) {
                    if (renderingFinal) {
                        CircularProgressIndicator(
                            color = onAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text("Download", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }

            if (settings.showSpectrumLine) {
                SpectrumLine()
            }

            // Interactive Preview Canvas (hold to compare original)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF090A0E))
                    .border(1.dp, Color(0xFF232634), RoundedCornerShape(20.dp))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                showingOriginal = true
                                tryAwaitRelease()
                                showingOriginal = false
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                val bmpToShow = if (showingOriginal) previewOriginal else previewPixelated
                if (bmpToShow != null) {
                    Image(
                        bitmap = bmpToShow.asImageBitmap(),
                        contentDescription = "Live Pixel Art Preview",
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None, // Strictly nearest-neighbor crisp pixels
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(color = accent)
                }
            }
        }
    }

    if (showCustomDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            containerColor = Color(0xFF151720),
            title = {
                Text("Save Custom Palette", color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Palette Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = customHexInput,
                        onValueChange = { customHexInput = it },
                        label = { Text("Hex Colors (comma-separated, 2–32)") }
                    )
                    TextButton(
                        onClick = {
                            customHexInput = activeColorsPreview.joinToString(", ") { c ->
                                String.format("#%06X", c and 0xFFFFFF)
                            }
                        }
                    ) {
                        Text("Use Current Active Colors", color = accent)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = customHexInput
                            .split(",", " ", "\n")
                            .mapNotNull { token ->
                                val clean = token.trim()
                                if (clean.isEmpty()) null
                                else runCatching {
                                    AndroidColor.parseColor(if (clean.startsWith("#")) clean else "#$clean")
                                }.getOrNull()
                            }
                            .take(32)

                        if (parsed.size >= 2 && customName.isNotBlank()) {
                            val id = "custom_${System.currentTimeMillis()}"
                            val created = CustomPalette(
                                id = id,
                                name = customName.trim(),
                                colors = parsed
                            )
                            onSaveCustomPalette(created)
                            params = params.copy(
                                presetId = id,
                                paletteSize = parsed.size.coerceIn(4, 32)
                            )
                            showCustomDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) {
                    Text("Cancel", color = Color.White)
                }
            }
        )
    }
}

@Composable
private fun EffectToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color(0xFF9CA2B4), fontSize = 12.sp)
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
