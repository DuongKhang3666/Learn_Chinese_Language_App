package vn.hoctiengtrung.ui.components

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
import vn.hoctiengtrung.ui.theme.HanziDisplay

/** Mặt trước: chữ Hán lớn. */
@Composable
fun HanziFace(item: StudyItem, modifier: Modifier = Modifier, showPinyin: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            item.hanzi,
            style = if (item.hanzi.length > 3) HanziDisplay.copy(fontSize = 44.sp, lineHeight = 54.sp) else HanziDisplay,
            textAlign = TextAlign.Center,
        )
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
    LaunchedEffect(item.key) {
        examples = item.wordId?.let { repo.examples(it) } ?: emptyList()
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (showHanzi) HanziFace(item)
        Row(verticalAlignment = Alignment.CenterVertically) {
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

@Composable
fun ExampleView(ex: ExampleEntity) {
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(ex.zh, style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp))
            PinyinText(ex.pinyin, style = MaterialTheme.typography.bodyMedium)
            Text(
                ex.translation,
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = if (ex.lang == "en") FontStyle.Italic else FontStyle.Normal,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SpeakButton(ex.zh, size = 36.dp)
    }
}
