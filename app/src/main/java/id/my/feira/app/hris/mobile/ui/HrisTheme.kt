package id.my.feira.app.hris.mobile.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object EmployeeV2Palette {
    val Background = Color(0xFFEEF3F1)
    val Surface = Color(0xFFFFFFFF)
    val Ink = Color(0xFF13202A)
    val Muted = Color(0xFF64717B)
    val Navy = Color(0xFF112437)
    val Gold = Color(0xFFC7922E)
    val Green = Color(0xFF15936B)
    val Blue = Color(0xFF2870BD)
    val Amber = Color(0xFFB96F1B)
    val Red = Color(0xFFD93F3C)
}

private val employeeV2Colors = lightColorScheme(
    primary = EmployeeV2Palette.Navy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8F3),
    onPrimaryContainer = EmployeeV2Palette.Navy,
    secondary = EmployeeV2Palette.Green,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF3EA),
    onSecondaryContainer = Color(0xFF0B4F3A),
    tertiary = EmployeeV2Palette.Gold,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEFCF),
    onTertiaryContainer = Color(0xFF664500),
    error = EmployeeV2Palette.Red,
    onError = Color.White,
    errorContainer = Color(0xFFFFE2DF),
    onErrorContainer = Color(0xFF7A1718),
    background = EmployeeV2Palette.Background,
    onBackground = EmployeeV2Palette.Ink,
    surface = EmployeeV2Palette.Surface,
    onSurface = EmployeeV2Palette.Ink,
    surfaceVariant = Color(0xFFE6ECE9),
    onSurfaceVariant = EmployeeV2Palette.Muted,
    outline = Color(0xFF9AA6A9),
    outlineVariant = Color(0xFFD4DDDA),
)

private val employeeV2Typography = Typography(
    headlineSmall = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 25.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, lineHeight = 18.sp),
)

private val employeeV2Shapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun HrisEmployeeV2Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = employeeV2Colors,
        typography = employeeV2Typography,
        shapes = employeeV2Shapes,
        content = content,
    )
}
