package vn.hoctiengtrung.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.PASS
import vn.hoctiengtrung.data.content.ReadingEntity
import vn.hoctiengtrung.data.content.SentenceRow
import vn.hoctiengtrung.data.readingGroups
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.EmptyState
import vn.hoctiengtrung.ui.components.FoldGroup
import vn.hoctiengtrung.ui.components.FoldItem
import vn.hoctiengtrung.ui.components.LevelChips
import vn.hoctiengtrung.ui.components.LevelProgressCard
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.Pic
import vn.hoctiengtrung.ui.components.TtsWarning
import vn.hoctiengtrung.ui.components.foldGroups
import vn.hoctiengtrung.ui.components.rememberFold
import vn.hoctiengtrung.ui.components.rememberLevel
import vn.hoctiengtrung.ui.reading.parseReadingBody

// Nghe đoạn văn: nghe cả bài đọc khi chưa thấy chữ rồi trả lời. Bản web: screens/Listen.tsx (giữ 1:1).

private fun listenFlag(id: Int) = "nd:$id"

@Composable
fun ListenListScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    var all by remember { mutableStateOf<List<ReadingEntity>>(emptyList()) }
    val flags by remember { repo.flags() }.collectAsState(initial = null)
    LaunchedEffect(Unit) { all = repo.readingsAll() }
    val pick = rememberLevel()
    val level = pick.level
    val rows = remember(all, level) { all.filter { it.level == level } }
    val f = flags
    fun best(r: ReadingEntity) = f?.get(listenFlag(r.id))
    fun passed(r: ReadingEntity) = (best(r) ?: -1) >= PASS
    val next = if (f == null) null else rows.firstOrNull { !passed(it) }
    val open = rememberFold(level, if (rows.isEmpty() || f == null) null else next?.kind ?: "-")
    val groups = readingGroups(rows).map { (k, rs) ->
        FoldGroup(k.code, k.label, { Pic(k.icon, 40.dp) }, rs.size, rs.count(::passed), rs.map { r ->
            FoldItem(listenFlag(r.id), r.title, best(r)?.let { "Cao nhất $it%" } ?: "Chưa nghe", passed(r), "Đã đạt") { nav.go(Routes.listen(r.id)) }
        })
    }
    Scaffold(topBar = { BackTopBar("Nghe đoạn văn", onBack = { nav.back() }) }) { padding ->
        if (rows.isEmpty() || f == null) return@Scaffold
        val done = rows.count(::passed)
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { TtsWarning() }
            item { LevelChips(level) { pick.pick(it) } }
            item {
                LevelProgressCard(
                    "${levelName(level)}: đã đạt $done/${rows.size} bài", "Nghe cả đoạn khi chưa thấy chữ, trả lời câu hỏi, rồi nghe lại từng câu. Từ $PASS% là đạt.",
                    done, rows.size, next?.let { "Nghe bài tiếp theo" },
                ) { next?.let { nav.go(Routes.listen(it.id)) } }
            }
            foldGroups(level, groups, open)
        }
    }
}

/** Câu hỏi về cả đoạn (chỉ câu cuối mới hiện chữ), sau đó nghe riêng tối đa 4 câu của đoạn. */
private fun listenQuestions(r: ReadingEntity): List<SQuestion> {
    val whole = passageQuestions(r, SKind.PASSAGE_LISTEN)
    val lines = if (whole.isEmpty()) emptyList() else parseReadingBody(r.body).mapIndexed { i, p ->
        SentenceRow(-r.id * 100 - i, p.text, p.tokens.map { it.py }.filter { it.isNotEmpty() }.joinToString(" "), p.vi, "", "", "", "", r.level)
    }
    return whole.mapIndexed { i, q -> q.copy(hidden = i + 1 < whole.size) } + buildSentenceQuestions(lines, listOf(SKind.LISTEN), emptyList()).shuffled().take(4)
}

@Composable
fun ListenRunScreen(nav: Nav, id: Int) {
    val container = LocalContainer.current
    val repo = container.repository
    val scope = rememberCoroutineScope()
    var all by remember { mutableStateOf<List<ReadingEntity>?>(null) }
    LaunchedEffect(Unit) { all = repo.readingsAll() }
    DisposableEffect(Unit) { onDispose { container.speaker.stop() } }
    val list = all ?: return
    val r = list.firstOrNull { it.id == id }
    if (r == null) {
        Scaffold(topBar = { BackTopBar("Nghe đoạn văn", onBack = { nav.back() }) }) { EmptyState("Không có bài này", "Hãy chọn bài khác trong danh sách.", Modifier.padding(it)) }
        return
    }
    val rows = list.filter { it.level == r.level }
    val next = rows.getOrNull(rows.indexOf(r) + 1)
    DrillScreen<SQuestion>(
        nav, "listen$id", "Nghe đoạn văn",
        make = { listenQuestions(r) },
        view = { q, chosen, answer -> SentenceQuestionView(q, chosen >= 0, chosen, reveal = true, onAnswer = answer) },
        explain = { _, _ -> },
        review = { WrongItem(it) },
        onDone = { correct, total -> scope.launch { repo.saveSetScore(listenFlag(id), Math.round(correct * 100f / total)) } },
        next = next?.let { n -> NextSet("Bài tiếp theo") { nav.replace(Routes.listen(n.id)) } },
    )
}
