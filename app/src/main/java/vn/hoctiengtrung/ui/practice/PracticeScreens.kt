package vn.hoctiengtrung.ui.practice

import vn.hoctiengtrung.ui.components.held
import vn.hoctiengtrung.ui.components.SheetSlot
import vn.hoctiengtrung.ui.components.PhaseContent
import vn.hoctiengtrung.ui.components.countUp
import vn.hoctiengtrung.ui.components.StepContent
import vn.hoctiengtrung.ui.components.StudyBar
import vn.hoctiengtrung.ui.components.AnswerSheet
import vn.hoctiengtrung.ui.theme.extraColors
import vn.hoctiengtrung.ui.components.Celebrate
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import vn.hoctiengtrung.ui.components.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import vn.hoctiengtrung.ui.components.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.Repository
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard

// ====================================================================== Luyện câu

class SentencePracticeVM(private val repo: Repository) : ViewModel() {
    var started by mutableStateOf(false); private set
    var loading by mutableStateOf(false); private set
    var questions by mutableStateOf<List<SQuestion>>(emptyList()); private set
    var index by mutableIntStateOf(0); private set
    var answered by mutableStateOf(false); private set
    var chosen by mutableIntStateOf(-1); private set
    var correct by mutableIntStateOf(0); private set
    val wrong = mutableStateListOf<SQuestion>()
    /** 0 = các từ đã học, 1..7 = cấp HSK. */
    var level by mutableIntStateOf(0)
    var count by mutableIntStateOf(10)
    val kinds = mutableStateListOf(SKind.ORDER, SKind.FILL, SKind.LISTEN, SKind.MEANING)

    fun start() {
        viewModelScope.launch {
            loading = true
            val n = count + 10
            val rows = if (level == 0) repo.learnedSentences(n) else repo.sentences(level, n)
            questions = loadSentenceQuestions(repo, rows, kinds.toList().ifEmpty { SKind.entries }).take(count)
            index = 0; answered = false; chosen = -1; correct = 0; wrong.clear()
            started = true
            loading = false
        }
    }

    fun answer(choice: Int, ok: Boolean) {
        answered = true; chosen = choice
        if (ok) correct++ else wrong += questions[index]
    }

    fun next() { index++; answered = false; chosen = -1 }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SentencePracticeScreen(nav: Nav) {
    val container = LocalContainer.current
    val vm: SentencePracticeVM = viewModel { SentencePracticeVM(container.repository) }
    val active = vm.started && !vm.loading && vm.index < vm.questions.size
    Scaffold(
        topBar = {
            if (active) StudyBar("Luyện câu", vm.index + 1, vm.questions.size, onBack = { nav.back() })
            else BackTopBar("Luyện câu", onBack = { nav.back() })
        },
        bottomBar = {
            SheetSlot(if (active && vm.answered) {
                val ok = vm.questions[vm.index] !in vm.wrong
                val next = if (vm.index + 1 < vm.questions.size) "Câu tiếp" else "Xem kết quả"
                ({ AnswerSheet(ok, next, { vm.next() }) })
            } else null)
        },
    ) { padding ->
        val stage = when {
            vm.loading -> "loading"
            !vm.started -> "setup"
            vm.index >= vm.questions.size -> "result"
            else -> "run"
        }
        PhaseContent(stage, Modifier.padding(padding).fillMaxSize()) {
            when (it) {
                "loading" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                "setup" -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "Luyện dùng từ trong câu: sắp xếp câu, điền từ, nghe hiểu và đọc hiểu — câu lấy từ hàng chục nghìn câu ví dụ biên soạn.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    SectionCard {
                        Text("Nguồn câu", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = vm.level == 0, onClick = { vm.level = 0 }, label = { Text("Từ đã học") })
                            (1..7).forEach { l ->
                                FilterChip(selected = vm.level == l, onClick = { vm.level = l }, label = { Text(levelName(l)) })
                            }
                        }
                    }
                    SectionCard {
                        Text("Dạng bài", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SKind.entries.forEach { k ->
                                FilterChip(
                                    selected = k in vm.kinds,
                                    onClick = { if (k in vm.kinds) { if (vm.kinds.size > 1) vm.kinds.remove(k) } else vm.kinds.add(k) },
                                    label = { Text(k.short) },
                                )
                            }
                        }
                    }
                    SectionCard {
                        Text("Số câu", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(10, 20, 30).forEach { n ->
                                FilterChip(selected = vm.count == n, onClick = { vm.count = n }, label = { Text("$n câu") })
                            }
                        }
                    }
                    Button(onClick = { vm.start() }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Bắt đầu") }
                }
                "result" -> ResultView(
                    title = "${countUp(vm.correct)}/${vm.questions.size}", seal = if (vm.correct == vm.questions.size) "满分" else "真棒",
                    passed = vm.questions.isNotEmpty() && vm.correct * 10 >= vm.questions.size * 7,
                    subtitle = when {
                        vm.questions.isEmpty() -> "Chưa có câu phù hợp — hãy chọn cấp khác."
                        vm.correct == vm.questions.size -> "Tuyệt vời! Không sai câu nào."
                        vm.correct * 10 >= vm.questions.size * 7 -> "Tốt lắm! Tiếp tục phát huy."
                        else -> "Cần luyện thêm một chút nhé."
                    },
                    wrong = vm.wrong,
                    onAgain = { vm.start() },
                    onDone = { nav.back() },
                )
                else -> StepContent(vm.index.coerceAtMost(vm.questions.lastIndex)) { i ->
                    val now = i == vm.index
                    SentenceQuestionView(vm.questions.getOrNull(i) ?: return@StepContent, held(now, vm.answered), held(now, vm.chosen), reveal = true, onAnswer = vm::answer)
                }
            }
        }
    }
}

@Composable
private fun ResultView(
    title: String,
    subtitle: String,
    passed: Boolean,
    wrong: List<SQuestion>,
    onAgain: () -> Unit,
    onDone: () -> Unit,
    seal: String = "真棒",
    header: @Composable () -> Unit = {},
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Celebrate(seal, party = passed)
        Text(title, style = MaterialTheme.typography.displayMedium)
        Text(subtitle, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        header()
        if (wrong.isNotEmpty()) SectionCard {
            Text("Câu làm sai", style = MaterialTheme.typography.titleSmall)
            wrong.forEach { WrongItem(it) }
        }
        Button(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text("Làm lượt mới") }
        OutlinedButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Xong") }
    }
}

@Composable
private fun WrongItem(q: SQuestion) {
    val speaker = LocalContainer.current.speaker
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(q.kind.short, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        if (q.prompt.isNotEmpty()) {
            Text("${q.prompt} → ${q.options.getOrNull(q.answer) ?: ""}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        TextButton(onClick = { speaker.speak(q.row.zh) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Text(q.row.zh, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        PinyinText(q.row.pinyin, style = MaterialTheme.typography.bodySmall)
        Text(q.row.translation, style = MaterialTheme.typography.bodySmall)
        if (q.kind == SKind.FILL || q.kind == SKind.LISTEN_FILL) {
            Text("Đáp án: ${q.row.word} — ${q.row.wordMeaning.split(';').first()}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ====================================================================== Kiểm tra nhanh (đề ngẫu nhiên)

data class QuickSection(val name: String, val questions: List<SQuestion>)

/**
 * Cấu trúc đề theo cấp: (nghe từ, nghe câu, điền từ, đọc hiểu câu, sắp xếp câu, số bài nghe đoạn, số bài đọc đoạn).
 * Mỗi bài đoạn có khoảng 2–3 câu hỏi.
 */
private fun examPlan(level: Int): IntArray = when (level) {
    1, 2 -> intArrayOf(5, 5, 5, 5, 3, 1, 1)
    3, 4 -> intArrayOf(5, 8, 10, 5, 5, 2, 2)
    else -> intArrayOf(4, 10, 10, 6, 8, 3, 3)
}

/** Số câu dự kiến (bài đoạn tính 3 câu). */
private fun examCount(p: IntArray) = p.take(5).sum() + (p[5] + p[6]) * 3

fun examMinutes(level: Int) = when (level) { 1 -> 15; 2 -> 18; 3 -> 30; 4 -> 35; 5 -> 50; 6 -> 55; else -> 60 }

class QuickTestVM(private val repo: Repository, private val prefs: android.content.SharedPreferences) : ViewModel() {
    var level by mutableIntStateOf(1)
    var phase by mutableStateOf("setup"); private set // setup | loading | run | result
    var sections by mutableStateOf<List<QuickSection>>(emptyList()); private set
    var flat by mutableStateOf<List<Pair<Int, SQuestion>>>(emptyList()); private set
    var index by mutableIntStateOf(0); private set
    var answered by mutableStateOf(false); private set
    var chosen by mutableIntStateOf(-1); private set
    var secondsLeft by mutableIntStateOf(0); private set
    val results = mutableStateListOf<Boolean>()

    fun best(l: Int) = prefs.getInt("quick_$l", -1)

    fun start() {
        viewModelScope.launch {
            phase = "loading"
            val p = examPlan(level)
            val rows = repo.sentences(level, p.sum() + 30).toMutableList()
            fun take(kind: SKind, n: Int): List<SQuestion> {
                val out = mutableListOf<SQuestion>()
                while (out.size < n && rows.isNotEmpty()) {
                    val batch = rows.take(n - out.size + 3)
                    rows.removeAll(batch)
                    out += buildSentenceQuestions(batch, listOf(kind), pool).take(n - out.size)
                }
                return out
            }
            pool = repo.levelWords(level, 200).map { it.hanzi }
            // Bài đoạn: lấy bài đọc cùng cấp (thiếu thì lấy cấp gần nhất).
            val all = repo.readingsAll().sortedBy { kotlin.math.abs(it.level - level) * 1000 + kotlin.random.Random.nextInt(1000) }
            val passL = all.take(p[5])
            val passR = all.drop(p[5]).take(p[6])
            val listen = take(SKind.LISTEN_FILL, p[0]) + take(SKind.LISTEN, p[1]) + passL.flatMap { passageQuestions(it, SKind.PASSAGE_LISTEN) }
            val read = take(SKind.FILL, p[2]) + take(SKind.MEANING, p[3]) + passR.flatMap { passageQuestions(it, SKind.PASSAGE_READ) }
            val write = take(SKind.ORDER, p[4])
            sections = listOf(
                QuickSection("Nghe", listen),
                QuickSection("Đọc", read),
                QuickSection("Viết · sắp xếp câu", write),
            ).filter { it.questions.isNotEmpty() }
            flat = sections.flatMapIndexed { si, s -> s.questions.map { si to it } }
            results.clear(); index = 0; answered = false; chosen = -1
            secondsLeft = examMinutes(level) * 60
            phase = "run"
        }
    }

    private var pool: List<String> = emptyList()

    fun tick() {
        if (phase != "run") return
        secondsLeft--
        if (secondsLeft <= 0) finish()
    }

    fun answer(choice: Int, ok: Boolean) {
        if (answered) return
        answered = true; chosen = choice
        results += ok
        viewModelScope.launch {
            delay(350)
            if (index + 1 < flat.size) { index++; answered = false; chosen = -1 } else finish()
        }
    }

    fun finish() {
        if (phase != "run") return
        while (results.size < flat.size) results += false // câu chưa làm tính sai
        val s = score()
        prefs.edit().putInt("quick_$level", maxOf(best(level), s)).apply()
        phase = "result"
    }

    /** Điểm từng phần (0–100). */
    fun sectionScores(): List<Int> {
        var k = 0
        return sections.map { s ->
            val r = results.subList(k, minOf(k + s.questions.size, results.size)); k += s.questions.size
            if (s.questions.isEmpty()) 0 else r.count { it } * 100 / s.questions.size
        }
    }

    fun score(): Int = sectionScores().let { if (it.isEmpty()) 0 else it.sum() / it.size }

    fun wrongQuestions(): List<SQuestion> = flat.mapIndexedNotNull { i, (_, q) -> if (results.getOrNull(i) == false) q else null }

    fun reset() { phase = "setup" }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickTestScreen(nav: Nav) {
    val container = LocalContainer.current
    val ctx = LocalContext.current
    val vm: QuickTestVM = viewModel { QuickTestVM(container.repository, ctx.getSharedPreferences("exam", Context.MODE_PRIVATE)) }
    var confirmQuit by androidx.compose.runtime.remember { mutableStateOf(false) }
    val onBack = { if (vm.phase == "run") confirmQuit = true else nav.back() }

    Scaffold(topBar = {
        BackTopBar(if (vm.phase == "setup") "Kiểm tra nhanh" else "Kiểm tra ${levelName(vm.level)}", onBack = { onBack() }, actions = {
            if (vm.phase == "run") {
                val m = vm.secondsLeft / 60; val s = vm.secondsLeft % 60
                Text(
                    "%d:%02d".format(m, s),
                    modifier = Modifier.padding(end = 16.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (vm.secondsLeft < 60) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
            }
        })
    }) { padding ->
        PhaseContent(vm.phase, Modifier.padding(padding).fillMaxSize()) {
            when (it) {
                "loading" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                "setup" -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "Đề ngắn gồm Nghe, Đọc và sắp xếp câu, câu lấy ngẫu nhiên nên mỗi lần một khác. Có tính giờ, nộp bài xong mới hiện đáp án.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    (1..7).forEach { l ->
                        val p = examPlan(l)
                        SectionCard(onClick = { vm.level = l }, container = if (vm.level == l) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(levelName(l), style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "~${examCount(p)} câu · ${examMinutes(l)} phút · Nghe ${p[0] + p[1]} câu + ${p[5]} đoạn, Đọc ${p[2] + p[3]} câu + ${p[6]} đoạn, Viết ${p[4]}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                val b = vm.best(l)
                                if (b >= 0) Text(
                                    "Cao nhất\n$b",
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (b >= 60) extraColors.ok else MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    Button(onClick = { vm.start() }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Bắt đầu kiểm tra ${levelName(vm.level)}") }
                }
                "run" -> {
                    LaunchedEffect(Unit) { while (true) { delay(1000); vm.tick() } }
                    val si = vm.flat[vm.index].first
                    Column(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Phần ${si + 1}: ${vm.sections[si].name}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text("Câu ${vm.index + 1}/${vm.flat.size}", style = MaterialTheme.typography.labelLarge)
                        }
                        LinearProgressIndicator(
                            progress = { (vm.index + 1f) / vm.flat.size },
                            modifier = Modifier.fillMaxWidth().padding(16.dp, 6.dp),
                        )
                        StepContent(vm.index, Modifier.weight(1f)) { i ->
                            val now = i == vm.index
                            SentenceQuestionView(vm.flat[i].second, held(now, vm.answered), held(now, vm.chosen), reveal = false, onAnswer = vm::answer)
                        }
                        TextButton(onClick = { confirmQuit = true }, modifier = Modifier.align(Alignment.End).padding(8.dp)) { Text("Nộp bài") }
                    }
                }
                "result" -> {
                    val score = vm.score()
                    ResultView(
                        title = "${countUp(score)} điểm", seal = "通过",
                        passed = score >= 60,
                        subtitle = if (score >= 60) "Tốt lắm! Bạn nắm chắc từ và câu của cấp này." else "Chưa đạt (cần 60). Ôn thêm rồi thử lại nhé.",
                        wrong = vm.wrongQuestions(),
                        onAgain = { vm.start() },
                        onDone = { vm.reset() },
                    ) {
                        SectionCard {
                            vm.sections.zip(vm.sectionScores()).forEach { (s, sc) ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                    Text(s.name, modifier = Modifier.weight(1f))
                                    Text("$sc/100", fontWeight = FontWeight.SemiBold, color = if (sc >= 60) extraColors.ok else MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmQuit) AlertDialog(
        onDismissRequest = { confirmQuit = false },
        title = { Text("Nộp bài?") },
        text = { Text("Các câu chưa làm sẽ tính là sai.") },
        confirmButton = { TextButton(onClick = { confirmQuit = false; vm.finish() }) { Text("Nộp bài") } },
        dismissButton = { TextButton(onClick = { confirmQuit = false }) { Text("Làm tiếp") } },
    )
}
