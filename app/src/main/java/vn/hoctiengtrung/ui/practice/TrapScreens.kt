package vn.hoctiengtrung.ui.practice

import vn.hoctiengtrung.ui.components.FoldCard
import vn.hoctiengtrung.ui.components.rememberFolds
import vn.hoctiengtrung.data.evenRanges
import vn.hoctiengtrung.data.FOLD_FROM
import vn.hoctiengtrung.ui.components.AnswerMark
import vn.hoctiengtrung.ui.components.answerMotion
import vn.hoctiengtrung.ui.components.Cloze
import vn.hoctiengtrung.ui.components.Reveal
import vn.hoctiengtrung.ui.components.Tick
import vn.hoctiengtrung.ui.components.Swap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.FillQuestion
import vn.hoctiengtrung.data.Mistake
import vn.hoctiengtrung.data.Repository
import vn.hoctiengtrung.data.confuse
import vn.hoctiengtrung.data.content.ExtraEntity
import vn.hoctiengtrung.data.fillQuestions
import vn.hoctiengtrung.data.flag
import vn.hoctiengtrung.data.isPunct
import vn.hoctiengtrung.data.joinSeg
import vn.hoctiengtrung.data.mistake
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.Button
import vn.hoctiengtrung.ui.components.ClickableRow
import vn.hoctiengtrung.ui.components.ExampleLine
import vn.hoctiengtrung.ui.components.LevelChips
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.OutlinedButton
import vn.hoctiengtrung.ui.components.rememberLevel
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.SpeakButton
import vn.hoctiengtrung.ui.dict.TipCard
import vn.hoctiengtrung.ui.theme.extraColors

// Từ dễ nhầm và Tìm chỗ sai. Bản web: screens/Traps.tsx (giữ 1:1).

/** Câu / nhóm chưa làm đúng lần nào đứng trước, trong mỗi nửa thì trộn. */
private suspend fun freshFirst(repo: Repository, es: List<ExtraEntity>): List<ExtraEntity> {
    val flags = repo.flags().first()
    return es.shuffled().sortedBy { it.flag in flags }
}

private const val QUIZ_SIZE = 10

/** Từ dễ nhầm và câu sai chỉ soạn cho HSK 1–6. */
private val LEVELS = (1..7).toList()

@Composable
fun BottomButton(text: String, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 8.dp).heightIn(min = 56.dp)) { Text(text, style = MaterialTheme.typography.titleMedium) }
}

@Composable
private fun Arrow() = Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)

// ====================================================================== từ dễ nhầm

@Composable
fun ConfuseListScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    val flags by remember { repo.flags() }.collectAsState(initial = null)
    var all by remember { mutableStateOf<List<ExtraEntity>>(emptyList()) }
    LaunchedEffect(Unit) { all = repo.extras("cf") }
    val pick = rememberLevel(LEVELS)
    val level = pick.level
    val typo = MaterialTheme.typography
    Scaffold(
        topBar = { BackTopBar("Từ dễ nhầm", onBack = { nav.back() }) },
        bottomBar = { if (level > 0) BottomButton("Luyện 10 câu ${levelName(level)}") { nav.go(Routes.confuseQuiz("l$level")) } },
    ) { padding ->
        val seen = flags
        if (all.isEmpty() || level == 0 || seen == null) return@Scaffold
        val rows = remember(all, level) { all.filter { it.level == level }.map { it to it.confuse().tip } }
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text("${all.size} nhóm từ gần nghĩa hay dùng lẫn. Mỗi nhóm có cách phân biệt, ví dụ và câu điền từ.", style = typo.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item { LevelChips(level, LEVELS) { pick.pick(it) } }
            item {
                Swap(level, rows) { shown ->
                    val parts = evenRanges(shown.size, if (shown.size > FOLD_FROM) 10 else FOLD_FROM).map { "Nhóm ${it.first + 1}–${it.last + 1}" to shown.slice(it) }
                    // Mở sẵn phần có nhóm chưa làm đúng đầu tiên.
                    val folds = rememberFolds(shown[0].first.level) { listOf((parts.firstOrNull { (_, es) -> es.any { it.first.flag !in seen } } ?: parts[0]).first) }
                    val row: @Composable (ExtraEntity, String) -> Unit = { e, tip ->
                        ClickableRow({ nav.go(Routes.confuse(e.id)) }) {
                            Column(Modifier.weight(1f)) {
                                Text(e.title, style = typo.titleLarge)
                                Text(tip, style = typo.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Tick(e.flag, e.flag in seen, "Đã làm đúng")
                            Arrow()
                        }
                    }
                    if (parts.size == 1) SectionCard(padding = PaddingValues(vertical = 4.dp)) {
                        shown.forEachIndexed { i, (e, tip) -> if (i > 0) HorizontalDivider(); row(e, tip) }
                    } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        parts.forEach { (name, es) ->
                            FoldCard(name, es.joinToString("，") { it.first.title }, name in folds, { folds.toggle(name) }, done = es.all { it.first.flag in seen }) {
                                es.forEach { (e, tip) -> HorizontalDivider(); row(e, tip) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConfuseScreen(nav: Nav, id: Int) {
    val repo = LocalContainer.current.repository
    var entity by remember { mutableStateOf<ExtraEntity?>(null) }
    var lessons by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    LaunchedEffect(id) {
        entity = repo.extra("cf", id)
        lessons = entity?.confuse()?.grammar.orEmpty().mapNotNull { g -> repo.grammar(g)?.let { g to it.title } }
    }
    val e = entity ?: return
    val d = remember(e) { e.confuse() }
    val typo = MaterialTheme.typography
    Scaffold(
        topBar = { BackTopBar(e.title, onBack = { nav.back() }) },
        bottomBar = { BottomButton("Làm ${d.blanks.size} câu điền từ") { nav.go(Routes.confuseQuiz("$id")) } },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { TipCard(d.tip) }
            items(d.words) { w ->
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(w.word, style = typo.headlineMedium)
                            PinyinText(w.pinyin, modifier = Modifier.weight(1f))
                            SpeakButton(w.word, size = 40.dp)
                        }
                        Text(w.use, style = typo.bodyLarge)
                        w.examples.forEach { ExampleLine(joinSeg(it.zh), it.pinyin, it.vi) }
                    }
                }
            }
            items(d.notes) { TipCard(it) }
            if (lessons.isNotEmpty()) item {
                SectionCard(padding = PaddingValues(vertical = 4.dp)) {
                    Text("Bài ngữ pháp liên quan", style = typo.titleMedium, modifier = Modifier.padding(16.dp, 10.dp))
                    lessons.forEach { (g, title) ->
                        HorizontalDivider()
                        ClickableRow({ nav.go(Routes.grammar(g)) }) { Text(title, Modifier.weight(1f), style = typo.bodyLarge); Arrow() }
                    }
                }
            }
        }
    }
}

/** [mode]: "l3" = trộn các nhóm của HSK 3, "28" = một nhóm. */
@Composable
fun ConfuseQuizScreen(nav: Nav, mode: String) {
    val repo = LocalContainer.current.repository
    val scope = rememberCoroutineScope()
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    DrillScreen<FillQuestion>(
        nav, "confuse$mode", "Từ dễ nhầm",
        make = {
            if (!mode.startsWith("l")) fillQuestions(listOfNotNull(repo.extra("cf", mode.toInt()))).shuffled()
            else freshFirst(repo, repo.extras("cf").filter { it.level == mode.drop(1).toInt() }).take(QUIZ_SIZE).map { fillQuestions(listOf(it)).random() }
        },
        view = { q, chosen, answer ->
            SectionCard {
                Column(Modifier.fillMaxWidth().heightIn(min = 150.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                    Text("Chọn từ đúng cho chỗ trống", style = typo.labelLarge, color = muted)
                    Cloze(q.before, q.zh.takeIf { chosen >= 0 }, typo.headlineSmall)
                    Text(q.vi, color = muted, textAlign = TextAlign.Center)
                }
            }
            DrillOptions(q.options, q.answer, chosen, { answer(it, it == q.answer) }, columns = 2) { Text(it, style = typo.titleLarge) }
        },
        explain = { q, _ ->
            PinyinText(q.pinyin, style = typo.bodyMedium)
            Text("${q.tip}.")
        },
        review = { q ->
            Text(q.zh, style = typo.titleMedium)
            Text(q.vi, style = typo.bodyMedium)
            Text("${q.group.title}: ${q.tip}", style = typo.bodySmall, color = muted)
        },
        onAnswer = { q, ok -> if (ok) scope.launch { repo.setFlag(q.group.flag) } },
    )
}

// ====================================================================== tìm chỗ sai

@Composable
fun MistakeTopicsScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    val flags by remember { repo.flags() }.collectAsState(initial = null)
    var all by remember { mutableStateOf<List<ExtraEntity>>(emptyList()) }
    LaunchedEffect(Unit) { all = repo.extras("er") }
    val pick = rememberLevel(LEVELS)
    val level = pick.level
    val topics = remember(all, level) { all.filter { it.level == level }.groupBy { it.sub }.values.toList() }
    val typo = MaterialTheme.typography
    Scaffold(
        topBar = { BackTopBar("Tìm chỗ sai", onBack = { nav.back() }) },
        bottomBar = { if (topics.isNotEmpty()) BottomButton("Làm ${minOf(QUIZ_SIZE, topics.sumOf { it.size })} câu ${levelName(level)}") { nav.go(Routes.mistakes("l$level")) } },
    ) { padding ->
        val seen = flags
        if (topics.isEmpty() || seen == null) return@Scaffold
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text("Mỗi câu có một lỗi người học hay mắc. Chạm vào chỗ sai, app hiện câu đúng và lý do.", style = typo.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item { LevelChips(level, LEVELS) { pick.pick(it) } }
            item {
                Swap(level, topics) { shown -> SectionCard(padding = PaddingValues(vertical = 4.dp)) {
                    shown.forEachIndexed { i, es ->
                        val n = es.count { it.flag in seen }
                        if (i > 0) HorizontalDivider()
                        ClickableRow({ nav.go(Routes.mistakes("${es[0].sub}-${es[0].level}")) }) {
                            Column(Modifier.weight(1f)) {
                                Text(es[0].title, style = typo.titleMedium)
                                Text("Đã tìm đúng $n/${es.size} câu", style = typo.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Tick("${es[0].sub}-${es[0].level}", n == es.size, "Đã xong")
                            Arrow()
                        }
                    }
                } }
            }
            item { OutlinedButton(onClick = { nav.go(Routes.mistakes("all")) }, modifier = Modifier.fillMaxWidth()) { Text("Trộn mọi cấp đã học") } }
        }
    }
}

private val LEVEL_CODE = Regex("l\\d")

private class MQ(val e: ExtraEntity, val d: Mistake)

/** [code]: all = trộn các cấp vừa sức, l3 = mọi lỗi của HSK 3, <chủ đề>-3 = một loại lỗi của HSK 3. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MistakeDrillScreen(nav: Nav, code: String) {
    val repo = LocalContainer.current.repository
    val scope = rememberCoroutineScope()
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    DrillScreen<MQ>(
        nav, "mistakes$code", "Tìm chỗ sai",
        make = {
            val all = repo.extras("er")
            // Trộn: chỉ lấy câu không vượt quá cấp đang học một bậc, để từ trong câu không quá lạ.
            val top = maxOf(3, repo.currentLevel() + 1)
            val pool = when {
                code == "all" -> all.filter { it.level <= top }
                LEVEL_CODE.matches(code) -> all.filter { it.level == code.drop(1).toInt() }
                else -> all.filter { "${it.sub}-${it.level}" == code }
            }
            freshFirst(repo, pool).take(if ('-' in code) 15 else QUIZ_SIZE).map { MQ(it, it.mistake()) }
        },
        view = { q, chosen, answer ->
            SectionCard {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Chạm vào chỗ sai trong câu", style = typo.labelLarge, color = muted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        q.d.words.forEachIndexed { i, t ->
                            if (isPunct(t)) Text(t, style = typo.titleLarge)
                            else WrongToken(t, bad = chosen >= 0 && i in q.d.bad, missed = chosen == i && i !in q.d.bad, enabled = chosen < 0) { answer(i, i in q.d.bad) }
                        }
                    }
                    Text(q.d.vi, color = muted, textAlign = TextAlign.Center)
                }
            }
            Reveal(q.d.takeIf { chosen >= 0 }) { d ->
                SectionCard(container = extraColors.okContainer) {
                    Text("Câu đúng", style = typo.labelLarge)
                    ExampleLine(joinSeg(d.zh), d.pinyin, d.vi)
                }
            }
        },
        explain = { q, _ -> Text(q.d.note) },
        review = { q ->
            Text(q.d.words.joinToString(""), style = typo.bodyLarge, color = muted, textDecoration = TextDecoration.LineThrough)
            Text(joinSeg(q.d.zh), style = typo.titleMedium)
            Text(q.d.note, style = typo.bodySmall, color = muted)
        },
        onAnswer = { q, ok -> if (ok) scope.launch { repo.setFlag(q.e.flag) } },
    )
}

@Composable
private fun WrongToken(text: String, bad: Boolean, missed: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        Modifier.answerMotion(if (bad) AnswerMark.CORRECT else if (missed) AnswerMark.WRONG else AnswerMark.NONE),
        shape = RoundedCornerShape(12.dp), color = if (bad) cs.errorContainer else cs.surfaceContainerLow, contentColor = if (bad) cs.onErrorContainer else cs.onSurface,
        border = BorderStroke(if (bad) 2.5.dp else if (missed) 2.dp else 1.5.dp, if (bad) cs.error else if (missed) cs.outline else cs.outlineVariant),
    ) {
        Text(
            text, fontSize = 23.sp, lineHeight = 32.sp, fontWeight = if (bad) FontWeight.SemiBold else null,
            modifier = Modifier.clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp),
        )
    }
}
