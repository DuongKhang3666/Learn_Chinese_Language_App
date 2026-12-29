package vn.hoctiengtrung.ui.practice

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.Repository
import vn.hoctiengtrung.data.SpeakItem
import vn.hoctiengtrung.data.content.ExtraEntity
import vn.hoctiengtrung.data.flag
import vn.hoctiengtrung.data.isListen
import vn.hoctiengtrung.data.joinSeg
import vn.hoctiengtrung.data.speakItems
import vn.hoctiengtrung.data.speakLabel
import vn.hoctiengtrung.data.speakPoints
import vn.hoctiengtrung.data.speakScore
import vn.hoctiengtrung.data.speakTimes
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.tts.Recorder
import vn.hoctiengtrung.tts.Speaker
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.Button
import vn.hoctiengtrung.ui.components.Celebrate
import vn.hoctiengtrung.ui.components.ClickableRow
import vn.hoctiengtrung.ui.components.FilledTonalButton
import vn.hoctiengtrung.ui.components.IconCircle
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.OutlinedButton
import vn.hoctiengtrung.ui.components.PhaseContent
import vn.hoctiengtrung.ui.components.Pic
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.Reveal
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.SectionTitle
import vn.hoctiengtrung.ui.components.StepContent
import vn.hoctiengtrung.ui.components.StudyBar
import vn.hoctiengtrung.ui.components.TtsWarning
import vn.hoctiengtrung.ui.components.countUp
import vn.hoctiengtrung.ui.components.held
import vn.hoctiengtrung.ui.theme.extraColors

// Luyện thi nói HSK 3–6. Bản web: screens/SpeakExam.tsx (giữ 1:1).

private fun plan(level: Int) = when (level) {
    3 -> "8 câu nhắc lại, 5 tranh, 2 câu hỏi. Khoảng 15 phút."
    4 -> "2 đoạn kể lại, 1 chuyện theo 3 tranh, 2 câu hỏi. Khoảng 20 phút."
    5 -> "2 đoạn kể lại, 1 chuyện theo 3 tranh, 2 câu hỏi. Khoảng 23 phút."
    else -> "2 đoạn kể lại, 1 chuyện theo 4 tranh, 2 câu hỏi. Khoảng 23 phút."
}

private fun clock(s: Int) = "%d:%02d".format(s / 60, s % 60)

@Composable
private fun examPrefs(): SharedPreferences {
    val ctx = LocalContext.current
    return remember { ctx.getSharedPreferences("exam", Context.MODE_PRIVATE) }
}

@Composable
fun SpeakExamListScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    val prefs = examPrefs()
    var groups by remember { mutableStateOf<List<Pair<Int, List<ExtraEntity>>>>(emptyList()) }
    LaunchedEffect(Unit) { groups = repo.extras("sp").groupBy { it.level }.toList() }
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Scaffold(topBar = { BackTopBar("Thi nói", onBack = { nav.back() }) }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text("Đề tự soạn theo cấu trúc phần nói của HSK mới. App tính giờ và ghi âm, bạn nghe lại, so với bài mẫu rồi tự chấm.", style = typo.bodyMedium, color = muted) }
            item { TtsWarning() }
            groups.forEach { (level, es) ->
                item(key = level) {
                    SectionTitle(levelName(level))
                    Text(plan(level), style = typo.bodyMedium, color = muted, modifier = Modifier.padding(bottom = 8.dp))
                    SectionCard(padding = PaddingValues(vertical = 4.dp)) {
                        es.forEachIndexed { i, e ->
                            if (i > 0) HorizontalDivider()
                            ClickableRow({ nav.go(Routes.speakExam(e.id)) }) {
                                IconCircle(Icons.Filled.Mic, extraColors.plum, extraColors.plumContainer)
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(e.title, style = typo.titleMedium)
                                    val best = prefs.getInt("speak_${e.id}", -1)
                                    Text(if (best >= 0) "Điểm tự chấm cao nhất: $best/100" else "Chưa làm", style = typo.bodySmall, color = muted)
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = muted)
                            }
                        }
                    }
                }
            }
        }
    }
}

enum class SpeakPhase { INTRO, LISTEN, PREP, TALK, GRADE, DONE }

class SpeakExamVM(id: Int, private val repo: Repository, private val speaker: Speaker, private val recorder: Recorder, private val prefs: SharedPreferences) : ViewModel() {
    var entity by mutableStateOf<ExtraEntity?>(null); private set
    var items by mutableStateOf<List<SpeakItem>>(emptyList()); private set
    var phase by mutableStateOf(SpeakPhase.INTRO); private set
    var at by mutableIntStateOf(0); private set
    var left by mutableIntStateOf(0); private set
    /** Có quyền và mở được micro. */
    var mic by mutableStateOf(false); private set
    val takes = mutableStateMapOf<Int, File>()
    val grades = mutableStateMapOf<Int, Int>()
    private var job: Job? = null
    val level get() = entity?.level ?: 3
    val score get() = speakScore(level, items.map { it.kind }, items.indices.map { grades[it] })

    init { viewModelScope.launch { entity = repo.extra("sp", id)?.also { items = it.speakItems() } } }

    fun start(micAllowed: Boolean) { mic = micAllowed; takes.clear(); grades.clear(); begin(0) }

    private fun begin(i: Int) {
        job?.cancel()
        if (i >= items.size) { phase = SpeakPhase.GRADE; return }
        at = i
        val it = items[i]
        if (isListen(it.kind)) {
            phase = SpeakPhase.LISTEN
            val zh = joinSeg(it.zh)
            speaker.speak(zh)
            // Phát một lần, đọc xong thì tự chuyển sang nói.
            job = viewModelScope.launch {
                val t0 = SystemClock.elapsedRealtime()
                do { delay(200); val t = SystemClock.elapsedRealtime() - t0 } while (t < 4000 + zh.length * 450 && (t < 1200 || speaker.busy))
                talk()
            }
        } else {
            phase = SpeakPhase.PREP
            countdown(speakTimes(level, it.kind).first) { talk() }
        }
    }

    private fun countdown(seconds: Int, done: () -> Unit) {
        job?.cancel()
        left = seconds
        val end = SystemClock.elapsedRealtime() + seconds * 1000L
        job = viewModelScope.launch {
            while (left > 0) { delay(200); left = ((end - SystemClock.elapsedRealtime() + 999) / 1000).toInt().coerceAtLeast(0) }
            done()
        }
    }

    fun talk() {
        if (phase != SpeakPhase.LISTEN && phase != SpeakPhase.PREP) return
        speaker.stop()
        if (mic && !recorder.start("$at")) mic = false
        phase = SpeakPhase.TALK
        countdown(speakTimes(level, items[at].kind).second) { finish() }
    }

    fun finish() {
        if (phase != SpeakPhase.TALK) return
        recorder.stop()?.let { takes[at] = it }
        begin(at + 1)
    }

    fun playTake(i: Int) { speaker.stop(); takes[i]?.let(recorder::play) }
    fun playSample(i: Int) { recorder.stopPlaying(); speaker.speak(joinSeg(items[i].zh)) }

    fun save() {
        val e = entity ?: return
        val key = "speak_${e.id}"
        prefs.edit().putInt(key, maxOf(prefs.getInt(key, -1), score)).apply()
        viewModelScope.launch { repo.setFlag(e.flag) }
        speaker.stop(); recorder.stopPlaying()
        phase = SpeakPhase.DONE
    }

    fun restart() { phase = SpeakPhase.INTRO }

    override fun onCleared() { speaker.stop(); recorder.clear() }
}

@Composable
fun SpeakExamScreen(nav: Nav, id: Int) {
    val container = LocalContainer.current
    val ctx = LocalContext.current
    val prefs = examPrefs()
    val vm: SpeakExamVM = viewModel { SpeakExamVM(id, container.repository, container.speaker, Recorder(ctx.applicationContext), prefs) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.start(it) }
    val e = vm.entity ?: return
    val title = "${levelName(e.level)}, ${e.title.lowercase()}"
    val running = vm.phase == SpeakPhase.LISTEN || vm.phase == SpeakPhase.PREP || vm.phase == SpeakPhase.TALK
    val typo = MaterialTheme.typography

    // Chuẩn bị lâu tới 3,5 phút mà không chạm: giữ màn hình sáng.
    val view = LocalView.current
    LaunchedEffect(running) { view.keepScreenOn = running }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { view.keepScreenOn = false } }

    Scaffold(
        topBar = {
            if (running) StudyBar(title, vm.at + 1, vm.items.size, onBack = { nav.back() })
            else BackTopBar(if (vm.phase == SpeakPhase.GRADE) "Nghe lại và tự chấm" else title, onBack = { nav.back() })
        },
        bottomBar = {
            when (vm.phase) {
                SpeakPhase.INTRO -> BottomButton("Bắt đầu") {
                    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.start(true)
                    else ask.launch(Manifest.permission.RECORD_AUDIO)
                }
                SpeakPhase.LISTEN -> MainButton("Đang phát câu…", enabled = false) {}
                SpeakPhase.PREP -> BottomButton("Nói luôn") { vm.talk() }
                SpeakPhase.TALK -> BottomButton("Nói xong") { vm.finish() }
                SpeakPhase.GRADE -> {
                    val rest = vm.items.size - vm.grades.size
                    MainButton(if (rest == 0) "Lưu điểm: ${vm.score}/100" else "Chấm nốt $rest câu", enabled = rest == 0) { vm.save() }
                }
                SpeakPhase.DONE -> {}
            }
        },
    ) { padding ->
        PhaseContent(if (running) SpeakPhase.TALK else vm.phase, Modifier.padding(padding).fillMaxSize()) { stage ->
            when (stage) {
                SpeakPhase.INTRO -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Cách làm", style = typo.titleMedium)
                            Text(plan(e.level))
                            Text("• Câu nghe chỉ phát một lần, nghe xong app ghi âm ngay.")
                            Text("• Có đồng hồ chuẩn bị và đồng hồ nói. Xong sớm thì bấm nút để đi tiếp.")
                            Text("• Cuối đề bạn nghe lại bài của mình, xem bài mẫu và tự chấm.")
                        }
                    }
                    TtsWarning()
                    Text(
                        "Máy sẽ hỏi quyền dùng micro. Bản ghi âm chỉ nằm trên máy này và bị xoá khi bạn rời đề. Không cho quyền thì vẫn làm được: nói to rồi tự chấm theo bài mẫu.",
                        style = typo.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SpeakPhase.GRADE -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!vm.mic) item { Text("Đề này không có bản ghi âm vì chưa dùng được micro.", style = typo.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    itemsIndexed(vm.items) { i, it -> GradeCard(vm, i, it) }
                }
                SpeakPhase.DONE -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val score = remember { vm.score }
                    Celebrate(if (score >= 90) "真棒" else "合格", party = score >= 60)
                    Text("${countUp(score)}/100", style = typo.displayMedium)
                    Text(if (score >= 60) "Đạt mức 60 điểm của kỳ thi." else "Chưa tới 60 điểm. Nghe bài mẫu vài lần rồi làm lại nhé.", style = typo.titleMedium, textAlign = TextAlign.Center)
                    Text("Điểm này do bạn tự chấm, dùng để so giữa các lần làm.", style = typo.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Button(onClick = { vm.restart() }, modifier = Modifier.fillMaxWidth()) { Text("Làm lại đề") }
                    OutlinedButton(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth()) { Text("Xong") }
                }
                else -> StepContent(vm.at) { i ->
                    val it = vm.items.getOrNull(i) ?: return@StepContent
                    TaskView(it, held(i == vm.at, vm.phase), held(i == vm.at, vm.left), vm.mic)
                }
            }
        }
    }
}

@Composable
private fun MainButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 8.dp).heightIn(min = 56.dp), enabled = enabled) { Text(text, style = MaterialTheme.typography.titleMedium) }
}

/** Câu đang làm: tranh / câu hỏi, rồi đồng hồ chuẩn bị hoặc nói. */
@Composable
private fun TaskView(it: SpeakItem, phase: SpeakPhase, left: Int, mic: Boolean) {
    val typo = MaterialTheme.typography
    val cs = MaterialTheme.colorScheme
    val (name, todo) = speakLabel(it.kind)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard {
            Column(Modifier.fillMaxWidth().heightIn(min = 180.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                Text(name, style = typo.labelLarge, color = cs.onSurfaceVariant)
                Text(todo, style = typo.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                Pictures(it.pics)
                it.question?.let { q -> Text(joinSeg(q.zh), style = typo.headlineSmall, textAlign = TextAlign.Center) }
                if (phase == SpeakPhase.LISTEN) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(40.dp), tint = cs.onSurfaceVariant)
                    Text("Đang phát, hãy nghe kỹ", style = typo.titleMedium)
                }
            }
        }
        if (phase != SpeakPhase.LISTEN) {
            val talking = phase == SpeakPhase.TALK
            val color = if (talking) cs.error else cs.onSurfaceVariant
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (talking) Box(Modifier.size(14.dp).background(cs.error, CircleShape))
                Text(clock(left), style = typo.displayMedium, color = color)
                Text(if (!talking) "Thời gian chuẩn bị" else if (mic) "Đang ghi âm, hãy nói" else "Hãy nói to", style = typo.titleMedium, color = color)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pictures(pics: List<String>) {
    if (pics.isEmpty()) return
    if (pics.size == 1) { Pic(pics[0], 240.dp); return }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        pics.forEachIndexed { i, p ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Pic(p, 72.dp); Text("${i + 1}", style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GradeCard(vm: SpeakExamVM, i: Int, it: SpeakItem) {
    var open by rememberSaveable { mutableStateOf(it.kind == "repeat") }
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row {
                Text("${i + 1}. ${speakLabel(it.kind).first}", style = typo.titleSmall, modifier = Modifier.weight(1f))
                Text("${speakPoints(vm.level, it.kind)} điểm", style = typo.bodyMedium, color = muted)
            }
            Pictures(it.pics)
            it.question?.let { q ->
                Text(joinSeg(q.zh), style = typo.titleMedium)
                Text(q.vi, style = typo.bodyMedium, color = muted)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                if (i in vm.takes) FilledTonalButton(onClick = { vm.playTake(i) }) {
                    Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text("Bài của tôi")
                }
                OutlinedButton(onClick = { vm.playSample(i) }) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text("Bài mẫu")
                }
                if (it.kind != "repeat") TextButton(onClick = { open = !open }) { Text(if (open) "Ẩn chữ" else "Xem chữ") }
            }
            Reveal(if (open) it else null) { s ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(joinSeg(s.zh), style = typo.titleMedium)
                    PinyinText(s.pinyin, style = typo.bodyMedium)
                    Text(s.vi, style = typo.bodyMedium, color = muted)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Chưa được", "Tạm được", "Tốt").forEachIndexed { g, label ->
                    FilterChip(selected = vm.grades[i] == g, onClick = { vm.grades[i] = g }, label = { Text(label) })
                }
            }
        }
    }
}
