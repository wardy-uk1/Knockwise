package com.wardy.knockwise.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.wardy.knockwise.model.Severity

val Amber = Color(0xFFFFB300)
val SafeGreen = Color(0xFF43A047)
val DangerRed = Color(0xFFE53935)

fun Severity.color(): Color = when (this) {
    Severity.GREEN -> SafeGreen
    Severity.AMBER -> Amber
    Severity.RED -> DangerRed
}

private val colors = darkColorScheme(
    primary = Amber,
    onPrimary = Color.Black,
    secondary = Color(0xFF90A4AE),
    background = Color(0xFF0F1113),
    onBackground = Color(0xFFECEFF1),
    surface = Color(0xFF181B1F),
    onSurface = Color(0xFFECEFF1),
    surfaceVariant = Color(0xFF23272C),
    onSurfaceVariant = Color(0xFFB0BEC5),
    error = DangerRed,
)

private val base = Typography()
private val type = base.copy(
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 24.sp),
    titleMedium = base.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 18.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    labelLarge = base.labelLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun KnockwiseTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = colors, typography = type, content = content)
