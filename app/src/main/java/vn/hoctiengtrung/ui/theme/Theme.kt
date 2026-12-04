package vn.hoctiengtrung.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Bảng màu: đỏ son (chu sa) + giấy dó + mực tàu.
private val Cinnabar = Color(0xFFC8322B)
private val CinnabarDark = Color(0xFFFF8A80)
private val Jade = Color(0xFF2E7D6B)
private val Gold = Color(0xFFB8860B)

private val Light = lightColorScheme(
    primary = Cinnabar,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD5),
    onPrimaryContainer = Color(0xFF410002),
    secondary = Jade,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDEDE3),
    onSecondaryContainer = Color(0xFF00201A),
    tertiary = Gold,
    tertiaryContainer = Color(0xFFFFE8B5),
    onTertiaryContainer = Color(0xFF2A1800),
    background = Color(0xFFFBF7F2),
    onBackground = Color(0xFF1E1B18),
    surface = Color(0xFFFBF7F2),
    onSurface = Color(0xFF1E1B18),
    surfaceVariant = Color(0xFFF1E9E1),
    onSurfaceVariant = Color(0xFF524640),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8F1EA),
    surfaceContainer = Color(0xFFF3EBE3),
    surfaceContainerHigh = Color(0xFFEDE4DB),
    outline = Color(0xFF85736C),
    outlineVariant = Color(0xFFD8C9C0),
)

private val Dark = darkColorScheme(
    primary = CinnabarDark,
    onPrimary = Color(0xFF690004),
    primaryContainer = Color(0xFF8F1A16),
    onPrimaryContainer = Color(0xFFFFDAD5),
    secondary = Color(0xFF8FD5C2),
    onSecondary = Color(0xFF00382E),
    secondaryContainer = Color(0xFF0E5144),
    onSecondaryContainer = Color(0xFFCDEDE3),
    tertiary = Color(0xFFF0C062),
    tertiaryContainer = Color(0xFF5C4200),
    onTertiaryContainer = Color(0xFFFFE8B5),
    background = Color(0xFF17130F),
    onBackground = Color(0xFFEDE0D8),
    surface = Color(0xFF17130F),
    onSurface = Color(0xFFEDE0D8),
    surfaceVariant = Color(0xFF2B2420),
    onSurfaceVariant = Color(0xFFD8C2BA),
    surfaceContainerLowest = Color(0xFF110D0A),
    surfaceContainerLow = Color(0xFF1F1A16),
    surfaceContainer = Color(0xFF241E1A),
    surfaceContainerHigh = Color(0xFF2E2824),
    outline = Color(0xFFA08D85),
    outlineVariant = Color(0xFF524640),
)

/** Màu thanh điệu (quy ước phổ biến kiểu Pleco): 1 đỏ, 2 xanh lá, 3 xanh dương, 4 tím, nhẹ xám. */
@Immutable
data class ToneColors(val t1: Color, val t2: Color, val t3: Color, val t4: Color, val t5: Color) {
    fun of(tone: Int): Color = when (tone) {
        1 -> t1; 2 -> t2; 3 -> t3; 4 -> t4; else -> t5
    }
}

private val LightTones = ToneColors(Color(0xFFD32F2F), Color(0xFF2E7D32), Color(0xFF1565C0), Color(0xFF7B1FA2), Color(0xFF757575))
private val DarkTones = ToneColors(Color(0xFFFF6F6F), Color(0xFF7BD47F), Color(0xFF74B4FF), Color(0xFFD08CF0), Color(0xFFAAAAAA))

val LocalToneColors = staticCompositionLocalOf { LightTones }

/** Màu cho 4 nút đánh giá ôn tập. */
@Immutable
data class RatingColors(val again: Color, val hard: Color, val good: Color, val easy: Color)

val LocalRatingColors = staticCompositionLocalOf {
    RatingColors(Color(0xFFC62828), Color(0xFFEF6C00), Color(0xFF2E7D32), Color(0xFF1565C0))
}

private val AppTypography = Typography().let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

/** Kiểu chữ Hán lớn trên thẻ học. */
val HanziDisplay = TextStyle(fontSize = 64.sp, fontWeight = FontWeight.Normal, lineHeight = 76.sp)

@Composable
fun AppTheme(themeMode: Int = 0, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalToneColors provides if (dark) DarkTones else LightTones,
    ) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, typography = AppTypography, content = content)
    }
}
