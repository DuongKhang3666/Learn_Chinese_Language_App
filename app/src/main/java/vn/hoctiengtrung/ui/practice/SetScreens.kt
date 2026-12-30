package vn.hoctiengtrung.ui.practice

import vn.hoctiengtrung.ui.components.FoldCard
import vn.hoctiengtrung.ui.components.rememberFolds
import vn.hoctiengtrung.data.topicFamily
import vn.hoctiengtrung.data.splitRound
import androidx.compose.ui.graphics.vector.ImageVector
import vn.hoctiengtrung.ui.components.pop
import vn.hoctiengtrung.ui.components.rememberJust
import vn.hoctiengtrung.ui.components.Tick
import vn.hoctiengtrung.ui.components.Swap
import vn.hoctiengtrung.ui.components.Segmented
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.GRAMMAR_ROUNDS_FROM
import vn.hoctiengtrung.data.MAX_SETS
import vn.hoctiengtrung.data.MAX_WORD_SETS
import vn.hoctiengtrung.data.PASS
import vn.hoctiengtrung.data.Repository
import vn.hoctiengtrung.data.SET_SIZE
import vn.hoctiengtrung.data.SetBy
import vn.hoctiengtrung.data.WORD_CLASSES
import vn.hoctiengtrung.data.content.SentenceRef
import vn.hoctiengtrung.data.content.SentenceRow
import vn.hoctiengtrung.data.groupRefs
import vn.hoctiengtrung.data.setByOptions
import vn.hoctiengtrung.data.setFlagKey
import vn.hoctiengtrung.data.splitSets
import vn.hoctiengtrung.data.toneGroupName
import vn.hoctiengtrung.data.toneItem
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.Button
import vn.hoctiengtrung.ui.components.Celebrate
import vn.hoctiengtrung.ui.components.ClickableRow
import vn.hoctiengtrung.ui.components.EmptyState
import vn.hoctiengtrung.ui.components.IconCircle
import vn.hoctiengtrung.ui.components.LevelChips
import vn.hoctiengtrung.ui.components.LinearProgressIndicator
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.MarkBox
import vn.hoctiengtrung.ui.components.OutlinedButton
import vn.hoctiengtrung.ui.components.Pic
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.SectionTitle
import vn.hoctiengtrung.ui.components.TtsWarning
import vn.hoctiengtrung.ui.components.countUp
import vn.hoctiengtrung.ui.components.rememberLevel
import vn.hoctiengtrung.ui.components.rememberPickPrefs
import vn.hoctiengtrung.ui.dict.topicIcon
import vn.hoctiengtrung.ui.quiz.VocabRunScreen
import vn.hoctiengtrung.ui.theme.extraColors

// Khung chung của Luyện câu, Viết câu, Nghe chép, Luyện nói, Luyện thanh điệu, Trắc nghiệm từ, Bài tập ngữ pháp: cấp HSK → nhóm câu → từng bài.
// Bản web: screens/SentenceSets.tsx (giữ 1:1).

private class Mode(val id: String, val name: String, val hint: String)
private class ToolInfo(val title: String, val intro: String, val modes: List<Mode>)

/** lc = Luyện câu, vc = Viết câu, nc = Nghe chép, ln = Luyện nói, td = Luyện thanh điệu, tv = Trắc nghiệm từ vựng, np = Bài tập ngữ pháp. */
private val TOOLS = mapOf(
    "lc" to ToolInfo(
        "Luyện câu", "Chọn cấp, dạng bài rồi chọn một nhóm câu. Mỗi bài khoảng 10 câu, app nhớ điểm cao nhất của từng bài.",
        listOf(
            Mode("mix", "Trộn các dạng", "Mỗi câu một dạng khác nhau."),
            Mode("ORDER", "Sắp xếp câu", "Xếp các từ thành câu đúng."),
            Mode("FILL", "Điền từ", "Chọn từ hợp với chỗ trống."),
            Mode("MEANING", "Đọc hiểu", "Đọc câu rồi chọn nghĩa đúng."),
            Mode("LISTEN", "Nghe hiểu", "Nghe câu rồi chọn nghĩa đúng."),
            Mode("LISTEN_FILL", "Nghe từ", "Nghe câu rồi chọn từ nghe thấy."),
        ),
    ),
    "vc" to ToolInfo(
        "Viết câu", "Chọn cấp, cách viết rồi chọn một nhóm câu. App chấm từng câu và nhớ điểm cao nhất của từng bài.",
        listOf(
            Mode("hint", "Dịch có gợi ý", "Có sẵn các từ của câu, chạm từng từ để ghép."),
            Mode("translate", "Dịch Việt → Trung", "Tự viết cả câu, chỉ được gợi ý một từ."),
            Mode("compose", "Đặt câu với từ", "Tự nghĩ một câu có dùng từ cho sẵn."),
        ),
    ),
    "nc" to ToolInfo(
        "Nghe chép", "Nghe câu tiếng Trung rồi viết lại đúng từng chữ. App đánh dấu chữ nào sai, chữ nào thiếu.",
        listOf(
            Mode("tiles", "Ghép từ", "Chạm các từ theo thứ tự nghe được, có vài từ thừa."),
            Mode("type", "Gõ cả câu", "Gõ bằng bàn phím tiếng Trung của máy. Gõ dấu câu hay không đều được."),
        ),
    ),
    "ln" to ToolInfo("Luyện nói", "Nghe câu mẫu, bấm micro và đọc to. App nhận giọng nói rồi chấm từng chữ, sau đó bạn có thể chấm riêng thanh điệu của từng từ.", emptyList()),
    "td" to ToolInfo("Luyện thanh điệu", "Đọc to từng từ, app đo cao độ giọng bạn rồi vẽ cạnh đường mẫu. Đọc sai thanh nào là thấy ngay, không cần mạng.", emptyList()),
    "tv" to ToolInfo(
        "Trắc nghiệm", "Mọi từ của từng cấp, chia thành các bài khoảng 10 từ. App nhớ điểm cao nhất của từng bài.",
        listOf(
            Mode("mix", "Trộn các dạng", "Mỗi từ một dạng khác nhau."),
            Mode("HANZI_TO_MEANING", "Chọn nghĩa", "Nhìn chữ Hán, chọn nghĩa đúng."),
            Mode("MEANING_TO_HANZI", "Chọn chữ Hán", "Đọc nghĩa, chọn chữ Hán đúng."),
            Mode("LISTEN_TO_HANZI", "Nghe chọn chữ", "Nghe từ, chọn chữ Hán đúng."),
            Mode("HANZI_TO_PINYIN", "Chọn cách đọc", "Nhìn chữ Hán, chọn pinyin đúng thanh điệu."),
        ),
    ),
    "np" to ToolInfo(
        "Bài tập ngữ pháp", "Câu luyện của mọi bài ngữ pháp trong cấp, xếp theo chặng trên lộ trình. App nhớ điểm cao nhất của từng bài.",
        listOf(
            Mode("mix", "Trộn các dạng", "Mỗi câu một dạng khác nhau."),
            Mode("FILL", "Điền từ", "Chọn từ đúng của mẫu câu cho chỗ trống."),
            Mode("ORDER", "Sắp xếp câu", "Xếp các từ thành câu đúng."),
            Mode("MEANING", "Đọc hiểu", "Đọc câu rồi chọn nghĩa đúng."),
            Mode("LISTEN", "Nghe hiểu", "Nghe câu rồi chọn nghĩa đúng."),
        ),
    ),
)

/** Câu (hoặc từ) của một cấp theo từng mục, và các cách chia nhóm. */
private suspend fun refsOf(repo: Repository, tool: String, level: Int) =
    when (tool) { "tv" -> repo.wordRefs(level); "td" -> repo.toneRefs(level); "np" -> repo.grammarRefs(level); else -> repo.sentenceRefs(level) }
private fun byOptions(tool: String, refs: List<SentenceRef>) = when (tool) {
    "np" -> listOf(SetBy.U)
    "td" -> listOf(SetBy.P) + setByOptions(refs).filter { it != SetBy.C }
    else -> setByOptions(refs)
}
private fun isWords(tool: String) = tool == "tv" || tool == "td"
private fun unitOf(tool: String) = if (isWords(tool)) "từ" else "câu"

private fun modeOf(tool: String, saved: String?) = TOOLS.getValue(tool).modes.let { ms -> ms.firstOrNull { it.id == saved } ?: ms.firstOrNull() }

private class GroupInfo(val by: SetBy, val key: String, val name: String, val sets: List<List<Int>>)

/** Các nhóm câu của một cấp, kèm tên và các bài. */
private suspend fun groupsOf(repo: Repository, tool: String, level: Int, by: SetBy): List<GroupInfo> {
    val topics = if (by == SetBy.T) repo.topics().associate { it.id.toString() to it.name } else emptyMap()
    val units = if (by == SetBy.U) repo.lessons().filter { it.level == level }.associate { it.unitNo.toString() to it.unit } else emptyMap()
    return groupRefs(refsOf(repo, tool, level), by).map { g ->
        val name = when (by) {
            SetBy.T -> topics[g.key]
            SetBy.U -> if (tool == "np" && level >= GRAMMAR_ROUNDS_FROM) "Vòng ${g.key}" else units[g.key]
            SetBy.C -> WORD_CLASSES.firstOrNull { it.code == g.key }?.label
            SetBy.P -> toneGroupName(g.key)
        }
        GroupInfo(by, g.key, name ?: g.key, splitSets(g.ids, if (isWords(tool)) MAX_WORD_SETS else MAX_SETS))
    }
}

@Composable
private fun GroupMark(by: SetBy, key: String) {
    if (by == SetBy.T) Pic(topicIcon(key.toInt()), 40.dp)
    else if (by == SetBy.P) ToneIcon(key)
    else MarkBox(if (by == SetBy.U) key else WORD_CLASSES.firstOrNull { it.code == key }?.sample.orEmpty().substringBefore(' ').take(2))
}

@Composable
private fun Arrow() = Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)

// ====================================================================== chọn cấp, dạng bài, nhóm câu

private fun passedText(passed: Int, sets: Int) = if (passed > 0) "Đạt $passed/$sets bài" else "$sets bài"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetHubScreen(nav: Nav, tool: String) {
    val info = TOOLS.getValue(tool)
    val repo = LocalContainer.current.repository
    val prefs = rememberPickPrefs()
    val pick = rememberLevel()
    val level = pick.level
    var mode by remember { mutableStateOf(modeOf(tool, prefs.getString("mode_$tool", null))) }
    var wantBy by rememberSaveable { mutableStateOf(if (tool == "td") SetBy.P else SetBy.T) }
    var options by remember { mutableStateOf(byOptions(tool, emptyList())) }
    val by = if (wantBy in options) wantBy else options.first()
    // Nhóm của lựa chọn trước còn hiện cho tới khi nhóm mới tính xong, danh sách không chớp trắng.
    var groups by remember { mutableStateOf<Pair<Int, List<GroupInfo>>?>(null) }
    LaunchedEffect(level, wantBy) {
        if (level == 0) return@LaunchedEffect
        val opts = byOptions(tool, refsOf(repo, tool, level))
        val list = groupsOf(repo, tool, level, if (wantBy in opts) wantBy else opts.first())
        options = opts
        groups = level to list
    }
    val flags by remember { repo.flags() }.collectAsState(initial = null)
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Scaffold(topBar = { BackTopBar(info.title, onBack = { nav.back() }) }) { padding ->
        // Có đủ danh sách rồi mới vẽ: quay lại từ một bài thì còn chỗ để cuộn về đúng dòng vừa bấm.
        if (level == 0 || groups == null || flags == null) return@Scaffold
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(info.intro, style = typo.bodyMedium, color = muted)
            if (tool == "nc" || tool == "tv") TtsWarning()
            LevelChips(level) { pick.pick(it) }
            if (info.modes.isNotEmpty()) SectionCard {
                Text(if (tool == "vc" || tool == "nc") "Cách làm" else "Dạng bài", style = typo.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    info.modes.forEach { m ->
                        FilterChip(selected = mode == m, onClick = { prefs.edit().putString("mode_$tool", m.id).apply(); mode = m }, label = { Text(m.name) })
                    }
                }
                Swap(info.modes.indexOf(mode), mode?.hint.orEmpty(), fade = true) { Text(it, style = typo.bodySmall, color = muted) }
            }
            SectionCard(padding = PaddingValues(vertical = 4.dp)) {
                QuickRow(Icons.Filled.Shuffle, "Làm nhanh 10 ${unitOf(tool)}", "Trộn mọi ${if (tool == "np") "bài ngữ pháp" else "chủ đề"} của ${levelName(level)}", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer) { nav.go(Routes.setRun(tool, level, "q", "mix", 1)) }
                HorizontalDivider()
                QuickRow(Icons.Filled.History, when (tool) { "np" -> "Ngữ pháp đã học"; "tv", "td" -> "Từ đã học"; else -> "Câu của từ đã học" }, if (tool == "np") "Câu của những bài đã xong trên lộ trình" else "Lấy từ những từ có trong ôn tập", MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiaryContainer) { nav.go(Routes.setRun(tool, 0, "q", "learned", 1)) }
            }
            SectionTitle("Bài theo nhóm, ${levelName(level)}")
            if (options.size > 1) Segmented(options.map { it.label }, options.indexOf(by)) { wantBy = options[it] }
            val done = flags
            if (done != null) groups?.let { got -> Swap(got.first * 10 + (got.second.firstOrNull()?.by?.ordinal ?: 0), got) { (lv, gs) ->
                val by1 = gs.firstOrNull()?.by
                fun passed(g: GroupInfo) = g.sets.indices.count { (done[setFlagKey(tool, lv, g.by, g.key, it + 1)] ?: -1) >= PASS }
                val row: @Composable (GroupInfo) -> Unit = { g ->
                    val n = passed(g)
                    ClickableRow({ nav.go(Routes.sets(tool, lv, g.by.name, g.key)) }) {
                        GroupMark(g.by, g.key)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(if (g.by == SetBy.U) splitRound(g.name)?.second ?: g.name else g.name, style = typo.titleMedium)
                            Text(passedText(n, g.sets.size), style = typo.bodySmall, color = muted)
                            if (n > 0) LinearProgressIndicator({ n.toFloat() / g.sets.size }, Modifier.fillMaxWidth().padding(top = 6.dp))
                        }
                        Tick("$tool$lv${g.by}${g.key}", n == g.sets.size, "Đã đạt hết")
                        if (n < g.sets.size) Arrow()
                    }
                }
                // Danh sách theo chủ đề, và theo chặng từ HSK 4, dài tới 28 dòng nên gom thành nhóm lớn.
                val families = gs.groupBy { if (it.by == SetBy.T) topicFamily(it.key.toInt()) else if (it.by == SetBy.P) (if (it.key.length == 1) "Một âm tiết" else "Bắt đầu bằng thanh ${it.key[0]}") else if (it.by == SetBy.U) splitRound(it.name)?.first.orEmpty() else "" }.toList()
                val folds = rememberFolds(lv, by1) { listOfNotNull((families.firstOrNull { (_, l) -> l.any { passed(it) < it.sets.size } } ?: families.firstOrNull())?.first) }
                if (families.size < 2) SectionCard(padding = PaddingValues(vertical = 4.dp)) {
                    gs.forEachIndexed { i, g -> if (i > 0) HorizontalDivider(); row(g) }
                } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    families.forEach { (name, l) ->
                        val n = l.sumOf(::passed)
                        val all = l.sumOf { it.sets.size }
                        val mark: (@Composable () -> Unit)? = if (by1 == SetBy.T) ({ GroupMark(SetBy.T, l[0].key) }) else if (by1 == SetBy.P) ({ ToneIcon(l[0].key.take(1)) }) else null
                        FoldCard(name, "${l.size} ${if (by1 == SetBy.T) "chủ đề" else if (by1 == SetBy.P) "nhóm" else "chặng"}, ${passedText(n, all).lowercase()}", name in folds, { folds.toggle(name) }, done = n == all, mark = mark) {
                            l.forEach { g -> HorizontalDivider(); Column(Modifier.padding(start = 8.dp)) { row(g) } }
                        }
                    }
                }
            } }
        }
    }
}

@Composable
private fun QuickRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, tint: androidx.compose.ui.graphics.Color, bg: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    ClickableRow(onClick) {
        IconCircle(icon, tint, bg)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Arrow()
    }
}

// ====================================================================== các bài của một nhóm

@Composable
fun SetListScreen(nav: Nav, tool: String, level: Int, by: String, key: String) {
    val info = TOOLS.getValue(tool)
    val repo = LocalContainer.current.repository
    val setBy = SetBy.valueOf(by)
    val prefs = rememberPickPrefs()
    val mode = modeOf(tool, prefs.getString("mode_$tool", null))
    var group by remember { mutableStateOf<GroupInfo?>(null) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { group = groupsOf(repo, tool, level, setBy).firstOrNull { it.key == key }; loaded = true }
    val flags by remember { repo.flags() }.collectAsState(initial = null)
    val f = flags
    val g = group
    val typo = MaterialTheme.typography
    val scores = if (g == null || f == null) emptyList() else g.sets.indices.map { (f[setFlagKey(tool, level, setBy, key, it + 1)] ?: -1).toInt() }
    // Bài nên làm: bài đầu tiên chưa đạt; đạt hết rồi thì bài điểm thấp nhất.
    val next = (scores.indexOfFirst { it < PASS }.takeIf { it >= 0 } ?: scores.indexOf(scores.minOrNull())) + 1
    Scaffold(
        topBar = { BackTopBar(g?.name ?: info.title, onBack = { nav.back() }) },
        bottomBar = { if (scores.isNotEmpty()) BottomButton("Làm bài $next") { nav.go(Routes.setRun(tool, level, by, key, next)) } },
    ) { padding ->
        if (loaded && g == null) EmptyState("Không có nhóm câu này", "Hãy chọn nhóm khác trong danh sách.", Modifier.padding(padding))
        if (g == null || scores.isEmpty()) return@Scaffold
        LazyVerticalGrid(
            GridCells.Adaptive(62.dp), Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SectionCard(Modifier.padding(bottom = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GroupMark(setBy, key)
                        Column(Modifier.weight(1f)) {
                            Text("${info.title}, ${levelName(level)}", style = typo.titleMedium)
                            Text((mode?.let { "${it.name}. " } ?: "") + "Đạt ${scores.count { it >= PASS }}/${scores.size} bài.", style = typo.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            itemsIndexed(scores) { i, s -> SetTile(setFlagKey(tool, level, setBy, key, i + 1), i + 1, "${g.sets[i].size} ${unitOf(tool)}", s, i + 1 == next) { nav.go(Routes.setRun(tool, level, by, key, i + 1)) } }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Từ $PASS% là đạt. Các bài đầu gặp trước trên lộ trình.", style = typo.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SetTile(id: String, no: Int, count: String, score: Int, next: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val x = extraColors
    val done = score >= PASS
    val just = rememberJust(id, done)
    Surface(
        Modifier.pop(just, from = 1f).clearAndSetSemantics { contentDescription = "Bài $no, $count" + if (score < 0) ", chưa làm" else ", cao nhất $score%" + if (done) ", đã đạt" else "" },
        RoundedCornerShape(14.dp),
        color = if (done) x.okContainer else if (next) cs.primaryContainer else cs.surfaceContainerLowest,
        contentColor = if (done) x.onOkContainer else if (next) cs.onPrimaryContainer else cs.onSurface,
        border = BorderStroke(1.5.dp, if (done) x.okContainer else if (next) cs.primary else cs.outlineVariant),
    ) {
        Box(Modifier.clickable(onClick = onClick).heightIn(min = 64.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$no", style = MaterialTheme.typography.titleMedium)
                Text(if (score < 0) count else "$score%", style = MaterialTheme.typography.labelSmall)
            }
            if (done) Icon(Icons.Filled.Check, contentDescription = null, tint = x.ok, modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(14.dp).pop(just))
        }
    }
}

// ====================================================================== làm bài

/** Phần chung của một lượt làm: lấy câu, lưu điểm, mở bài sau. */
class SetRun(
    val store: String, val title: String, val mode: String,
    val rows: suspend () -> List<SentenceRow>,
    val finish: (percent: Int) -> Unit,
    /** Nút sang bài sau, chỉ có khi nhóm còn bài. */
    val next: NextSet?,
)

/** [by] = "q": lượt làm nhanh, không lưu điểm; [level] = 0 thì lấy câu của từ đã học. */
@Composable
fun SetRunScreen(nav: Nav, tool: String, level: Int, by: String, key: String, no: Int) {
    val container = LocalContainer.current
    val repo = container.repository
    val scope = rememberCoroutineScope()
    val quick = by == "q"
    val prefs = rememberPickPrefs()
    val mode = remember { modeOf(tool, prefs.getString("mode_$tool", null))?.id.orEmpty() }
    DisposableEffect(Unit) { onDispose { container.speaker.stop() } }
    val sets by produceState(if (quick) emptyList<List<Int>>() else null) {
        if (!quick) value = groupsOf(repo, tool, level, SetBy.valueOf(by)).firstOrNull { it.key == key }?.sets.orEmpty()
    }
    val all = sets ?: return
    val title = TOOLS.getValue(tool).title
    val run = SetRun(
        "$tool$level$by$key$no$mode", if (quick) title else "$title, bài $no", mode,
        rows = {
            if (!quick) repo.sentencesById(all.getOrElse(no - 1) { emptyList() }).shuffled()
            else if (level == 0) repo.learnedSentences(SET_SIZE) else repo.sentences(level, SET_SIZE)
        },
        finish = { percent -> if (!quick) scope.launch { repo.saveSetScore(setFlagKey(tool, level, SetBy.valueOf(by), key, no), percent) } },
        next = if (no < all.size) NextSet("Bài ${no + 1}") { nav.replace(Routes.setRun(tool, level, by, key, no + 1)) } else null,
    )
    when (tool) {
        "lc" -> SentenceRunScreen(nav, run)
        "tv" -> VocabRunScreen(nav, run) {
            if (!quick) repo.wordsById(all.getOrElse(no - 1) { emptyList() }).shuffled()
            else if (level == 0) repo.practicePool(SET_SIZE) else repo.levelWords(level, SET_SIZE)
        }
        "np" -> GrammarRunScreen(nav, run) {
            val ids = all.getOrElse(no - 1) { emptyList() }.toSet()
            if (!quick) repo.grammarSentences().filter { it.row.id in ids }.shuffled()
            else if (level == 0) repo.learnedGrammar(SET_SIZE) else repo.grammarSentences().filter { it.row.level == level }.shuffled().take(SET_SIZE)
        }
        "td" -> ToneRunScreen(nav, run) {
            if (!quick) repo.wordsById(all.getOrElse(no - 1) { emptyList() }).shuffled()
            else if (level == 0) repo.practicePool(200).filter { toneItem(it.hanzi, it.pinyin) != null }.take(SET_SIZE)
            else repo.wordsById(repo.toneRefs(level).shuffled().take(SET_SIZE).map { it.id })
        }
        "vc" -> WritingRunScreen(nav, run)
        "nc" -> DictationRunScreen(nav, run)
        else -> SpeakingRunScreen(nav, run)
    }
}

/** Kết quả của bài viết câu, luyện nói: điểm trung bình theo phần trăm. [percent] = null: lượt này không chấm được. */
@Composable
fun SetResult(nav: Nav, run: SetRun, percent: Int?, count: Int, onAgain: () -> Unit, extra: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (count > 0) Celebrate(if (percent == 100) "满分" else "真棒", party = (percent ?: 0) >= PASS)
        if (percent != null) Text("${countUp(percent)}%", style = MaterialTheme.typography.displayMedium)
        Text(
            when {
                count == 0 -> "Chưa có câu nào ở phần này."
                percent == null -> "Đã luyện $count câu."
                percent >= PASS -> "Đạt! Tiếp tục phát huy."
                else -> "Cần $PASS% để đạt, thử lại nhé."
            },
            style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
        )
        extra()
        run.next?.let { Button(onClick = it.go, modifier = Modifier.fillMaxWidth()) { Text(it.label) } }
        if (run.next == null) Button(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text("Làm lại") }
        else OutlinedButton(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text("Làm lại") }
        OutlinedButton(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth()) { Text("Xong") }
    }
}

@Composable
internal fun LoadingBox() = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
