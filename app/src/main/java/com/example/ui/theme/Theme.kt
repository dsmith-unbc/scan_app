package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = EmeraldPine,
    onPrimary = Color.White,
    primaryContainer = EmeraldMintContainer,
    onPrimaryContainer = OnEmeraldMintContainer,
    secondary = EmeraldTeal,
    onSecondary = Color.White,
    secondaryContainer = GrocerySageSoft,
    onSecondaryContainer = GrocerySageDark,
    tertiary = FuelAmber,
    onTertiary = Color.White,
    tertiaryContainer = FuelAmberSoft,
    onTertiaryContainer = FuelAmberDark,
    background = WarmPaper,
    onBackground = InkPrimary,
    surface = PaperWhite,
    onSurface = InkPrimary,
    surfaceVariant = PaperMuted,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = PaperWhite,
    surfaceContainerLow = PaperElevated,
    surfaceContainer = WarmPaper,
    surfaceContainerHigh = PaperMuted,
    surfaceContainerHighest = PaperHairline,
    outline = PaperHairline,
    outlineVariant = Color(0xFFE7E2D6),
    error = LedgerError,
    onError = Color.White,
    errorContainer = LedgerErrorSoft,
    onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = EmeraldPineDeep,
    primaryContainer = Color(0xFF124D48),
    onPrimaryContainer = EmeraldMintContainer,
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF003731),
    secondaryContainer = GrocerySageDarkSurface,
    onSecondaryContainer = GrocerySageSoft,
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = FuelAmberDarkSurface,
    onTertiaryContainer = FuelAmberSoft,
    background = NightPine,
    onBackground = NightInk,
    surface = NightCard,
    onSurface = NightInk,
    surfaceVariant = NightCardElevated,
    onSurfaceVariant = NightInkSecondary,
    surfaceContainerLowest = Color(0xFF080F0F),
    surfaceContainerLow = NightCard,
    surfaceContainer = NightCardElevated,
    surfaceContainerHigh = Color(0xFF1F3232),
    surfaceContainerHighest = NightHairline,
    outline = NightHairline,
    outlineVariant = Color(0xFF1C2D2D),
    error = LedgerErrorDark,
    onError = Color(0xFF690005),
    errorContainer = LedgerErrorDarkContainer,
    onErrorContainer = LedgerErrorSoft,
)

val SnapLedgerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SnapLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SnapLedgerTypography,
        shapes = SnapLedgerShapes,
        content = content
    )
}
