package de.wochenplan.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt

object AppColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF0F1624)
    val Elevated = Color(0xFF1A2333)
    val Border = Color(0xFF1E293B)
    val TodayBorder = Color(0xFF94A3B8)
    val Done = Color(0xFF22C55E)
    val DoneContainer = Color(0xFF14291F)
    val Skipped = Color(0xFFEF4444)
    val Link = Color(0xFF38BDF8)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

fun parseHexColor(hex: String): Color =
    runCatching { Color(hex.toColorInt()) }.getOrDefault(AppColors.TextSecondary)

private const val TNUM = "tnum"

private fun style(size: Int, weight: FontWeight = FontWeight.Normal, line: Int = size + 6) = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    fontFeatureSettings = TNUM,
)

private val typography = Typography(
    headlineSmall = style(20, FontWeight.Bold),
    titleLarge = style(18, FontWeight.Bold),
    titleMedium = style(15, FontWeight.SemiBold),
    titleSmall = style(13, FontWeight.SemiBold),
    bodyLarge = style(15),
    bodyMedium = style(14),
    bodySmall = style(12, line = 17),
    labelLarge = style(14, FontWeight.SemiBold),
    labelMedium = style(12, FontWeight.Medium),
    labelSmall = style(11, FontWeight.Medium),
)

private val colors = darkColorScheme(
    primary = AppColors.Done,
    onPrimary = Color.Black,
    primaryContainer = AppColors.DoneContainer,
    onPrimaryContainer = AppColors.Done,
    secondary = AppColors.Link,
    onSecondary = Color.Black,
    secondaryContainer = AppColors.DoneContainer,
    onSecondaryContainer = AppColors.Done,
    tertiary = AppColors.Link,
    onTertiary = Color.Black,
    tertiaryContainer = AppColors.DoneContainer,
    onTertiaryContainer = AppColors.Done,
    background = AppColors.Background,
    onBackground = AppColors.TextPrimary,
    surface = AppColors.Surface,
    onSurface = AppColors.TextPrimary,
    surfaceVariant = AppColors.Elevated,
    onSurfaceVariant = AppColors.TextSecondary,
    surfaceContainerLowest = AppColors.Background,
    surfaceContainerLow = AppColors.Surface,
    surfaceContainer = AppColors.Surface,
    surfaceContainerHigh = AppColors.Surface,
    surfaceContainerHighest = AppColors.Elevated,
    outline = AppColors.TextMuted,
    outlineVariant = AppColors.Border,
    error = AppColors.Skipped,
    onError = Color.Black,
    inverseSurface = AppColors.Elevated,
    inverseOnSurface = AppColors.TextPrimary,
)

val CardShape = RoundedCornerShape(14.dp)

@Composable
fun WochenplanTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = colors,
        typography = typography,
        shapes = Shapes(medium = CardShape, large = CardShape),
        content = content,
    )
}
