package com.prismstudio.personalization.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object StudioColors {
    val AmoledBlack = Color(0xFF000000)
    val ObsidianBg = Color(0xFF000000)
    val SurfaceElevated = Color(0xFF101218)
    val SurfaceGlass = Color(0xFF171A23)
    val PillBarBg = Color(0xE614161E)

    val SolarGold = Color(0xFFFACC15)
    val CyanPrism = Color(0xFF67E8F9)
    val VioletPulse = Color(0xFFA855F7)
    val EmeraldMint = Color(0xFF34D399)
    val AmberWarn = Color(0xFFF59E0B)
    val CoralError = Color(0xFFF87171)

    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF6B7280)
    val GlassBorder = Color(0x33FFFFFF)
    val GlassHighlight = Color(0x55FFFFFF)
}

object StudioSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
}

object StudioRadii {
    val sm = 14.dp
    val md = 20.dp
    val lg = 26.dp
    val pill = 999.dp
}

val StudioTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = StudioColors.TextPrimary,
    ),
    headlineSmall = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.25).sp,
        color = StudioColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        color = StudioColors.TextPrimary,
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal,
        color = StudioColors.TextSecondary,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp,
        color = StudioColors.TextSecondary,
    ),
)
