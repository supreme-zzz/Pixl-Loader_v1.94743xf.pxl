package com.pixl.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixl.app.data.AppSettings
import com.pixl.app.data.AppThemeMode

/**
 * Main UI (Home Base):
 * Pure black (or dark gray per Settings), white text, pixel star logo, thin spectrum line,
 * and strictly three large buttons in exact order:
 * 1. Settings
 * 2. Pixel! (biggest, centered, accent button)
 * 3. Others
 */
@Composable
fun MainScreen(
    settings: AppSettings,
    hasUpdateBadge: Boolean,
    onOpenSettings: () -> Unit,
    onStartPixel: () -> Unit,
    onOpenOthers: () -> Unit
) {
    val bg = if (settings.themeMode == AppThemeMode.BLACK) Color.Black else Color(0xFF141416)
    val surface = if (settings.themeMode == AppThemeMode.BLACK) Color(0xFF0E0F14) else Color(0xFF1E1F24)
    val border = Color(0xFF2A2D38)
    val accent = settings.accentColor()
    // Ensure >= 4.5:1 WCAG AA contrast on the primary Pixel! accent button
    val onAccent = if (accent.luminance() > 0.36f) Color.Black else Color.White

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Brand lockup at top
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (settings.pixelUiTouches) {
                PixelStarLogo(size = 56.dp, accentColor = accent)
                Spacer(modifier = Modifier.height(14.dp))
            }

            Text(
                text = "Pixl",
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )

            if (settings.showSpectrumLine) {
                Spacer(modifier = Modifier.height(16.dp))
                SpectrumLine(modifier = Modifier.fillMaxWidth(0.55f))
            }
        }

        // Strictly the three buttons in exact order: 1. Settings, 2. Pixel!, 3. Others
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Settings
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, border),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = surface,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = "Settings",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // 2. Pixel! (the biggest, centered, accent button)
            Button(
                onClick = onStartPixel,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = onAccent
                )
            ) {
                Text(
                    text = "Pixel!",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                )
            }

            // 3. Others
            OutlinedButton(
                onClick = onOpenOthers,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (hasUpdateBadge) Color(0xFFFF5FA2) else border
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = surface,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = if (hasUpdateBadge) "Others · Update Ready" else "Others",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Quiet bottom spacer so the 3 buttons stay centered without competing UI
        Box(modifier = Modifier.height(24.dp))
    }
}
