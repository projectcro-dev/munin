package dev.projectcro.munin.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// MURDER Theme Colors
val MurderBackground = Color(0xFF0D0D0D)
val MurderSurface = Color(0xFF1A1A1A)
val MurderSurface2 = Color(0xFF222027)
val MurderPrimary = Color(0xFF9B59B6)
val MurderPrimaryVariant = Color(0xFF7D3C98)
val MurderPrimaryDark = Color(0xFF4A2361)
val MurderOnBackground = Color(0xFFFFFFFF)
val MurderOnSurface = Color(0xFFE0E0E0)
val MurderOutline = Color(0xFF49454F)
val MurderError = Color(0xFFCF6679)

// Munin accents
val Muted = Color(0xFF8D8794)
val Gold = Color(0xFFD4AF37)
val SunOrange = Color(0xFFF39C12)
val MoonLight = Color(0xFFE9E4D8)
val Divider = Color(0xFF252525)
val DottedLine = Color(0xFF7A5F8F)
val SheetBg = Color(0xFF1D1B22)

private val DarkColorScheme = darkColorScheme(
    primary = MurderPrimary,
    secondary = MurderPrimaryVariant,
    tertiary = MurderPrimaryDark,
    background = MurderBackground,
    surface = MurderSurface,
    surfaceVariant = MurderSurface2,
    onPrimary = MurderOnBackground,
    onSecondary = MurderOnBackground,
    onTertiary = MurderOnBackground,
    onBackground = MurderOnBackground,
    onSurface = MurderOnSurface,
    onSurfaceVariant = Muted,
    outline = MurderOutline,
    error = MurderError,
)

@Composable
fun MuninTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
