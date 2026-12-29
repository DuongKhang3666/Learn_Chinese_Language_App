package vn.hoctiengtrung.ui.dict

import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.coroutineScope
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.data.confuse
import vn.hoctiengtrung.data.content.ExtraEntity
import vn.hoctiengtrung.data.content.WordBrief
import vn.hoctiengtrung.data.classLabel
import vn.hoctiengtrung.data.WORD_CLASSES
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.ScrollState
import vn.hoctiengtrung.data.Repository
import kotlinx.coroutines.Job
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.ViewModel
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import vn.hoctiengtrung.ui.components.PhaseContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import vn.hoctiengtrung.ui.components.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.SearchHit
import vn.hoctiengtrung.data.StudyItem
import vn.hoctiengtrung.data.content.CharEntity
import vn.hoctiengtrung.data.content.DictEntity
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.EmptyState
import vn.hoctiengtrung.ui.components.LevelBadge
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.SectionTitle
import vn.hoctiengtrung.ui.components.SpeakButton
import vn.hoctiengtrung.ui.components.WordDetails

/** Mỗi lần hiện thêm chừng này kết quả. */
private const val PAGE = 20

/** Giữ từ khoá, kết quả và chỗ đang cuộn khi mở một từ rồi quay lại. */
class DictVM(private val repo: Repository) : ViewModel() {
    var query by mutableStateOf(""); private set
    var results by mutableStateOf<List<SearchHit>>(emptyList()); private set
    /** Đã có kết quả của ít nhất một lần tra kể từ lúc ô tìm trống. */
    var searched by mutableStateOf(false); private set
    /** Chỉ bật khi tra lâu hơn 300ms, để biểu tượng không nháy theo từng phím gõ. */
    var slow by mutableStateOf(false); private set
    val list = LazyListState()
    val home = ScrollState(0)
    private var job: Job? = null

    /** Lọc kết quả: cấp (0 = ngoài đề cương) và từ loại; null = tất cả. Gõ tiếp vẫn giữ, trừ khi kết quả mới không còn loại đó. */
    var level by mutableStateOf<Int?>(null); private set
    var cls by mutableStateOf<String?>(null); private set
    /** Số dòng đang hiện, bấm "Xem thêm" thì tăng. */
    var limit by mutableIntStateOf(PAGE)

    val levels by derivedStateOf { results.groupingBy { it.level ?: 0 }.eachCount().toList().sortedBy { (l, _) -> if (l == 0) 99 else l } }
    private val atLevel by derivedStateOf { level?.takeIf { l -> levels.any { it.first == l } }.let { l -> if (l == null) results else results.filter { (it.level ?: 0) == l } } }
    val classes by derivedStateOf { WORD_CLASSES.map { c -> c to atLevel.count { c.code in it.pos.split(',') } }.filter { it.second > 0 } }
    val filtered by derivedStateOf { cls?.takeIf { c -> classes.any { it.first.code == c } }.let { c -> if (c == null) atLevel else atLevel.filter { c in it.pos.split(',') } } }

    fun pickLevel(l: Int?) { level = l; top() }
    fun pickClass(c: String?) { cls = c; top() }
    private fun top() { limit = PAGE; list.requestScrollToItem(0) }

    /** Kho từ vựng cho mục lục lúc chưa gõ gì. */
    var words by mutableStateOf<List<WordBrief>>(emptyList()); private set
    var learned by mutableStateOf<Set<String>>(emptySet()); private set
    /** Lần mở đầu sau khi cập nhật app phải chép lại dữ liệu, mất vài giây: báo đang tải. */
    var loading by mutableStateOf(false); private set
    suspend fun refresh() = coroutineScope {
        val timer = launch { delay(300); loading = words.isEmpty() }
        try { learned = repo.learnedWordKeys(); words = repo.wordBriefs() } finally { timer.cancel(); loading = false }
    }
    fun isLearned(w: WordBrief) = repo.wordKey(w.simplified) in learned

    fun type(q: String) {
        query = q
        job?.cancel()
        slow = false
        if (q.isBlank()) { results = emptyList(); searched = false; level = null; cls = null; return }
        job = viewModelScope.launch {
            delay(250)
            val timer = launch { delay(300); slow = true }
            results = repo.search(q)
            timer.cancel()
            slow = false
            searched = true
            top()
        }
    }
}

@Composable
fun DictScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    val vm: DictVM = viewModel { DictVM(repo) }
    LaunchedEffect(Unit) { vm.refresh() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text("Tra từ", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(16.dp, 8.dp))
        OutlinedTextField(
            value = vm.query,
            onValueChange = vm::type,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text("Chữ Hán, pinyin hoặc tiếng Việt", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = {
                if (vm.slow || vm.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Icon(Icons.Filled.Search, contentDescription = null)
            },
            trailingIcon = {
                if (vm.query.isNotEmpty()) IconButton(onClick = { vm.type("") }) { Icon(Icons.Filled.Clear, contentDescription = "Xoá") }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        // Đang gõ thì giữ kết quả cũ cho tới khi có kết quả mới: danh sách không giật, không loé "Không tìm thấy".
        val stage = when {
            vm.query.isBlank() -> if (vm.words.isEmpty()) "wait" else "intro"
            !vm.searched -> "wait"
            vm.results.isEmpty() -> "none"
            else -> "list"
        }
        PhaseContent(stage, Modifier.fillMaxSize()) {
            when (it) {
                "intro" -> Column(Modifier.fillMaxSize().verticalScroll(vm.home)) {
                    Catalog(nav, vm.words, remember(vm.learned) { vm::isLearned })
                    Text(
                        "Gõ ở trên để tra cả từ điển hơn 120.000 mục từ, bằng chữ Hán, pinyin hoặc tiếng Việt, có dấu hay không dấu đều được.",
                        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                "none" -> EmptyState("Không tìm thấy", "Thử gõ pinyin không dấu, ví dụ \"xuexi\" cho 学习.")
                "list" -> LazyColumn(Modifier.fillMaxSize(), vm.list) {
                    if (vm.results.size > 8) item(key = "filters") { ResultFilters(vm) }
                    items(vm.filtered.take(vm.limit), key = { h -> h.hanzi + "#" + (h.dictId ?: 0) }) { hit ->
                        WordRow(hit.hanzi, hit.pinyin, hit.meaning, onClick = { nav.go(Routes.word(hit.hanzi)) }, level = hit.level, cls = classLabel(hit.pos))
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    }
                    if (vm.filtered.size > vm.limit) item(key = "more") {
                        TextButton(onClick = { vm.limit += PAGE }, modifier = Modifier.fillMaxWidth().padding(8.dp)) { Text("Xem thêm (còn ${vm.filtered.size - vm.limit})") }
                    }
                }
            }
        }
    }
}

/** Chip lọc kết quả theo cấp và từ loại, chỉ gồm loại có trong kết quả. */
@Composable
private fun ResultFilters(vm: DictVM) {
    Column(Modifier.padding(vertical = 4.dp)) {
        val level = vm.level?.takeIf { l -> vm.levels.any { it.first == l } }
        if (vm.levels.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = level == null, onClick = { vm.pickLevel(null) }, label = { Text("Mọi cấp") })
            vm.levels.forEach { (l, n) -> FilterChip(selected = level == l, onClick = { vm.pickLevel(if (level == l) null else l) }, label = { Text("${if (l == 0) "Từ điển" else levelName(l)} ($n)") }) }
        }
        val cls = vm.cls?.takeIf { c -> vm.classes.any { it.first.code == c } }
        if (vm.classes.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = cls == null, onClick = { vm.pickClass(null) }, label = { Text("Mọi từ loại") })
            vm.classes.forEach { (c, n) -> FilterChip(selected = cls == c.code, onClick = { vm.pickClass(if (cls == c.code) null else c.code) }, label = { Text("${c.label} ($n)") }) }
        }
    }
}

/** Chi tiết một từ: nghĩa, ví dụ, từng chữ, thêm vào ôn tập. */
@Composable
fun WordScreen(nav: Nav, hanzi: String) {
    val container = LocalContainer.current
    val repo = container.repository
    val scope = rememberCoroutineScope()
    var item by remember { mutableStateOf<StudyItem?>(null) }
    var pos by remember { mutableStateOf("") }
    var dictEntries by remember { mutableStateOf<List<DictEntity>>(emptyList()) }
    var chars by remember { mutableStateOf<List<CharEntity>>(emptyList()) }
    var inReview by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var confusing by remember { mutableStateOf<List<ExtraEntity>>(emptyList()) }

    LaunchedEffect(hanzi) {
        confusing = repo.confusing(hanzi)
        val w = repo.wordBySimplified(hanzi)
        pos = w?.pos.orEmpty()
        dictEntries = repo.dictExact(hanzi)
        item = if (w != null) repo.item(repo.wordKey(hanzi)) else null
        chars = repo.chars(hanzi)
        inReview = repo.isInReview(repo.wordKey(hanzi))
        loaded = true
    }

    Scaffold(topBar = { BackTopBar(hanzi, onBack = { nav.back() }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!loaded) return@Column
            val it = item
            if (it != null) {
                SectionCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(classLabel(pos), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LevelBadge(it.level)
                    }
                    WordDetails(it, Modifier.fillMaxWidth(), onWrite = { t -> nav.go(Routes.writing(t)) })
                }
                confusing.forEach { e ->
                    SectionCard(onClick = { nav.go(Routes.confuse(e.id)) }, container = MaterialTheme.colorScheme.tertiaryContainer) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Dễ nhầm với ${e.sub.split(' ').filter { it != hanzi }.joinToString("、")}", style = MaterialTheme.typography.titleMedium)
                                Text(remember(e) { e.confuse().tip }, style = MaterialTheme.typography.bodySmall)
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        }
                    }
                }
                PhaseContent(inReview) { added -> if (added) {
                    OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Check, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Đã có trong lịch ôn tập")
                    }
                } else {
                    Button(onClick = { scope.launch { repo.addToReview(it.key); inReview = true } }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Thêm vào ôn tập")
                    }
                } }
            } else {
                SectionCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(hanzi, style = vn.hoctiengtrung.ui.theme.HanziDisplay)
                        SpeakButton(hanzi)
                    }
                }
                Button(onClick = { nav.go(Routes.addWord(hanzi)) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Thêm vào Từ của tôi")
                }
            }
            if (dictEntries.isNotEmpty()) {
                SectionTitle("Từ điển")
                SectionCard {
                    dictEntries.forEachIndexed { i, d ->
                        if (i > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PinyinText(d.pinyin, style = MaterialTheme.typography.titleMedium)
                            if (d.traditional != d.simplified) Text("  · phồn thể ${d.traditional}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(d.meaningVi.replace("; ", "\n• ").let { s -> "• $s" }, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (chars.size > 1 || (chars.size == 1 && item == null)) {
                SectionTitle("Từng chữ")
            }
            if (chars.isNotEmpty()) {
                chars.forEach { ch ->
                    SectionCard(onClick = { nav.go(Routes.char(ch.ch)) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(ch.ch, style = MaterialTheme.typography.displaySmall, modifier = Modifier.width(72.dp))
                            Column(Modifier.weight(1f)) {
                                PinyinText(ch.pinyin, style = MaterialTheme.typography.titleSmall)
                                if (ch.hanViet.isNotBlank()) Text("Hán Việt: ${ch.hanViet.uppercase()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                                Text(ch.meaningVi, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
