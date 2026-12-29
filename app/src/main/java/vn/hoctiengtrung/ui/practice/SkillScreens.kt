package vn.hoctiengtrung.ui.practice

import vn.hoctiengtrung.ui.components.WordTiles
import vn.hoctiengtrung.ui.components.Reveal
import vn.hoctiengtrung.ui.components.PhaseContent
import vn.hoctiengtrung.ui.components.StepContent
import vn.hoctiengtrung.ui.components.StudyBar
import vn.hoctiengtrung.ui.components.held
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hoctiengtrung.ui.theme.extraColors
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import vn.hoctiengtrung.ui.components.Button
import androidx.compose.material3.FilledIconButton
import vn.hoctiengtrung.ui.components.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.content.SentenceRow
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import java.text.Normalizer

// ====================================================================== chấm điểm

private fun isHan(c: Char) = Character.UnicodeScript.of(c.code) == Character.UnicodeScript.HAN

/** Pinyin không dấu của một âm tiết ("hǎo" → "hao", "lǜ" → "lv"). */
private fun plain(py: String) =
    Normalizer.normalize(py.lowercase().replace("ü", "v"), Normalizer.Form.NFD).filter { it in 'a'..'z' }

/** Thanh điệu của một âm tiết pinyin (có dấu, hoặc dạng "hao3"): 1–4, 5 = thanh nhẹ. */
fun toneOf(py: String): Int {
    py.lastOrNull()?.digitToIntOrNull()?.let { return if (it in 1..4) it else 5 }
    val d = Normalizer.normalize(py.lowercase(), Normalizer.Form.NFD)
    return when {
        '̄' in d -> 1
        '́' in d -> 2
        '̌' in d -> 3
        '̀' in d -> 4
        else -> 5
    }
}

/** Trạng thái từng chữ của câu mẫu sau khi chấm. */
const val M_MISS = 0
const val M_OK = 1
const val M_TONE = 2

/**
 * Pinyin theo ngữ cảnh cho từng chữ Hán của câu mẫu ("hao3"…), dò theo pinyin của cả câu nên đúng
 * cả chữ đa âm. [readings] = các cách đọc của chữ (bảng chữ). Không dò được thì trả về rỗng.
 */
fun sentencePinyin(zh: String, pinyin: String, readings: Map<Char, List<String>>): List<String> {
    // Chuỗi chữ cái không dấu + thanh của từng chữ cái (dấu thanh gắn vào nguyên âm đứng trước nó).
    val letters = StringBuilder()
    val tones = mutableListOf<Int>()
    Normalizer.normalize(pinyin.lowercase(), Normalizer.Form.NFD).forEach { c ->
        when (c) {
            '̄' -> if (tones.isNotEmpty()) tones[tones.size - 1] = 1
            '́' -> if (tones.isNotEmpty()) tones[tones.size - 1] = 2
            '̌' -> if (tones.isNotEmpty()) tones[tones.size - 1] = 3
            '̀' -> if (tones.isNotEmpty()) tones[tones.size - 1] = 4
            '̈' -> if (letters.isNotEmpty()) letters.setCharAt(letters.length - 1, 'v')
            else -> if (c in 'a'..'z') { letters.append(c); tones += 0 }
        }
    }
    val text = letters.toString()
    val out = mutableListOf<String>()
    var pos = 0
    for (ch in zh) {
        if (!isHan(ch)) continue
        val cands = readings[ch].orEmpty().map(::plain).filter { it.isNotEmpty() }.distinct().sortedByDescending { it.length }
        val hit = cands.firstOrNull { text.startsWith(it, pos) } ?: return emptyList()
        val t = (pos until pos + hit.length).map { tones[it] }.firstOrNull { it > 0 } ?: 5
        out += hit + t
        pos += hit.length
    }
    return out
}

/** Các cách đọc của từng chữ, từ cột pinyin của bảng chữ ("hǎo,hào" hoặc "hǎo hào"). */
fun readingsOf(rows: List<vn.hoctiengtrung.data.content.CharEntity>): Map<Char, List<String>> =
    rows.associate { r -> r.ch[0] to r.pinyin.split(' ', ',', ';').filter { it.isNotBlank() } }

/**
 * So khớp câu mẫu với câu người học nói/viết (chỉ tính chữ Hán), bằng LCS.
 * Khi [byPinyin]: chữ khác nhưng cùng âm vẫn tính là khớp (máy nhận giọng hay ra chữ đồng âm);
 * nếu cùng âm mà khác thanh thì đánh dấu [M_TONE] (tính nửa điểm).
 * [targetPy] = pinyin theo ngữ cảnh của từng chữ câu mẫu (có thể rỗng), [pinyin] = bảng pinyin chữ.
 * Trả về trạng thái từng chữ của câu mẫu và điểm 0–100.
 */
fun matchScore(
    target: String, got: String, pinyin: Map<Char, String>, byPinyin: Boolean, targetPy: List<String> = emptyList(),
): Pair<List<Int>, Int> {
    val a = target.filter(::isHan)
    val b = got.filter(::isHan)
    if (a.isEmpty()) return emptyList<Int>() to 0
    fun pyA(i: Int) = targetPy.getOrNull(i) ?: pinyin[a[i]]
    fun same(i: Int, y: Char): Boolean {
        if (a[i] == y) return true
        if (!byPinyin) return false
        val pa = pyA(i) ?: return false
        val pb = pinyin[y] ?: return false
        return plain(pa) == plain(pb)
    }
    val dp = Array(a.length + 1) { IntArray(b.length + 1) }
    for (i in a.indices.reversed()) for (j in b.indices.reversed()) {
        dp[i][j] = if (same(i, b[j])) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
    }
    val st = MutableList(a.length) { M_MISS }
    var i = 0; var j = 0
    while (i < a.length && j < b.length) {
        when {
            same(i, b[j]) -> {
                val pa = pyA(i); val pb = pinyin[b[j]]
                st[i] = if (a[i] == b[j] || pa == null || pb == null || toneOf(pa) == toneOf(pb) || toneOf(pa) == 5) M_OK else M_TONE
                i++; j++
            }
            dp[i + 1][j] >= dp[i][j + 1] -> i++
            else -> j++
        }
    }
    val points = st.count { it == M_OK } * 2 + st.count { it == M_TONE }
    val score = points * 50 / maxOf(a.length, b.length)
    return st to score
}

/** Câu mẫu: xanh = đúng, cam = sai thanh, đỏ = thiếu/sai. */
@Composable
fun ColoredSentence(text: String, states: List<Int>) {
    val cs = MaterialTheme.colorScheme
    var k = 0
    Text(
        buildAnnotatedString {
            text.forEach { c ->
                if (isHan(c)) {
                    val color = when (states.getOrNull(k++)) { M_OK -> extraColors.ok; M_TONE -> extraColors.hard; else -> cs.error }
                    withStyle(SpanStyle(color = color)) { append(c) }
                } else append(c)
            }
        },
        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp),
        textAlign = TextAlign.Center,
    )
}

private fun verdict(score: Int) = when {
    score >= 90 -> "Xuất sắc!"
    score >= 75 -> "Tốt lắm!"
    score >= 50 -> "Khá, thử lại cho chuẩn hơn nhé."
    else -> "Chưa đúng, nghe mẫu rồi thử lại."
}

/** Đi lần lượt qua các câu của một bài. [first]: chỉ tính lần đầu (làm lại sau khi xem câu mẫu thì không cộng điểm). */
class RowsVM(private val run: SetRun, private val first: Boolean) : ViewModel() {
    var loading by mutableStateOf(true); private set
    var rows by mutableStateOf<List<SentenceRow>>(emptyList()); private set
    var index by mutableIntStateOf(0); private set
    private val scores = mutableStateMapOf<Int, Int>()

    /** Viết câu có gợi ý: thứ tự các từ đã chạm. Để ở đây cùng [hints] để xoay máy không lệch nhau. */
    var picked by mutableStateOf<List<Int>>(emptyList())
    private val shuffled = mutableMapOf<String, List<String>>()
    fun hints(r: SentenceRow) = shuffled.getOrPut(r.zh) { r.seg.split(' ').filter { it.isNotBlank() && !isPunct(it) }.shuffled() }

    val percent: Int? get() = if (scores.isEmpty()) null else Math.round(scores.values.sum() / rows.size.toFloat())

    init { start() }

    fun start() {
        viewModelScope.launch {
            loading = true
            rows = run.rows()
            index = 0; scores.clear(); shuffled.clear(); picked = emptyList()
            loading = false
        }
    }

    fun score(v: Int) { val old = scores[index]; scores[index] = if (old == null) v else if (first) old else maxOf(old, v) }

    /** [finish] lấy từ màn hình đang hiện, vì màn có thể đã được dựng lại (xoay máy). */
    fun next(finish: (Int) -> Unit) {
        if (index + 1 == rows.size) percent?.let(finish)
        index++
    }
}

/** Khung chung của luyện nói và viết câu: thanh tiến độ, từng câu, kết quả. [bar] = các nút ở đáy. */
@Composable
private fun RowsScreen(nav: Nav, run: SetRun, vm: RowsVM, bar: @Composable RowScope.() -> Unit, content: @Composable (SentenceRow) -> Unit) {
    val active = !vm.loading && vm.index < vm.rows.size
    Scaffold(
        topBar = { if (active) StudyBar(run.title, vm.index + 1, vm.rows.size, onBack = { nav.back() }) else BackTopBar(run.title, onBack = { nav.back() }) },
        bottomBar = { if (active) Row(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp, 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) { bar() } },
    ) { padding ->
        PhaseContent(if (vm.loading) "loading" else if (active) "run" else "result", Modifier.padding(padding).fillMaxSize()) { stage ->
            when (stage) {
                "loading" -> LoadingBox()
                "run" -> StepContent(vm.index.coerceAtMost(vm.rows.lastIndex)) { i ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { vm.rows.getOrNull(i)?.let { content(it) } }
                }
                else -> SetResult(nav, run, vm.percent, vm.rows.size) { vm.start() }
            }
        }
    }
}

@Composable
private fun RowScope.BarButton(text: String, enabled: Boolean = true, outlined: Boolean = false, onClick: () -> Unit) {
    val m = Modifier.weight(1f).heightIn(min = 56.dp)
    if (outlined) OutlinedButton(onClick, m, enabled) { Text(text, style = MaterialTheme.typography.titleMedium) }
    else Button(onClick, m, enabled) { Text(text, style = MaterialTheme.typography.titleMedium) }
}

// ====================================================================== Luyện nói

private class Spoken(val row: SentenceRow, val said: String, val states: List<Int>, val score: Int)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeakingRunScreen(nav: Nav, run: SetRun) {
    val container = LocalContainer.current
    val repo = container.repository
    val speaker = container.speaker
    val scope = rememberCoroutineScope()
    val vm: RowsVM = viewModel(key = "rows:${run.store}") { RowsVM(run, first = false) }
    var result by remember { mutableStateOf<Spoken?>(null) }
    var showPinyin by rememberSaveable { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    val row = vm.rows.getOrNull(vm.index)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val alts = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
        if (res.resultCode == Activity.RESULT_OK && alts.isNotEmpty() && row != null) {
            scope.launch {
                // Máy trả về vài phương án nhận dạng: chấm từng phương án, lấy phương án điểm cao nhất.
                val rd = readingsOf(repo.chars(row.zh + alts.joinToString("")))
                val first = rd.mapValues { it.value.first() }
                val tpy = sentencePinyin(row.zh, row.pinyin, rd)
                val (said, best) = alts.map { it to matchScore(row.zh, it, first, byPinyin = true, targetPy = tpy) }.maxBy { it.second.second }
                result = Spoken(row, said, best.first, best.second)
                vm.score(best.second)
            }
        } else when (res.resultCode) {
            Activity.RESULT_OK -> Unit
            // Mất mạng thì hộp thoại của Google tự báo (tiếng Anh) rồi đóng lại, app chỉ nhận được "đã huỷ".
            Activity.RESULT_CANCELED -> error = "Chưa nghe được câu nào. Nếu máy báo mất mạng: nhận giọng nói cần có mạng, hoặc gói tiếng Trung ngoại tuyến đã tải trong cài đặt giọng nói của máy. Bạn vẫn nghe câu mẫu và đọc theo được."
            RecognizerIntent.RESULT_NO_MATCH -> error = "Không nghe rõ, hãy thử lại."
            RecognizerIntent.RESULT_NETWORK_ERROR, RecognizerIntent.RESULT_SERVER_ERROR ->
                error = "Nhận giọng nói đang cần mạng. Để dùng khi mất mạng, hãy tải gói nhận dạng giọng nói ngoại tuyến tiếng Trung trong cài đặt giọng nói của máy."
            else -> error = "Không nhận được giọng nói, hãy thử lại."
        }
    }
    fun listen(r: SentenceRow) {
        error = null
        speaker.stop()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Hãy đọc: ${r.zh}")
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        runCatching { launcher.launch(intent) }.onFailure {
            error = "Máy chưa có dịch vụ nhận giọng nói. Hãy cài/bật ứng dụng Google và tải gói tiếng Trung."
        }
    }

    RowsScreen(nav, run, vm, bar = {
        BarButton("Nói lại", enabled = result != null, outlined = true) { result = null }
        BarButton(if (vm.index + 1 < vm.rows.size) "Câu tiếp" else "Xem kết quả") { result = null; error = null; vm.next(run.finish) }
    }) { r ->
        val res = result?.takeIf { it.row == r }
        SectionCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (res != null) ColoredSentence(r.zh, res.states)
                else Text(r.zh, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp), textAlign = TextAlign.Center)
                if (showPinyin || res != null) PinyinText(r.pinyin, style = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center))
                Text(r.translation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), itemVerticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = { speaker.speak(r.zh) }) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, null); Spacer(Modifier.size(6.dp)); Text("Nghe mẫu")
            }
            OutlinedButton(onClick = { speaker.speak(r.zh, slow = true) }) { Text("Nghe chậm") }
            FilterChip(selected = showPinyin, onClick = { showPinyin = !showPinyin }, label = { Text("Pinyin") })
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            FilledIconButton(onClick = { listen(r) }, modifier = Modifier.size(84.dp), colors = IconButtonDefaults.filledIconButtonColors()) {
                Icon(Icons.Filled.Mic, contentDescription = "Nói", modifier = Modifier.size(44.dp))
            }
            Text("Bấm để nói", style = MaterialTheme.typography.labelLarge)
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Reveal(res) { x ->
            SectionCard {
                Text("${x.score} điểm — ${verdict(x.score)}", style = MaterialTheme.typography.titleLarge, color = if (x.score >= 75) extraColors.ok else MaterialTheme.colorScheme.error)
                Text("Máy nghe được: ${x.said}", style = MaterialTheme.typography.bodyLarge)
                Text("Xanh: đúng · Cam: đúng âm nhưng sai thanh · Đỏ: chưa nghe ra.", style = MaterialTheme.typography.bodySmall)
                val toneWrong = x.states.count { it == M_TONE }
                if (toneWrong > 0) Text("Có $toneWrong chữ sai thanh — nghe chậm câu mẫu và chú ý cao độ của những chữ màu cam.", style = MaterialTheme.typography.bodySmall, color = extraColors.hard)
            }
        }
    }
}

// ====================================================================== Viết câu

/** Bài vừa chấm. [result] = null khi đặt câu với từ. */
private class Checked(val row: SentenceRow, val input: String, val result: Pair<List<Int>, Int>?, val samples: List<String>) {
    val hasWord = input.contains(row.word)
    val longEnough = input.count(::isHan) >= row.word.length + 3
}

/** run.mode: hint = ghép từ các từ có sẵn (mỗi từ dùng một lần), translate = tự dịch, compose = đặt câu với từ. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WritingRunScreen(nav: Nav, run: SetRun) {
    val container = LocalContainer.current
    val repo = container.repository
    val scope = rememberCoroutineScope()
    val vm: RowsVM = viewModel(key = "rows:${run.store}") { RowsVM(run, first = true) }
    val compose = run.mode == "compose"
    var typed by rememberSaveable { mutableStateOf("") }
    var checked by remember { mutableStateOf<Checked?>(null) }
    val row = vm.rows.getOrNull(vm.index)
    val input = if (run.mode == "hint") row?.let { r -> vm.picked.joinToString("") { vm.hints(r)[it] } }.orEmpty() else typed
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    fun reset() { typed = ""; vm.picked = emptyList(); checked = null }
    fun check(r: SentenceRow) {
        if (compose) scope.launch {
            val samples = repo.wordBySimplified(r.word)?.let { repo.examples(it.id) }.orEmpty().take(3).map { "${it.zh} — ${it.translation}" }
            val c = Checked(r, input, null, samples)
            checked = c
            vm.score(if (c.hasWord && c.longEnough) 100 else 0)
        } else {
            val m = matchScore(r.zh, input, emptyMap(), byPinyin = false)
            checked = Checked(r, input, m, emptyList())
            vm.score(m.second)
        }
    }

    RowsScreen(nav, run, vm, bar = {
        if (checked == null) BarButton("Kiểm tra", enabled = input.any(::isHan)) { row?.let(::check) }
        else {
            BarButton("Viết lại", outlined = true) { reset() }
            BarButton(if (vm.index + 1 < vm.rows.size) "Câu tiếp" else "Xem kết quả") { reset(); vm.next(run.finish) }
        }
    }) { r ->
        // Câu đang trượt đi giữ nguyên bài đã viết, không bị xoá trắng giữa chừng.
        val live = r == row
        val done = held(live, checked)
        SectionCard {
            if (!compose) {
                Text("Dịch sang tiếng Trung:", style = typo.labelLarge, color = muted)
                Text(r.translation, style = typo.titleLarge)
                if (run.mode == "translate") Text("Gợi ý: câu có dùng từ ${r.word}", style = typo.bodySmall, color = muted)
            } else {
                Text("Dùng từ sau để đặt một câu:", style = typo.labelLarge, color = muted)
                Text(r.word, style = typo.displaySmall)
                PinyinText(r.wordPinyin)
                Text(r.wordMeaning.split(';').take(2).joinToString("; "), style = typo.bodyMedium)
            }
        }
        if (run.mode == "hint") {
            val hints = remember(r) { vm.hints(r) }
            val picked = held(live, vm.picked)
            WordTiles(
                hints, picked, { if (live) vm.picked = it }, enabled = live && done == null, showBank = done == null,
                hint = "Chạm hoặc kéo từ vào đây. Chạm lại hoặc kéo ra để bỏ.",
            )
            Reveal(if (done == null) hints else null) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = { if (live) vm.picked = emptyList() }, enabled = picked.isNotEmpty()) { Text("Xoá hết") }
                }
            }
        } else {
            val text = held(live, typed)
            OutlinedTextField(
                value = text, onValueChange = { typed = it }, enabled = done == null, label = { Text("Câu tiếng Trung của bạn") },
                modifier = Modifier.fillMaxWidth(), minLines = 2, textStyle = typo.headlineSmall,
            )
        }
        Reveal(done) { c ->
            SectionCard {
                if (c.result != null) {
                    val (flags, score) = c.result
                    Text("$score% giống câu mẫu — ${verdict(score)}", style = typo.titleMedium, color = if (score >= 75) extraColors.ok else MaterialTheme.colorScheme.error)
                    Text("Câu mẫu (chữ đỏ là chữ bạn thiếu hoặc viết khác):", style = typo.labelLarge)
                    ColoredSentence(c.row.zh, flags)
                    PinyinText(c.row.pinyin, style = typo.bodyMedium)
                    Text("Câu dịch có thể đúng dù khác câu mẫu — hãy tự so sánh.", style = typo.bodySmall)
                } else {
                    Text(
                        when {
                            !c.hasWord -> "Câu chưa dùng từ ${c.row.word}."
                            !c.longEnough -> "Câu hơi ngắn, hãy viết đầy đủ hơn (chủ ngữ, vị ngữ…)."
                            else -> "Câu đã dùng đúng từ. Hãy so với các câu mẫu bên dưới."
                        },
                        style = typo.titleMedium, color = if (c.hasWord && c.longEnough) extraColors.ok else MaterialTheme.colorScheme.error,
                    )
                    Text("Câu mẫu:", style = typo.labelLarge)
                    c.samples.forEach { Text(it, style = typo.bodyLarge) }
                }
                FilledTonalButton(onClick = { container.speaker.speak(c.input) }) { Text("Nghe câu của bạn") }
            }
        }
    }
}
