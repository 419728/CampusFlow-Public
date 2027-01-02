package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.model.AppThemeMode
import com.example.data.model.AppUiTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLightColorScheme

val LocalIsDarkTheme = compositionLocalOf { false }

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF002244),
    primaryContainer = TcfshNavyContainer,
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = TcfshGoldLight,
    onSecondary = Color(0xFF451A03),
    secondaryContainer = Color(0xFF78350F),
    onSecondaryContainer = Color(0xFFFEF3C7),
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = Color(0xFF115E59),
    onTertiaryContainer = Color(0xFFCCFBF1),
    background = SurfaceDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceCardDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF2B3B59),
    error = ScoreFailRed,
    errorContainer = Color(0xFF7F1D1D)
)

private val CampusFlowLightColorScheme = lightColorScheme(
    primary = TcfshNavyPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0EBFF),
    onPrimaryContainer = Color(0xFF0D2C54),
    secondary = TcfshBlueAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = CampusTeal,
    onTertiary = Color.White,
    tertiaryContainer = CampusTealContainer,
    onTertiaryContainer = Color(0xFF0F766E),
    background = SurfaceLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceCardLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFE2E8F0),
    error = ScoreFailRed,
    errorContainer = ScoreFailContainer
)

private val CampusFlowMiuixLightColors = miuixLightColorScheme(
    primary = TcfshBlueAccent,
    onPrimary = Color.White,
    primaryVariant = TcfshNavyPrimary,
    onPrimaryVariant = Color(0xFFDBEAFE),
    primaryContainer = Color(0xFFE0EBFF),
    onPrimaryContainer = TcfshNavyPrimary,
    secondary = SurfaceVariantLight,
    onSecondary = TextPrimaryLight,
    secondaryContainer = Color(0xFFE8EEF8),
    onSecondaryContainer = TextSecondaryLight,
    tertiaryContainer = CampusTealContainer,
    onTertiaryContainer = Color(0xFF0F766E),
    background = SurfaceLight,
    onBackground = TextPrimaryLight,
    onBackgroundVariant = TextSecondaryLight,
    surface = SurfaceCardLight,
    onSurface = TextPrimaryLight,
    error = ScoreFailRed,
    errorContainer = ScoreFailContainer
)

private val CampusFlowMiuixDarkColors = miuixDarkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF002244),
    primaryVariant = Color(0xFF3B82F6),
    onPrimaryVariant = Color(0xFFDBEAFE),
    primaryContainer = TcfshNavyContainer,
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = SurfaceVariantDark,
    onSecondary = TextPrimaryDark,
    secondaryContainer = Color(0xFF1B2740),
    onSecondaryContainer = TextSecondaryDark,
    tertiaryContainer = Color(0xFF115E59),
    onTertiaryContainer = Color(0xFFCCFBF1),
    background = SurfaceDark,
    onBackground = TextPrimaryDark,
    onBackgroundVariant = TextSecondaryDark,
    surface = SurfaceCardDark,
    onSurface = TextPrimaryDark,
    error = ScoreFailRed,
    errorContainer = Color(0xFF7F1D1D)
)

val CampusFlowShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun MyApplicationTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    darkTheme: Boolean = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    },
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> CampusFlowLightColorScheme
    }

    val miuixColors = if (darkTheme) CampusFlowMiuixDarkColors else CampusFlowMiuixLightColors

    CompositionLocalProvider(
        LocalAppUiTheme provides AppUiTheme.MIUIX_GLASS,
        LocalIsDarkTheme provides darkTheme
    ) {
        MiuixTheme(colors = miuixColors) {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = Typography,
                shapes = CampusFlowShapes,
                content = content
            )
        }
    }
}
