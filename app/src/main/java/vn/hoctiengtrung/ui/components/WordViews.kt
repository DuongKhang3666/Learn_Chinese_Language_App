package vn.hoctiengtrung.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import vn.hoctiengtrung.data.content.CharEntity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.hoctiengtrung.data.StudyItem
import vn.hoctiengtrung.data.content.ExampleEntity

/** Mặt trước: chữ Hán lớn. */
@Composable
fun HanziFace(item: StudyItem, modifier: Modifier = Modifier, showPinyin: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        HanziTiles(item.hanzi)
        if (showPinyin) PinyinText(item.pinyin, style = MaterialTheme.typography.headlineSmall)
    }
}

/** Toàn bộ thông tin của một từ: pinyin, Hán Việt, nghĩa, ví dụ. */
@Composable
fun WordDetails(
    item: StudyItem,
    modifier: Modifier = Modifier,
    showHanzi: Boolean = true,
    onWrite: ((String) -> Unit)? = null,
) {
    val repo = LocalContainer.current.repository
    val settings = LocalSettings.current
    var examples by remember(item.key) { mutableStateOf<List<ExampleEntity>>(emptyList()) }
    var chars by remember(item.key) { mutableStateOf<List<CharEntity>>(emptyList()) }
    LaunchedEffect(item.key) {
        examples = item.wordId?.let { repo.examples(it) } ?: emptyList()
        chars = if (item.hanzi.length > 1) repo.chars(item.hanzi) else emptyList()
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (showHanzi) HanziFace(item)
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            PinyinText(item.pinyin, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.width(12.dp))
            SpeakButton(item.hanzi)
        }
        if (settings.showHanViet && item.hanViet.isNotBlank()) {
            Text(
                "Hán Việt: ${item.hanViet.uppercase()}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            item.meaning,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        if (item.meaning == item.meaningEn && item.meaningEn.isNotBlank()) {
            Text("(nghĩa tiếng Anh)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
        }
        if (chars.size > 1) {
            Spacer(Modifier.height(10.dp))
            CharBreakdown(chars, item.hanzi, item.hanViet)
        }
        if (onWrite != null) {
            Spacer(Modifier.height(8.dp))
            AssistChip(
                onClick = { onWrite(item.hanzi) },
                label = { Text("Luyện viết") },
                leadingIcon = { Icon(Icons.Filled.Draw, contentDescription = null) },
            )
        }
        if (examples.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                examples.forEach { ExampleView(it) }
            }
        }
    }
}

/** Nghĩa từng chữ trong từ: 温室 = 温 ÔN (ấm) + 室 THẤT (phòng). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharBreakdown(chars: List<CharEntity>, word: String = "", wordHanViet: String = "") {
    val syllables = wordHanViet.split(' ').filter { it.isNotBlank() }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        chars.forEach { c ->
            Column(
                Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 6.dp).widthIn(max = 140.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(c.ch, style = MaterialTheme.typography.headlineSmall)
                val hv = syllables.getOrNull(word.indexOf(c.ch)) ?: c.hanViet.split(',').first().trim()
                if (hv.isNotBlank()) Text(hv.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                if (c.meaningVi.isNotBlank()) Text(
                    c.meaningVi.replace(Regex("\\([^)]*\\)"), "").split(';', ',').first().trim().ifEmpty { c.meaningVi.substringBefore(';') }, style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun ExampleView(ex: ExampleEntity) = ExampleLine(ex.zh, ex.pinyin, ex.translation, italic = ex.lang == "en")

/** Một câu mẫu: chữ Hán, pinyin, nghĩa và nút nghe. */
@Composable
fun ExampleLine(zh: String, pinyin: String, vi: String, italic: Boolean = false) {
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(zh, style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp))
            PinyinText(pinyin, style = MaterialTheme.typography.bodyMedium)
            Text(
                vi,
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SpeakButton(zh, size = 40.dp)
    }
}
