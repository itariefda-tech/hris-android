package id.my.feira.app.hris.mobile.auth

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

/** Auth-only palette from the user's pastel geometric reference; workspace stays independent. */
internal object AuthColors {
    val Green = Color(0xFF54BC5D)
    val Blue = Color(0xFF35B4F6)
    val Gold = Color(0xFFD4AF37)
    val Ink = Color(0xFF0B2048)
    val LightBackground = Color(0xFFF7FAFC)
    val LightBackgroundEnd = Color(0xFFDBEAFE)
    val DarkBackground = Color(0xFF0B1020)
    val DarkBackgroundEnd = Color(0xFF0A1B2C)
}

@Composable
internal fun HrisAuthTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) darkColorScheme(
        primary = AuthColors.Blue,
        onPrimary = AuthColors.Ink,
        background = AuthColors.DarkBackground,
        surface = Color(0xFF172637),
        onSurface = Color(0xFFF1F5F9),
        onSurfaceVariant = Color(0xFFB8C4D2),
        outline = Color(0xFF94A3B8),
        outlineVariant = Color.White.copy(alpha = .14f),
        error = Color(0xFFFDA4AF),
        errorContainer = Color(0xFF481D2A),
        onErrorContainer = Color(0xFFFFE4E6),
    ) else lightColorScheme(
        primary = Color(0xFF166534),
        onPrimary = Color.White,
        background = AuthColors.LightBackground,
        surface = Color(0xFFFCFCFF),
        onSurface = AuthColors.Ink,
        onSurfaceVariant = Color(0xFF53647B),
        outline = Color(0xFF9BA9B8),
        outlineVariant = AuthColors.Ink.copy(alpha = .12f),
        error = Color(0xFFB42336),
        errorContainer = Color(0xFFFFE9E9),
        onErrorContainer = Color(0xFF822231),
    )
    MaterialTheme(colorScheme = colors, typography = MaterialTheme.typography) {
        CompositionLocalProvider(LocalContentColor provides colors.onSurface, content = content)
    }
}
