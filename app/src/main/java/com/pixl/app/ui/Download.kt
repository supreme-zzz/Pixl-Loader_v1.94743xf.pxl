package com.pixl.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixl.app.data.AppSettings
import com.pixl.app.data.AppThemeMode
import com.pixl.app.data.ExportFormat
import com.pixl.app.export.Exporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Step 5 of Pixel! flow:
 * Shows final crisp pixel art, format choice (PNG default, JPEG, WebP),
 * nearest-neighbor integer upscale (1x, 2x, 4x, 8x), Save (MediaStore Pictures/Pixl),
 * Share, and full-width "Pixl more!" button at the very bottom returning to Pick.
 */
@Composable
fun DownloadScreen(
    finalBitmap: Bitmap,
    settings: AppSettings,
    onBackToEditor: () -> Unit,
    onPixlMore: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var format by remember { mutableStateOf(settings.defaultExportFormat) }
    var upscale by remember { mutableIntStateOf(settings.defaultUpscale) }
    var busy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val bg = if (settings.themeMode == AppThemeMode.BLACK) Color.Black else Color(0xFF141416)
    val cardBg = if (settings.themeMode == AppThemeMode.BLACK) Color(0xFF0E1017) else Color(0xFF1C1E26)
    val accent = settings.accentColor()
    val onAccent = if (accent.luminance() > 0.36f) Color.Black else Color.White

    val outW = finalBitmap.width * upscale
    val outH = finalBitmap.height * upscale

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .systemBarsPadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackToEditor,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Editor",
                    tint = Color.White
                )
            }
            Column {
                Text(
                    text = "Export & Save",
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${outW} × ${outH} px · ${format.label} · Nearest-neighbor",
                    color = Color(0xFFA2A8B9),
                    fontSize = 12.sp
                )
            }
        }

        if (settings.showSpectrumLine) {
            SpectrumLine()
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Crisp Nearest-Neighbor Result Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF08090D))
                    .border(1.dp, Color(0xFF252836), RoundedCornerShape(20.dp))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = finalBitmap.asImageBitmap(),
                    contentDescription = "Final Pixel Art",
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.fillMaxSize()
                )
            }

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
                        text = "Image Format",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExportFormat.entries.forEach { item ->
                            val selected = format == item
                            OutlinedButton(
                                onClick = { format = item },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (selected) accent else Color(0xFF323645)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
                                    contentColor = if (selected) accent else Color.White
                                )
                            ) {
                                Text(item.label, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Text(
                        text = "Integer Nearest-Neighbor Upscale",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1, 2, 4, 8).forEach { factor ->
                            val selected = upscale == factor
                            OutlinedButton(
                                onClick = { upscale = factor },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp),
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                if (busy) return@Button
                                busy = true
                                statusMessage = null
                                scope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        Exporter.saveToGallery(context, finalBitmap, format, upscale)
                                    }
                                    busy = false
                                    statusMessage = res.fold(
                                        onSuccess = { "Saved to Pictures/Pixl (${format.label}, ${upscale}x)" },
                                        onFailure = { "Save error: ${it.message}" }
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = onAccent
                            )
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                if (busy) return@OutlinedButton
                                busy = true
                                scope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        Exporter.shareImage(context, finalBitmap, format, upscale)
                                    }
                                    busy = false
                                    res.onFailure {
                                        statusMessage = "Share error: ${it.message}"
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFF353948)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Share", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (statusMessage != null) {
                        Text(
                            text = statusMessage ?: "",
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Pinned at the very bottom: full-width "Pixl more!" button returning to Step 3 (Pick)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Button(
                onClick = onPixlMore,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFF5FA2),
                    contentColor = Color.Black
                )
            ) {
                Text(
                    text = "Pixl more!",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
