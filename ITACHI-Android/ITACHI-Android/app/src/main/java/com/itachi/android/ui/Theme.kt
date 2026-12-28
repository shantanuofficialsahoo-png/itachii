package com.itachi.android.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.itachi.android.R

object ItachiColors {
    val Ground = Color(0xFF05080D)
    val GroundSoft = Color(0xFF0B1018)
    val PanelBg = Color(0xCC0A121D)
    val PanelBgDeep = Color(0xCC161008)
    val Line = Color(0xFF1E2D3D)

    val Ice = Color(0xFFF1F6F9)
    val Mist = Color(0xFFA9B0B5)
    val Dim = Color(0xFF6B7785)

    // Standard Aperture palette (Signal Cyan)
    val Signal = Color(0xFF80DBED)
    val SignalBright = Color(0xFF4AC8F5)
    val SignalDeep = Color(0xFF124663)

    // Deep Focus palette (Original MIT-licensed gold/amber lattice)
    val Gold = Color(0xFFF5B85C)
    val GoldBright = Color(0xFFFFCA6B)
    val GoldDeep = Color(0xFF5A370F)

    val Verified = Color(0xFF4ADE80)
    val Danger = Color(0xFFF87171)

    fun accent(deepFocus: Boolean): Color = if (deepFocus) Gold else Signal
    fun accentBright(deepFocus: Boolean): Color = if (deepFocus) GoldBright else SignalBright
    fun accentDeep(deepFocus: Boolean): Color = if (deepFocus) GoldDeep else SignalDeep
    fun panelBg(deepFocus: Boolean): Color = if (deepFocus) PanelBgDeep else PanelBg
}

val AnekFont = FontFamily(
    Font(R.font.anek, FontWeight.Light),
    Font(R.font.anek, FontWeight.Normal),
    Font(R.font.anek, FontWeight.Medium),
    Font(R.font.anek, FontWeight.SemiBold),
    Font(R.font.anek, FontWeight.Bold)
)

val OxaniumFont = FontFamily(
    Font(R.font.oxanium, FontWeight.Normal),
    Font(R.font.oxanium, FontWeight.Medium),
    Font(R.font.oxanium, FontWeight.SemiBold),
    Font(R.font.oxanium, FontWeight.Bold)
)

private val ItachiColorScheme = darkColorScheme(
    primary = ItachiColors.Signal,
    secondary = ItachiColors.Gold,
    background = ItachiColors.Ground,
    surface = ItachiColors.GroundSoft,
    onPrimary = ItachiColors.Ground,
    onSecondary = ItachiColors.Ground,
    onBackground = ItachiColors.Ice,
    onSurface = ItachiColors.Ice,
    error = ItachiColors.Danger
)

private val ItachiTypography = Typography(
    displaySmall = TextStyle(fontFamily = OxaniumFont, fontWeight = FontWeight.Medium, fontSize = 32.sp, color = ItachiColors.Ice),
    headlineSmall = TextStyle(fontFamily = AnekFont, fontWeight = FontWeight.Medium, fontSize = 22.sp, color = ItachiColors.Ice),
    titleMedium = TextStyle(fontFamily = OxaniumFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 1.2.sp, color = ItachiColors.Ice),
    bodyMedium = TextStyle(fontFamily = AnekFont, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp, color = ItachiColors.Ice),
    bodySmall = TextStyle(fontFamily = AnekFont, fontWeight = FontWeight.Normal, fontSize = 13.sp, color = ItachiColors.Mist),
    labelSmall = TextStyle(fontFamily = OxaniumFont, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.8.sp, color = ItachiColors.Mist)
)

@Composable
fun ItachiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ItachiColorScheme,
        typography = ItachiTypography,
        content = content
    )
}
