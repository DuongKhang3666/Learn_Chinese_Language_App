package vn.hoctiengtrung.ui.writing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import vn.hoctiengtrung.data.StudyItem
import vn.hoctiengtrung.data.content.CharEntity
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.SpeakButton

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WritingScreen(nav: Nav, initialText: String) {
    val repo = LocalContainer.current.repository
    var text by rememberSaveable { mutableStateOf(initialText) }
    var input by rememberSaveable { mutableStateOf(initialText) }
    var chars by remember { mutableStateOf<List<CharEntity>>(emptyList()) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var suggestions by remember { mutableStateOf<List<StudyItem>>(emptyList()) }

    LaunchedEffect(text) {
        chars = repo.chars(text).filter { it.strokes.isNotBlank() }
        selected = 0
    }
    LaunchedEffect(Unit) { suggestions = repo.practicePool(12) }

    Scaffold(topBar = { BackTopBar("Luyện viết", onBack = { nav.back() }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input, onValueChange = { input = it },
                    modifier = Modifier.weight(1f), singleLine = true,
                    placeholder = { Text("Nhập chữ Hán muốn luyện") },
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = { text = input }) { Text("Luyện") }
            }
            if (chars.isEmpty()) {
                if (text.isNotBlank()) Text("Chưa có dữ liệu nét cho chữ này (chỉ hỗ trợ ~3.000 chữ trong HSK).", style = MaterialTheme.typography.bodyMedium)
                if (suggestions.isNotEmpty()) {
                    Text("Gợi ý từ đã học", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggestions.forEach { s ->
                            AssistChip(onClick = { input = s.hanzi; text = s.hanzi }, label = { Text(s.hanzi, style = MaterialTheme.typography.titleMedium) })
                        }
                    }
                }
                return@Column
            }
            if (chars.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chars.forEachIndexed { i, c ->
                        FilterChip(selected = i == selected, onClick = { selected = i }, label = { Text(c.ch, style = MaterialTheme.typography.titleLarge) })
                    }
                }
            }
            val ch = chars[selected.coerceIn(0, chars.size - 1)]
            CharPractice(ch)
        }
    }
}

@Composable
private fun CharPractice(ch: CharEntity) {
    val data = remember(ch.ch) { StrokeData.parse(ch.strokes) } ?: return
    val cs = MaterialTheme.colorScheme
    var mode by rememberSaveable(ch.ch) { mutableIntStateOf(0) }
    var playKey by remember(ch.ch) { mutableIntStateOf(0) }
    var resetKey by remember(ch.ch) { mutableIntStateOf(0) }
    var showOutline by rememberSaveable { mutableStateOf(true) }
    var done by remember(ch.ch, resetKey) { mutableIntStateOf(0) }
    var mistakes by remember(ch.ch, resetKey) { mutableIntStateOf(0) }

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ch.ch, style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                PinyinText(ch.pinyin)
                if (ch.hanViet.isNotBlank()) Text("Hán Việt: ${ch.hanViet.uppercase()}", style = MaterialTheme.typography.labelMedium, color = cs.tertiary)
                Text("${data.strokes.size} nét · ${ch.meaningVi}", style = MaterialTheme.typography.bodySmall, maxLines = 2)
            }
            SpeakButton(ch.ch)
        }
    }

    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        listOf("Xem thứ tự nét", "Tự viết").forEachIndexed { i, label ->
            SegmentedButton(
                selected = mode == i,
                onClick = { mode = i; resetKey++; playKey++ },
                shape = SegmentedButtonDefaults.itemShape(i, 2),
            ) { Text(label) }
        }
    }

    SectionCard(container = cs.surfaceContainerLowest) {
        if (mode == 0) {
            StrokeAnimation(data, playKey, inkColor = cs.onSurface, outlineColor = cs.outlineVariant.copy(alpha = 0.5f), gridColor = cs.primary.copy(alpha = 0.25f))
        } else {
            StrokeQuiz(
                data, resetKey, showOutline,
                inkColor = cs.onSurface,
                outlineColor = cs.outlineVariant.copy(alpha = 0.35f),
                hintColor = cs.primary.copy(alpha = 0.6f),
                userColor = cs.primary.copy(alpha = 0.8f),
                gridColor = cs.primary.copy(alpha = 0.25f),
                onProgress = { d, m -> done = d; mistakes = m },
            )
        }
    }

    if (mode == 0) {
        OutlinedButton(onClick = { playKey++ }, modifier = Modifier.fillMaxWidth()) { Text("Xem lại") }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (done >= data.strokes.size) "Hoàn thành! Sai $mistakes lần 🎉" else "Nét ${done + 1}/${data.strokes.size} · Sai $mistakes",
                style = MaterialTheme.typography.titleSmall,
                color = if (done >= data.strokes.size) cs.secondary else cs.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text("Hiện mẫu", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.width(4.dp))
            Switch(checked = showOutline, onCheckedChange = { showOutline = it })
        }
        OutlinedButton(onClick = { resetKey++ }, modifier = Modifier.fillMaxWidth()) { Text("Viết lại") }
        Text(
            "Viết từng nét theo đúng thứ tự: ngang trước sổ sau, trên trước dưới sau, trái trước phải sau. Sai 3 lần, nét đúng sẽ được gợi ý.",
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(8.dp))
}
