package vn.hoctiengtrung.ui.practice

import vn.hoctiengtrung.ui.components.Reveal
import vn.hoctiengtrung.ui.components.NextContent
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import vn.hoctiengtrung.ui.components.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.Repository
import vn.hoctiengtrung.data.content.SentenceRow
import vn.hoctiengtrung.reminder.levelName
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LevelPicker(level: Int, onPick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = level == 0, onClick = { onPick(0) }, label = { Text("Từ đã học") })
        (1..7).forEach { l -> FilterChip(selected = level == l, onClick = { onPick(l) }, label = { Text(levelName(l)) }) }
    }
}

private suspend fun loadRows(repo: Repository, level: Int): List<SentenceRow> =
    if (level == 0) repo.learnedSentences(20) else repo.sentences(level, 20)

// ====================================================================== Luyện nói

@Composable
fun SpeakingScreen(nav: Nav) {
    val container = LocalContainer.current
    val repo = container.repository
    val speaker = container.speaker
    val scope = rememberCoroutineScope()
    var level by remember { mutableIntStateOf(4) }
    var rows by remember { mutableStateOf<List<SentenceRow>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var heard by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<Pair<List<Int>, Int>?>(null) }
    var showPinyin by remember { mutableStateOf(true) }
    var done by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }

    fun reload() = scope.launch { rows = loadRows(repo, level); index = 0; heard = null; result = null }
    LaunchedEffect(level) { reload() }

    val row = rows.getOrNull(index)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val alts = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
        if (res.resultCode == Activity.RESULT_OK && alts.isNotEmpty() && row != null) {
            scope.launch {
                // Máy trả về vài phương án nhận dạng: chấm từng phương án, lấy phương án điểm cao nhất.
                val rd = readingsOf(repo.chars(row.zh + alts.joinToString("")))
                val first = rd.mapValues { it.value.first() }
                val tpy = sentencePinyin(row.zh, row.pinyin, rd)
                val best = alts.map { it to matchScore(row.zh, it, first, byPinyin = true, targetPy = tpy) }.maxBy { it.second.second }
                heard = best.first
                result = best.second
                done++; total += best.second.second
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

    Scaffold(topBar = { BackTopBar("Luyện nói", onBack = { nav.back() }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Nghe câu mẫu, bấm micro và đọc to. App nhận giọng nói rồi chấm từng chữ và thanh điệu.", style = MaterialTheme.typography.bodyMedium)
            LevelPicker(level) { level = it }
            if (done > 0) Text("Đã luyện $done câu · điểm trung bình ${total / done}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (row == null) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                return@Column
            }
            NextContent(row) { r ->
                SectionCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val res = result.takeIf { r == row }
                        if (res != null) ColoredSentence(r.zh, res.first)
                        else Text(r.zh, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp), textAlign = TextAlign.Center)
                        if (showPinyin || res != null) PinyinText(r.pinyin, style = MaterialTheme.typography.bodyLarge)
                        Text(r.translation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = { speaker.speak(row.zh) }) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, null); Spacer(Modifier.size(6.dp)); Text("Nghe mẫu")
                }
                OutlinedButton(onClick = { speaker.speak(row.zh, slow = true) }) { Text("Nghe chậm") }
                FilterChip(selected = showPinyin, onClick = { showPinyin = !showPinyin }, label = { Text("Pinyin") })
            }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                FilledIconButton(
                    onClick = {
                        error = null
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Hãy đọc: ${row.zh}")
                            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                        runCatching { launcher.launch(intent) }.onFailure {
                            error = "Máy chưa có dịch vụ nhận giọng nói. Hãy cài/bật ứng dụng Google và tải gói tiếng Trung."
                        }
                    },
                    modifier = Modifier.size(84.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(),
                ) { Icon(Icons.Filled.Mic, contentDescription = "Nói", modifier = Modifier.size(44.dp)) }
                Text("Bấm để nói", style = MaterialTheme.typography.labelLarge)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Reveal(result?.let { Triple(it.first, it.second, heard.orEmpty()) }) { (st, score, said) ->
                SectionCard {
                    Text("$score điểm — ${verdict(score)}", style = MaterialTheme.typography.titleLarge, color = if (score >= 75) extraColors.ok else MaterialTheme.colorScheme.error)
                    Text("Máy nghe được: $said", style = MaterialTheme.typography.bodyLarge)
                    val toneWrong = st.count { it == M_TONE }
                    Text("Xanh: đúng · Cam: đúng âm nhưng sai thanh · Đỏ: chưa nghe ra.", style = MaterialTheme.typography.bodySmall)
                    if (toneWrong > 0) Text("Có $toneWrong chữ sai thanh — nghe chậm câu mẫu và chú ý cao độ của những chữ màu cam.", style = MaterialTheme.typography.bodySmall, color = extraColors.hard)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { heard = null; result = null }, enabled = result != null) { Text("Thử lại") }
                Button(onClick = {
                    heard = null; result = null
                    if (index + 1 < rows.size) index++ else reload()
                }) { Text("Câu tiếp") }
            }
        }
    }
}

// ====================================================================== Luyện viết câu

/** Bài vừa chấm, giữ nguyên để thẻ kết quả thu lại gọn khi sang câu sau. */
private data class Checked(val row: SentenceRow, val mode: Int, val input: String, val result: Pair<List<Int>, Int>?, val samples: List<String>)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SentenceWritingScreen(nav: Nav) {
    val container = LocalContainer.current
    val repo = container.repository
    val speaker = container.speaker
    val scope = rememberCoroutineScope()
    var level by remember { mutableIntStateOf(4) }
    /** 0 = dịch Việt → Trung, 1 = đặt câu với từ cho sẵn. */
    var mode by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf<List<SentenceRow>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var checked by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Pair<List<Int>, Int>?>(null) }
    var samples by remember { mutableStateOf<List<String>>(emptyList()) }
    var done by remember { mutableIntStateOf(0) }
    var good by remember { mutableIntStateOf(0) }

    fun reset() { input = ""; checked = false; result = null; samples = emptyList() }
    fun reload() = scope.launch { rows = loadRows(repo, level); index = 0; reset() }
    LaunchedEffect(level) { reload() }
    val row = rows.getOrNull(index)

    Scaffold(topBar = { BackTopBar("Luyện viết câu", onBack = { nav.back() }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Luyện phần Viết của HSK 4–9: dịch câu sang tiếng Trung hoặc tự đặt câu với từ cho sẵn. Gõ bằng bàn phím pinyin hoặc viết tay của điện thoại.",
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == 0, onClick = { mode = 0; reset() }, label = { Text("Dịch Việt → Trung") })
                FilterChip(selected = mode == 1, onClick = { mode = 1; reset() }, label = { Text("Đặt câu với từ") })
            }
            LevelPicker(level) { level = it }
            if (done > 0) Text("Đã làm $done câu · đạt $good", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (row == null) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                return@Column
            }
            NextContent(row to mode) { (r, m) ->
                SectionCard {
                    if (m == 0) {
                        Text("Dịch sang tiếng Trung:", style = MaterialTheme.typography.labelLarge)
                        Text(r.translation, style = MaterialTheme.typography.titleLarge)
                        Text("Gợi ý: câu có dùng từ ${r.word}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("Dùng từ sau để đặt một câu:", style = MaterialTheme.typography.labelLarge)
                        Text(r.word, style = MaterialTheme.typography.displaySmall)
                        PinyinText(r.wordPinyin)
                        Text(r.wordMeaning.split(';').take(2).joinToString("; "), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            OutlinedTextField(
                value = input, onValueChange = { input = it; checked = false },
                label = { Text("Câu tiếng Trung của bạn") },
                modifier = Modifier.fillMaxWidth(), minLines = 2,
                textStyle = MaterialTheme.typography.headlineSmall,
            )
            Button(
                enabled = input.any(::isHan) && !checked,
                onClick = {
                    checked = true; done++
                    if (mode == 0) {
                        scope.launch {
                            val r = matchScore(row.zh, input, emptyMap(), byPinyin = false)
                            result = r
                            if (r.second >= 75) good++
                        }
                    } else {
                        scope.launch {
                            val w = repo.wordBySimplified(row.word)
                            samples = w?.let { repo.examples(it.id).map { e -> e.zh + " — " + e.translation } }.orEmpty().take(3)
                            if (input.contains(row.word) && input.count(::isHan) >= row.word.length + 3) good++
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Kiểm tra") }

            // Dịch câu: chờ chấm xong mới mở, không để lộ "0%" trong lúc đang tính.
            Reveal(if (checked && (mode == 1 || result != null)) Checked(row, mode, input, result, samples) else null) { c ->
                SectionCard {
                    if (c.result != null) {
                        val (flags, score) = c.result
                        Text("$score% giống câu mẫu — ${verdict(score)}", style = MaterialTheme.typography.titleMedium, color = if (score >= 75) extraColors.ok else MaterialTheme.colorScheme.error)
                        Text("Câu mẫu (chữ đỏ là chữ bạn thiếu hoặc viết khác):", style = MaterialTheme.typography.labelLarge)
                        ColoredSentence(c.row.zh, flags)
                        PinyinText(c.row.pinyin, style = MaterialTheme.typography.bodyMedium)
                        Text("Câu dịch có thể đúng dù khác câu mẫu — hãy tự so sánh.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        val hasWord = c.input.contains(c.row.word)
                        val longEnough = c.input.count(::isHan) >= c.row.word.length + 3
                        Text(
                            when {
                                !hasWord -> "Câu chưa dùng từ ${c.row.word}."
                                !longEnough -> "Câu hơi ngắn, hãy viết đầy đủ hơn (chủ ngữ, vị ngữ…)."
                                else -> "Câu đã dùng đúng từ. Hãy so với các câu mẫu bên dưới."
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (hasWord && longEnough) extraColors.ok else MaterialTheme.colorScheme.error,
                        )
                        Text("Câu mẫu:", style = MaterialTheme.typography.labelLarge)
                        c.samples.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
                    }
                    FilledTonalButton(onClick = { speaker.speak(c.input) }) { Text("Nghe câu của bạn") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { reset() }, enabled = checked) { Text("Làm lại") }
                Button(onClick = { reset(); if (index + 1 < rows.size) index++ else reload() }) { Text("Câu tiếp") }
            }
        }
    }
}
