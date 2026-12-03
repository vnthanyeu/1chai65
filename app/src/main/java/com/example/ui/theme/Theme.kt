package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

val NeonPink = Color(0xFFFF2E88)
val NeonPinkSoft = Color(0xFFFF85B8)
val NeonCyan = Color(0xFF00F5D4)
val NeonCyanSoft = Color(0xFF67E8F9)
val NeonPurple = Color(0xFF9D4EDD)
val NeonViolet = Color(0xFFC084FC)
val BgDeep = Color(0xFF070B14)
val BgDark = Color(0xFF0B111E)
val BgAuraPurple = Color(0xFF241838)
val CardGlass = Color(0xC4192030)
val SurfaceElevated = Color(0xED161E32)
val SurfaceDeep = Color(0xE60A0F1B)
val BorderGlass = Color(0x18FFFFFF)
val TextMain = Color(0xFFFFFFFF)
val TextMuted = Color(0xFF94A3B8)
val DangerRed = Color(0xFFEF4444)
val DangerSoft = Color(0xFFFCA5A5)
val OnlineGreen = Color(0xFF4ADE80)
val FacebookBlue = Color(0xFF3B82F6)
val ZaloBlue = Color(0xFF38BDF8)

val BeVietnamProFamily = FontFamily(
    Font(R.font.be_vietnam_pro, FontWeight.Normal),
    Font(R.font.be_vietnam_pro, FontWeight.Medium),
    Font(R.font.be_vietnam_pro, FontWeight.SemiBold),
    Font(R.font.be_vietnam_pro, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

private val DarkColors = darkColorScheme(
    primary = NeonPink,
    onPrimary = Color.White,
    secondary = NeonCyan,
    onSecondary = Color(0xFF05201D),
    tertiary = NeonPurple,
    background = BgDark,
    onBackground = TextMain,
    surface = CardGlass,
    onSurface = TextMain,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextMuted,
    outline = BorderGlass,
    error = DangerRed,
    onError = Color.White
)

val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = BeVietnamProFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = BeVietnamProFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.4.sp
    ),
    titleSmall = TextStyle(
        fontFamily = BeVietnamProFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = BeVietnamProFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = BeVietnamProFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = BeVietnamProFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun Chai65Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
