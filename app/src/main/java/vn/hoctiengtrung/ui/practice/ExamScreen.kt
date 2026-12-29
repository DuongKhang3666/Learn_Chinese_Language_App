package vn.hoctiengtrung.ui.practice

import vn.hoctiengtrung.ui.components.StepContent
import vn.hoctiengtrung.ui.components.PhaseContent
import vn.hoctiengtrung.ui.components.tileSize
import vn.hoctiengtrung.ui.components.picOnly
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.layout.size
import vn.hoctiengtrung.ui.components.isPhoto
import vn.hoctiengtrung.ui.components.hasPic
import vn.hoctiengtrung.ui.components.PicText
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.BorderStroke
import vn.hoctiengtrung.ui.components.countUp
import vn.hoctiengtrung.ui.components.answerMotion
import vn.hoctiengtrung.ui.components.PressSurface
import vn.hoctiengtrung.ui.components.AnswerOption
import vn.hoctiengtrung.ui.components.AnswerMark
import vn.hoctiengtrung.ui.theme.extraColors
import android.content.Context
import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import vn.hoctiengtrung.ui.components.Button
import androidx.compose.material3.CircularProgressIndicator
import vn.hoctiengtrung.ui.components.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import vn.hoctiengtrung.ui.components.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import vn.hoctiengtrung.data.Repository
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.Celebrate
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.SectionTitle
import vn.hoctiengtrung.ui.components.TtsWarning
import vn.hoctiengtrung.ui.components.rememberAnswerHaptic

// Bản web: web/src/screens/Exam.tsx (giữ 1:1).

private const val MAX_PLAYS = 2
private const val DRAFT = "draft"

class ExamPaper(val id: Int, val level: Int, val no: Int, val sections: List<ExamPaperSection>)

/** Một trang của phần thi: một nhóm câu hỏi. */
class ExamPage(val part: ExamPart, val pi: Int, val group: ExamGroup, val gi: Int)

fun pagesOf(s: ExamPaperSection) = s.parts.flatMapIndexed { pi, p -> p.groups.mapIndexed { gi, g -> ExamPage(p, pi, g, gi) } }

/** Số thứ tự câu đầu tiên của một trang (đánh số câu như đề in). */
fun firstNumber(s: ExamPaperSection, page: Int) = 1 + pagesOf(s).take(page).sumOf { it.group.items.size }

class ExamVM(private val repo: Repository, private val prefs: SharedPreferences) : ViewModel() {
    var papers by mutableStateOf<List<ExamPaper>>(emptyList()); private set
    var phase by mutableStateOf("setup"); private set // setup | run | grade | result
    var timedMode by mutableStateOf(true)
    var paper by mutableStateOf<ExamPaper?>(null); private set
    var section by mutableIntStateOf(0); private set
    var page by mutableIntStateOf(0); private set
    var endsAt by mutableLongStateOf(0L); private set
    var now by mutableLongStateOf(System.currentTimeMillis()); private set
    val answers = mutableStateMapOf<String, Any>()
    val self = mutableStateMapOf<String, Double>()
    /** Số lần đã nghe, theo khoá nhóm / câu. */
    val plays = mutableStateMapOf<String, Int>()

    init {
        viewModelScope.launch {
            papers = withContext(Dispatchers.Default) { repo.exams().mapNotNull { e -> repo.exam(e.id)?.let { ExamPaper(it.id, it.level, it.no, parseExam(it.data)) } } }
            restore()
        }
    }

    val timed get() = phase == "run" && timedMode
    val sections get() = paper?.sections.orEmpty()
    fun best(id: Int) = prefs.getInt("paper_$id", -1)
    fun scores() = paperScores(sections, answers, self)

    fun start(p: ExamPaper) {
        paper = p; section = 0; page = 0
        answers.clear(); self.clear(); plays.clear()
        now = System.currentTimeMillis()
        endsAt = now + p.sections[0].minutes * 60_000L
        phase = "run"
        save()
    }

    fun go(p: Int) { page = p; save() }

    fun answer(key: String, v: Any) { answers[key] = v; save() }
    fun grade(key: String, v: Double) { self[key] = v; save() }

    /** Đếm một lượt nghe; false = đã hết lượt. */
    fun countPlay(key: String): Boolean {
        if (!timed) return true
        val n = plays[key] ?: 0
        if (n >= MAX_PLAYS) return false
        plays[key] = n + 1
        save()
        return true
    }

    fun tick() {
        now = System.currentTimeMillis()
        if (timed && now >= endsAt) nextSection()
    }

    fun nextSection() {
        when {
            section + 1 < sections.size -> {
                section++; page = 0
                now = System.currentTimeMillis()
                endsAt = now + sections[section].minutes * 60_000L
            }
            sections.any { s -> s.parts.any { isSelfGraded(it.kind) } } -> phase = "grade"
            else -> { finish(); return }
        }
        save()
    }

    fun finish() {
        val p = paper ?: return
        if (timedMode) {
            val score = averageScore(scores())
            prefs.edit().putInt("paper_${p.id}", maxOf(best(p.id), score)).putInt("best_${p.level}", maxOf(prefs.getInt("best_${p.level}", -1), score)).apply()
        }
        phase = "result"
        prefs.edit().remove(DRAFT).apply()
    }

    fun reset() { phase = "setup"; prefs.edit().remove(DRAFT).apply() }

    /** Giữ bài làm dở để không mất khi lỡ đóng app. */
    private fun save() {
        val p = paper ?: return
        val o = JSONObject().put("phase", phase).put("id", p.id).put("timed", timedMode).put("section", section).put("page", page).put("endsAt", endsAt)
            .put("answers", JSONObject(answers.toMap())).put("self", JSONObject(self.toMap())).put("plays", JSONObject(plays.toMap()))
        prefs.edit().putString(DRAFT, o.toString()).apply()
    }

    private fun restore() {
        val o = runCatching { JSONObject(prefs.getString(DRAFT, null) ?: return) }.getOrNull() ?: return
        val p = papers.firstOrNull { it.id == o.optInt("id") } ?: return
        runCatching {
            paper = p
            timedMode = o.getBoolean("timed")
            section = o.getInt("section").coerceIn(p.sections.indices)
            page = o.getInt("page")
            endsAt = o.getLong("endsAt")
            o.getJSONObject("answers").let { a -> a.keys().forEach { answers[it] = a.get(it) } }
            o.getJSONObject("self").let { a -> a.keys().forEach { self[it] = a.getDouble(it) } }
            o.getJSONObject("plays").let { a -> a.keys().forEach { plays[it] = a.getInt(it) } }
            phase = o.getString("phase")
        }.onFailure { reset() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExamScreen(nav: Nav) {
    val container = LocalContainer.current
    val ctx = LocalContext.current
    val vm: ExamVM = viewModel { ExamVM(container.repository, ctx.getSharedPreferences("exam", Context.MODE_PRIVATE)) }
    val speaker = container.speaker
    var ask by remember { mutableStateOf("") }
    val paper = vm.paper
    val busy = vm.phase == "run" || vm.phase == "grade"
    val onBack: () -> Unit = {
        when {
            busy -> ask = "leave"
            vm.phase == "result" -> vm.reset()
            else -> nav.back()
        }
    }
    BackHandler(enabled = vm.phase != "setup", onBack = onBack)
    DisposableEffect(Unit) { onDispose { speaker.stop() } }
    LaunchedEffect(vm.section, vm.page, vm.phase) { speaker.stop() }
    if (vm.timed) LaunchedEffect(Unit) { while (true) { vm.tick(); delay(1000) } }

    val title = if (vm.phase == "setup" || paper == null) "Thi thử HSK" else "${levelName(paper.level)} · Đề ${paper.no}"
    Scaffold(
        topBar = {
            BackTopBar(title, onBack = onBack, actions = {
                if (vm.timed) {
                    val left = ((vm.endsAt - vm.now) / 1000).coerceAtLeast(0)
                    Text(
                        "%d:%02d".format(left / 60, left % 60), modifier = Modifier.padding(end = 16.dp), style = MaterialTheme.typography.titleMedium,
                        color = if (left < 60) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                }
            })
        },
        bottomBar = {
            if (busy) Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (vm.phase == "grade") Button(onClick = { vm.finish() }, modifier = Modifier.weight(1f)) { Text("Xem kết quả") }
                else {
                    val last = vm.page + 1 >= pagesOf(vm.sections[vm.section]).size
                    OutlinedButton(onClick = { vm.go(vm.page - 1) }, enabled = vm.page > 0, modifier = Modifier.weight(1f)) { Text("Trước") }
                    Button(onClick = { if (last) ask = "next" else vm.go(vm.page + 1) }, modifier = Modifier.weight(1f)) {
                        Text(if (!last) "Tiếp" else vm.sections.getOrNull(vm.section + 1)?.let { "Sang phần ${it.name}" } ?: "Nộp bài")
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().imePadding()) {
            val stage = when {
                vm.papers.isEmpty() -> "loading"
                paper == null -> "setup"
                else -> vm.phase
            }
            PhaseContent(stage, Modifier.fillMaxSize()) {
                when (it) {
                    "loading" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    "setup" -> Setup(vm, nav)
                    "run" -> Run(vm)
                    else -> Review(vm, grading = it == "grade")
                }
            }
        }
    }

    if (ask == "leave") AlertDialog(
        onDismissRequest = { ask = "" },
        title = { Text("Bỏ bài thi?") },
        text = { Text("Bài làm sẽ không được chấm điểm.") },
        confirmButton = { TextButton(onClick = { ask = ""; vm.reset() }) { Text("Bỏ bài") } },
        dismissButton = { TextButton(onClick = { ask = "" }) { Text("Làm tiếp") } },
    )
    if (ask == "next" && vm.phase == "run") {
        val s = vm.sections[vm.section]
        val last = vm.section + 1 >= vm.sections.size
        val blank = pagesOf(s).sumOf { x ->
            x.group.items.indices.count { x.part.kind != "speak" && (vm.answers[itemKey(vm.section, x.pi, x.gi, it)] ?: "") == "" }
        }
        if (blank == 0 && last) LaunchedEffect(Unit) { ask = ""; vm.nextSection() }
        else AlertDialog(
            onDismissRequest = { ask = "" },
            title = { Text(if (last) "Nộp bài?" else "Sang phần tiếp theo?") },
            text = { Text((if (blank > 0) "Còn $blank câu chưa làm. " else "") + if (last) "Nộp rồi thì không sửa được nữa." else "Bạn sẽ không quay lại được phần này.") },
            confirmButton = { TextButton(onClick = { ask = ""; vm.nextSection() }) { Text(if (last) "Nộp bài" else "Sang phần tiếp") } },
            dismissButton = { TextButton(onClick = { ask = "" }) { Text("Làm tiếp") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Setup(vm: ExamVM, nav: Nav) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Đề soạn theo cấu trúc bài thi HSK mới (thi chính thức từ 13/12/2026): đủ số câu, đúng dạng câu và thời gian từng phần. Đạt từ $EXAM_PASS điểm trở lên là đậu.",
            style = MaterialTheme.typography.bodyLarge,
        )
        TtsWarning()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = vm.timedMode, onClick = { vm.timedMode = true }, label = { Text("Thi như thật") })
            FilterChip(selected = !vm.timedMode, onClick = { vm.timedMode = false }, label = { Text("Luyện tập") })
        }
        Text(
            if (vm.timedMode) "Có tính giờ từng phần, mỗi bài nghe tối đa hai lần, nộp bài xong mới hiện đáp án."
            else "Không tính giờ, hiện đáp án ngay, nghe bao nhiêu lần cũng được. Không lưu điểm.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        vm.papers.groupBy { it.level }.forEach { (level, list) ->
            SectionCard {
                Text(levelName(level), style = MaterialTheme.typography.titleMedium)
                Text(list[0].sections.joinToString(" · ") { "${it.name} ${it.countItems()} câu, ${it.minutes} phút" }, style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    list.forEach { p ->
                        val b = vm.best(p.id)
                        FilledTonalButton(onClick = { vm.start(p) }) {
                            Text("Đề ${p.no}")
                            if (b >= 0) Text(" · ${b}đ", fontWeight = FontWeight.Bold, color = if (b >= EXAM_PASS) extraColors.ok else MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        SectionCard(onClick = { nav.go(Routes.QUICK_TEST) }) {
            Text("Kiểm tra nhanh", style = MaterialTheme.typography.titleMedium)
            Text("Đề ngắn, câu lấy ngẫu nhiên nên mỗi lần một khác. Hợp để ôn lại từ và câu của một cấp.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Làm bài: tên phần và thanh tiến độ đứng yên, chỉ nhóm câu hỏi trượt khi chuyển nhóm. */
@Composable
private fun Run(vm: ExamVM) {
    val sections = vm.sections
    // Đánh số nhóm liền mạch qua các phần để sang phần mới cũng trượt đúng chiều.
    val steps = remember(sections) { sections.flatMapIndexed { si, s -> pagesOf(s).indices.map { si to it } } }
    val step = steps.indexOf(vm.section to vm.page).coerceAtLeast(0)
    val (section, page) = steps.getOrNull(step) ?: return
    val count = steps.count { it.first == section }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text("Phần ${section + 1}: ${sections[section].name}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text("Nhóm ${page + 1}/$count", style = MaterialTheme.typography.labelLarge)
            }
            LinearProgressIndicator(progress = { (page + 1f) / count }, modifier = Modifier.fillMaxWidth())
        }
        StepContent(step, Modifier.weight(1f)) { i ->
            val (si, pi) = steps.getOrNull(i) ?: return@StepContent
            val s = sections[si]
            val cur = remember(s, pi) { pagesOf(s)[pi] }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(cur.part.hint, style = MaterialTheme.typography.bodyLarge)
                GroupView(vm, s.name == "Nghe", cur, si, firstNumber(s, pi), reveal = false)
            }
        }
    }
}

/** Màn tự chấm (grade) và màn kết quả (result). */
@Composable
private fun Review(vm: ExamVM, grading: Boolean) {
    val paper = vm.paper ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (grading) Text("So bài của bạn với bài mẫu rồi tự chấm. Phần trắc nghiệm app đã chấm xong.", style = MaterialTheme.typography.bodyLarge)
        else {
            val scores = remember { vm.scores() }
            val total = averageScore(scores)
            val passed = total >= EXAM_PASS
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Celebrate("通过", party = passed)
                Text("${countUp(total)} điểm", style = MaterialTheme.typography.displayMedium)
                Text(
                    if (passed) "Đậu! Bạn đã sẵn sàng cho ${levelName(paper.level)}." else "Chưa đạt (cần $EXAM_PASS). Xem lại câu sai rồi thử lại nhé.",
                    style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                )
                SectionCard {
                    paper.sections.forEachIndexed { i, s ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text(s.name, modifier = Modifier.weight(1f))
                            Text("${scores[i]}/100", fontWeight = FontWeight.SemiBold, color = if (scores[i] >= EXAM_PASS) extraColors.ok else MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Button(onClick = { vm.reset() }, modifier = Modifier.fillMaxWidth()) { Text("Chọn đề khác") }
            }
            SectionTitle("Xem lại câu sai")
        }
        paper.sections.forEachIndexed { si, s ->
            pagesOf(s).forEachIndexed { page, x ->
                val show = if (grading) isSelfGraded(x.part.kind) else x.group.items.indices.any {
                    val k = itemKey(si, x.pi, x.gi, it)
                    itemScore(x.part.kind, x.group.items[it], vm.answers[k], vm.self[k]) < 0.75
                }
                if (show) {
                    Text("${s.name} · Dạng ${x.pi + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                    GroupView(vm, s.name == "Nghe", x, si, firstNumber(s, page), reveal = true)
                }
            }
        }
    }
}

private fun allPics(l: List<ExamText>) = l.all { !it.ruby && picOnly(it.plain) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZhText(t: ExamText, modifier: Modifier = Modifier) {
    if (!t.ruby) {
        if (hasPic(t.plain)) PicText(t.plain, modifier, when { isPhoto(t.plain) -> 220.dp; picOnly(t.plain) -> 88.dp; else -> 48.dp })
        else Text(t.plain, modifier = modifier, fontSize = 18.sp, lineHeight = 29.sp)
        return
    }
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        t.tokens.forEach { (zh, py) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PinyinText(py.ifEmpty { " " }, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp))
                Text(zh, fontSize = 20.sp, lineHeight = 26.sp)
            }
        }
    }
}

@Composable
private fun PlayButton(vm: ExamVM, key: String, lines: List<Pair<String, String>>, label: String) {
    val speaker = LocalContainer.current.speaker
    val left = (MAX_PLAYS - (vm.plays[key] ?: 0)).coerceAtLeast(0)
    FilledTonalButton(onClick = { if (vm.countPlay(key)) speaker.speakDialogue(lines) }, enabled = !vm.timed || left > 0) {
        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(label + if (vm.timed) " (còn $left lần)" else "")
    }
}

@Composable
private fun Transcript(lines: List<Pair<String, String>>) {
    lines.forEach { (sp, t) -> Text((if (sp.isEmpty()) "" else "$sp：") + t, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupView(vm: ExamVM, listening: Boolean, x: ExamPage, si: Int, first: Int, reveal: Boolean) {
    val g = x.group
    val kind = x.part.kind
    val base = "$si.${x.pi}.${x.gi}"
    val single = g.items.singleOrNull()
    val haptic = rememberAnswerHaptic()
    val practice = !vm.timedMode
    val choose = { key: String, v: Int, item: ExamItem ->
        if (!reveal && !(practice && key in vm.answers)) {
            if (practice) haptic(v == item.right)
            vm.answer(key, v)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (g.audio.isNotEmpty()) SectionCard {
            PlayButton(vm, base, if (listening && single?.spoken != null) g.audio + ("" to single.spoken) else g.audio, if (listening) "Nghe" else "Nghe đoạn văn")
            if (reveal) Transcript(g.audio)
        }
        if (g.text.isNotEmpty()) SectionCard { g.text.forEach { ZhText(it, Modifier.padding(bottom = 8.dp)) } }
        if (g.bank.isNotEmpty() && allPics(g.bank)) SectionCard {
            g.bank.withIndex().chunked(3).forEach { row ->
                Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { (i, b) ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${'A' + i}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            PicText(b.plain, size = tileSize(b.plain))
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        } else if (g.bank.isNotEmpty()) SectionCard {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                g.bank.forEachIndexed { i, b ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Letter(i)
                        ZhText(b)
                    }
                }
            }
        }
        g.items.forEachIndexed { ii, item ->
            val key = "$base.$ii"
            val a = vm.answers[key]
            val show = reveal || (practice && a is Int)
            SectionCard {
                Row {
                    Text("${first + ii}", modifier = Modifier.width(32.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 27.sp)
                    Column(Modifier.weight(1f)) {
                        if (item.audio.isNotEmpty()) PlayButton(vm, key, item.audio, "Nghe")
                        if (item.spoken != null && single == null) PlayButton(vm, key, listOf("" to item.spoken), "Nghe câu hỏi")
                        if (item.audio.isNotEmpty() && show) Transcript(item.audio)
                        if (item.q != null && !(listening && item.spoken != null && !show)) ZhText(item.q)
                        if (item.words != null) Text("Từ bắt buộc: ${item.words}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                    }
                }
                if (item.options.isNotEmpty() && allPics(item.options)) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item.options.forEachIndexed { oi, o ->
                        Choice(oi, a, item.right, show, Modifier.weight(1f), { choose(key, oi, item) }, letter = true) {
                            Box(Modifier.fillMaxWidth().padding(6.dp)) {
                                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${'A' + oi}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Box(Modifier.heightIn(min = 80.dp), contentAlignment = Alignment.Center) { PicText(o.plain, size = tileSize(o.plain)) }
                                }
                                if (show && (oi == item.right || oi == a)) Icon(
                                    if (oi == item.right) Icons.Filled.Check else Icons.Filled.Close, contentDescription = if (oi == item.right) "Đúng" else "Sai",
                                    tint = if (oi == item.right) extraColors.ok else MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.TopEnd).size(20.dp),
                                )
                            }
                        }
                    }
                } else if (item.options.isNotEmpty()) Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item.options.forEachIndexed { oi, o ->
                        Choice(oi, a, item.right, show, Modifier.fillMaxWidth(), { choose(key, oi, item) }) { Letter(oi); ZhText(o, Modifier.weight(1f)) }
                    }
                } else if (g.bank.isNotEmpty()) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    g.bank.indices.forEach { oi ->
                        Choice(
                            oi, a, item.right, show, Modifier.weight(1f).semantics { contentDescription = "Đáp án ${'A' + oi}" }, { choose(key, oi, item) }, letter = true,
                        ) { Text("${'A' + oi}", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
                    }
                }
                val typed = a as? String ?: ""
                if (kind == "type" || kind == "short") OutlinedTextField(
                    typed, { vm.answer(key, it) }, readOnly = reveal, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    placeholder = { Text(if (kind == "type") "Gõ chữ Hán" else "Trả lời bằng tiếng Trung") },
                )
                if (kind == "write") {
                    OutlinedTextField(
                        typed, { vm.answer(key, it) }, readOnly = reveal, minLines = if (item.minChars > 0) 8 else 2, modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        placeholder = { Text("Viết ở đây (hoặc viết ra giấy)") },
                    )
                    if (item.minChars > 0) Text("${hanCount(typed)}/${item.minChars} chữ", style = MaterialTheme.typography.labelLarge)
                }
                if (kind == "speak" && !reveal) Text(
                    "Nói to câu trả lời. Nộp bài xong, bạn nghe bài mẫu và tự chấm.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
                )
                if (reveal && item.sample != null) Column(
                    Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(if (kind == "type" || kind == "short") "Đáp án" else "Bài mẫu", style = MaterialTheme.typography.labelLarge)
                    Text(item.sample, fontSize = 17.sp, lineHeight = 28.sp)
                    if (kind == "speak") PlayButton(vm, "$key.mẫu", listOf("" to item.sample), "Nghe bài mẫu")
                }
                if (reveal && isSelfGraded(kind)) SelfGrade(kind, vm.self[key] ?: itemScore(kind, item, a, null), enabled = vm.phase == "grade") { vm.grade(key, it) }
            }
        }
    }
}

@Composable
private fun Letter(i: Int) = Text("${'A' + i}", modifier = Modifier.width(24.dp), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

@Composable
private fun Choice(
    i: Int, answer: Any?, right: Int, show: Boolean, modifier: Modifier, onClick: () -> Unit, letter: Boolean = false,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val picked = i == answer
    val mark = when { show && i == right -> AnswerMark.CORRECT; show && picked -> AnswerMark.WRONG; else -> AnswerMark.NONE }
    if (!letter) return AnswerOption(mark, show && mark == AnswerMark.NONE, onClick, modifier, picked = picked, enabled = !show, start = true, content = content)
    val cs = MaterialTheme.colorScheme
    val (bg, line) = when {
        mark == AnswerMark.CORRECT -> extraColors.okContainer to extraColors.ok
        mark == AnswerMark.WRONG -> cs.errorContainer to cs.error
        picked -> cs.primaryContainer to cs.primary
        else -> cs.surfaceContainerLowest to cs.outlineVariant
    }
    PressSurface(
        onClick, modifier.answerMotion(mark), !show, RoundedCornerShape(12.dp), bg, cs.onSurface, line, BorderStroke(1.5.dp, line),
        contentPadding = PaddingValues(0.dp), content = content,
    )
}

private val GRADES = listOf(0.0 to "Chưa làm được", 0.5 to "Tạm được", 0.75 to "Khá", 1.0 to "Tốt")
private val SHORT_GRADES = listOf(0.0 to "Sai", 1.0 to "Đúng")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelfGrade(kind: String, value: Double, enabled: Boolean, onChange: (Double) -> Unit) {
    Text("Tự chấm" + if (kind == "short") "" else ": đủ ý, đúng ngữ pháp, dùng từ hợp, đủ số chữ", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (if (kind == "short") SHORT_GRADES else GRADES).forEach { (v, l) -> FilterChip(selected = value == v, onClick = { onChange(v) }, enabled = enabled, label = { Text(l) }) }
    }
}
