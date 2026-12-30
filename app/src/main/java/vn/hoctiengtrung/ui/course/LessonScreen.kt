package vn.hoctiengtrung.ui.course

import vn.hoctiengtrung.ui.components.held
import vn.hoctiengtrung.ui.components.SheetSlot
import vn.hoctiengtrung.ui.components.PhaseContent
import vn.hoctiengtrung.ui.quiz.WordLine
import vn.hoctiengtrung.ui.components.StepContent
import vn.hoctiengtrung.ui.components.StudyBar
import vn.hoctiengtrung.ui.components.AnswerSheet
import vn.hoctiengtrung.ui.theme.extraColors
import vn.hoctiengtrung.ui.components.Celebrate
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import vn.hoctiengtrung.ui.components.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.PathItem
import vn.hoctiengtrung.data.Repository
import vn.hoctiengtrung.data.StudyItem
import vn.hoctiengtrung.data.WORK_LEVEL
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.LocalSettings
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.TtsWarning
import vn.hoctiengtrung.ui.components.WordDetails
import vn.hoctiengtrung.ui.quiz.Question
import vn.hoctiengtrung.ui.quiz.QuestionView
import vn.hoctiengtrung.ui.quiz.buildQuestion
import vn.hoctiengtrung.ui.quiz.buildQuestions

class LessonVM(private val repo: Repository, val level: Int, val lesson: Int) : ViewModel() {
    enum class Phase { OVERVIEW, LEARN, QUIZ, RESULT }

    /** Cả bài. */
    var all by mutableStateOf<List<StudyItem>>(emptyList()); private set
    /** Từ đã học từ trước (ở bài khác hoặc tự thêm). */
    var known by mutableStateOf<Set<String>>(emptySet()); private set
    /** Các từ học và kiểm tra lần này: mặc định bỏ qua từ đã biết. */
    var words by mutableStateOf<List<StudyItem>>(emptyList()); private set
    var topic by mutableStateOf(""); private set
    var phase by mutableStateOf(Phase.OVERVIEW)
    var learnIndex by mutableIntStateOf(0)
    var questions by mutableStateOf<List<Question>>(emptyList()); private set
    var qIndex by mutableIntStateOf(0)
    var chosen by mutableIntStateOf(-1)
    val results = mutableStateMapOf<String, Boolean>()
    val wrong = mutableStateListOf<StudyItem>()
    var next by mutableStateOf<PathItem?>(null); private set
    var loading by mutableStateOf(true); private set
    var alreadyDone by mutableStateOf(false); private set
    private var pool: List<StudyItem> = emptyList()
    private val requeued = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            all = repo.lessonWords(level, lesson)
            known = repo.learnedKeys(all.map { it.key })
            words = all.filter { it.key !in known }.ifEmpty { all }
            topic = repo.lessonInfo(level, lesson)?.title.orEmpty()
            alreadyDone = repo.isLessonDone(level, lesson)
            loading = false
        }
    }

    fun studyAll(on: Boolean) { words = if (on) all else all.filter { it.key !in known } }

    fun startQuiz() {
        viewModelScope.launch {
            pool = all + repo.distractors(level, 30)
            questions = buildQuestions(words.shuffled(), pool)
            qIndex = 0; chosen = -1
            results.clear(); wrong.clear(); requeued.clear()
            phase = Phase.QUIZ
        }
    }

    fun choose(i: Int) {
        chosen = i
        val q = questions[qIndex]
        val ok = i == q.answerIndex
        // Lần trả lời đầu tiên cho mỗi từ mới được tính.
        if (q.item.key !in results) results[q.item.key] = ok
        if (!ok) {
            wrong += q.item
            // Câu sai được hỏi lại một lần ở cuối bài (đáp án xáo lại).
            if (requeued.add(q.item.key)) questions = questions + buildQuestion(q.item, q.type, pool)
        }
    }

    fun nextQuestion() {
        if (qIndex + 1 < questions.size) {
            qIndex++; chosen = -1
        } else finish()
    }

    private fun finish() {
        viewModelScope.launch {
            val score = if (words.isEmpty()) 0 else results.count { it.value } * 100 / words.size
            repo.completeLesson(level, lesson, results.toMap(), score)
            next = if (level == WORK_LEVEL) null else repo.nextItem()
            phase = Phase.RESULT
        }
    }
}

@Composable
fun LessonScreen(nav: Nav, level: Int, lesson: Int) {
    val container = LocalContainer.current
    val vm: LessonVM = viewModel(key = "lesson-$level-$lesson") { LessonVM(container.repository, level, lesson) }
    val title = "${levelName(level)} · Bài $lesson"

    Scaffold(
        topBar = {
            when {
                !vm.loading && vm.phase == LessonVM.Phase.LEARN -> StudyBar(title, vm.learnIndex + 1, vm.words.size, onBack = { nav.back() })
                !vm.loading && vm.phase == LessonVM.Phase.QUIZ -> StudyBar(title, vm.qIndex + 1, vm.questions.size, onBack = { nav.back() })
                else -> BackTopBar(title, onBack = { nav.back() })
            }
        },
        bottomBar = {
            val q = vm.questions.getOrNull(vm.qIndex)
            SheetSlot(if (vm.phase == LessonVM.Phase.QUIZ && vm.chosen >= 0 && q != null) {
                val ok = vm.chosen == q.answerIndex
                val next = if (vm.qIndex + 1 < vm.questions.size) "Câu tiếp" else "Xem kết quả"
                ({ AnswerSheet(ok, next, { vm.nextQuestion() }, if (ok) null else ({ WordLine(q.item) })) })
            } else null)
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (vm.loading) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
                return@Box
            }
            PhaseContent(vm.phase) { phase ->
                when (phase) {
                    LessonVM.Phase.OVERVIEW -> Overview(vm)
                    LessonVM.Phase.LEARN -> Learn(vm, onWrite = { nav.go(Routes.writing(it)) })
                    LessonVM.Phase.QUIZ -> Quiz(vm)
                    LessonVM.Phase.RESULT -> Result(vm, nav)
                }
            }
        }
    }
}

@Composable
private fun Overview(vm: LessonVM) {
    val repo = LocalContainer.current.repository
    val settings = LocalSettings.current
    val newToday by remember { repo.newToday() }.collectAsState(initial = 0)
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f)) {
            item {
                Column(Modifier.padding(16.dp)) {
                    TtsWarning()
                    if (!vm.alreadyDone && newToday >= settings.newPerDay) {
                        SectionCard(container = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.padding(bottom = 12.dp)) {
                            Text("Hôm nay bạn đã học $newToday/${settings.newPerDay} từ mới", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Học thêm vẫn được, nhưng vài ngày tới số từ cần ôn sẽ tăng nhanh. Nên ôn tập xong rồi để mai học bài này.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    if (vm.alreadyDone) {
                        Text("Bạn đã học bài này. Có thể xem lại hoặc làm lại bài kiểm tra.", style = MaterialTheme.typography.bodySmall, color = extraColors.ok)
                    }
                    val fresh = vm.all.size - vm.known.size
                    if (vm.topic.isNotEmpty()) Text(vm.topic, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${vm.all.size} từ" + if (vm.known.isNotEmpty() && fresh > 0) " · $fresh từ mới" else "",
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "Xem từng thẻ, nghe phát âm, rồi làm bài kiểm tra nhanh. Kết quả sẽ được đưa vào lịch ôn tập.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!vm.alreadyDone && vm.known.isNotEmpty() && fresh > 0) {
                        SectionCard(modifier = Modifier.padding(top = 12.dp), padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Học lại cả ${vm.known.size} từ đã biết", modifier = Modifier.weight(1f))
                                Switch(checked = vm.words.size == vm.all.size, onCheckedChange = { vm.studyAll(it) })
                            }
                        }
                    }
                }
            }
            itemsIndexed(vm.all, key = { _, w -> w.key }) { i, w ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${i + 1}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(28.dp), color = MaterialTheme.colorScheme.outline)
                    Text(w.hanzi, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.width(96.dp))
                    Column(Modifier.weight(1f)) {
                        PinyinText(w.pinyin, style = MaterialTheme.typography.bodyLarge)
                        Text(w.meaning, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (w.key in vm.known) Icon(Icons.Filled.Check, contentDescription = "Đã học", tint = extraColors.ok, modifier = Modifier.size(20.dp))
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { vm.startQuiz() }, modifier = Modifier.weight(1f)) { Text("Kiểm tra luôn") }
            Button(onClick = { vm.learnIndex = 0; vm.phase = LessonVM.Phase.LEARN }, modifier = Modifier.weight(1f)) { Text("Bắt đầu học") }
        }
    }
}

@Composable
private fun Learn(vm: LessonVM, onWrite: (String) -> Unit) {
    val speaker = LocalContainer.current.speaker
    val settings = LocalSettings.current
    val item = vm.words.getOrNull(vm.learnIndex) ?: return
    LaunchedEffect(item.key) {
        if (settings.autoPlayAudio && speaker.canSpeak(item.hanzi)) speaker.speak(item.hanzi)
    }
    Column(Modifier.fillMaxSize()) {
        StepContent(vm.learnIndex, Modifier.weight(1f)) { i ->
            vm.words.getOrNull(i)?.let { w -> SectionCard { WordDetails(w, Modifier.fillMaxWidth(), onWrite = onWrite) } }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = { vm.learnIndex-- },
                enabled = vm.learnIndex > 0,
                modifier = Modifier.weight(1f),
            ) { Text("Trước") }
            Button(
                onClick = { if (vm.learnIndex + 1 < vm.words.size) vm.learnIndex++ else vm.startQuiz() },
                modifier = Modifier.weight(1f),
            ) { Text(if (vm.learnIndex + 1 < vm.words.size) "Tiếp" else "Làm bài kiểm tra") }
        }
    }
}

@Composable
private fun Quiz(vm: LessonVM) {
    StepContent(vm.qIndex) { i ->
        vm.questions.getOrNull(i)?.let { q -> QuestionView(q, held(i == vm.qIndex, vm.chosen), onChoose = { vm.choose(it) }) }
    }
}

@Composable
private fun Result(vm: LessonVM, nav: Nav) {
    val correct = vm.results.count { it.value }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Celebrate(if (correct == vm.words.size) "满分" else "完成")
        Text("Hoàn thành bài ${vm.lesson}!", style = MaterialTheme.typography.headlineSmall)
        if (vm.topic.isNotEmpty()) Text(vm.topic, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Đúng $correct/${vm.words.size} từ ngay lần đầu", style = MaterialTheme.typography.titleMedium)
        Text(
            "Các từ đã được thêm vào lịch ôn tập. Từ trả lời sai sẽ được hỏi lại sớm hơn.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val wrongDistinct = vm.wrong.distinctBy { it.key }
        if (wrongDistinct.isNotEmpty()) {
            SectionCard {
                Text("Cần chú ý", style = MaterialTheme.typography.titleSmall)
                wrongDistinct.forEach {
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(it.hanzi, style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(80.dp))
                        Column {
                            PinyinText(it.pinyin, style = MaterialTheme.typography.bodyMedium)
                            Text(it.meaning, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        vm.next?.let { n ->
            Button(onClick = { nav.back(); nav.go(Routes.item(n)) }, modifier = Modifier.fillMaxWidth()) {
                Text(Routes.nextLabel(n), maxLines = 1)
            }
        }
        OutlinedButton(onClick = { vm.startQuiz() }, modifier = Modifier.fillMaxWidth()) { Text("Làm lại bài kiểm tra") }
        OutlinedButton(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth()) { Text("Xong") }
    }
}
