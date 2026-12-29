package vn.hoctiengtrung.ui.dict

import vn.hoctiengtrung.ui.components.FoldCard
import vn.hoctiengtrung.ui.components.rememberFolds
import vn.hoctiengtrung.data.evenRanges
import vn.hoctiengtrung.ui.components.Reveal
import vn.hoctiengtrung.ui.components.swapMotion
import vn.hoctiengtrung.ui.components.Segmented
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.COMMON_RADICAL
import vn.hoctiengtrung.data.CharPart
import vn.hoctiengtrung.data.RKind
import vn.hoctiengtrung.data.kindLabel
import vn.hoctiengtrung.data.label
import vn.hoctiengtrung.data.parseParts
import vn.hoctiengtrung.data.radicalFlag
import vn.hoctiengtrung.data.radicalQuestions
import vn.hoctiengtrung.data.roleLabel
import vn.hoctiengtrung.data.shown
import vn.hoctiengtrung.data.content.CharBrief
import vn.hoctiengtrung.data.content.CharEntity
import vn.hoctiengtrung.data.content.RadicalEntity
import vn.hoctiengtrung.data.content.WordBrief
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.Button
import vn.hoctiengtrung.ui.components.EmptyState
import vn.hoctiengtrung.ui.components.LevelBadge
import vn.hoctiengtrung.ui.components.LevelChips
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.rememberLevel
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.SpeakButton
import vn.hoctiengtrung.ui.components.Zi
import vn.hoctiengtrung.ui.practice.DrillOptions
import vn.hoctiengtrung.ui.practice.DrillScreen
import vn.hoctiengtrung.ui.theme.extraColors

// Bản web: screens/Chars.tsx (giữ 1:1).

// ====================================================================== một chữ

private class CharData(
    val c: CharEntity, val parts: List<CharPart>, val radical: RadicalEntity?, val family: List<CharBrief>,
    val words: List<WordBrief>, val learned: Set<String>, val strokes: Int,
) {
    val sound = parts.firstOrNull { it.role == "p" }
}

@Composable
fun CharScreen(nav: Nav, ch: String) {
    val repo = LocalContainer.current.repository
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<CharData?>(null) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(ch) {
        data = repo.chars(ch).firstOrNull()?.let { c ->
            val parts = parseParts(c.parts)
            val sound = parts.firstOrNull { it.role == "p" }
            CharData(
                c, parts, repo.radicals().firstOrNull { it.no == c.radical },
                sound?.let { s -> repo.charsOfSound(s.c).filter { it.ch != ch } }.orEmpty(),
                repo.wordsWith(ch, 8), repo.learnedWordKeys(), "\"M ".toRegex().findAll(c.strokes).count(),
            )
        }
        loaded = true
    }
    /** Phần là bộ thủ thì mở trang bộ thủ, là chữ trong đề cương thì mở trang chữ. */
    fun openPart(c: String) = scope.launch {
        val r = repo.radicals().firstOrNull { it.ch == c || c in it.forms }
        nav.push(if (r != null) Routes.radical(r.no) else if (repo.chars(c).isNotEmpty()) Routes.char(c) else Routes.word(c))
    }

    val cs = MaterialTheme.colorScheme
    Scaffold(
        topBar = { BackTopBar("Chữ $ch", onBack = { nav.back() }) },
        bottomBar = {
            if (!data?.c?.strokes.isNullOrEmpty()) BottomAction("Luyện viết") { nav.go(Routes.writing(ch)) }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!loaded) return@Column
            val d = data
            if (d == null) {
                EmptyState("Chưa có dữ liệu", "Chữ này nằm ngoài đề cương HSK nên app chưa có phần cấu tạo.")
                return@Column
            }
            SectionCard {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Zi(ch, 104.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PinyinText(d.c.pinyin, style = MaterialTheme.typography.headlineSmall)
                            SpeakButton(ch, size = 40.dp)
                        }
                        if (d.c.hanViet.isNotBlank()) Text("Hán Việt: ${d.c.hanViet.uppercase()}", style = MaterialTheme.typography.labelLarge, color = cs.tertiary)
                        Text(d.c.meaningVi, style = MaterialTheme.typography.bodyLarge)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (d.strokes > 0) Text("${d.strokes} nét", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            LevelBadge(d.c.level)
                        }
                    }
                }
            }
            val kind = kindLabel(d.c.kind)
            if (d.parts.isNotEmpty() || kind != null) SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cấu tạo", style = MaterialTheme.typography.titleMedium)
                    kind?.let { (name, note) ->
                        Text("$name.", style = MaterialTheme.typography.titleSmall)
                        Text(note, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    d.parts.forEach { p -> PartRow(p) { openPart(p.c) } }
                }
            }
            if (d.c.tip.isNotEmpty()) TipCard("Cách nhớ: ${d.c.tip}")
            d.radical?.let { r ->
                SectionCard(onClick = { nav.push(Routes.radical(r.no)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(r.ch, style = MaterialTheme.typography.displaySmall, modifier = Modifier.width(68.dp), textAlign = TextAlign.Center)
                        Column(Modifier.weight(1f)) {
                            val other = r.shown().drop(1)
                            Text("Bộ thủ" + if (other.isEmpty()) "" else " (còn viết ${other.joinToString(" ")})", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                            Text("Bộ ${r.hanViet}", style = MaterialTheme.typography.titleMedium)
                            Text(r.meaningVi, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = cs.onSurfaceVariant)
                    }
                }
            }
            if (d.family.isNotEmpty() && d.sound != null) SectionCard {
                Text("Cùng phần gợi âm ${d.sound.c}", style = MaterialTheme.typography.titleMedium)
                Text("Các chữ này thường đọc na ná nhau.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Spacer(Modifier.size(8.dp))
                CharGrid(d.family.take(18)) { nav.push(Routes.char(it)) }
            }
            if (d.words.isNotEmpty()) SectionCard(padding = PaddingValues(vertical = 4.dp)) {
                Text("Từ có chữ $ch", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp, 10.dp))
                d.words.forEach { w ->
                    HorizontalDivider()
                    WordRow(w.simplified, w.pinyin, w.meaningVi, { nav.push(Routes.word(w.simplified)) }, level = w.level, learned = repo.wordKey(w.simplified) in d.learned)
                }
            }
        }
    }
}

@Composable
private fun PartRow(p: CharPart, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Zi(p.c, 52.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    roleLabel(p.role), style = MaterialTheme.typography.labelLarge,
                    color = when (p.role) { "s" -> extraColors.ok; "p" -> cs.primary; else -> cs.onSurfaceVariant },
                )
                if (p.role == "p" && p.pinyin.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PinyinText(p.pinyin)
                    if (p.meaning.isNotEmpty()) Text(p.meaning, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                } else if (p.meaning.isNotEmpty()) Text(p.meaning, style = MaterialTheme.typography.bodyLarge) else PinyinText(p.pinyin)
                if (p.hanViet.isNotEmpty()) Text(p.hanViet.uppercase(), style = MaterialTheme.typography.labelMedium, color = cs.tertiary)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = cs.onSurfaceVariant)
        }
    }
}

/** Ghi chú có bóng đèn, nền vàng. */
@Composable
fun TipCard(text: String) {
    SectionCard(container = MaterialTheme.colorScheme.tertiaryContainer) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun BottomAction(text: String, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 8.dp).heightIn(min = 56.dp)) {
        if (text == "Luyện viết") { Icon(Icons.Filled.Draw, contentDescription = null); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/** Ô chữ có hai dòng phụ, xếp lưới; bộ đã nhớ có nền ngọc và dấu ✓. */
@Composable
private fun NamedTile(big: String, modifier: Modifier, done: Boolean, desc: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier.semantics { contentDescription = desc }, RoundedCornerShape(12.dp),
        color = if (done) extraColors.okContainer else cs.surfaceContainerLow, contentColor = if (done) extraColors.onOkContainer else cs.onSurface,
    ) {
        Box(Modifier.clickable(onClick = onClick)) {
            Column(Modifier.fillMaxWidth().padding(4.dp, 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(big, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                content()
            }
            if (done) Icon(Icons.Filled.Check, contentDescription = null, tint = extraColors.ok, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(14.dp))
        }
    }
}

@Composable
private fun <T> Grid(items: List<T>, columns: Int, tile: @Composable (T, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { tile(it, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CharGrid(chars: List<CharBrief>, onPick: (String) -> Unit) = Grid(chars, 4) { c, m ->
    NamedTile(c.ch, m, false, "${c.ch}, ${c.meaningVi}", { onPick(c.ch) }) {
        PinyinText(c.pinyin.substringBefore(',').substringBefore(' '), style = MaterialTheme.typography.labelMedium)
        Text(c.hanViet.substringBefore(','), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Vài chữ đầu của nhóm, hiện ở dòng tiêu đề. */
private fun preview(chars: List<String>) = chars.take(10).joinToString(" ") + if (chars.size > 10) " …" else ""

// ====================================================================== 214 bộ thủ

@Composable
fun RadicalsScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    val flags by remember { repo.flags() }.collectAsState(initial = null)
    var all by remember { mutableStateOf<List<RadicalEntity>>(emptyList()) }
    var counts by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    /** level = theo cấp HSK, common = hay gặp, strokes = đủ 214 bộ. */
    var mode by rememberSaveable { mutableStateOf("level") }
    val modes = listOf("level", "common", "strokes")
    val pick = rememberLevel()
    val level = pick.level
    var ofLevel by remember { mutableStateOf<Pair<Int, List<RadicalEntity>>?>(null) }
    LaunchedEffect(Unit) { counts = repo.radicalCounts(); all = repo.radicals() }
    LaunchedEffect(all, level) {
        if (all.isEmpty() || level == 0) return@LaunchedEffect
        val m = repo.radicalsAt(level)
        ofLevel = level to all.filter { it.no in m }.sortedByDescending { m[it.no] }
    }
    val common = remember(all) { all.filter { (counts[it.no] ?: 0) >= COMMON_RADICAL }.sortedByDescending { counts[it.no] } }
    fun chunk(rs: List<RadicalEntity>) = evenRanges(rs.size, 16).map { "Bộ ${it.first + 1}–${it.last + 1}" to rs.slice(it) }
    // Danh sách của cấp trước còn hiện cho tới khi cấp mới đọc xong, nên nhóm mở sẵn tính theo cấp của danh sách.
    val shownLevel = ofLevel?.first ?: 0
    val groups = when (mode) {
        "strokes" -> all.groupBy { it.strokes }.map { "${it.key} nét" to it.value }
        "common" -> chunk(common)
        else -> ofLevel?.let { chunk(it.second) }.orEmpty()
    }
    fun got(r: RadicalEntity) = radicalFlag(r.no) in flags.orEmpty()
    val known = all.count(::got)
    Scaffold(
        topBar = { BackTopBar("Bộ thủ", onBack = { nav.back() }) },
        bottomBar = { if (level > 0) BottomAction(if (mode == "level") "Luyện 10 câu ${levelName(level)}" else "Luyện 10 câu") { nav.go(Routes.radicalQuiz(if (mode == "level") "l$level" else mode)) } },
    ) { padding ->
        if (all.isEmpty() || level == 0 || flags == null || groups.isEmpty()) return@Scaffold
        // Mở sẵn nhóm có bộ chưa nhớ đầu tiên.
        val folds = rememberFolds(mode, if (mode == "level") shownLevel else 0) { listOf((groups.firstOrNull { (_, rs) -> !rs.all(::got) } ?: groups[0]).first) }
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Bộ thủ là phần cho biết chữ nói về việc gì. Nhớ các bộ hay gặp thì đoán được nghĩa của nhiều chữ mới.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column {
                        Segmented(listOf("Theo cấp", "Hay gặp", "Đủ 214 bộ"), modes.indexOf(mode)) { mode = modes[it] }
                        Reveal(level.takeIf { mode == "level" }) { l -> LevelChips(l, modifier = Modifier.padding(top = 12.dp)) { pick.pick(it) } }
                    }
                    if (known > 0) Text("Đã trả lời đúng $known/214 bộ.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (mode != "strokes") Text(
                        (if (mode == "level") "${ofLevel?.second.orEmpty().size} bộ có trong chữ ${levelName(shownLevel)}" else "${common.size} bộ có nhiều chữ nhất") + ", bộ nhiều chữ đứng trước.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(groups, key = { "$mode-${if (mode == "level") shownLevel else 0}-${it.first}" }) { (name, rs) ->
                val n = rs.count(::got)
                FoldCard(name, (if (n > 0) "Đã nhớ $n/${rs.size}: " else "") + preview(rs.map { it.ch }), name in folds, { folds.toggle(name) }, swapMotion(), done = n == rs.size, pad = true) {
                    Grid(rs, 4) { r, m ->
                        val done = got(r)
                        NamedTile(r.shown().take(2).joinToString(" "), m, done, "Bộ ${r.hanViet}, ${r.meaningVi}${if (done) ", đã nhớ" else ""}", { nav.go(Routes.radical(r.no)) }) {
                            Text(r.hanViet, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(r.meaningVi.split(';', ',', '(')[0].trim(), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadicalScreen(nav: Nav, no: Int) {
    val repo = LocalContainer.current.repository
    var radical by remember { mutableStateOf<RadicalEntity?>(null) }
    var groups by remember { mutableStateOf<List<Pair<Int, List<CharBrief>>>?>(null) }
    LaunchedEffect(no) {
        radical = repo.radicals().firstOrNull { it.no == no }
        groups = repo.charsOfRadical(no).groupBy { it.level }.toList()
    }
    val r = radical ?: return
    val folds = rememberFolds(groups == null) { groups.orEmpty().take(1).map { it.first.toString() } }
    val cs = MaterialTheme.colorScheme
    Scaffold(topBar = { BackTopBar("Bộ ${r.hanViet}", onBack = { nav.back() }) }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SectionCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { r.shown().forEach { Zi(it, 84.dp) } }
                        Text("Bộ ${r.hanViet}", style = MaterialTheme.typography.titleLarge)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PinyinText(r.pinyin)
                            SpeakButton(r.ch, size = 40.dp)
                        }
                        Text(r.meaningVi, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                        val other = r.shown().drop(1)
                        Text(
                            "Bộ số ${r.no}, ${r.strokes} nét" + if (other.isEmpty()) "" else ". Dạng khác: ${other.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            if (r.tip.isNotEmpty()) item { TipCard("${r.tip}.") }
            groups?.let { gs ->
                if (gs.isEmpty()) item { EmptyState("Chưa có chữ nào", "Đề cương HSK không có chữ nào thuộc bộ này.") }
                items(gs, key = { it.first }) { (level, cs) ->
                    val key = level.toString()
                    FoldCard(if (level == 0) "Ngoài đề cương" else levelName(level), "${cs.size} chữ: ${preview(cs.map { it.ch })}", key in folds, { folds.toggle(key) }, pad = true) {
                        CharGrid(cs) { nav.push(Routes.char(it)) }
                    }
                }
            }
        }
    }
}

// ====================================================================== luyện bộ thủ

private const val QUIZ_SIZE = 10

@Composable
fun RadicalQuizScreen(nav: Nav, mode: String) {
    val repo = LocalContainer.current.repository
    val scope = rememberCoroutineScope()
    val typo = MaterialTheme.typography
    DrillScreen(
        nav, "radical$mode", "Luyện bộ thủ",
        make = {
            val counts = repo.radicalCounts()
            val flags = repo.flags().first()
            // mode: l3 = bộ thủ của HSK 3, common = hay gặp, strokes = mọi bộ có chữ.
            val at = if (Regex("l\\d").matches(mode)) repo.radicalsAt(mode.drop(1).toInt()) else null
            val pool = repo.radicals().filter { if (at != null) it.no in at else (counts[it.no] ?: 0) >= if (mode == "common") COMMON_RADICAL else 1 }
            // Bộ chưa trả lời đúng lần nào được hỏi trước.
            val targets = pool.shuffled().sortedBy { radicalFlag(it.no) in flags }.take(QUIZ_SIZE)
            val chars = targets.associate { r -> r.no to repo.charsOfRadical(r.no).filter { it.level > 0 && it.ch != r.ch }.take(12).map { it.ch } }
            radicalQuestions(targets, pool, chars)
        },
        view = { q, chosen, answer ->
            SectionCard {
                Column(Modifier.fillMaxWidth().heightIn(min = 150.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                    Text(
                        when (q.kind) { RKind.GLYPH -> "Đâu là bộ này?"; RKind.MEANING -> "Bộ này nghĩa là gì?"; RKind.IN_CHAR -> "Chữ này thuộc bộ nào?" },
                        style = typo.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (q.kind == RKind.GLYPH) {
                        Text("Bộ ${q.radical.hanViet}", style = typo.headlineSmall)
                        Text(q.radical.meaningVi, style = typo.bodyLarge, textAlign = TextAlign.Center)
                    } else Zi(q.prompt, 136.dp)
                }
            }
            DrillOptions(q.options, q.answer, chosen, { answer(it, it == q.answer) }, columns = if (q.kind == RKind.MEANING) 1 else 2) { o ->
                if (q.kind == RKind.MEANING) Text("${o.hanViet}: ${o.meaningVi}", textAlign = TextAlign.Center)
                else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(o.label(), style = typo.titleLarge)
                    if (chosen >= 0) Text(o.hanViet, style = typo.labelMedium)
                }
            }
        },
        explain = { q, _ -> Text("${q.radical.label()} bộ ${q.radical.hanViet}: ${q.radical.meaningVi}${if (q.kind == RKind.IN_CHAR) ", có trong chữ ${q.prompt}" else ""}") },
        review = { q -> Text("${q.radical.label()} bộ ${q.radical.hanViet}: ${q.radical.meaningVi}", style = typo.bodyLarge) },
        onAnswer = { q, ok -> if (ok) scope.launch { repo.setFlag(radicalFlag(q.radical.no)) } },
    )
}
