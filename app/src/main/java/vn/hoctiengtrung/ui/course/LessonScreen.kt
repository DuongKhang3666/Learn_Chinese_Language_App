package vn.hoctiengtrung.ui.course

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.tts.Speaker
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

    var words by mutableStateOf<List<StudyItem>>(emptyList()); private set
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
            words = repo.lessonWords(level, lesson)
            alreadyDone = repo.isLessonDone(level, lesson)
            loading = false
        }
    }

    fun startQuiz() {
        viewModelScope.launch {
            pool = words + repo.distractors(level, 30)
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
            next = repo.nextItem()
            phase = Phase.RESULT
        }
    }
}

@Composable
fun LessonScreen(nav: Nav, level: Int, lesson: Int) {
    val container = LocalContainer.current
    val vm: LessonVM = viewModel(key = "lesson-$level-$lesson") { LessonVM(container.repository, level, lesson) }
    val title = "${levelName(level)} · Bài $lesson"

    Scaffold(topBar = { BackTopBar(title, onBack = { nav.back() }) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (vm.loading) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
                return@Box
            }
            AnimatedContent(vm.phase, label = "phase") { phase ->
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
                        Text("Bạn đã học bài này — có thể xem lại hoặc làm lại bài kiểm tra.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Text("${vm.words.size} từ trong bài", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Xem từng thẻ, nghe phát âm, rồi làm bài kiểm tra nhanh. Kết quả sẽ được đưa vào lịch ôn tập.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            itemsIndexed(vm.words, key = { _, w -> w.key }) { i, w ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${i + 1}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(28.dp), color = MaterialTheme.colorScheme.outline)
                    Text(w.hanzi, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.width(96.dp))
                    Column(Modifier.weight(1f)) {
                        PinyinText(w.pinyin, style = MaterialTheme.typography.bodyLarge)
                        Text(w.meaning, style = MaterialTheme.typography.bodySmall, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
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
        if (settings.autoPlayAudio && speaker.status.value == Speaker.Status.READY) speaker.speak(item.hanzi)
    }
    Column(Modifier.fillMaxSize()) {
        LinearProgressIndicator(
            progress = { (vm.learnIndex + 1f) / vm.words.size },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Text(
            "${vm.learnIndex + 1}/${vm.words.size}",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SectionCard {
                WordDetails(item, Modifier.fillMaxWidth(), onWrite = onWrite)
            }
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
    val q = vm.questions.getOrNull(vm.qIndex) ?: return
    Column(Modifier.fillMaxSize()) {
        LinearProgressIndicator(
            progress = { (vm.qIndex + 1f) / vm.questions.size },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            QuestionView(q, vm.chosen, onChoose = { vm.choose(it) })
        }
        if (vm.chosen >= 0) {
            val ok = vm.chosen == q.answerIndex
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(
                    if (ok) "Chính xác! 👍" else "Chưa đúng — ${q.item.hanzi} (${q.item.pinyin}): ${q.item.meaning}",
                    color = if (ok) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { vm.nextQuestion() }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (vm.qIndex + 1 < vm.questions.size) "Câu tiếp" else "Xem kết quả")
                }
            }
        }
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
        Text(if (correct == vm.words.size) "🎉" else "💪", style = MaterialTheme.typography.displayLarge)
        Text("Hoàn thành bài ${vm.lesson}!", style = MaterialTheme.typography.headlineSmall)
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
