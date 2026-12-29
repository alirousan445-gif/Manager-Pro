package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoContainer,
    onPrimaryContainer = IndigoOnContainer,
    secondary = TealAccent,
    onSecondary = Color.White,
    secondaryContainer = TealContainer,
    onSecondaryContainer = TealOnContainer,
    tertiary = VioletAccent,
    onTertiary = Color.White,
    tertiaryContainer = VioletContainer,
    onTertiaryContainer = VioletOnContainer,
    background = SurfaceLightBg,
    onBackground = SlateDark,
    surface = SurfaceLightCard,
    onSurface = SlateDark,
    surfaceVariant = SurfaceLightVariant,
    onSurfaceVariant = SlateMuted,
    outline = SlateBorderStrong,
    outlineVariant = SlateBorder,
    error = RoseError,
    onError = Color.White,
    errorContainer = RoseContainer,
    onErrorContainer = RoseOnContainer
)

private val DarkColors = darkColorScheme(
    primary = IndigoLight,
    onPrimary = IndigoDeep,
    primaryContainer = IndigoRich,
    onPrimaryContainer = IndigoContainer,
    secondary = TealBright,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = TealPrimary,
    onSecondaryContainer = TealContainer,
    tertiary = Color(0xFFA78BFA),
    onTertiary = Color(0xFF2E1065),
    tertiaryContainer = Color(0xFF4C1D95),
    onTertiaryContainer = VioletContainer,
    background = SurfaceDarkBg,
    onBackground = TextDarkPrimary,
    surface = SurfaceDarkCard,
    onSurface = TextDarkPrimary,
    surfaceVariant = SurfaceDarkVariant,
    onSurfaceVariant = TextDarkMuted,
    outline = BorderDark,
    outlineVariant = Color(0xFF1E293B),
    error = Color(0xFFFB7185),
    onError = Color(0xFF4C0519),
    errorContainer = Color(0xFF881337),
    onErrorContainer = RoseContainer
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun BusinessManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
