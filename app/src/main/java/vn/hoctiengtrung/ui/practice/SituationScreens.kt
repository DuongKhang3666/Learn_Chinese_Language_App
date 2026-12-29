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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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

// Hội thoại theo tình huống. Bản web: screens/Situations.tsx (giữ 1:1).

@Composable
fun SituationListScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    val flags by remember { repo.flags() }.collectAsState(initial = null)
    var all by remember { mutableStateOf<List<Pair<ExtraEntity, String>>>(emptyList()) }
    LaunchedEffect(Unit) { all = repo.extras("st").map { it to it.situation().icon } }
    val pick = rememberLevel()
    val level = pick.level
    val rows = all.filter { it.first.level == level }
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Scaffold(topBar = { BackTopBar("Tình huống giao tiếp", onBack = { nav.back() }) }) { padding ->
        val done = flags
        if (rows.isEmpty() || done == null) return@Scaffold
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text("${all.size} hội thoại. Nghe, học mẫu câu, rồi đóng một vai để tự nói.", style = typo.bodyMedium, color = muted) }
            item { LevelChips(level) { pick.pick(it) } }
            item { Text("${levelName(level)}: đã đóng vai ${rows.count { it.first.flag in done }}/${rows.size} tình huống.", style = typo.bodySmall, color = muted) }
            item {
                Swap(level, rows) { shown -> SectionCard(padding = PaddingValues(vertical = 4.dp)) {
                    shown.forEachIndexed { i, (e, icon) ->
                        if (i > 0) HorizontalDivider()
                        ClickableRow({ nav.go(Routes.situation(e.id)) }) {
                            Pic(icon, 40.dp)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(e.title, style = typo.titleMedium)
                                Text(e.sub, style = typo.bodyMedium, color = muted)
                            }
                            Tick(e.flag, e.flag in done, "Đã đóng vai")
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = muted)
                        }
                    }
                } }
            }
        }
    }
}

@Composable
private fun rememberSituation(id: Int): Pair<ExtraEntity, Situation>? {
    val container = LocalContainer.current
    var got by remember { mutableStateOf<Pair<ExtraEntity, Situation>?>(null) }
    LaunchedEffect(id) { got = container.repository.extra("st", id)?.let { it to it.situation() } }
    DisposableEffect(Unit) { onDispose { container.speaker.stop() } }
    return got
}

@Composable
fun SituationScreen(nav: Nav, id: Int) {
    val speaker = LocalContainer.current.speaker
    var showPinyin by rememberSaveable { mutableStateOf(true) }
    var showVi by rememberSaveable { mutableStateOf(true) }
    val spoken by speaker.line.collectAsState()
    val (e, d) = rememberSituation(id) ?: return
    val typo = MaterialTheme.typography
    Scaffold(
        topBar = { BackTopBar(e.title, onBack = { nav.back() }) },
        bottomBar = { BottomButton("Đóng vai: ${d.b.lowercase()}") { nav.go(Routes.rolePlay(id)) } },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Pic(d.icon, 56.dp)
                        Column(Modifier.weight(1f)) {
                            Text(e.sub, style = typo.titleLarge)
                            Text(d.scene, style = typo.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item { TtsWarning() }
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

/** Đóng vai B: máy đọc câu của A, đến lượt B chỉ hiện nghĩa tiếng Việt, tự nói rồi mở câu mẫu. */
@Composable
fun RolePlayScreen(nav: Nav, id: Int) {
    val container = LocalContainer.current
    val speaker = container.speaker
    val scope = rememberCoroutineScope()
    var at by rememberSaveable { mutableIntStateOf(0) }
    var shown by rememberSaveable { mutableStateOf(false) }
    var good by rememberSaveable { mutableIntStateOf(0) }
    val (e, d) = rememberSituation(id) ?: return
    val total = d.lines.size
    val mine = d.lines.count { it.who == "B" }
    val active = at < total
    LaunchedEffect(at) { d.lines.getOrNull(at)?.let { if (it.who == "A") speaker.speak(joinSeg(it.zh)) } }
    fun next(ok: Boolean = false) {
        if (ok) good++
        if (at + 1 == total) scope.launch { container.repository.setFlag(e.flag) }
        shown = false
        at++
    }
    val typo = MaterialTheme.typography
    Scaffold(
        topBar = { if (active) StudyBar(e.title, at + 1, total, onBack = { nav.back() }) else BackTopBar(e.title, onBack = { nav.back() }) },
        bottomBar = {
            if (active) {
                if (d.lines[at].who == "A") BottomButton("Đến lượt tôi") { next() }
                else if (!shown) BottomButton("Xem câu mẫu") { shown = true; speaker.speak(joinSeg(d.lines[at].zh)) }
                else Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { next() }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) { Text("Chưa nói được") }
                    Button(onClick = { next(true) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) { Text("Nói được") }
                }
            }
        },
    ) { padding ->
        PhaseContent(active, Modifier.padding(padding).fillMaxSize()) { run ->
            if (run) StepContent(at.coerceAtMost(total - 1)) { i ->
                val t = d.lines.getOrNull(i) ?: return@StepContent
                val open = held(i == at, shown)
                SectionCard {
                    Column(Modifier.fillMaxWidth().heightIn(min = 220.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                        Text(
                            if (t.who == "A") "${d.a} nói" else "Đến lượt bạn (${d.b.lowercase()}). Hãy nói to câu này:",
                            style = typo.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                        )
                        if (t.who == "B") Text(t.vi, style = typo.titleLarge, textAlign = TextAlign.Center)
                        Reveal(t.takeIf { it.who == "A" || open }) { Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(joinSeg(t.zh), style = typo.headlineSmall, textAlign = TextAlign.Center)
                            PinyinText(t.pinyin, style = typo.bodyLarge.copy(textAlign = TextAlign.Center))
                            if (t.who == "A") Text(t.vi, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                            FilledTonalButton(onClick = { speaker.speak(joinSeg(t.zh)) }) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text("Nghe")
                            }
                        } }
                    }
                }
            } else Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Celebrate(if (good == mine) "满分" else "真棒", party = good * 10 >= mine * 7)
                Text("${countUp(good)}/$mine", style = typo.displayMedium)
                Text(if (good == mine) "Bạn nói được cả vai này." else "Nghe lại các câu chưa nói được rồi thử lần nữa nhé.", style = typo.titleMedium, textAlign = TextAlign.Center)
                Button(onClick = { good = 0; shown = false; at = 0 }, modifier = Modifier.fillMaxWidth()) { Text("Đóng vai lại") }
                OutlinedButton(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth()) { Text("Xong") }
            }
        }
    }
}
