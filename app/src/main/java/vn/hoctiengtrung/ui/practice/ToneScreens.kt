package vn.hoctiengtrung.ui.practice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.hoctiengtrung.data.Contour
import vn.hoctiengtrung.data.StudyItem
import vn.hoctiengtrung.data.T_OK
import vn.hoctiengtrung.data.T_UNSURE
import vn.hoctiengtrung.data.ToneChunk
import vn.hoctiengtrung.data.ToneMark
import vn.hoctiengtrung.data.ToneModel
import vn.hoctiengtrung.data.Track
import vn.hoctiengtrung.data.addRange
import vn.hoctiengtrung.data.contour
import vn.hoctiengtrung.data.guessTones
import vn.hoctiengtrung.data.judge
import vn.hoctiengtrung.data.parseToneModel
import vn.hoctiengtrung.data.rangeOf
import vn.hoctiengtrung.data.spokenTones
import vn.hoctiengtrung.data.toneGroupName
import vn.hoctiengtrung.data.toneItem
import vn.hoctiengtrung.data.toneScore
import vn.hoctiengtrung.data.toneShape
import vn.hoctiengtrung.data.track
import vn.hoctiengtrung.tts.ClipRecorder
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.Button
import vn.hoctiengtrung.ui.components.ClickableRow
import vn.hoctiengtrung.ui.components.FilledTonalButton
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.OutlinedButton
import vn.hoctiengtrung.ui.components.PhaseContent
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.Reveal
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.StepContent
import vn.hoctiengtrung.ui.components.StudyBar
import vn.hoctiengtrung.ui.theme.extraColors

// Chấm thanh điệu bằng cao độ giọng. Bản web: screens/Tones.tsx (giữ 1:1).

private var modelCache: ToneModel? = null
private fun toneModel(context: Context): ToneModel =
    modelCache ?: parseToneModel(context.assets.open("tones.json").bufferedReader().use { it.readText() }).also { modelCache = it }

@Composable
private fun rememberToneModel(): ToneModel { val ctx = LocalContext.current; return remember { toneModel(ctx) } }

// ====================================================================== quãng giọng của người học

/** Quãng giọng nhớ trên máy, không nằm trong file sao lưu. null: chưa chỉnh lần nào. */
class ToneRange(context: Context) {
    private val prefs = context.getSharedPreferences("tone", Context.MODE_PRIVATE)
    var hist by mutableStateOf(prefs.getString("range", null)?.split(',')?.mapNotNull { it.toDoubleOrNull() }?.takeIf { it.isNotEmpty() }); private set
    fun set(h: List<Double>) {
        prefs.edit().putString("range", h.joinToString(",") { (Math.round(it * 1000) / 1000.0).toString() }).apply()
        hist = h
    }
    fun clear() { hist = null }
}

@Composable
private fun rememberRange(): ToneRange { val ctx = LocalContext.current; return remember { ToneRange(ctx) } }

private val TIPS = listOf(
    "", "Thanh 1: giữ giọng cao và ngang, kéo đều đến hết.", "Thanh 2: đi từ giữa lên cao, như khi hỏi lại \"hả?\".",
    "Thanh 3: hạ giọng thật thấp, giữ ở dưới, đừng vội lên.", "Thanh 4: bắt đầu thật cao rồi rơi nhanh, dứt khoát.", "Thanh nhẹ: đọc ngắn và nhẹ.",
)
private fun toneWord(t: Int) = if (t == 5) "thanh nhẹ" else "thanh $t"

class ToneTarget(val zh: String, val pinyin: String, val meaning: String, val tones: List<Int>)
class ToneTry(val pcm: FloatArray, val marks: List<ToneMark>, val line: Contour, val spans: List<Pair<Int, Int>>)

/** Đo một bản ghi. null: không đo được cao độ (nói nhỏ, ồn, hoặc quá ngắn). */
private fun measure(pcm: FloatArray, t: Track, want: List<Int>, hist: List<Double>, model: ToneModel): ToneTry? {
    val line = contour(t, rangeOf(hist)) ?: return null
    val said = spokenTones(want)
    val neutral = said.getOrNull(1) == 5
    val g = guessTones(line, said.size, neutral, model) ?: return null
    val marks = g.mapIndexed { i, x -> if (said[i] == 5) ToneMark(5, 5, T_OK) else judge(x, said[i]) }
    return ToneTry(pcm, if (neutral) marks.take(1) else marks, line, g.map { it.from to it.to })
}

// ====================================================================== micro

/** Xin quyền micro rồi làm tiếp. */
@Composable
fun rememberMicPermission(): (denied: () -> Unit, go: () -> Unit) -> Unit {
    val ctx = LocalContext.current
    val then = remember { arrayOfNulls<Pair<() -> Unit, () -> Unit>>(1) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> then[0]?.let { (denied, go) -> if (ok) go() else denied() } }
    return { denied, go ->
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) go()
        else { then[0] = denied to go; ask.launch(Manifest.permission.RECORD_AUDIO) }
    }
}

private class ToneMic(val on: Boolean, val error: String?, val tap: () -> Unit, val play: (FloatArray) -> Unit, val quiet: () -> Unit)

/** Chạm để ghi, nói xong tự dừng, chạm lần nữa để dừng ngay. [onClip] trả về lời báo lỗi, hoặc null khi ổn. */
@Composable
private fun rememberToneMic(onClip: suspend (FloatArray?) -> String?): ToneMic {
    val speaker = LocalContainer.current.speaker
    val scope = rememberCoroutineScope()
    val recorder = remember { ClipRecorder() }
    val permit = rememberMicPermission()
    val handle by rememberUpdatedState(onClip)
    var on by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) { onDispose { recorder.stopPlaying(); speaker.stop() } }
    fun start() {
        if (on) return
        speaker.stop()
        recorder.stopPlaying()
        error = null
        on = true
        scope.launch {
            try { error = handle(recorder.record()) }
            catch (e: IllegalStateException) { if (e is kotlinx.coroutines.CancellationException) throw e; error = "Chưa mở được micro. Có thể app khác đang dùng, hãy thử lại." }
            finally { on = false }
        }
    }
    return ToneMic(
        on, error,
        tap = { if (on) recorder.stop() else permit({ error = "Chưa cho phép dùng micro. Hãy bật quyền micro cho app trong cài đặt của máy." }) { start() } },
        play = { speaker.stop(); recorder.play(it) },
        quiet = { recorder.stopPlaying() },
    )
}

/** Nút micro lớn dùng ở Luyện thanh điệu và Đóng vai. [stop]: đang ghi thì chạm lần nữa là dừng. */
@Composable
fun MicButton(on: Boolean, label: String, stop: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FilledIconButton(
            onClick, Modifier.size(84.dp), enabled,
            colors = if (on) IconButtonDefaults.filledIconButtonColors(cs.primaryContainer, cs.primary, cs.primaryContainer, cs.primary) else IconButtonDefaults.filledIconButtonColors(),
        ) { Icon(if (on && stop) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = if (on && stop) "Dừng ghi" else label, modifier = Modifier.size(44.dp)) }
        Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
private fun ErrorText(t: String?) {
    t?.let { Text(it, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center) }
}

// ====================================================================== hình vẽ cao độ

/** Đường cong êm qua các điểm. */
private fun smooth(ps: List<Offset>) = Path().apply {
    ps.forEachIndexed { i, p ->
        if (i == 0) moveTo(p.x, p.y)
        else { val q = ps[i - 1]; val m = (p.x + q.x) / 2; cubicTo(m, q.y, m, p.y, p.x, p.y) }
    }
}

/** Dải nhạt là đường mẫu, nét đậm là giọng người học. */
@Composable
private fun ToneChart(model: ToneModel, tones: List<Int>, got: ToneTry?) {
    val cs = MaterialTheme.colorScheme
    val x = extraColors
    val colors = listOf(cs.error, x.ok, x.hard)
    val label = if (got != null) "Đường cao độ của bạn trên đường mẫu" else "Đường cao độ mẫu"
    val shapes = remember(tones) { toneShape(model, spokenTones(tones)) }
    Canvas(Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(320f / 132f).semantics { contentDescription = label }) {
        val u = size.width / 320f
        val w = 320f
        val h = 132f
        fun yOf(v: Double) = (h / 2 - v.coerceIn(-1.9, 1.9).toFloat() / 1.9f * (h / 2 - 12)) * u
        val n = got?.line?.x?.size ?: 1
        fun xOf(k: Int) = (k.toFloat() / n * (w - 24) + 12) * u
        // Nói cao hay thấp hơn thường lệ một chút không tính là sai, nên khi vẽ cũng dời về ngang đường mẫu.
        val shift = got?.let { (shapes.flatten().average() - it.line.x.average()).coerceIn(-0.8, 0.8) } ?: 0.0
        listOf(-1.4, 0.0, 1.4).forEach { drawLine(cs.outlineVariant, Offset(8 * u, yOf(it)), Offset((w - 8) * u, yOf(it)), u) }
        shapes.forEachIndexed { i, s ->
            val a = if (got != null) xOf(got.spans[i].first) else (12 + i * (w - 24) / shapes.size) * u
            val b = if (got != null) xOf(got.spans[i].second) else (12 + (i + 1) * (w - 24) / shapes.size) * u
            drawPath(smooth(s.mapIndexed { k, v -> Offset(a + (b - a) * (.08f + k * .21f), yOf(v)) }), cs.primaryContainer, style = Stroke(18 * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        got?.spans?.forEachIndexed { i, (a, b) ->
            val path = Path()
            var first = true
            for (k in a until b) if (got.line.voiced[k] || (k > a && k < b - 1)) {
                val y = yOf(got.line.x[k] + shift)
                if (first) path.moveTo(xOf(k), y) else path.lineTo(xOf(k), y)
                first = false
            }
            drawPath(path, colors[got.marks.getOrNull(i)?.state ?: T_OK], style = Stroke(4.5f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Hình nhỏ của một cặp thanh, làm dấu đầu dòng. */
@Composable
fun ToneIcon(key: String) {
    val model = rememberToneModel()
    val cs = MaterialTheme.colorScheme
    val shapes = remember(key) { toneShape(model, spokenTones(key.map { it.digitToInt() })) }
    Canvas(Modifier.size(40.dp).clip(CircleShape).background(cs.primaryContainer)) {
        val u = size.width / 48f
        val w = 40f / shapes.size
        shapes.forEachIndexed { i, s ->
            drawPath(smooth(s.mapIndexed { j, v -> Offset((4 + i * w + w * (.1f + j * .2f)) * u, (24 - v.coerceIn(-1.6, 1.6).toFloat() / 1.6f * 16) * u) }), cs.primary, style = Stroke(3.5f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

// ====================================================================== chỉnh giọng lần đầu

private val CALIBRATE = listOf(Triple("妈", "mā", "mẹ"), Triple("麻", "má", "cây gai"), Triple("马", "mǎ", "con ngựa"), Triple("骂", "mà", "mắng"))
private const val UNCLEAR = "Chưa nghe rõ. Nói to hơn một chút, gần micro hơn."

@Composable
private fun Calibrate(onDone: (List<Double>) -> Unit, onBack: () -> Unit) {
    val speaker = LocalContainer.current.speaker
    var at by remember { mutableIntStateOf(0) }
    var hist by remember { mutableStateOf(emptyList<Double>()) }
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val mic = rememberToneMic { pcm ->
        val next = if (pcm != null) withContext(Dispatchers.Default) { addRange(hist, track(pcm)) } else hist
        if (next === hist) UNCLEAR else { hist = next; if (at + 1 == CALIBRATE.size) onDone(next) else at++; null }
    }
    Scaffold(topBar = { StudyBar("Làm quen với giọng bạn", at + 1, CALIBRATE.size, onBack = onBack) }) { padding ->
        StepContent(at, Modifier.padding(padding)) { i ->
            val (zh, py, vi) = CALIBRATE[i]
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Làm quen với giọng bạn", style = typo.titleLarge)
                Text("Giọng mỗi người cao thấp khác nhau. Đọc bốn tiếng này để app biết quãng giọng của bạn, chỉ cần làm một lần.", color = muted)
                SectionCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(zh, style = typo.displayMedium)
                        PinyinText(py)
                        Text(vi, color = muted)
                        FilledTonalButton(onClick = { mic.quiet(); speaker.speak(zh) }, enabled = !mic.on) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text("Nghe mẫu") }
                    }
                }
                MicButton(mic.on, if (mic.on) "Đang ghi, nói đi…" else "Bấm rồi đọc to", stop = true, onClick = mic.tap)
                ErrorText(mic.error)
                Text(TIPS[i + 1], Modifier.fillMaxWidth(), style = typo.bodyMedium, color = muted, textAlign = TextAlign.Center)
            }
        }
    }
}

// ====================================================================== chấm một từ

@Composable
private fun VerdictCard(target: ToneTarget, marks: List<ToneMark>) {
    val syl = target.pinyin.split(Regex("\\s+"))
    val x = extraColors
    val typo = MaterialTheme.typography
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            marks.forEachIndexed { i, m ->
                val color = when (m.state) { T_OK -> x.ok; T_UNSURE -> x.hard; else -> MaterialTheme.colorScheme.error }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(when (m.state) { T_OK -> Icons.Filled.Check; T_UNSURE -> Icons.Filled.Warning; else -> Icons.Filled.Close }, null, tint = color)
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(target.zh.substring(i, i + 1), style = typo.titleMedium)
                            PinyinText(syl[i], style = typo.bodyLarge)
                        }
                        Text(
                            when (m.state) {
                                T_OK -> "Đúng ${toneWord(m.want)}."
                                T_UNSURE -> "Chưa chắc: gần giống ${toneWord(m.want)}, hơi lẫn sang ${toneWord(m.heard)}."
                                else -> "Cần ${toneWord(m.want)}, app nghe ra ${toneWord(m.heard)}."
                            },
                            style = typo.bodyMedium, color = color,
                        )
                    }
                }
            }
            marks.firstOrNull { it.state != T_OK }?.let { Text(TIPS[it.want], style = typo.bodyMedium) }
            if (spokenTones(target.tones) != target.tones) Text("Hai thanh 3 đứng liền nhau thì chữ đầu đọc thành thanh 2.", style = typo.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Thẻ từ, hình cao độ, micro và lời nhận xét. [onScore]: điểm của từng lần nói. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToneWord(target: ToneTarget, range: ToneRange, onScore: (Int) -> Unit) {
    val speaker = LocalContainer.current.speaker
    val model = rememberToneModel()
    var got by remember(target) { mutableStateOf<ToneTry?>(null) }
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val mic = rememberToneMic { pcm ->
        if (pcm == null) "Không nghe thấy gì, hãy thử lại."
        else {
            val (h, r) = withContext(Dispatchers.Default) {
                val t = track(pcm)
                val h = addRange(range.hist.orEmpty(), t)
                h to measure(pcm, t, target.tones, h, model)
            }
            if (r == null) UNCLEAR else { range.set(h); got = r; onScore(toneScore(r.marks)); null }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(target.zh, style = typo.displayMedium)
                PinyinText(target.pinyin)
                if (target.meaning.isNotEmpty()) Text(target.meaning, style = typo.bodyMedium, color = muted, textAlign = TextAlign.Center)
                ToneChart(model, target.tones, got)
                Text(if (got != null) "Dải nhạt: đường mẫu. Nét đậm: giọng bạn." else "Dải nhạt là đường lên xuống cần đọc theo.", style = typo.bodySmall, color = muted, textAlign = TextAlign.Center)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    FilledTonalButton(onClick = { mic.quiet(); speaker.speak(target.zh) }, enabled = !mic.on) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text("Nghe mẫu") }
                    OutlinedButton(onClick = { got?.let { mic.play(it.pcm) } }, enabled = got != null && !mic.on) { Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text("Nghe giọng mình") }
                }
            }
        }
        MicButton(mic.on, if (mic.on) "Đang ghi, nói đi…" else if (got != null) "Bấm để đọc lại" else "Bấm rồi đọc to", stop = true, onClick = mic.tap)
        ErrorText(mic.error)
        Reveal(got) { VerdictCard(target, it.marks) }
    }
}

// ====================================================================== một bài luyện thanh

class ToneVM(private val load: suspend () -> List<StudyItem>) : ViewModel() {
    var loading by mutableStateOf(true); private set
    var rows by mutableStateOf<List<ToneTarget>>(emptyList()); private set
    var index by mutableIntStateOf(0); private set
    val scores = mutableStateMapOf<Int, Int>()
    val percent: Int? get() = if (scores.isEmpty()) null else Math.round(scores.values.sum() / rows.size.toFloat())
    init { start() }
    fun start() {
        viewModelScope.launch {
            loading = true
            rows = load().mapNotNull { w -> toneItem(w.hanzi, w.pinyin)?.let { ToneTarget(w.hanzi, w.pinyin, w.meaning.substringBefore(';'), it) } }
            scores.clear(); index = 0
            loading = false
        }
    }
    fun score(i: Int, v: Int) { scores[i] = maxOf(scores[i] ?: 0, v) }
    fun next(finish: (Int) -> Unit) { if (index + 1 == rows.size) percent?.let(finish); index++ }
}

@Composable
fun ToneRunScreen(nav: Nav, run: SetRun, items: suspend () -> List<StudyItem>) {
    val vm: ToneVM = viewModel(key = "tone:${run.store}") { ToneVM(items) }
    val range = rememberRange()
    val speaker = LocalContainer.current.speaker
    val active = !vm.loading && vm.index < vm.rows.size
    if (active && range.hist == null) return Calibrate(range::set) { nav.back() }
    Scaffold(
        topBar = { if (active) StudyBar(run.title, vm.index + 1, vm.rows.size, onBack = { nav.back() }) else BackTopBar(run.title, onBack = { nav.back() }) },
        bottomBar = {
            if (active) {
                val done = vm.index in vm.scores
                StepButton(if (vm.index + 1 == vm.rows.size) "Xem kết quả" else if (done) "Từ tiếp" else "Bỏ qua từ này", done) { vm.next(run.finish) }
            }
        },
    ) { padding ->
        PhaseContent(if (vm.loading) "loading" else if (active) "run" else "result", Modifier.padding(padding).fillMaxSize()) { stage ->
            when (stage) {
                "loading" -> LoadingBox()
                "run" -> StepContent(vm.index.coerceAtMost(vm.rows.lastIndex)) { i ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        vm.rows.getOrNull(i)?.let { t -> ToneWord(t, range) { vm.score(i, it) } }
                        TextButton(onClick = { range.clear() }) { Text("Chỉnh lại quãng giọng") }
                    }
                }
                else -> SetResult(nav, run, vm.percent, vm.rows.size, onAgain = { vm.start() }) {
                    val weak = vm.rows.indices.filter { (vm.scores[it] ?: 0) < 100 }
                    if (weak.isNotEmpty() && vm.percent != null) SectionCard {
                        Text("Cần đọc thêm", style = MaterialTheme.typography.titleSmall)
                        weak.forEach { i ->
                            val w = vm.rows[i]
                            ClickableRow({ speaker.speak(w.zh) }) {
                                Text(w.zh, Modifier.widthIn(min = 64.dp), style = MaterialTheme.typography.titleLarge)
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    PinyinText(w.pinyin)
                                    Text(toneGroupName(w.tones.joinToString("")), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(vm.scores[i]?.let { "$it%" } ?: "Bỏ qua", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Nút ở đáy: nút chính khi đã nói được, nút viền khi bỏ qua. */
@Composable
private fun StepButton(text: String, main: Boolean, onClick: () -> Unit) {
    val m = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 8.dp).heightIn(min = 56.dp)
    if (main) Button(onClick, m) { Text(text, style = MaterialTheme.typography.titleMedium) }
    else OutlinedButton(onClick, m) { Text(text, style = MaterialTheme.typography.titleMedium) }
}

// ====================================================================== chấm thanh từng từ của một câu

/** Mở đè lên bài đang làm (Luyện nói, Đóng vai); [onBack] trả lại đúng chỗ cũ. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToneSentence(zh: String, vi: String, chunks: List<ToneChunk>, onBack: () -> Unit) {
    val range = rememberRange()
    var at by rememberSaveable { mutableIntStateOf(0) }
    val scores = remember { mutableStateMapOf<Int, Int>() }
    val targets = remember(chunks) { chunks.map { ToneTarget(it.zh, it.pinyin, "", it.tones) } }
    val typo = MaterialTheme.typography
    BackHandler(onBack = onBack)
    if (targets.isEmpty()) return
    if (range.hist == null) return Calibrate(range::set, onBack)
    val now = at.coerceAtMost(targets.lastIndex)
    Scaffold(
        topBar = { BackTopBar("Chấm thanh từng từ", onBack = onBack) },
        bottomBar = { if (now + 1 < targets.size) StepButton("Từ tiếp", now in scores) { at = now + 1 } else StepButton("Quay lại bài", true, onBack) },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            Column(Modifier.fillMaxWidth().padding(16.dp, 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(zh, style = typo.titleMedium, textAlign = TextAlign.Center)
                Text(vi, style = typo.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    targets.forEachIndexed { i, t ->
                        FilterChip(
                            selected = i == now, onClick = { at = i }, label = { Text(t.zh, fontSize = 17.sp) },
                            leadingIcon = if (scores[i] == 100) ({ Icon(Icons.Filled.Check, "Đã đúng", Modifier.size(16.dp), tint = extraColors.ok) }) else null,
                        )
                    }
                }
            }
            StepContent(now, Modifier.weight(1f)) { i -> ToneWord(targets[i], range) { scores[i] = maxOf(scores[i] ?: 0, it) } }
        }
    }
}

@Composable
fun ToneButton(text: String = "Chấm thanh từng từ", onClick: () -> Unit) =
    FilledTonalButton(onClick = onClick) { Icon(Icons.Filled.Mic, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text(text) }
