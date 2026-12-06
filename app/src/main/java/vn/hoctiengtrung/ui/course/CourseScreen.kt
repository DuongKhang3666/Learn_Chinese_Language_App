package vn.hoctiengtrung.ui.course

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import vn.hoctiengtrung.data.PathItem
import vn.hoctiengtrung.data.grammarFlag
import vn.hoctiengtrung.data.readingFlag
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.IconCircle
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.SectionCard

private val levelDescriptions = mapOf(
    1 to "Nhập môn · chào hỏi, số đếm, gia đình, đồ ăn",
    2 to "Sơ cấp · sinh hoạt hằng ngày, mua sắm, thời gian",
    3 to "Sơ cấp · học tập, công việc, đi lại",
    4 to "Trung cấp · trao đổi đa dạng chủ đề",
    5 to "Trung cấp · đọc báo, phim, diễn đạt quan điểm",
    6 to "Trung cao cấp · thảo luận chuyên sâu",
    7 to "Cao cấp (HSK 7–9) · học thuật, chuyên ngành",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CourseScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    var path by remember { mutableStateOf<List<PathItem>>(emptyList()) }
    var next by remember { mutableStateOf<PathItem?>(null) }
    val progress by remember { repo.lessonProgress() }.collectAsState(initial = emptyList())
    val flags by remember { repo.flags() }.collectAsState(initial = emptyMap())
    val done = remember(progress) { progress.associateBy { it.level to it.lesson } }
    var expanded by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) { path = repo.path() }
    LaunchedEffect(progress, flags) {
        next = repo.nextItem()
        if (expanded == null) expanded = next?.level ?: 1
    }
    val byLevel = remember(path) { path.groupBy { it.level } }
    val flagSet = flags.keys
    val vocabCount = path.count { it is PathItem.Vocab }
    val wordTotal = path.sumOf { (it as? PathItem.Vocab)?.wordCount ?: 0 }
    val grammarTotal = path.count { it is PathItem.Grammar }
    val readingTotal = path.count { it is PathItem.Reading }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Lộ trình học", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Chuẩn HSK 3.0 · $wordTotal từ · $vocabCount bài từ vựng · $grammarTotal bài ngữ pháp · $readingTotal bài đọc",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            SectionCard(onClick = { nav.go(Routes.PINYIN) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconCircle(Icons.Filled.RecordVoiceOver, MaterialTheme.colorScheme.onTertiaryContainer, MaterialTheme.colorScheme.tertiaryContainer)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Nhập môn: Pinyin & thanh điệu", style = MaterialTheme.typography.titleMedium)
                        Text("Thanh mẫu, vận mẫu, 4 thanh, quy tắc biến điệu", style = MaterialTheme.typography.bodySmall)
                    }
                    if (flags.containsKey("pinyin_done")) Icon(Icons.Filled.Check, contentDescription = "Đã học", tint = MaterialTheme.colorScheme.secondary)
                }
            }
        }
        items(byLevel.keys.sorted(), key = { it }) { level ->
            val items = byLevel[level].orEmpty()
            val ls = items.filterIsInstance<PathItem.Vocab>()
            val gs = items.filterIsInstance<PathItem.Grammar>()
            val rs = items.filterIsInstance<PathItem.Reading>()
            val doneCount = ls.count { (level to it.lesson) in done }
            val open = expanded == level
            SectionCard(padding = PaddingValues(0.dp)) {
                Row(
                    Modifier.fillMaxWidth().clickable { expanded = if (open) -1 else level }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(levelName(level), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        Text(levelDescriptions[level].orEmpty(), style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { if (ls.isEmpty()) 0f else doneCount.toFloat() / ls.size },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "$doneCount/${ls.size} bài · ${ls.sumOf { it.wordCount }} từ · ${gs.count { grammarFlag(it.id) in flagSet }}/${gs.size} ngữ pháp · ${rs.count { readingFlag(it.id) in flagSet }}/${rs.size} bài đọc",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
                }
                AnimatedVisibility(open) {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items.forEach { item ->
                            val isDone = repo.isDone(item, done.keys, flagSet)
                            val isNext = item == next
                            when (item) {
                                is PathItem.Vocab -> LessonBubble("${item.lesson}", isDone, isNext, BubbleKind.VOCAB) { nav.go(Routes.item(item)) }
                                is PathItem.Grammar -> LessonBubble("语", isDone, isNext, BubbleKind.GRAMMAR) { nav.go(Routes.item(item)) }
                                is PathItem.Reading -> LessonBubble("读", isDone, isNext, BubbleKind.READING) { nav.go(Routes.item(item)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class BubbleKind { VOCAB, GRAMMAR, READING }

@Composable
private fun LessonBubble(label: String, done: Boolean, isNext: Boolean, kind: BubbleKind, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val bg = when {
        done -> cs.secondary
        isNext -> cs.primary
        kind == BubbleKind.GRAMMAR -> cs.tertiaryContainer
        kind == BubbleKind.READING -> cs.primaryContainer
        else -> cs.surfaceContainer
    }
    val fg = when {
        done -> cs.onSecondary
        isNext -> cs.onPrimary
        else -> cs.onSurface
    }
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(bg)
            .then(if (!done && !isNext) Modifier.border(1.dp, cs.outlineVariant, RoundedCornerShape(14.dp)) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (done) Icon(Icons.Filled.Check, contentDescription = "Bài $label đã học", tint = fg)
        else Text(
            label,
            color = when {
                isNext -> fg
                kind == BubbleKind.GRAMMAR -> cs.onTertiaryContainer
                kind == BubbleKind.READING -> cs.onPrimaryContainer
                else -> fg
            },
            style = MaterialTheme.typography.titleSmall,
        )
    }
}
