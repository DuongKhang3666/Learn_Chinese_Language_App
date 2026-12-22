package vn.hoctiengtrung.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.hoctiengtrung.R

// Xanh men lam (gốm Thanh Hoa) trên nền sứ. Giống web/src/styles.css, đổi ở đây thì đổi cả bên đó.
// Mỗi màu một nghĩa: lam = việc bấm được / đang học, ngọc (ok) = đúng hoặc đã xong,
// vàng = thành quả và ghi chú, đỏ = sai (và con dấu khi hoàn thành), tím = thi và bài đọc.

private val Light = lightColorScheme(
    primary = Color(0xFF2A4FB5), onPrimary = Color.White,
    primaryContainer = Color(0xFFDFE8FF), onPrimaryContainer = Color(0xFF12285F),
    // secondary cùng họ lam: chip, thanh điều hướng, nút tonal của Material tự lấy đúng màu.
    secondary = Color(0xFF2A4FB5), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFE8FF), onSecondaryContainer = Color(0xFF12285F),
    tertiary = Color(0xFF8A5300), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEBC2), onTertiaryContainer = Color(0xFF4A2D00),
    error = Color(0xFFBC2C28), onError = Color.White,
    errorContainer = Color(0xFFFDE2DF), onErrorContainer = Color(0xFF5B110E),
    background = Color(0xFFF3F6FB), onBackground = Color(0xFF172036),
    surface = Color(0xFFF3F6FB), onSurface = Color(0xFF172036),
    surfaceVariant = Color(0xFFDBE4F1), onSurfaceVariant = Color(0xFF4D5A78),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFECF1F9),
    surfaceContainer = Color(0xFFECF1F9),
    surfaceContainerHigh = Color(0xFFF9FBFE),
    surfaceContainerHighest = Color(0xFFE4EBF5),
    outline = Color(0xFF7683A0), outlineVariant = Color(0xFFD6DEEA),
    inverseSurface = Color(0xFF172036), inverseOnSurface = Color(0xFFF3F6FB),
    surfaceTint = Color.Transparent,
)

private val Dark = darkColorScheme(
    primary = Color(0xFFA8BFFF), onPrimary = Color(0xFF0F2360),
    primaryContainer = Color(0xFF2A3F7E), onPrimaryContainer = Color(0xFFDFE8FF),
    secondary = Color(0xFFA8BFFF), onSecondary = Color(0xFF0F2360),
    secondaryContainer = Color(0xFF2A3F7E), onSecondaryContainer = Color(0xFFDFE8FF),
    tertiary = Color(0xFFFFC65C), onTertiary = Color(0xFF3A2300),
    tertiaryContainer = Color(0xFF4A3614), onTertiaryContainer = Color(0xFFFFE9BF),
    error = Color(0xFFFFB1A9), onError = Color(0xFF5B110E),
    errorContainer = Color(0xFF5C2126), onErrorContainer = Color(0xFFFFE0DC),
    background = Color(0xFF101729), onBackground = Color(0xFFE6EBF7),
    surface = Color(0xFF101729), onSurface = Color(0xFFE6EBF7),
    surfaceVariant = Color(0xFF2C385A), onSurfaceVariant = Color(0xFFA9B4D0),
    surfaceContainerLowest = Color(0xFF18213A),
    surfaceContainerLow = Color(0xFF141C31),
    surfaceContainer = Color(0xFF141C31),
    surfaceContainerHigh = Color(0xFF1E2846),
    surfaceContainerHighest = Color(0xFF263254),
    outline = Color(0xFF7E8BAD), outlineVariant = Color(0xFF2C385A),
    inverseSurface = Color(0xFFE6EBF7), inverseOnSurface = Color(0xFF101729),
    surfaceTint = Color.Transparent,
)

/** Các màu ngoài bảng của Material. */
@Immutable
data class ExtraColors(
    /** Đúng / đã xong. */
    val ok: Color, val onOk: Color, val okContainer: Color, val onOkContainer: Color,
    val plum: Color, val plumContainer: Color,
    val hard: Color, val hardContainer: Color,
    val gold: Color, val seal: Color,
    /** Thẻ "học tiếp" ở Trang chủ. */
    val hero: Color, val heroEdge: Color,
    /** Vạch của ô 田字格. */
    val grid: Color,
)

private val LightExtra = ExtraColors(
    ok = Color(0xFF14745A), onOk = Color.White, okContainer = Color(0xFFD0F0E3), onOkContainer = Color(0xFF063D2D),
    plum = Color(0xFF75449A), plumContainer = Color(0xFFEFE3F8),
    hard = Color(0xFF9A4A00), hardContainer = Color(0xFFFFE4CC),
    gold = Color(0xFFFFBE3D), seal = Color(0xFFC8322B),
    hero = Color(0xFF2A4FB5), heroEdge = Color(0xFF1C3888), grid = Color(0xFFC3D0E8),
)

private val DarkExtra = ExtraColors(
    ok = Color(0xFF7BD6B4), onOk = Color(0xFF00382A), okContainer = Color(0xFF14503F), onOkContainer = Color(0xFFCFF3E5),
    plum = Color(0xFFD9B3F2), plumContainer = Color(0xFF4E2E68),
    hard = Color(0xFFFFB876), hardContainer = Color(0xFF543012),
    gold = Color(0xFFFFC65C), seal = Color(0xFFC8322B),
    hero = Color(0xFF2A3F7E), heroEdge = Color(0xFF1C2C5C), grid = Color(0xFF3B4A75),
)

private val LocalExtraColors = staticCompositionLocalOf { LightExtra }

val extraColors: ExtraColors
    @Composable @ReadOnlyComposable get() = LocalExtraColors.current

/** Màu thanh điệu (quy ước phổ biến kiểu Pleco): 1 đỏ, 2 xanh lá, 3 xanh dương, 4 tím, nhẹ xám. */
@Immutable
data class ToneColors(val t1: Color, val t2: Color, val t3: Color, val t4: Color, val t5: Color) {
    fun of(tone: Int): Color = when (tone) {
        1 -> t1; 2 -> t2; 3 -> t3; 4 -> t4; else -> t5
    }
}

private val LightTones = ToneColors(Color(0xFFCC2F3A), Color(0xFF25773A), Color(0xFF0A6CBE), Color(0xFF8A2BA8), Color(0xFF5F6B85))
private val DarkTones = ToneColors(Color(0xFFFF8088), Color(0xFF7FD48B), Color(0xFF7CC0FF), Color(0xFFDDA0F2), Color(0xFFA9B4D0))

val LocalToneColors = staticCompositionLocalOf { LightTones }

/** Lexend (OFL, tạo bằng tools/build_font.py): chữ rộng, thoáng, dễ đọc. Chữ Hán vẫn dùng font của máy. */
@OptIn(ExperimentalTextApi::class)
private fun lexend(w: FontWeight) = Font(R.font.lexend, w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))

val Lexend = FontFamily(lexend(FontWeight.Normal), lexend(FontWeight.Medium), lexend(FontWeight.SemiBold), lexend(FontWeight.Bold))

private val AppTypography = Typography().let { t ->
    fun TextStyle.f(weight: FontWeight? = null, size: Float? = null, line: Float? = null) = copy(
        fontFamily = Lexend, letterSpacing = 0.sp, fontWeight = weight ?: fontWeight,
        fontSize = size?.sp ?: fontSize, lineHeight = line?.sp ?: lineHeight,
    )
    t.copy(
        displayLarge = t.displayLarge.f(FontWeight.Bold), displayMedium = t.displayMedium.f(FontWeight.Bold), displaySmall = t.displaySmall.f(FontWeight.Bold),
        headlineLarge = t.headlineLarge.f(FontWeight.Bold), headlineMedium = t.headlineMedium.f(FontWeight.Bold), headlineSmall = t.headlineSmall.f(FontWeight.Bold),
        titleLarge = t.titleLarge.f(FontWeight.SemiBold, 21f), titleMedium = t.titleMedium.f(FontWeight.SemiBold), titleSmall = t.titleSmall.f(FontWeight.SemiBold, 15f, 21f),
        bodyLarge = t.bodyLarge.f(), bodyMedium = t.bodyMedium.f(size = 14.5f, line = 21f), bodySmall = t.bodySmall.f(size = 13f, line = 18f),
        labelLarge = t.labelLarge.f(FontWeight.SemiBold, 15f), labelMedium = t.labelMedium.f(FontWeight.Medium, 12.5f), labelSmall = t.labelSmall.f(FontWeight.Medium, 12f),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(24.dp),
)

/** Kiểu chữ Hán lớn trên thẻ học. */
val HanziDisplay = TextStyle(fontSize = 64.sp, fontWeight = FontWeight.Normal, lineHeight = 76.sp)

@Composable
fun AppTheme(themeMode: Int = 0, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    CompositionLocalProvider(
        LocalToneColors provides if (dark) DarkTones else LightTones,
        LocalExtraColors provides if (dark) DarkExtra else LightExtra,
    ) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
