package vn.hoctiengtrung.ui.quiz

import vn.hoctiengtrung.ui.components.held
import vn.hoctiengtrung.ui.components.SheetSlot
import vn.hoctiengtrung.ui.components.PhaseContent
import vn.hoctiengtrung.ui.components.countUp
import vn.hoctiengtrung.ui.components.StepContent
import vn.hoctiengtrung.ui.components.StudyBar
import vn.hoctiengtrung.ui.components.AnswerSheet
import vn.hoctiengtrung.ui.components.Celebrate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import vn.hoctiengtrung.ui.components.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import vn.hoctiengtrung.ui.components.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.Repository
import vn.hoctiengtrung.data.StudyItem
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard

class QuizVM(private val repo: Repository) : ViewModel() {
    var started by mutableStateOf(false); private set
    var loading by mutableStateOf(false); private set
    var questions by mutableStateOf<List<Question>>(emptyList()); private set
    var index by mutableIntStateOf(0)
    var chosen by mutableIntStateOf(-1)
    var correct by mutableIntStateOf(0); private set
    val wrong = mutableStateListOf<StudyItem>()
    val types = mutableStateListOf(*QType.entries.toTypedArray())
    var count by mutableIntStateOf(10)

    fun start() {
        viewModelScope.launch {
            loading = true
            val pool = repo.practicePool(count)
            val maxLevel = pool.maxOfOrNull { it.level }?.coerceAtLeast(1) ?: 1
            val distractors = repo.distractors(maxLevel, 40)
            questions = buildQuestions(pool.take(count), pool + distractors, types.toList().ifEmpty { QType.entries })
            index = 0; chosen = -1; correct = 0; wrong.clear()
            started = true
            loading = false
        }
    }

    fun choose(i: Int) {
        chosen = i
        val q = questions[index]
        if (i == q.answerIndex) correct++ else wrong += q.item
    }

    fun next() { index++; chosen = -1 }
    fun reset() { started = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizScreen(nav: Nav) {
    val container = LocalContainer.current
    val vm: QuizVM = viewModel { QuizVM(container.repository) }

    val active = vm.started && !vm.loading && vm.index < vm.questions.size
    Scaffold(
        topBar = {
            if (active) StudyBar("Trắc nghiệm", vm.index + 1, vm.questions.size, onBack = { nav.back() })
            else BackTopBar("Trắc nghiệm", onBack = { nav.back() })
        },
        bottomBar = {
            SheetSlot(if (active && vm.chosen >= 0) {
                val q = vm.questions[vm.index]
                val ok = vm.chosen == q.answerIndex
                val next = if (vm.index + 1 < vm.questions.size) "Câu tiếp" else "Xem kết quả"
                ({ AnswerSheet(ok, next, { vm.next() }, if (ok) null else ({ WordLine(q.item) })) })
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
                    Text("Ôn nhanh bằng câu hỏi ngẫu nhiên từ những từ bạn đã học.", style = MaterialTheme.typography.bodyLarge)
                    SectionCard {
                        Text("Dạng câu hỏi", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QType.entries.forEach { t ->
                                FilterChip(
                                    selected = t in vm.types,
                                    onClick = { if (t in vm.types) { if (vm.types.size > 1) vm.types.remove(t) } else vm.types.add(t) },
                                    label = { Text(t.title) },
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
                "result" -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val good = vm.correct * 10 >= vm.questions.size * 7
                    Celebrate(if (vm.correct == vm.questions.size) "满分" else "真棒", party = good)
                    Text("${countUp(vm.correct)}/${vm.questions.size}", style = MaterialTheme.typography.displayMedium)
                    Text(
                        when {
                            vm.correct == vm.questions.size -> "Tuyệt vời! Không sai câu nào."
                            vm.correct * 10 >= vm.questions.size * 7 -> "Tốt lắm! Tiếp tục phát huy."
                            else -> "Cần ôn thêm một chút nhé."
                        },
                        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                    )
                    val wrong = vm.wrong.distinctBy { it.key }
                    if (wrong.isNotEmpty()) SectionCard {
                        Text("Từ trả lời sai", style = MaterialTheme.typography.titleSmall)
                        wrong.forEach {
                            Column(Modifier.padding(vertical = 4.dp)) {
                                Text(it.hanzi, style = MaterialTheme.typography.titleLarge)
                                PinyinText(it.pinyin, style = MaterialTheme.typography.bodyMedium)
                                Text(it.meaning, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                            }
                        }
                    }
                    Button(onClick = { vm.start() }, modifier = Modifier.fillMaxWidth()) { Text("Làm lượt mới") }
                    OutlinedButton(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth()) { Text("Xong") }
                }
                else -> {
                    StepContent(vm.index.coerceAtMost(vm.questions.lastIndex)) { i ->
                        QuestionView(vm.questions.getOrNull(i) ?: return@StepContent, held(i == vm.index, vm.chosen), onChoose = { vm.choose(it) })
                    }
                }
            }
        }
    }
}
