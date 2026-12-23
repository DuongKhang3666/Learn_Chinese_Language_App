package vn.hoctiengtrung.ui.dict

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hoctiengtrung.data.GROUP_LIMIT
import vn.hoctiengtrung.data.GroupBy
import vn.hoctiengtrung.data.Repository
import vn.hoctiengtrung.data.TopicStat
import vn.hoctiengtrung.data.WORD_CLASSES
import vn.hoctiengtrung.data.WordFilter
import vn.hoctiengtrung.data.WordGroup
import vn.hoctiengtrung.data.classLabel
import vn.hoctiengtrung.data.content.WordBrief
import vn.hoctiengtrung.data.groupOptions
import vn.hoctiengtrung.data.groupWords
import vn.hoctiengtrung.data.narrow
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.Chevron
import vn.hoctiengtrung.ui.components.EmptyState
import vn.hoctiengtrung.ui.components.IconCircle
import vn.hoctiengtrung.ui.components.LevelBadge
import vn.hoctiengtrung.ui.components.LinearProgressIndicator
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.Pic
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.SectionTitle
import vn.hoctiengtrung.ui.theme.extraColors

// Bản web: web/src/screens/Browse.tsx (giữ 1:1).

/** 5562 → "5.562". */
internal fun count(n: Int): String = "%,d".format(java.util.Locale.ROOT, n).replace(',', '.')

/** Lọc theo việc đã học hay chưa. */
private val STATUS = listOf("Mọi từ", "Chưa học", "Đã học")

/** Giữ bộ lọc, nhóm đang mở và chỗ đang cuộn khi xem một từ rồi quay lại. */
class BrowseVM(private val repo: Repository, start: WordFilter) : ViewModel() {
    var filter by mutableStateOf(start); private set
    var status by mutableStateOf(0); private set
    private var chosen by mutableStateOf<GroupBy?>(null)
    var words by mutableStateOf<List<WordBrief>>(emptyList()); private set
    var topics by mutableStateOf<List<TopicStat>>(emptyList()); private set
    var learned by mutableStateOf<Set<String>>(emptySet()); private set
    /** Nhóm người dùng đã bấm đổi trạng thái so với mặc định, và số từ đang trải ra của nhóm dài. */
    val toggled = mutableStateMapOf<String, Boolean>()
    val shown = mutableStateMapOf<String, Int>()
    val list = LazyListState()

    val by: GroupBy get() = groupOptions(filter).let { o -> chosen?.takeIf { it in o } ?: o.first() }

    suspend fun refresh() {
        learned = repo.learnedWordKeys()
        if (topics.isEmpty()) topics = repo.topics()
        words = repo.wordBriefs()
    }

    fun isLearned(w: WordBrief) = repo.wordKey(w.simplified) in learned
    fun matching(f: WordFilter) = words.filter { f.matches(it) && (status == 0 || isLearned(it) == (status == 2)) }
    fun topicName(id: Int) = topics.firstOrNull { it.id == id }?.name ?: "Chủ đề"

    fun title(f: WordFilter = filter) = listOfNotNull(
        levelName(f.level).takeIf { f.level > 0 }, classLabel(f.cls).takeIf { f.cls.isNotEmpty() }, topicName(f.topic).takeIf { f.topic > 0 },
    ).joinToString(" · ").ifEmpty { "Kho từ vựng" }

    private fun reset() { toggled.clear(); shown.clear(); list.requestScrollToItem(0) }
    fun set(f: WordFilter) { filter = f; reset() }
    fun choose(s: Int) { status = s; reset() }
    fun group(b: GroupBy) { chosen = b; reset() }
}

/** Từ vựng theo bộ lọc cấp / từ loại / chủ đề, luôn chia nhóm; nhóm lớn mở thành màn riêng để chia nhỏ tiếp. */
@Composable
fun BrowseScreen(nav: Nav, start: WordFilter) {
    val repo = LocalContainer.current.repository
    val vm: BrowseVM = viewModel { BrowseVM(repo, start) }
    LaunchedEffect(Unit) { vm.refresh() }
    val f = vm.filter
    val by = vm.by
    val words = remember(f, vm.status, vm.words, vm.learned) { vm.matching(f) }
    val groups = remember(words, by) { groupWords(words, by) }
    val autoOpen = words.size <= GROUP_LIMIT || groups.size == 1

    Scaffold(topBar = { BackTopBar(vm.title(), onBack = { nav.back() }) }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), vm.list, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (vm.words.isEmpty()) return@LazyColumn
            item(key = "filters") { Filters(vm, words) }
            if (words.isEmpty()) item(key = "none") {
                EmptyState("Không có từ nào", if (vm.status == 2) "Bạn chưa học từ nào trong phần này." else "Thử bỏ bớt một bộ lọc.")
            }
            items(groups, key = { "${it.by}${it.key}" }) { g ->
                val drill = by != GroupBy.LETTER && g.words.size > GROUP_LIMIT && groups.size > 1
                val open = !drill && (autoOpen != (vm.toggled[g.key] == true))
                GroupCard(vm, g, open, drill, onHead = {
                    if (drill) nav.push(Routes.words(f.narrow(g))) else vm.toggled[g.key] = vm.toggled[g.key] != true
                }) { nav.go(Routes.word(it.simplified)) }
            }
        }
    }
}

@Composable
private fun Filters(vm: BrowseVM, words: List<WordBrief>) {
    val f = vm.filter
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Chỉ liệt kê lựa chọn còn từ với các bộ lọc khác đang bật.
            FilterMenu("Mọi cấp", f.level, { l -> levelName(l) }, 0, { groupWords(vm.matching(f.copy(level = 0)), GroupBy.LEVEL).map { it.key.toInt() to it.words.size } }) { vm.set(f.copy(level = it)) }
            FilterMenu("Mọi từ loại", f.cls, ::classLabel, "", { groupWords(vm.matching(f.copy(cls = "")), GroupBy.CLASS).map { it.key to it.words.size } }) { vm.set(f.copy(cls = it)) }
            FilterMenu("Mọi chủ đề", f.topic, vm::topicName, 0, { groupWords(vm.matching(f.copy(topic = 0)), GroupBy.TOPIC).map { it.key.toInt() to it.words.size } }) { vm.set(f.copy(topic = it)) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            STATUS.forEachIndexed { i, s -> FilterChip(selected = vm.status == i, onClick = { vm.choose(i) }, label = { Text(s) }) }
        }
        val options = groupOptions(f)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${count(words.size)} từ" + if (vm.status == 0) ", đã học ${count(words.count(vm::isLearned))}" else "",
                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (options.size > 1) Menu("Nhóm: ${vm.by.label}", options.map { it to it.label }, vm.by) { vm.group(it) }
        }
    }
}

/** Chip mở danh sách lựa chọn; đang lọc thì tô màu. */
@Composable
private fun <T> FilterMenu(all: String, value: T, name: (T) -> String, none: T, options: () -> List<Pair<T, Int>>, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = value != none, onClick = { open = true },
            label = { Text(if (value == none) all else name(value)) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
        )
        DropdownMenu(open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 420.dp)) {
            val list = remember { options() }
            (listOf(none to -1) + list).forEach { (v, n) ->
                DropdownMenuItem(
                    text = { Text(if (n < 0) all else name(v)) },
                    trailingIcon = {
                        if (v == value) Icon(Icons.Filled.Check, contentDescription = "Đang chọn", tint = MaterialTheme.colorScheme.primary)
                        else if (n >= 0) Text(count(n), style = MaterialTheme.typography.bodySmall)
                    },
                    onClick = { open = false; onPick(v) },
                )
            }
        }
    }
}

@Composable
private fun <T> Menu(label: String, options: List<Pair<T, String>>, value: T, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) { Text(label); Icon(Icons.Filled.ArrowDropDown, contentDescription = null) }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            options.forEach { (v, s) ->
                DropdownMenuItem(text = { Text(s) }, trailingIcon = { if (v == value) Icon(Icons.Filled.Check, contentDescription = "Đang chọn") }, onClick = { open = false; onPick(v) })
            }
        }
    }
}

@Composable
private fun GroupCard(vm: BrowseVM, g: WordGroup, open: Boolean, drill: Boolean, onHead: () -> Unit, onWord: (WordBrief) -> Unit) {
    val name = when (g.by) {
        GroupBy.LEVEL -> levelName(g.key.toInt())
        GroupBy.CLASS -> classLabel(g.key)
        GroupBy.TOPIC -> vm.topicName(g.key.toInt())
        GroupBy.LETTER -> g.key
    }
    SectionCard(padding = PaddingValues(0.dp)) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onHead).heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (g.by == GroupBy.TOPIC) { Pic(topicIcon(g.key.toInt()), 32.dp); Spacer(Modifier.width(12.dp)) }
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${count(g.words.size)} từ" + if (vm.status == 0) g.words.count(vm::isLearned).let { if (it > 0) ", đã học ${count(it)}" else "" } else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (drill) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Chia nhỏ tiếp", tint = MaterialTheme.colorScheme.onSurfaceVariant) else Chevron(open)
        }
        AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column {
                val n = vm.shown[g.key] ?: GROUP_LIMIT
                g.words.take(n).forEach { w ->
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    WordRow(
                        w.simplified, w.pinyin, w.meaningVi, onClick = { onWord(w) },
                        level = w.level.takeIf { vm.filter.level == 0 && g.by != GroupBy.LEVEL },
                        cls = if (vm.filter.cls.isEmpty() && g.by != GroupBy.CLASS) classLabel(w.pos) else "",
                        learned = vm.isLearned(w),
                    )
                }
                if (g.words.size > n) TextButton(onClick = { vm.shown[g.key] = n + GROUP_LIMIT }, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                    Text("Xem thêm (còn ${count(g.words.size - n)} từ)")
                }
            }
        }
    }
}

/** Một dòng từ, dùng cho cả kết quả tra lẫn kho từ vựng. */
@Composable
internal fun WordRow(hanzi: String, pinyin: String, meaning: String, onClick: () -> Unit, level: Int? = null, cls: String = "", learned: Boolean = false) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(hanzi, style = MaterialTheme.typography.titleLarge, modifier = Modifier.widthIn(min = 84.dp, max = 148.dp).padding(end = 12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PinyinText(pinyin, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false))
                level?.let { LevelBadge(it) }
            }
            Text(meaning, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            if (cls.isNotEmpty()) Text(cls, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (learned) Icon(Icons.Filled.Check, contentDescription = "Đã học", tint = extraColors.ok)
    }
}

/** Mục lục hiện ở Tra từ khi chưa gõ gì: chọn cấp, chủ đề hoặc từ loại. */
@Composable
internal fun Catalog(nav: Nav, words: List<WordBrief>, isLearned: (WordBrief) -> Boolean) {
    Column(Modifier.padding(16.dp, 4.dp, 16.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Theo cấp HSK")
        remember(words) { groupWords(words, GroupBy.LEVEL) }.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { g ->
                    val done = remember(g, isLearned) { g.words.count(isLearned) }
                    SectionCard(Modifier.weight(1f), onClick = { nav.go(Routes.words(WordFilter(level = g.key.toInt()))) }, padding = PaddingValues(10.dp)) {
                        Text(levelName(g.key.toInt()), style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text("${count(g.words.size)} từ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        LinearProgressIndicator({ done.toFloat() / g.words.size }, Modifier.fillMaxWidth().padding(top = 6.dp))
                    }
                }
            }
        }
        SectionTitle("Theo chủ đề")
        SectionCard(onClick = { nav.go(Routes.TOPICS) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconCircle(Icons.AutoMirrored.Filled.Label, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("28 chủ đề", style = MaterialTheme.typography.titleMedium)
                    Text("Ăn uống, công việc, cảm xúc, du lịch…", style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SectionTitle("Theo từ loại")
        val total = remember(words) { groupWords(words, GroupBy.CLASS).associate { it.key to it.words.size } }
        WORD_CLASSES.chunked(2).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { c ->
                    SectionCard(Modifier.weight(1f).fillMaxHeight(), onClick = { nav.go(Routes.words(WordFilter(cls = c.code))) }, padding = PaddingValues(12.dp)) {
                        Text(c.label, style = MaterialTheme.typography.titleSmall)
                        Text(c.sample, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                        Text("${count(total[c.code] ?: 0)} từ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f).size(0.dp))
            }
        }
    }
}
