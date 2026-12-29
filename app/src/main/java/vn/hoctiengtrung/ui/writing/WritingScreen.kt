package vn.hoctiengtrung.ui.writing

import vn.hoctiengtrung.ui.components.FoldCard
import vn.hoctiengtrung.ui.components.FoldRow
import vn.hoctiengtrung.ui.components.Folds
import vn.hoctiengtrung.ui.components.rememberFolds
import vn.hoctiengtrung.ui.components.Reveal
import vn.hoctiengtrung.data.splitRound
import androidx.compose.material3.HorizontalDivider
import vn.hoctiengtrung.ui.components.AnswerMark
import vn.hoctiengtrung.ui.components.answerMotion
import vn.hoctiengtrung.ui.components.Segmented
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import vn.hoctiengtrung.ui.components.rowMotion
import vn.hoctiengtrung.ui.components.Chevron
import vn.hoctiengtrung.ui.components.PhaseContent
import vn.hoctiengtrung.ui.theme.extraColors
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import vn.hoctiengtrung.ui.components.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import vn.hoctiengtrung.ui.components.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.WritingChar
import vn.hoctiengtrung.data.content.CharEntity
import vn.hoctiengtrung.data.writingFlag
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.EmptyState
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.SpeakButton

/**
 * Luyện viết: không có chữ cụ thể thì hiện mục lục (theo bài HSK, số nét, từ đã học, đã luyện);
 * chọn một chữ thì sang phần xem thứ tự nét / tự viết.
 */
@Composable
fun WritingScreen(nav: Nav, initialText: String) {
    val repo = LocalContainer.current.repository
    var text by rememberSaveable { mutableStateOf(initialText) }
    var input by rememberSaveable { mutableStateOf(initialText) }
    var index by remember { mutableStateOf<List<WritingChar>?>(null) }
    var learned by remember { mutableStateOf<Set<String>>(emptySet()) }
    var units by remember { mutableStateOf<Map<Pair<Int, Int>, String>>(emptyMap()) }
    val flags by remember { repo.flags() }.collectAsState(initial = emptyMap())
    val practiced = remember(flags) {
        flags.filterKeys { it.startsWith("wr:") }.mapKeys { it.key.removePrefix("wr:") }
    }

    LaunchedEffect(Unit) {
        units = repo.lessons().associate { (it.level to it.lesson) to it.unit }
        learned = repo.learnedChars()
        index = repo.writingIndex()
    }

    // Mở từ mục lục: nút quay lại trở về mục lục thay vì thoát màn hình.
    val fromIndex = initialText.isBlank() && text.isNotBlank()
    val backToIndex = { text = ""; input = "" }
    BackHandler(enabled = fromIndex) { backToIndex() }
    val pick: (String) -> Unit = { ch -> input = ch; text = ch }
    // Mục lục nhớ thẻ đang mở và chỗ đang cuộn khi vào luyện một chữ rồi quay lại.
    val holder = rememberSaveableStateHolder()

    Scaffold(topBar = {
        BackTopBar(if (text.isBlank()) "Luyện viết" else "Luyện viết · $text", onBack = { if (fromIndex) backToIndex() else nav.back() })
    }) { padding ->
        PhaseContent(text) { t ->
            if (t.isBlank()) holder.SaveableStateProvider("index") {
                WritingIndex(
                    index = index, practiced = practiced, learned = learned, units = units,
                    input = input, onInput = { input = it }, onSubmit = { text = input },
                    onPick = pick, contentPadding = padding,
                )
            }
            else PracticePage(
                t, index, practiced, input, onInput = { input = it }, onSubmit = { text = input }, onPick = pick,
                onIndex = backToIndex, showIndexButton = initialText.isNotBlank(), modifier = Modifier.padding(padding),
            )
        }
    }
}

/** Luyện các chữ trong [text]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PracticePage(
    text: String, index: List<WritingChar>?, practiced: Map<String, Long>, input: String, onInput: (String) -> Unit, onSubmit: () -> Unit,
    onPick: (String) -> Unit, onIndex: () -> Unit, showIndexButton: Boolean, modifier: Modifier,
) {
    val repo = LocalContainer.current.repository
    var chars by remember { mutableStateOf<List<CharEntity>?>(null) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(text) { chars = repo.chars(text).filter { it.strokes.isNotBlank() } }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SearchRow(input, onInput, onSubmit)
        val list = chars ?: return@Column
        if (list.isEmpty()) {
            Text("Chưa có dữ liệu nét cho chữ này (chỉ hỗ trợ ~3.000 chữ trong HSK).", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onIndex, modifier = Modifier.fillMaxWidth()) { Text("Xem mục lục chữ") }
            return@Column
        }
        if (list.size > 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                list.forEachIndexed { i, c ->
                    FilterChip(selected = i == selected, onClick = { selected = i }, label = { Text(c.ch, style = MaterialTheme.typography.titleLarge) })
                }
            }
        }
        val ch = list[selected.coerceIn(0, list.size - 1)]
        CharPractice(ch, practicedAt = practiced[ch.ch])

        // Đang luyện theo mục lục: sang chữ kế tiếp trong lộ trình.
        if (list.size == 1 && index != null) {
            val i = index.indexOfFirst { it.ch == ch.ch }
            val next = index.getOrNull(i + 1)
            if (i >= 0 && next != null) {
                Button(onClick = { onPick(next.ch) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Chữ tiếp theo: ${next.ch} ›", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        if (showIndexButton) {
            OutlinedButton(onClick = onIndex, modifier = Modifier.fillMaxWidth()) { Text("Xem mục lục chữ") }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SearchRow(input: String, onInput: (String) -> Unit, onSubmit: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = input, onValueChange = onInput,
            modifier = Modifier.weight(1f), singleLine = true,
            placeholder = { Text("Nhập chữ Hán muốn luyện") },
            shape = RoundedCornerShape(14.dp),
        )
        Spacer(Modifier.width(8.dp))
        Button(onClick = onSubmit, enabled = input.isNotBlank()) { Text("Luyện") }
    }
}

// ------------------------------------------------------------------ mục lục

private val TABS = listOf("Theo bài HSK", "HSK viết tay", "Theo số nét", "Từ đã học", "Đã luyện")

private val STROKE_BUCKETS = listOf(1..3, 4..5, 6..7, 8..9, 10..11, 12..13, 14..99)

private fun bucketName(r: IntRange) = if (r.last >= 99) "Từ ${r.first} nét trở lên" else "${r.first}–${r.last} nét"

@Composable
private fun WritingIndex(
    index: List<WritingChar>?,
    practiced: Map<String, Long>,
    learned: Set<String>,
    units: Map<Pair<Int, Int>, String>,
    input: String,
    onInput: (String) -> Unit,
    onSubmit: () -> Unit,
    onPick: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val firstTodo = remember(index, practiced.size) { index?.firstOrNull { it.ch !in practiced } }
    val byLevel = remember(index) { index.orEmpty().groupBy { it.level }.toList().map { (level, chars) -> level to lessonParts(level, chars, units) } }
    // Mặc định mở cấp và chặng đang luyện dở (chữ đầu tiên chưa luyện).
    val folds = rememberFolds(index == null) {
        val c = firstTodo
        if (c == null) emptyList() else listOf("L${c.level}") + byLevel.first { it.first == c.level }.second.flatMap { listOf(it) + it.parts }.filter { c in it.chars }.map { it.key }
    }
    val learnedFolds = rememberFolds(index == null) { index.orEmpty().filter { it.ch in learned }.take(1).map { "K${it.level}" } }
    val doneFolds = rememberFolds { listOf("today", "earlier") }

    LazyColumn(
        Modifier.padding(contentPadding).fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SearchRow(input, onInput, onSubmit) }
        if (index == null) {
            item { Text("Đang tải danh sách chữ…", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            return@LazyColumn
        }
        item { Summary(index, practiced, firstTodo, onPick) }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TABS.forEachIndexed { i, t -> FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(t) }) }
            }
        }
        when (tab) {
            0 -> byLevel.forEach { (level, parts) ->
                val chars = parts.flatMap { it.chars }
                groupSection("L$level", levelName(level), "${chars.size} chữ mới, ${chars.distinctBy { it.lesson }.size} bài", chars, parts, practiced, folds, onPick)
            }
            1 -> byHandwriting(index, practiced, folds, onPick)
            2 -> byStrokes(index, practiced, folds, onPick)
            3 -> byLearned(index, practiced, learned, learnedFolds, onPick)
            else -> byPracticed(index, practiced, doneFolds, onPick)
        }
    }
}

@Composable
private fun Summary(index: List<WritingChar>, practiced: Map<String, Long>, next: WritingChar?, onPick: (String) -> Unit) {
    val done = index.count { it.ch in practiced }
    val cs = MaterialTheme.colorScheme
    SectionCard(container = cs.primaryContainer) {
        Text("Đã luyện $done / ${index.size} chữ", style = MaterialTheme.typography.titleMedium, color = cs.onPrimaryContainer)
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(progress = { done / index.size.coerceAtLeast(1).toFloat() }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Text(
            "Chữ được xếp theo lần đầu xuất hiện trong lộ trình HSK. Tự viết xong một chữ sẽ được đánh dấu ✓.",
            style = MaterialTheme.typography.bodySmall, color = cs.onPrimaryContainer,
        )
        if (next != null) {
            Spacer(Modifier.height(12.dp))
            Button(onClick = { onPick(next.ch) }, modifier = Modifier.fillMaxWidth()) {
                Text("Luyện tiếp: ${next.ch}  ·  ${levelName(next.level)} · Bài ${next.lesson}")
            }
        }
    }
}

/** Một phần nhỏ trong nhóm: vòng, chặng hoặc số nét. [byLesson]: chia tiếp theo bài. */
private class Part(val key: String, val title: String, val sub: String, val chars: List<WritingChar>, val parts: List<Part> = emptyList(), val byLesson: Boolean = false)

private fun lessonSpan(cs: List<WritingChar>) = if (cs.first().lesson == cs.last().lesson) "Bài ${cs.first().lesson}" else "Bài ${cs.first().lesson}–${cs.last().lesson}"

/** Chữ của một cấp theo chặng trên lộ trình; từ HSK 4 thì vòng rồi mới tới chặng. */
private fun lessonParts(level: Int, chars: List<WritingChar>, units: Map<Pair<Int, Int>, String>): List<Part> {
    fun unit(c: WritingChar) = units[c.level to c.lesson].orEmpty()
    return chars.groupBy { splitRound(unit(it))?.first ?: unit(it) }.map { (name, cs) ->
        val key = "L$level-$name"
        val inner = if (splitRound(unit(cs[0])) == null) emptyList() else cs.groupBy(::unit).map { (u, list) -> Part("$key-$u", splitRound(u)!!.second, lessonSpan(list), list) }
        Part(key, name, lessonSpan(cs), cs, inner, byLesson = inner.isEmpty())
    }
}

/** Thẻ của một cấp / nhóm số nét: bấm thì xổ ra các phần, mỗi phần xổ tiếp ra lưới chữ. */
private fun LazyListScope.groupSection(
    id: String, title: String, subtitle: String, chars: List<WritingChar>, parts: List<Part>, practiced: Map<String, Long>, folds: Folds, onPick: (String) -> Unit,
) {
    fun count(cs: List<WritingChar>) = cs.count { it.ch in practiced }
    // Mở nhóm là thấy chữ ngay: mở luôn phần đầu tiên chưa luyện hết (kể cả phần con của nó), trừ khi đã có phần đang mở.
    fun first(ps: List<Part>): List<String> {
        if (ps.isEmpty() || ps.any { it.key in folds }) return emptyList()
        val p = ps.firstOrNull { count(it.chars) < it.chars.size } ?: ps[0]
        return listOf(p.key) + first(p.parts)
    }
    item(key = id) {
        val cs = MaterialTheme.colorScheme
        val done = count(chars)
        SectionCard(rowMotion(), padding = PaddingValues(0.dp)) {
            Column(Modifier.fillMaxWidth().clickable { folds.toggle(id, first(parts)) }.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleLarge, color = cs.primary)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    Chevron(id in folds)
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { done / chars.size.coerceAtLeast(1).toFloat() }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text("Đã luyện $done/${chars.size} chữ", style = MaterialTheme.typography.labelMedium)
            }
            Reveal(if (id in folds) Unit else null) { Column { parts.forEach { PartRow(it, practiced, folds, ::first, onPick) } } }
        }
    }
}

@Composable
private fun PartRow(p: Part, practiced: Map<String, Long>, folds: Folds, first: (List<Part>) -> List<String>, onPick: (String) -> Unit) {
    val n = p.chars.count { it.ch in practiced }
    val sub = listOf(p.sub, (if (n > 0) "đã luyện $n/" else "") + "${p.chars.size} chữ").filter { it.isNotEmpty() }.joinToString(", ").replaceFirstChar { it.uppercase() }
    HorizontalDivider()
    FoldRow(p.title, sub, p.key in folds, { folds.toggle(p.key, first(p.parts)) }, done = n == p.chars.size) {
        if (p.parts.isNotEmpty()) Column(Modifier.padding(start = 8.dp)) { p.parts.forEach { PartRow(it, practiced, folds, first, onPick) } }
        else Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!p.byLesson) CharGrid(p.chars, practiced, onPick)
            else p.chars.groupBy { it.lesson }.forEach { (lesson, list) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bài $lesson", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text("${list.count { it.ch in practiced }}/${list.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                CharGrid(list, practiced, onPick)
            }
        }
    }
}

/** Nhóm chữ gập riêng thành một thẻ (chữ đã học, đã luyện). */
private fun LazyListScope.charFold(id: String, title: String, chars: List<WritingChar>, practiced: Map<String, Long>, folds: Folds, onPick: (String) -> Unit) {
    item(key = id) {
        val done = chars.count { it.ch in practiced }
        FoldCard(title, "Đã luyện $done/${chars.size} chữ", id in folds, { folds.toggle(id) }, rowMotion(), done = done == chars.size, pad = true) { CharGrid(chars, practiced, onPick) }
    }
}

/** Bảng chữ viết tay của đề cương HSK mới, theo cấp. */
private fun LazyListScope.byHandwriting(
    index: List<WritingChar>, practiced: Map<String, Long>, folds: Folds, onPick: (String) -> Unit,
) {
    item {
        Text(
            "1.200 chữ đề cương HSK mới yêu cầu viết được bằng tay (từ cấp 2). Chữ còn lại chỉ cần đọc và gõ được.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    index.filter { it.writeLevel > 0 }.groupBy { it.writeLevel }.toSortedMap().forEach { (level, chars) ->
        val parts = STROKE_BUCKETS.map { r -> Part("W$level-${r.first}", bucketName(r), "", chars.filter { it.strokes in r }) }.filter { it.chars.isNotEmpty() }
        groupSection("W$level", levelName(level), "${chars.size} chữ viết tay", chars, parts, practiced, folds, onPick)
    }
}

private fun LazyListScope.byStrokes(
    index: List<WritingChar>, practiced: Map<String, Long>, folds: Folds, onPick: (String) -> Unit,
) {
    item {
        Text(
            "Chữ ít nét dễ viết hơn — nên bắt đầu từ nhóm đầu. Trong mỗi nhóm, chữ thông dụng (HSK thấp) đứng trước.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    STROKE_BUCKETS.forEach { range ->
        val chars = index.filter { it.strokes in range }
        if (chars.isEmpty()) return@forEach
        val key = "S${range.first}"
        val parts = chars.groupBy { it.strokes }.toSortedMap().map { (n, list) -> Part("$key-$n", "$n nét", "", list) }
        groupSection(key, bucketName(range), "${chars.size} chữ", chars, parts, practiced, folds, onPick)
    }
}

private fun LazyListScope.byLearned(index: List<WritingChar>, practiced: Map<String, Long>, learned: Set<String>, folds: Folds, onPick: (String) -> Unit) {
    val chars = index.filter { it.ch in learned }
    if (chars.isEmpty()) {
        item { EmptyState("Chưa có chữ nào", "Học xong bài từ vựng đầu tiên, các chữ trong bài sẽ xuất hiện ở đây để bạn luyện viết.") }
        return
    }
    item {
        Text(
            "${chars.size} chữ trong các từ bạn đã học. Chữ chưa có dấu ✓ là chữ chưa tự viết lần nào.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    chars.groupBy { it.level }.forEach { (level, list) -> charFold("K$level", levelName(level), list, practiced, folds, onPick) }
}

private fun LazyListScope.byPracticed(index: List<WritingChar>, practiced: Map<String, Long>, folds: Folds, onPick: (String) -> Unit) {
    val byCh = index.associateBy { it.ch }
    val list = practiced.entries.sortedByDescending { it.value }.mapNotNull { byCh[it.key] }
    if (list.isEmpty()) {
        item { EmptyState("Chưa luyện chữ nào", "Chọn một chữ, bấm \"Tự viết\" và viết hết các nét — chữ đó sẽ được lưu ở đây.") }
        return
    }
    val startOfToday = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    val (today, earlier) = list.partition { (practiced[it.ch] ?: 0) >= startOfToday }
    if (today.isNotEmpty()) charFold("today", "Hôm nay", today, practiced, folds, onPick)
    if (earlier.isNotEmpty()) charFold("earlier", "Trước đó, mới nhất đứng trước", earlier, practiced, folds, onPick)
}

/** Lưới ô chữ: chữ + pinyin, ô đã luyện tô màu và có dấu ✓. */
@Composable
private fun CharGrid(chars: List<WritingChar>, practiced: Map<String, Long>, onPick: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cols = (maxWidth / 68.dp).toInt().coerceAtLeast(4)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            chars.chunked(cols).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { c -> CharTile(c, c.ch in practiced, Modifier.weight(1f)) { onPick(c.ch) } }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun CharTile(c: WritingChar, done: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.aspectRatio(0.9f),
        shape = RoundedCornerShape(12.dp),
        color = if (done) extraColors.okContainer else cs.surfaceContainerLow,
        contentColor = if (done) extraColors.onOkContainer else cs.onSurface,
    ) {
        Column(
            Modifier.clickable(onClick = onClick).padding(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Text(c.ch, style = MaterialTheme.typography.headlineSmall)
                if (done) Icon(Icons.Filled.CheckCircle, contentDescription = "Đã luyện", tint = extraColors.ok, modifier = Modifier.padding(start = 1.dp).width(12.dp))
            }
            PinyinText(
                c.pinyin.substringBefore(',').substringBefore(' ').trim(),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

// ------------------------------------------------------------------ luyện một chữ

@Composable
private fun CharPractice(ch: CharEntity, practicedAt: Long?) {
    val data = remember(ch.ch) { StrokeData.parse(ch.strokes) } ?: return
    val repo = LocalContainer.current.repository
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    var mode by rememberSaveable(ch.ch) { mutableIntStateOf(0) }
    var playKey by remember(ch.ch) { mutableIntStateOf(0) }
    var resetKey by remember(ch.ch) { mutableIntStateOf(0) }
    var showOutline by rememberSaveable { mutableStateOf(true) }
    var done by remember(ch.ch, resetKey) { mutableIntStateOf(0) }
    var mistakes by remember(ch.ch, resetKey) { mutableIntStateOf(0) }
    val finished = data.strokes.isNotEmpty() && done >= data.strokes.size

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ch.ch, style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                PinyinText(ch.pinyin)
                if (ch.hanViet.isNotBlank()) Text("Hán Việt: ${ch.hanViet.uppercase()}", style = MaterialTheme.typography.labelMedium, color = cs.tertiary)
                Text("${data.strokes.size} nét · ${ch.meaningVi}", style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (practicedAt != null) Text("✓ Đã tự viết chữ này", style = MaterialTheme.typography.labelMedium, color = extraColors.ok)
            }
            SpeakButton(ch.ch)
        }
    }

    Segmented(listOf("Xem thứ tự nét", "Tự viết"), mode) { mode = it; resetKey++; playKey++ }

    SectionCard(Modifier.answerMotion(if (mode == 1 && finished) AnswerMark.CORRECT else AnswerMark.NONE), container = cs.surfaceContainerLowest) {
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
                onProgress = { d, m ->
                    done = d; mistakes = m
                    if (d >= data.strokes.size) scope.launch { repo.setFlag(writingFlag(ch.ch)) }
                },
            )
        }
    }

    if (mode == 0) {
        OutlinedButton(onClick = { playKey++ }, modifier = Modifier.fillMaxWidth()) { Text("Xem lại") }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (finished) "Hoàn thành! Sai $mistakes lần" else "Nét ${done + 1}/${data.strokes.size} · Sai $mistakes",
                style = MaterialTheme.typography.titleSmall,
                color = if (finished) extraColors.ok else cs.onSurface,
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
            textAlign = TextAlign.Start,
        )
    }
}
