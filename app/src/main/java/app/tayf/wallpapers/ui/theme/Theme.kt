package app.tayf.wallpapers.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import app.tayf.wallpapers.R

/** Tayf 2027 palette. All text pairs below are >= WCAG 4.5:1 on [Obsidian]. */
object Tayf {
    val Obsidian = Color(0xFF06080E)        // base
    val Surface = Color(0xFF0D111B)         // raised surfaces
    val SurfaceHigh = Color(0xFF151A27)
    val Stroke = Color(0x1FF5F7FC)          // hairline strokes
    val TextPrimary = Color(0xFFF5F7FC)     // 18.9:1 on Obsidian
    val TextSecondary = Color(0xFFA6B0C8)   // 9.0:1 on Obsidian
    val Accent = Color(0xFF8FB4FF)          // 9.3:1 on Obsidian
    val AccentInk = Color(0xFF06080E)       // text on accent
    val Danger = Color(0xFFFF8A8A)
    val Heart = Color(0xFFFF6B8B)
    /** Frosted pill used behind any text that floats over an image. */
    val ScrimPill = Color(0xB306080E)
    val GlassFallback = Color(0xE60B0F18)

    val spectrum = Brush.linearGradient(
        listOf(Color(0xFF7C5CFF), Color(0xFF3EC6FF), Color(0xFF4BF0C8))
    )

    /** Bottom scrim: alpha 0.0 → 0.78 so overlaid titles keep strong contrast. */
    val bottomScrim = Brush.verticalGradient(
        0f to Color(0x0006080E),
        0.45f to Color(0x5206080E),
        1f to Color(0xC706080E),
    )
    val topScrim = Brush.verticalGradient(
        0f to Color(0x9906080E),
        1f to Color(0x0006080E),
    )
}

val Readex = FontFamily(
    Font(R.font.readex_pro_regular, FontWeight.Normal),
    Font(R.font.readex_pro_medium, FontWeight.Medium),
    Font(R.font.readex_pro_semibold, FontWeight.SemiBold),
    Font(R.font.readex_pro_bold, FontWeight.Bold),
)

val Plex = FontFamily(
    Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic_semibold, FontWeight.SemiBold),
)

/** Tabular numerals for resolution / size badges and the preview clock. */
val NumericStyle = TextStyle(
    fontFamily = Readex,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    fontFeatureSettings = "tnum",
    color = Tayf.TextPrimary,
)

private val TayfTypography = Typography(
    displayLarge = TextStyle(fontFamily = Readex, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, lineHeight = 48.sp),
    headlineLarge = TextStyle(fontFamily = Readex, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontFamily = Readex, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = Readex, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = Readex, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = Readex, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)

private val TayfColors = darkColorScheme(
    primary = Tayf.Accent,
    onPrimary = Tayf.AccentInk,
    secondary = Tayf.TextSecondary,
    background = Tayf.Obsidian,
    onBackground = Tayf.TextPrimary,
    surface = Tayf.Surface,
    onSurface = Tayf.TextPrimary,
    surfaceVariant = Tayf.SurfaceHigh,
    onSurfaceVariant = Tayf.TextSecondary,
    surfaceContainer = Tayf.Surface,
    surfaceContainerHigh = Tayf.SurfaceHigh,
    surfaceContainerLow = Tayf.Surface,
    outline = Tayf.Stroke,
    error = Tayf.Danger,
)

@Composable
fun TayfTheme(content: @Composable () -> Unit) {
    // The whole app is Arabic-first: force RTL regardless of the system locale.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = TayfColors, typography = TayfTypography, content = content)
    }
}
