package vn.hoctiengtrung.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.components.AnswerMark
import vn.hoctiengtrung.ui.components.AnswerOption
import vn.hoctiengtrung.ui.components.AnswerSheet
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.Button
import vn.hoctiengtrung.ui.components.Celebrate
import vn.hoctiengtrung.ui.components.OutlinedButton
import vn.hoctiengtrung.ui.components.PhaseContent
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.SheetSlot
import vn.hoctiengtrung.ui.components.StepContent
import vn.hoctiengtrung.ui.components.StudyBar
import vn.hoctiengtrung.ui.components.countUp
import vn.hoctiengtrung.ui.components.held
import vn.hoctiengtrung.ui.components.rememberAnswerHaptic

// Khung làm bài dùng chung: từng câu, bảng đúng / sai, kết quả. Bản web: screens/Drill.tsx

class DrillVM<Q>(private val make: suspend () -> List<Q>) : ViewModel() {
    var loading by mutableStateOf(true); private set
    var qs by mutableStateOf<List<Q>>(emptyList()); private set
    var index by mutableIntStateOf(0); private set
    var chosen by mutableIntStateOf(-1); private set
    var ok by mutableStateOf(false); private set
    var correct by mutableIntStateOf(0); private set
    val wrong = mutableStateListOf<Q>()

    init { start() }

    fun start() {
        viewModelScope.launch {
            loading = true
            qs = make()
            index = 0; chosen = -1; correct = 0; wrong.clear()
            loading = false
        }
    }

    fun answer(choice: Int, right: Boolean) {
        chosen = choice; ok = right
        if (right) correct++ else wrong += qs[index]
    }

    fun next() { index++; chosen = -1 }
}

/** Nút sang bài sau ở màn kết quả. */
class NextSet(val label: String, val go: () -> Unit)

/**
 * [view]: hiện câu hỏi; chosen = -1 là chưa trả lời; gọi answer(lựa chọn, đúng hay không).
 * [explain]: lời giải trong bảng kết quả. [review]: một dòng trong danh sách câu sai.
 */
@Composable
fun <Q> DrillScreen(
    nav: Nav, store: String, title: String, make: suspend () -> List<Q>,
    view: @Composable (q: Q, chosen: Int, answer: (Int, Boolean) -> Unit) -> Unit,
    explain: @Composable (q: Q, ok: Boolean) -> Unit,
    review: @Composable (Q) -> Unit,
    onAnswer: (Q, Boolean) -> Unit = { _, _ -> },
    onDone: (correct: Int, total: Int) -> Unit = { _, _ -> },
    next: NextSet? = null,
    /** Khung câu hỏi đã tự rung khi trả lời. */
    silent: Boolean = false,
) {
    val vm: DrillVM<Q> = viewModel(key = "drill:$store") { DrillVM(make) }
    val haptic = rememberAnswerHaptic()
    val total = vm.qs.size
    val active = !vm.loading && vm.index < total
    Scaffold(
        topBar = {
            if (active) StudyBar(title, vm.index + 1, total, onBack = { nav.back() }) else BackTopBar(title, onBack = { nav.back() })
        },
        bottomBar = {
            SheetSlot(if (active && vm.chosen >= 0) {
                val q = vm.qs[vm.index]
                val ok = vm.ok
                val label = if (vm.index + 1 < total) "Câu tiếp" else "Xem kết quả"
                ({ AnswerSheet(ok, label, { vm.next() }) { explain(q, ok) } })
            } else null)
        },
    ) { padding ->
        PhaseContent(if (vm.loading) "loading" else if (active) "run" else "result", Modifier.padding(padding).fillMaxSize()) { stage ->
            when (stage) {
                "loading" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                "run" -> StepContent(vm.index.coerceAtMost(total - 1)) { i ->
                    val q = vm.qs.getOrNull(i) ?: return@StepContent
                    val chosen = held(i == vm.index, vm.chosen)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        view(q, chosen) { c, right ->
                            if (i == vm.index && vm.chosen < 0) {
                                if (!silent) haptic(right)
                                vm.answer(c, right)
                                onAnswer(q, right)
                                if (vm.index + 1 == total) onDone(vm.correct, total)
                            }
                        }
                    }
                }
                else -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (total > 0) Celebrate(if (vm.correct == total) "满分" else "真棒", party = vm.correct * 10 >= total * 7)
                    Text("${countUp(vm.correct)}/$total", style = MaterialTheme.typography.displayMedium)
                    Text(
                        when {
                            total == 0 -> "Chưa có câu nào ở phần này."
                            vm.correct == total -> "Tuyệt vời! Không sai câu nào."
                            vm.correct * 10 >= total * 7 -> "Tốt lắm! Tiếp tục phát huy."
                            else -> "Cần luyện thêm một chút nhé."
                        },
                        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                    )
                    if (vm.wrong.isNotEmpty()) SectionCard {
                        Text("Câu trả lời sai", style = MaterialTheme.typography.titleSmall)
                        vm.wrong.forEachIndexed { i, q ->
                            if (i > 0) HorizontalDivider()
                            Column(Modifier.fillMaxWidth().padding(PaddingValues(vertical = 8.dp))) { review(q) }
                        }
                    }
                    if (next == null) Button(onClick = { vm.start() }, modifier = Modifier.fillMaxWidth()) { Text("Làm lượt mới") }
                    else {
                        Button(onClick = next.go, modifier = Modifier.fillMaxWidth()) { Text(next.label) }
                        OutlinedButton(onClick = { vm.start() }, modifier = Modifier.fillMaxWidth()) { Text("Làm lại") }
                    }
                    OutlinedButton(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth()) { Text("Xong") }
                }
            }
        }
    }
}

/** Các lựa chọn trắc nghiệm của một câu; đúng tô xanh, chọn sai tô đỏ. [columns] = 2: xếp thành hai cột. */
@Composable
fun <T> DrillOptions(items: List<T>, answer: Int, chosen: Int, onPick: (Int) -> Unit, columns: Int = 1, content: @Composable RowScope.(T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.withIndex().chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (i, o) ->
                    val mark = if (chosen < 0) AnswerMark.NONE else if (i == answer) AnswerMark.CORRECT else if (i == chosen) AnswerMark.WRONG else AnswerMark.NONE
                    AnswerOption(mark, dim = chosen >= 0 && mark == AnswerMark.NONE, onClick = { onPick(i) }, modifier = Modifier.weight(1f), enabled = chosen < 0) { content(o) }
                }
            }
        }
    }
}
