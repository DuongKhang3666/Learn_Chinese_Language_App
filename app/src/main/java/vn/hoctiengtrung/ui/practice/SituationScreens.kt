package vn.hoctiengtrung.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import vn.hoctiengtrung.ui.components.countUp
import vn.hoctiengtrung.ui.components.Motion
import vn.hoctiengtrung.ui.components.Reveal
import vn.hoctiengtrung.ui.components.Tick
import vn.hoctiengtrung.ui.components.Swap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import vn.hoctiengtrung.data.Repository
import vn.hoctiengtrung.data.RoleTurn
import vn.hoctiengtrung.data.TURN_PASS
import vn.hoctiengtrung.data.ToneChunk
import vn.hoctiengtrung.data.WORK_LEVEL
import vn.hoctiengtrung.data.turnsOf
import vn.hoctiengtrung.data.workWordsFlag
import vn.hoctiengtrung.tts.Listener
import vn.hoctiengtrung.tts.Speaker
import vn.hoctiengtrung.ui.components.FoldCard
import vn.hoctiengtrung.ui.components.IconCircle
import vn.hoctiengtrung.ui.components.LinearProgressIndicator
import vn.hoctiengtrung.ui.components.Segmented
import vn.hoctiengtrung.ui.components.rememberFolds
import vn.hoctiengtrung.ui.theme.extraColors
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.Situation
import vn.hoctiengtrung.data.Turn
import vn.hoctiengtrung.data.content.ExtraEntity
import vn.hoctiengtrung.data.flag
import vn.hoctiengtrung.data.joinSeg
import vn.hoctiengtrung.data.situation
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.Button
import vn.hoctiengtrung.ui.components.Celebrate
import vn.hoctiengtrung.ui.components.ClickableRow
import vn.hoctiengtrung.ui.components.ExampleLine
import vn.hoctiengtrung.ui.components.FilledTonalButton
import vn.hoctiengtrung.ui.components.LevelChips
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.rememberLevel
import vn.hoctiengtrung.ui.components.OutlinedButton
import vn.hoctiengtrung.ui.components.PhaseContent
import vn.hoctiengtrung.ui.components.Pic
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.StepContent
import vn.hoctiengtrung.ui.components.StudyBar
import vn.hoctiengtrung.ui.components.TtsWarning
import vn.hoctiengtrung.ui.components.held

// Hội thoại theo tình huống (st) và lộ trình Đi làm (wk). Bản web: screens/Situations.tsx (giữ 1:1).

private class Talk(val e: ExtraEntity, val d: Situation)

@Composable
private fun rememberTalks(kind: String): List<Talk> {
    val repo = LocalContainer.current.repository
    var all by remember { mutableStateOf<List<Talk>>(emptyList()) }
    LaunchedEffect(Unit) { all = repo.extras(kind).map { Talk(it, it.situation()) } }
    return all
}

@Composable
private fun TalkRow(nav: Nav, t: Talk, done: Boolean, sub: String? = null) {
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    ClickableRow({ nav.go(Routes.talk(t.e.kind, t.e.id)) }) {
        Pic(t.d.icon, 40.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(t.e.title, style = typo.titleMedium)
            Text(t.e.sub, style = typo.bodyMedium, color = muted)
            sub?.let { Text(it, style = typo.bodySmall, color = muted) }
        }
        Tick(t.e.flag, done, "Đã đóng vai")
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = muted)
    }
}

@Composable
fun SituationListScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    val flags by remember { repo.flags() }.collectAsState(initial = null)
    val all = rememberTalks("st")
    val pick = rememberLevel()
    val level = pick.level
    val rows = all.filter { it.e.level == level }
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Scaffold(topBar = { BackTopBar("Tình huống giao tiếp", onBack = { nav.back() }) }) { padding ->
        val done = flags
        if (rows.isEmpty() || done == null) return@Scaffold
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text("${all.size} hội thoại. Nghe, học mẫu câu, rồi đóng một vai: bạn nói, app nghe, chấm và đáp lại.", style = typo.bodyMedium, color = muted) }
            item { LevelChips(level) { pick.pick(it) } }
            item { Text("${levelName(level)}: đã đóng vai ${rows.count { it.e.flag in done }}/${rows.size} tình huống.", style = typo.bodySmall, color = muted) }
            item {
                Swap(level, rows) { shown -> SectionCard(padding = PaddingValues(vertical = 4.dp)) {
                    shown.forEachIndexed { i, t -> if (i > 0) HorizontalDivider(); TalkRow(nav, t, t.e.flag in done) }
                } }
            }
        }
    }
}

// ====================================================================== lộ trình Đi làm

/** Các từ đã học trong số [words]; null khi chưa đọc xong. */
@Composable
private fun rememberLearned(words: List<String>): Set<String>? {
    val repo = LocalContainer.current.repository
    val got by produceState<Set<String>?>(null, words) {
        if (words.isNotEmpty()) value = repo.learnedKeys(words.map(repo::wordKey)).mapTo(HashSet()) { it.removePrefix("w:") }
    }
    return got
}

@Composable
fun WorkScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    val flags by remember { repo.flags() }.collectAsState(initial = null)
    val all = rememberTalks("wk")
    val learned = rememberLearned(remember(all) { all.flatMap { it.d.words } })
    var byLevel by rememberSaveable { mutableStateOf(false) }
    val done = flags
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val next = if (done == null) null else all.firstOrNull { it.e.flag !in done }
    val count = if (done == null) 0 else all.count { it.e.flag in done }
    Scaffold(
        topBar = { BackTopBar("Tiếng Trung đi làm", onBack = { nav.back() }) },
        bottomBar = { next?.let { BottomButton("${if (count > 0) "Học tiếp" else "Bắt đầu"}: ${it.e.title}") { nav.go(Routes.talk("wk", it.e.id)) } } },
    ) { padding ->
        if (done == null || learned == null || all.isEmpty()) return@Scaffold
        val words = all.sumOf { it.d.words.size }
        val known = all.sumOf { t -> t.d.words.count { it in learned } }
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("${all.size} hội thoại ở xưởng và văn phòng: nhận ca, báo lỗi máy, kiểm hàng, xin nghỉ, hỏi giá, giục giao hàng. Mỗi bài có khoảng 10 từ.", style = typo.bodyMedium, color = muted)
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row { Text("Đã đóng vai", Modifier.weight(1f), style = typo.titleSmall); Text("$count/${all.size} bài", style = typo.bodyMedium) }
                    LinearProgressIndicator({ count.toFloat() / all.size }, Modifier.fillMaxWidth())
                    Row { Text("Từ đã học", Modifier.weight(1f), style = typo.titleSmall); Text("$known/$words từ", style = typo.bodyMedium) }
                    LinearProgressIndicator({ known.toFloat() / words }, Modifier.fillMaxWidth())
                }
            }
            Segmented(listOf("Theo việc", "Theo cấp HSK"), if (byLevel) 1 else 0) { byLevel = it == 1 }
            val groups = (if (byLevel) all.sortedWith(compareBy({ it.e.level }, { it.e.id })) else all.sortedBy { it.e.id })
                .groupBy { if (byLevel) levelName(it.e.level) else it.d.group }.toList()
            Swap(if (byLevel) 1 else 0, byLevel to groups) { (lv, gs) ->
                val folds = rememberFolds(lv) { listOf((gs.firstOrNull { (_, l) -> l.any { it.e.id == next?.e?.id } } ?: gs[0]).first) }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    gs.forEach { (name, l) ->
                        val n = l.count { it.e.flag in done }
                        FoldCard(name, if (n > 0) "Đã đóng vai $n/${l.size} bài" else "${l.size} bài", name in folds, { folds.toggle(name) }, done = n == l.size, mark = { Pic(l[0].d.icon, 40.dp) }) {
                            l.forEach { t ->
                                HorizontalDivider()
                                TalkRow(nav, t, t.e.flag in done, (if (lv) "" else "${levelName(t.e.level)}, ") + "đã học ${t.d.words.count { it in learned }}/${t.d.words.size} từ")
                            }
                        }
                    }
                }
            }
        }
    }
}

// ====================================================================== một hội thoại

/** Vai B ghi là "Bạn", "Bạn (người mua)" thì không cần nhắc lại vai. */
private val Situation.isYou get() = b.startsWith("Bạn")

@Composable
fun SituationScreen(nav: Nav, kind: String, id: Int) {
    val container = LocalContainer.current
    val speaker = container.speaker
    var showPinyin by rememberSaveable { mutableStateOf(true) }
    var showVi by rememberSaveable { mutableStateOf(true) }
    val spoken by speaker.line.collectAsState()
    val flags by remember { container.repository.flags() }.collectAsState(initial = emptyMap())
    val talk by produceState<Talk?>(null) { value = container.repository.extra(kind, id)?.let { Talk(it, it.situation()) } }
    val words = talk?.d?.words.orEmpty()
    val known = rememberLearned(words)?.size ?: 0
    DisposableEffect(Unit) { onDispose { speaker.stop() } }
    val e = talk?.e ?: return
    val d = talk?.d ?: return
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Scaffold(
        topBar = { BackTopBar(e.title, onBack = { nav.back() }) },
        bottomBar = { BottomButton(if (d.isYou) "Bắt đầu đóng vai" else "Đóng vai: ${d.b.lowercase()}") { nav.go(Routes.rolePlay(kind, id)) } },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Pic(d.icon, 56.dp)
                        Column(Modifier.weight(1f)) {
                            Text(e.sub, style = typo.titleLarge)
                            Text(d.scene, style = typo.bodyMedium, color = muted)
                        }
                    }
                }
            }
            item { TtsWarning() }
            if (words.isNotEmpty()) item {
                SectionCard(padding = PaddingValues(vertical = 4.dp)) {
                    ClickableRow({ nav.go(Routes.lesson(WORK_LEVEL, id)) }) {
                        IconCircle(Icons.Filled.School, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text("Học ${words.size} từ của bài", style = typo.titleMedium)
                            Text(words.joinToString("、"), style = typo.bodyMedium, color = muted)
                            if (known > 0) Text("Đã học $known/${words.size} từ", style = typo.bodySmall, color = muted)
                        }
                        Tick(workWordsFlag(id), workWordsFlag(id) in flags, "Đã học từ")
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = muted)
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = showPinyin, onClick = { showPinyin = !showPinyin }, label = { Text("Pinyin") })
                    FilterChip(selected = showVi, onClick = { showVi = !showVi }, label = { Text("Bản dịch") })
                    Spacer(Modifier.weight(1f))
                    FilledTonalButton(onClick = { speaker.speakDialogue(d.lines.map { it.who to joinSeg(it.zh) }) }) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text("Nghe")
                    }
                }
            }
            itemsIndexed(d.lines) { i, t -> Bubble(t, if (i < 2) (if (t.who == "A") d.a else d.b) else null, showPinyin, showVi, spoken == i) { speaker.speak(joinSeg(t.zh)) } }
            item {
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Mẫu câu cần nhớ", style = typo.titleMedium)
                        d.key.forEach { ExampleLine(joinSeg(it.zh), it.pinyin, it.vi) }
                    }
                }
            }
        }
    }
}

/** Lời của A bên trái, của người học (B) bên phải. */
@Composable
private fun Bubble(t: Turn, name: String?, showPinyin: Boolean, showVi: Boolean, spoken: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val typo = MaterialTheme.typography
    val mine = t.who == "B"
    val ring by animateColorAsState(if (spoken) cs.primary else cs.primary.copy(alpha = 0f), tween(Motion.MID), label = "spoken")
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(18.dp, 18.dp, if (mine) 5.dp else 18.dp, if (mine) 18.dp else 5.dp),
            color = if (mine) cs.primaryContainer else cs.surfaceContainerLowest,
            contentColor = if (mine) cs.onPrimaryContainer else cs.onSurface,
            border = BorderStroke(2.dp, ring),
            modifier = Modifier.padding(start = if (mine) 44.dp else 0.dp, end = if (mine) 0.dp else 44.dp),
        ) {
            Column(Modifier.padding(14.dp, 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                name?.let { Text(it, style = typo.labelMedium) }
                Text(joinSeg(t.zh), style = typo.titleLarge)
                Reveal(t.pinyin.takeIf { showPinyin }) { PinyinText(it, style = typo.bodyMedium) }
                Reveal(t.vi.takeIf { showVi }) { Text(it, style = typo.bodyMedium) }
            }
        }
    }
}

// ====================================================================== đóng vai

private const val AGAIN = "不好意思，我没听清楚，请你再说一遍。"

/** [score] = null: tự chấm hoặc bỏ qua. [helped]: đã xem câu mẫu trước khi nói được. */
class SaidLine(val score: Int?, val ok: Boolean, val helped: Boolean)

/** Máy nói câu của A, bạn nhìn nghĩa tiếng Việt rồi nói; máy nghe, chấm, và A đáp lại. Không nhận được giọng nói thì tự chấm. */
class RolePlayVM(kind: String, id: Int, private val repo: Repository, private val speaker: Speaker, private val listener: Listener, val canListen: Boolean) : ViewModel() {
    var entity by mutableStateOf<ExtraEntity?>(null); private set
    var data by mutableStateOf<Situation?>(null); private set
    var turns by mutableStateOf<List<RoleTurn>>(emptyList()); private set
    val mine get() = turns.mapNotNull { it.b }
    var at by mutableIntStateOf(0); private set
    val said = mutableStateListOf<SaidLine>()
    var shown by mutableStateOf(false); private set
    private var tries = 0
    var busy by mutableStateOf(false); private set
    var last by mutableStateOf<BestMatch?>(null); private set
    var error by mutableStateOf<String?>(null); private set
    var self by mutableStateOf(!canListen); private set
    /** Câu đang chấm thanh ở màn kết quả, -1: không. */
    var toneOf by mutableIntStateOf(-1)
    val passed get() = (last?.score ?: -1) >= TURN_PASS
    private var reply: Job? = null

    init {
        viewModelScope.launch {
            val e = repo.extra(kind, id) ?: return@launch
            val d = e.situation()
            turns = turnsOf(d.lines); data = d; entity = e
            talk()
        }
    }

    fun talk(lines: List<Turn> = turns.getOrNull(at)?.a.orEmpty()) { if (lines.isNotEmpty()) speaker.speakDialogue(lines.map { it.who to joinSeg(it.zh) }) }
    fun quiet() { listener.stop(); reply?.cancel(); speaker.stop(); busy = false }

    fun next(s: SaidLine? = null) {
        quiet()
        if (s != null) said += s
        if (at + 1 == turns.size) entity?.let { e -> viewModelScope.launch { repo.setFlag(e.flag) } }
        shown = false; tries = 0; last = null; error = null
        at++
        talk()
    }
    fun pass() = next(SaidLine(last?.score, ok = true, helped = shown))

    fun show() { shown = true; turns[at].b?.let { speaker.speak(joinSeg(it.zh)) } }
    fun denied() { error = "Chưa cho phép dùng micro. Hãy bật quyền micro cho app trong cài đặt của máy. Bạn tự chấm nhé."; self = true }
    fun useSelf(on: Boolean) { quiet(); error = null; self = on }

    fun say() {
        val b = turns.getOrNull(at)?.b ?: return
        if (busy || passed) return
        quiet()
        error = null; last = null; busy = true
        listener.listen(object : Listener.Events {
            override fun heard(alts: List<String>) {
                viewModelScope.launch {
                    val zh = joinSeg(b.zh)
                    val m = bestMatch(zh, b.pinyin, alts, repo.readings(zh + alts.joinToString("")))
                    busy = false
                    last = m
                    if (m.score >= TURN_PASS) {
                        // Nói được: dừng một nhịp cho kịp nhìn điểm rồi người kia đáp lại.
                        reply = viewModelScope.launch { delay(1800); reply = null; pass() }
                    } else if (++tries >= 2) show() else speaker.speak(AGAIN)
                }
            }
            override fun error(message: String, fatal: Boolean) {
                busy = false
                error = if (fatal) "$message Bạn tự chấm nhé." else message
                if (fatal) self = true
            }
        })
    }

    fun restart() { said.clear(); at = 0; talk() }
    override fun onCleared() = quiet()
}

@Composable
fun RolePlayScreen(nav: Nav, kind: String, id: Int) {
    val container = LocalContainer.current
    val ctx = LocalContext.current.applicationContext
    val speaker = container.speaker
    val vm: RolePlayVM = viewModel { RolePlayVM(kind, id, container.repository, speaker, Listener(ctx), Listener.available(ctx)) }
    val permit = rememberMicPermission()
    val spoken by speaker.line.collectAsState()
    val e = vm.entity ?: return
    val d = vm.data ?: return
    val total = vm.turns.size
    val active = vm.at < total
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    vm.mine.getOrNull(vm.toneOf)?.let { t ->
        val chunks by produceState(emptyList<ToneChunk>(), t) { value = container.repository.sentenceTones(joinSeg(t.zh), t.zh, t.pinyin) }
        return ToneSentence(joinSeg(t.zh), t.vi, chunks) { vm.toneOf = -1 }
    }
    Scaffold(
        topBar = { if (active) StudyBar(e.title, vm.at + 1, total, onBack = { nav.back() }) else BackTopBar(e.title, onBack = { nav.back() }) },
        bottomBar = {
            if (active) {
                val big = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 8.dp).heightIn(min = 56.dp)
                if (vm.turns[vm.at].b == null) BottomButton("Xem kết quả") { vm.next() }
                else if (vm.passed) BottomButton("Tiếp tục") { vm.pass() }
                else if (!vm.shown) {
                    if (vm.self) BottomButton("Xem câu mẫu") { vm.show() }
                    else OutlinedButton({ vm.show() }, big, enabled = !vm.busy) { Text("Xem câu mẫu", style = typo.titleMedium) }
                } else if (vm.self) Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { vm.next(SaidLine(null, ok = false, helped = true)) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) { Text("Chưa nói được") }
                    Button(onClick = { vm.next(SaidLine(null, ok = true, helped = false)) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) { Text("Nói được") }
                } else OutlinedButton({ vm.next(SaidLine(vm.last?.score, ok = false, helped = true)) }, big, enabled = !vm.busy) { Text("Bỏ qua câu này", style = typo.titleMedium) }
            }
        },
    ) { padding ->
        PhaseContent(active, Modifier.padding(padding).fillMaxSize()) { run ->
            if (run) StepContent(vm.at.coerceAtMost(total - 1)) { i ->
                val t = vm.turns[i]
                val live = i == vm.at
                val open = held(live, vm.shown)
                val last = held(live, vm.last)
                val passed = (last?.score ?: -1) >= TURN_PASS
                val self = held(live, vm.self)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    t.a.forEachIndexed { k, l -> Bubble(l, if (k == 0) d.a else null, true, true, live && !open && spoken == k) { vm.talk(listOf(l)) } }
                    val b = t.b ?: return@Column
                    SectionCard {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Đến lượt bạn${if (d.isYou) "" else " (${d.b.lowercase()})"}. Hãy nói bằng tiếng Trung:", style = typo.labelLarge, color = muted, textAlign = TextAlign.Center)
                            Text(b.vi, style = typo.titleLarge, textAlign = TextAlign.Center)
                            if (passed && last != null) ColoredSentence(joinSeg(b.zh), last.flags)
                            Reveal(b.takeIf { open && !passed }) {
                                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(joinSeg(it.zh), style = typo.headlineSmall, textAlign = TextAlign.Center)
                                    PinyinText(it.pinyin, style = typo.bodyLarge.copy(textAlign = TextAlign.Center))
                                    FilledTonalButton(onClick = { speaker.speak(joinSeg(it.zh)) }, enabled = !vm.busy) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text("Nghe")
                                    }
                                }
                            }
                        }
                    }
                    if (!self) {
                        val busy = live && vm.busy
                        val replies = vm.turns.getOrNull(i + 1)?.a?.isNotEmpty() == true
                        MicButton(
                            busy, if (busy) "Đang nghe…" else if (passed) "${last?.score} điểm.${if (replies) " ${d.a} đang trả lời…" else ""}" else "Bấm để nói",
                            stop = false, enabled = live && !busy && !passed,
                        ) { permit(vm::denied, vm::say) }
                    }
                    Reveal(last?.takeIf { !passed }) { m ->
                        SectionCard {
                            Text("${m.score} điểm. ${if (open) "Nghe câu mẫu rồi nói lại nhé." else "${d.a} chưa nghe rõ, bạn nói lại nhé."}", style = typo.titleSmall, color = MaterialTheme.colorScheme.error)
                            Text("Máy nghe được: ${m.text}", style = typo.bodyMedium)
                        }
                    }
                    held(live, vm.error)?.let { Text(it, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.error, style = typo.bodyMedium, textAlign = TextAlign.Center) }
                    if (vm.canListen && !passed) TextButton(onClick = { vm.useSelf(!self) }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(if (self) "Dùng micro để app chấm" else "Không dùng micro, tự chấm") }
                }
            } else {
                val mine = vm.mine
                val good = vm.said.count { it.ok && !it.helped }
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Celebrate(if (good == mine.size) "满分" else "真棒", party = good * 10 >= mine.size * 7)
                    Text("${countUp(good)}/${mine.size}", style = typo.displayMedium)
                    Text(if (good == mine.size) "Bạn nói được cả vai này." else "Số câu bạn tự nói được. Nghe lại các câu còn lại rồi thử lần nữa nhé.", style = typo.titleMedium, textAlign = TextAlign.Center)
                    SectionCard {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("Các câu của bạn", style = typo.titleSmall)
                            mine.forEachIndexed { i, t -> SaidRow(t, vm.said.getOrNull(i), { speaker.speak(joinSeg(t.zh)) }) { speaker.stop(); vm.toneOf = i } }
                        }
                    }
                    Button(onClick = { vm.restart() }, modifier = Modifier.fillMaxWidth()) { Text("Đóng vai lại") }
                    OutlinedButton(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth()) { Text("Xong") }
                }
            }
        }
    }
}

@Composable
private fun SaidRow(t: Turn, s: SaidLine?, onSpeak: () -> Unit, onTones: () -> Unit) {
    val typo = MaterialTheme.typography
    val good = s != null && s.ok && !s.helped
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(
            if (good) Icons.Filled.Check else Icons.Filled.Close, contentDescription = if (good) "Tự nói được" else "Chưa tự nói được",
            tint = if (good) extraColors.ok else MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp).size(22.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(joinSeg(t.zh), Modifier.fillMaxWidth().clickable(onClickLabel = "Nghe", onClick = onSpeak), style = typo.titleMedium)
            Text(t.vi, style = typo.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                when { s?.score != null -> "${s.score} điểm" + if (s.ok && s.helped) ", sau khi xem mẫu" else ""; s?.ok == true -> "Tự chấm: nói được"; else -> "Chưa nói được" },
                style = typo.bodyMedium,
            )
            ToneButton("Chấm thanh", onTones)
        }
    }
}
