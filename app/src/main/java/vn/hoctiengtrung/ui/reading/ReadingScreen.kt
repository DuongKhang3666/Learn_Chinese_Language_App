package vn.hoctiengtrung.ui.reading

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.collectAsState
import vn.hoctiengtrung.ui.components.Motion
import vn.hoctiengtrung.ui.components.Swap
import vn.hoctiengtrung.ui.components.Reveal
import vn.hoctiengtrung.ui.components.PhaseContent
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import vn.hoctiengtrung.ui.components.SpeakButton
import vn.hoctiengtrung.ui.components.HanziTiles
import vn.hoctiengtrung.ui.components.AnswerOption
import vn.hoctiengtrung.ui.components.AnswerMark
import vn.hoctiengtrung.ui.components.Celebrate
import vn.hoctiengtrung.ui.components.rememberAnswerHaptic
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import vn.hoctiengtrung.ui.components.Button
import androidx.compose.material3.CircularProgressIndicator
import vn.hoctiengtrung.ui.components.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import vn.hoctiengtrung.data.PathItem
import vn.hoctiengtrung.data.SearchHit
import vn.hoctiengtrung.data.content.ReadingEntity
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.LevelBadge
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.LocalSettings
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.TtsWarning

/** Một từ trong bài đọc; dấu câu có [py] rỗng. */
data class ReadingToken(val zh: String, val py: String) {
    val isWord get() = py.isNotEmpty()
}

/** Một đoạn văn hoặc một lượt thoại ([speaker] = người nói). */
data class ReadingPara(val tokens: List<ReadingToken>, val vi: String, val speaker: List<ReadingToken>) {
    val text get() = tokens.joinToString("") { it.zh }
}

data class ReadingQuestion(val q: String, val options: List<String>, val answer: Int)

private fun parseTokens(arr: JSONArray?): List<ReadingToken> =
    if (arr == null) emptyList() else (0 until arr.length()).map {
        val t = arr.getJSONArray(it)
        ReadingToken(t.getString(0), t.optString(1))
    }

fun parseReadingBody(json: String): List<ReadingPara> = runCatching {
    val arr = JSONArray(json)
    (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        ReadingPara(parseTokens(o.getJSONArray("t")), o.optString("vi"), parseTokens(o.optJSONArray("sp")))
    }
}.getOrDefault(emptyList())

fun parseQuestions(json: String): List<ReadingQuestion> = runCatching {
    val arr = JSONArray(json)
    (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        val opts = o.getJSONArray("o")
        ReadingQuestion(o.getString("q"), (0 until opts.length()).map { opts.getString(it) }, o.getInt("a"))
    }
}.getOrDefault(emptyList())

/** Số chữ Hán của bài (để hiện độ dài). */
fun hanziCount(paras: List<ReadingPara>) =
    paras.sumOf { p -> p.text.count { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN } }

@Composable
fun ReadingScreen(nav: Nav, id: Int) {
    val repo = LocalContainer.current.repository
    val speaker = LocalContainer.current.speaker
    val scope = rememberCoroutineScope()
    var r by remember { mutableStateOf<ReadingEntity?>(null) }
    var paras by remember { mutableStateOf<List<ReadingPara>>(emptyList()) }
    var questions by remember { mutableStateOf<List<ReadingQuestion>>(emptyList()) }
    var showPinyin by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var showVi by rememberSaveable { mutableStateOf(false) }
    val answers = remember { mutableStateMapOf<Int, Int>() }
    var finished by remember { mutableStateOf(false) }
    var next by remember { mutableStateOf<PathItem?>(null) }
    var lookup by remember { mutableStateOf<ReadingToken?>(null) }
    val spoken by speaker.line.collectAsState()

    LaunchedEffect(id) {
        val e = repo.reading(id)
        r = e
        if (e != null) {
            paras = parseReadingBody(e.body)
            questions = parseQuestions(e.questions)
            if (showPinyin == null) showPinyin = e.level <= 3
        }
    }
    DisposableEffect(Unit) { onDispose { speaker.stop() } }

    Scaffold(topBar = { BackTopBar(r?.let { "Bài đọc · ${levelName(it.level)}" } ?: "Bài đọc", onBack = { nav.back() }) }) { padding ->
        val rd = r
        if (rd == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        PhaseContent(finished, Modifier.padding(padding).fillMaxSize()) { end -> Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (end) {
                val correct = remember { questions.indices.count { answers[it] == questions[it].answer } }
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Spacer(Modifier.height(24.dp))
                    Celebrate()
                    Text("Hoàn thành: ${rd.title}", style = MaterialTheme.typography.titleLarge)
                    if (questions.isNotEmpty()) Text("Trả lời đúng $correct/${questions.size} câu", style = MaterialTheme.typography.titleMedium)
                    next?.let { n ->
                        Button(onClick = { nav.back(); nav.go(Routes.item(n)) }, modifier = Modifier.fillMaxWidth()) { Text(Routes.nextLabel(n), maxLines = 1) }
                    }
                    OutlinedButton(onClick = { finished = false; answers.clear() }, modifier = Modifier.fillMaxWidth()) { Text("Đọc lại bài") }
                    OutlinedButton(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth()) { Text("Xong") }
                }
                return@Column
            }

            TtsWarning()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(rd.titleZh, style = MaterialTheme.typography.headlineSmall)
                    Text(rd.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LevelBadge(rd.level)
            }
            Text(
                "${hanziCount(paras)} chữ · chạm vào một từ để xem nghĩa",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = showPinyin == true, onClick = { showPinyin = showPinyin != true }, label = { Text("Pinyin") })
                FilterChip(selected = showVi, onClick = { showVi = !showVi }, label = { Text("Bản dịch") })
                Spacer(Modifier.weight(1f))
                FilledTonalButton(onClick = { speaker.speakDialogue(paras.map { p -> p.speaker.joinToString("") { it.zh } to p.text }) }) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Nghe cả bài")
                }
            }

            SectionCard(padding = PaddingValues(10.dp)) {
                Swap(if (showPinyin == true) 1 else 0, showPinyin == true, fade = true) { py ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        paras.forEachIndexed { i, p ->
                            val bg by animateColorAsState(MaterialTheme.colorScheme.primaryContainer.let { if (spoken == i) it else it.copy(alpha = 0f) }, tween(Motion.MID), label = "spoken")
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).drawBehind { drawRect(bg) }.padding(horizontal = 6.dp, vertical = 6.dp)) {
                                ParagraphView(p, py, showVi, onWord = { t -> lookup = t; speaker.speak(t.zh) }, onSpeak = { speaker.speak(p.text) })
                            }
                        }
                    }
                }
            }

            if (questions.isNotEmpty()) {
                Text("Câu hỏi đọc hiểu", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                questions.forEachIndexed { qi, q -> QuestionCard(qi, q, answers[qi]) { answers[qi] = it } }
            }
            val allAnswered = questions.indices.all { it in answers }
            Button(
                onClick = {
                    scope.launch {
                        repo.completeReading(rd.id)
                        next = repo.nextItem()
                        finished = true
                    }
                },
                enabled = allAnswered,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(if (allAnswered) "Hoàn thành bài đọc" else "Trả lời hết câu hỏi để hoàn thành") }
        } }
    }

    lookup?.let { t -> WordLookupDialog(t, onOpen = { lookup = null; nav.go(Routes.word(t.zh)) }, onDismiss = { lookup = null }) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParagraphView(p: ReadingPara, showPinyin: Boolean, showVi: Boolean, onWord: (ReadingToken) -> Unit, onSpeak: () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        FlowRow(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(if (showPinyin) 3.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(if (showPinyin) 6.dp else 2.dp),
        ) {
            if (p.speaker.isNotEmpty()) {
                TokenView(ReadingToken(p.speaker.joinToString("") { it.zh } + "：", p.speaker.joinToString(" ") { it.py }), showPinyin, bold = true, onClick = null)
            }
            groupTokens(p.tokens).forEach { g ->
                Row(verticalAlignment = Alignment.Bottom) {
                    g.forEach { t -> TokenView(t, showPinyin, bold = false, onClick = if (t.isWord) ({ onWord(t) }) else null) }
                }
            }
        }
        IconButton(onClick = onSpeak) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Nghe đoạn này", tint = MaterialTheme.colorScheme.primary)
        }
    }
    Reveal(p.vi.takeIf { showVi && it.isNotBlank() }) {
        Text(
            p.vi, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, end = 40.dp),
        )
    }
}

/** Gộp dấu câu với từ đứng cạnh (ngoặc mở với từ sau) để dấu câu không rơi xuống đầu dòng. */
private fun groupTokens(tokens: List<ReadingToken>): List<List<ReadingToken>> {
    val out = ArrayList<MutableList<ReadingToken>>()
    var open = false
    tokens.forEach { t ->
        val opening = !t.isWord && t.zh.firstOrNull()?.let { it in "“‘《（【" } == true
        if (out.isNotEmpty() && (open || (!t.isWord && !opening))) out.last() += t else out += mutableListOf(t)
        open = opening
    }
    return out
}

@Composable
private fun TokenView(t: ReadingToken, showPinyin: Boolean, bold: Boolean, onClick: (() -> Unit)?) {
    Column(
        Modifier.clip(RoundedCornerShape(6.dp)).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = if (showPinyin) 1.dp else 0.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showPinyin) PinyinText(t.py.ifEmpty { " " }, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp))
        Text(
            t.zh,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 32.sp),
            fontWeight = if (bold) FontWeight.Bold else null,
        )
    }
}

@Composable
private fun QuestionCard(index: Int, q: ReadingQuestion, chosen: Int?, onChoose: (Int) -> Unit) {
    val haptic = rememberAnswerHaptic()
    SectionCard {
        Text("${index + 1}. ${q.q}", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        q.options.forEachIndexed { oi, opt ->
            val isAnswer = oi == q.answer
            AnswerOption(
                mark = when { chosen == null -> AnswerMark.NONE; isAnswer -> AnswerMark.CORRECT; oi == chosen -> AnswerMark.WRONG; else -> AnswerMark.NONE },
                dim = chosen != null && !isAnswer && oi != chosen, enabled = chosen == null, start = true,
                onClick = { haptic(isAnswer); onChoose(oi) }, modifier = Modifier.padding(vertical = 3.dp),
            ) { Text("${'A' + oi}. $opt") }
        }
    }
}

/** Hộp thoại nghĩa của từ được chạm trong bài đọc. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WordLookupDialog(t: ReadingToken, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val repo = LocalContainer.current.repository
    val settings = LocalSettings.current
    var hit by remember(t.zh) { mutableStateOf<SearchHit?>(null) }
    var hanViet by remember(t.zh) { mutableStateOf("") }
    var loaded by remember(t.zh) { mutableStateOf(false) }
    LaunchedEffect(t.zh) {
        val w = repo.wordBySimplified(t.zh)
        hit = repo.suggest(t.zh)
        hanViet = w?.hanViet.orEmpty()
        loaded = true
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HanziTiles(t.zh, Modifier.weight(1f, fill = false), small = true)
                Spacer(Modifier.width(14.dp))
                SpeakButton(t.zh)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PinyinText(hit?.pinyin ?: t.py, style = MaterialTheme.typography.titleLarge)
                hit?.level?.let { LevelBadge(it) }
            }
            if (settings.showHanViet && hanViet.isNotBlank()) {
                Text("Hán Việt: ${hanViet.uppercase()}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
            }
            Text(
                when {
                    hit != null -> hit!!.meaning
                    loaded -> "Không tìm thấy trong từ điển."
                    else -> "…"
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onOpen) { Text("Chi tiết") }
                TextButton(onClick = onDismiss) { Text("Đóng") }
            }
        }
    }
}
