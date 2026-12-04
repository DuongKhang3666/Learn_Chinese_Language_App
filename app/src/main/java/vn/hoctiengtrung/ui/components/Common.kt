package vn.hoctiengtrung.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vn.hoctiengtrung.AppContainer
import vn.hoctiengtrung.data.AppSettings
import vn.hoctiengtrung.ui.theme.LocalToneColors
import vn.hoctiengtrung.ui.theme.ToneColors
import java.text.Normalizer

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("Chưa cung cấp AppContainer") }
val LocalSettings = staticCompositionLocalOf { AppSettings() }

// ------------------------------------------------------------------ Pinyin

private const val V = "aeiouüvāáǎàēéěèīíǐìōóǒòūúǔùǖǘǚǜAEIOUÜĀÁǍÀĒÉĚÈĪÍǏÌŌÓǑÒŪÚǓÙ"
private val SYLLABLE = Regex(
    "(?i)(zh|ch|sh|[bpmfdtnlgkhjqxrzcsyw])?[$V]+(ng(?![$V])|n(?![$V])|r(?![$V]))?"
)

/** Thanh điệu của một âm tiết pinyin có dấu: 1–4, hoặc 5 (thanh nhẹ). */
fun toneOf(syllable: String): Int {
    for (ch in Normalizer.normalize(syllable, Normalizer.Form.NFD)) {
        when (ch) {
            '̄' -> return 1
            '́' -> return 2
            '̌' -> return 3
            '̀' -> return 4
        }
    }
    return 5
}

fun pinyinAnnotated(pinyin: String, colors: ToneColors?, base: Color): AnnotatedString = buildAnnotatedString {
    if (colors == null) {
        append(pinyin); return@buildAnnotatedString
    }
    var last = 0
    for (m in SYLLABLE.findAll(pinyin)) {
        if (m.range.first > last) withStyle(SpanStyle(color = base)) { append(pinyin.substring(last, m.range.first)) }
        withStyle(SpanStyle(color = colors.of(toneOf(m.value)))) { append(m.value) }
        last = m.range.last + 1
    }
    if (last < pinyin.length) withStyle(SpanStyle(color = base)) { append(pinyin.substring(last)) }
}

@Composable
fun PinyinText(
    pinyin: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    colored: Boolean = LocalSettings.current.toneColors,
) {
    val base = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        pinyinAnnotated(pinyin, if (colored) LocalToneColors.current else null, base),
        modifier = modifier,
        style = style.copy(fontWeight = FontWeight.Medium),
    )
}

// ------------------------------------------------------------------ Âm thanh

@Composable
fun SpeakButton(text: String, modifier: Modifier = Modifier, size: Dp = 44.dp, slow: Boolean = false) {
    val speaker = LocalContainer.current.speaker
    FilledTonalIconButton(onClick = { speaker.speak(text, slow) }, modifier = modifier.size(size)) {
        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Phát âm")
    }
}

// ------------------------------------------------------------------ Khung chung

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1) },
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại") }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    container: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val colors = CardDefaults.cardColors(containerColor = container)
    val border = CardDefaults.outlinedCardBorder()
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, colors = colors, border = border) {
            Column(Modifier.padding(padding), content = content)
        }
    } else {
        Card(modifier = modifier.fillMaxWidth(), shape = shape, colors = colors, border = border) {
            Column(Modifier.padding(padding), content = content)
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = modifier.padding(top = 8.dp, bottom = 8.dp),
    )
}

@Composable
fun LevelBadge(level: Int, modifier: Modifier = Modifier) {
    if (level <= 0) return
    Text(
        if (level >= 7) "HSK 7–9" else "HSK $level",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
fun IconCircle(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, bg: Color, size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(bg),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.55f)) }
}

/** Thanh cảnh báo khi máy chưa có giọng đọc tiếng Trung. */
@Composable
fun TtsWarning(modifier: Modifier = Modifier) {
    val speaker = LocalContainer.current.speaker
    val status by speaker.status.collectAsState()
    if (status == vn.hoctiengtrung.tts.Speaker.Status.MISSING_DATA || status == vn.hoctiengtrung.tts.Speaker.Status.UNAVAILABLE) {
        SectionCard(
            modifier = modifier,
            container = MaterialTheme.colorScheme.tertiaryContainer,
            onClick = { if (!speaker.openInstallVoiceData()) speaker.openGoogleTtsInStore() },
        ) {
            Text("Chưa có giọng đọc tiếng Trung", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                "Chạm để tải giọng Trung (Phổ thông) cho \"Dịch vụ lời nói của Google\". Sau khi tải, giọng đọc chạy cả khi không có mạng.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ClickableRow(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
