package com.fossquiz.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fossquiz.app.data.ThemeMode

private val Ink = Color(0xFF1C1915)
private val Paper = Color(0xFFF3EEE4)
private val PaperCard = Color(0xFFFFFBF5)
private val Terracotta = Color(0xFFC24E26)
private val Forest = Color(0xFF1F6B4A)

private val LightColors = lightColorScheme(
    primary = Terracotta,
    onPrimary = Color(0xFFFFFBF7),
    primaryContainer = Color(0xFFFFDBCF),
    onPrimaryContainer = Color(0xFF3B0B00),
    secondary = Forest,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC8EED9),
    onSecondaryContainer = Color(0xFF002113),
    tertiary = Color(0xFF3E5875),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD5E4F6),
    onTertiaryContainer = Color(0xFF0D2238),
    background = Paper,
    onBackground = Ink,
    surface = PaperCard,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE7E0D4),
    onSurfaceVariant = Color(0xFF514C45),
    outline = Color(0xFF84786C),
    outlineVariant = Color(0xFFD6CEC2),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE8885A),
    onPrimary = Color(0xFF3B1408),
    primaryContainer = Color(0xFF8C3416),
    onPrimaryContainer = Color(0xFFFFDBCF),
    secondary = Color(0xFF8FD6B0),
    onSecondary = Color(0xFF003824),
    secondaryContainer = Color(0xFF0E4D34),
    onSecondaryContainer = Color(0xFFC8EED9),
    tertiary = Color(0xFFB7C9E2),
    onTertiary = Color(0xFF0E2236),
    tertiaryContainer = Color(0xFF283E56),
    onTertiaryContainer = Color(0xFFD5E4F6),
    background = Color(0xFF131311),
    onBackground = Color(0xFFE8E2D8),
    surface = Color(0xFF1C1B18),
    onSurface = Color(0xFFE8E2D8),
    surfaceVariant = Color(0xFF35322C),
    onSurfaceVariant = Color(0xFFD0C8BB),
    outline = Color(0xFF9A9186),
    outlineVariant = Color(0xFF49453E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF7D231B),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val FossquizShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(32.dp),
)

private val FossquizType = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
)

@Composable
fun FossquizTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = FossquizType,
        shapes = FossquizShapes,
        content = content,
    )
}
