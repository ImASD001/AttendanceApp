package com.attendance.worklog.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendance.worklog.R

val ManropeFontFamily = FontFamily(
    Font(R.font.manrope, FontWeight.Normal),
    Font(R.font.manrope, FontWeight.Medium),
    Font(R.font.manrope, FontWeight.SemiBold),
    Font(R.font.manrope, FontWeight.Bold),
    Font(R.font.manrope, FontWeight.ExtraBold),
)

@Immutable
data class AttendanceColors(
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val accentInk: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val navBg: Color,
    val navBorder: Color,
    val navText: Color,
    val navActiveBg: Color,
    val navActiveText: Color,
    val checkoutBg: Color,
    val checkoutInk: Color,
    val positiveGreen: Color,
    val warningOrange: Color,
    val dangerRed: Color,
    val isDark: Boolean,
)

private val DefaultLightAttendanceColors = AttendanceColors(
    background = Color(0xFFF4F7F2),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFEFF5E9),
    border = Color(0xFFD8DED8),
    text = Color(0xFF102016),
    muted = Color(0xFF6D8275),
    accent = Color(0xFFC8F058),
    accentInk = Color(0xFF102016),
    heroStart = Color(0xFF1B3829),
    heroEnd = Color(0xFF13281D),
    navBg = Color(0xF7FFFFFF),
    navBorder = Color(0xFFD8DED8),
    navText = Color(0xFF849188),
    navActiveBg = Color(0xFFE7F5D7),
    navActiveText = Color(0xFF29442F),
    checkoutBg = Color(0xFFFBBF24),
    checkoutInk = Color(0xFF1C1917),
    positiveGreen = Color(0xFF16A34A),
    warningOrange = Color(0xFFEA580C),
    dangerRed = Color(0xFFDC2626),
    isDark = false,
)

private val DefaultDarkAttendanceColors = AttendanceColors(
    background = Color(0xFF0C140F),
    surface = Color(0xFF162019),
    surfaceRaised = Color(0xFF24351F),
    border = Color(0xFF29362D),
    text = Color(0xFFF3F6F1),
    muted = Color(0xFF789184),
    accent = Color(0xFFBAF45C),
    accentInk = Color(0xFF111A0C),
    heroStart = Color(0xFF1B3829),
    heroEnd = Color(0xFF13281D),
    navBg = Color(0xF7121B14),
    navBorder = Color(0xFF2B382F),
    navText = Color(0xFF718078),
    navActiveBg = Color(0xFF2B3D24),
    navActiveText = Color(0xFFBAF45C),
    checkoutBg = Color(0xFFFBBF24),
    checkoutInk = Color(0xFF1C1917),
    positiveGreen = Color(0xFF4ADE80),
    warningOrange = Color(0xFFFB923C),
    dangerRed = Color(0xFFF87171),
    isDark = true,
)

val LocalAttendanceColors = staticCompositionLocalOf { DefaultLightAttendanceColors }

fun hslColor(hue: Float, saturation: Float, lightness: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val c = (1f - kotlin.math.abs(2f * lightness - 1f)) * saturation
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = lightness - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(r1 + m, g1 + m, b1 + m, 1f)
}

val AttendanceTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = (-1.2).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.6).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.6.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.8.sp,
    ),
)

val AttendanceShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AttendanceTheme(
    darkTheme: Boolean = false,
    accentHue: Float? = null,
    content: @Composable () -> Unit,
) {
    val base = if (darkTheme) DefaultDarkAttendanceColors else DefaultLightAttendanceColors
    val customColors = if (accentHue != null) {
        val primaryAccent = hslColor(accentHue, 0.75f, if (darkTheme) 0.58f else 0.48f)
        val deepStart = hslColor(accentHue, 0.45f, 0.19f)
        val deepEnd = hslColor(accentHue, 0.48f, 0.13f)
        base.copy(
            accent = primaryAccent,
            accentInk = if (darkTheme) Color(0xFF0C120E) else Color.White,
            heroStart = deepStart,
            heroEnd = deepEnd,
            navActiveBg = primaryAccent.copy(alpha = if (darkTheme) 0.22f else 0.18f),
            navActiveText = if (darkTheme) primaryAccent else hslColor(accentHue, 0.65f, 0.30f),
        )
    } else {
        base
    }

    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = customColors.accent,
            onPrimary = customColors.accentInk,
            secondary = customColors.surfaceRaised,
            onSecondary = customColors.text,
            background = customColors.background,
            onBackground = customColors.text,
            surface = customColors.surface,
            onSurface = customColors.text,
            surfaceVariant = customColors.surfaceRaised,
            onSurfaceVariant = customColors.muted,
            outline = customColors.border,
            error = customColors.dangerRed,
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF173023),
            onPrimary = Color.White,
            secondary = customColors.surfaceRaised,
            onSecondary = customColors.text,
            background = customColors.background,
            onBackground = customColors.text,
            surface = customColors.surface,
            onSurface = customColors.text,
            surfaceVariant = customColors.surfaceRaised,
            onSurfaceVariant = customColors.muted,
            outline = customColors.border,
            error = customColors.dangerRed,
        )
    }

    CompositionLocalProvider(LocalAttendanceColors provides customColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = AttendanceTypography,
            shapes = AttendanceShapes,
            content = content,
        )
    }
}
