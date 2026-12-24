package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = SapphirePrimary,
    onPrimary = Color.White,
    primaryContainer = SapphireSoft,
    onPrimaryContainer = SapphireDark,
    secondary = TealWater,
    onSecondary = Color.White,
    secondaryContainer = TealSoft,
    onSecondaryContainer = SlateNavy900,
    tertiary = EmeraldSuccess,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldSoft,
    onTertiaryContainer = EmeraldSuccess,
    background = CanvasSteel,
    onBackground = SlateNavy900,
    surface = SurfaceWhite,
    onSurface = SlateNavy900,
    surfaceVariant = SurfaceTint,
    onSurfaceVariant = SlateMuted,
    outline = BorderStrong,
    outlineVariant = BorderHairline,
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonSoft,
    onErrorContainer = CrimsonDark
)

val ErpShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ShiftGuardTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = ErpTypography,
        shapes = ErpShapes,
        content = content
    )
}
