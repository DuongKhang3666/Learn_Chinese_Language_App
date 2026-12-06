package vn.hoctiengtrung.ui.practice

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.hoctiengtrung.data.Repository
import vn.hoctiengtrung.data.content.SentenceRow
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText

/** Các dạng bài tập mức câu. */
enum class SKind(val title: String, val short: String) {
    ORDER("Sắp xếp các từ thành câu đúng", "Sắp xếp câu"),
    FILL("Chọn từ thích hợp điền vào chỗ trống", "Điền từ"),
    LISTEN("Nghe câu và chọn nghĩa đúng", "Nghe hiểu"),
    MEANING("Đọc câu và chọn nghĩa đúng", "Đọc hiểu"),
    LISTEN_FILL("Nghe câu và chọn từ bạn nghe thấy", "Nghe từ"),
    PASSAGE_LISTEN("Nghe đoạn hội thoại / đoạn văn rồi trả lời", "Nghe đoạn"),
    PASSAGE_READ("Đọc đoạn văn rồi trả lời", "Đọc đoạn"),
}

/** Câu hỏi đọc/nghe hiểu theo một bài đọc. */
private val NL = 10.toChar().toString()

fun passageQuestions(r: vn.hoctiengtrung.data.content.ReadingEntity, kind: SKind): List<SQuestion> {
    val paras = vn.hoctiengtrung.ui.reading.parseReadingBody(r.body)
    val lines = paras.map { p -> p.speaker.joinToString("") { it.zh } to p.text }
    val row = SentenceRow(
        id = -r.id, zh = paras.joinToString(NL) { p -> (p.speaker.joinToString("") { it.zh }.let { if (it.isEmpty()) "" else "$it：" }) + p.text },
        pinyin = "", translation = paras.joinToString(NL) { it.vi }, seg = "", word = r.titleZh.replace(" ", ""),
        wordPinyin = "", wordMeaning = r.title, level = r.level,
    )
    return vn.hoctiengtrung.ui.reading.parseQuestions(r.questions).map { q ->
        SQuestion(kind, row, options = q.options, answer = q.answer, passage = lines, prompt = q.q, passageId = r.id)
    }
}

private val PUNCT = setOf("。", "，", "？", "！", "、", "：", "；", "“", "”", "…", "……", "《", "》", "（", "）", ",", ".", "?", "!")
fun isPunct(t: String) = t.all { it.toString() in PUNCT || !Character.isLetterOrDigit(it) }

/**
 * Một câu hỏi mức câu.
 * ORDER: [tokens] = các từ cần xếp (đã bỏ dấu câu cuối), [options] rỗng.
 * Các dạng khác: [options] 4 lựa chọn, [answer] = chỉ số đúng.
 */
data class SQuestion(
    val kind: SKind,
    val row: SentenceRow,
    val tokens: List<String> = emptyList(),
    val tail: String = "",
    val options: List<String> = emptyList(),
    val answer: Int = -1,
    /** Câu hiển thị với chỗ trống (FILL). */
    val blanked: String = "",
    /** Bài nghe/đọc đoạn: (người nói, câu), câu hỏi, id bài. */
    val passage: List<Pair<String, String>> = emptyList(),
    val prompt: String = "",
    val passageId: Int = 0,
)

private fun tokensOf(r: SentenceRow) = r.seg.split(' ').filter { it.isNotBlank() }

/** Tạo câu hỏi từ các câu ví dụ; [wordPool] dùng làm phương án nhiễu cho dạng điền từ. */
fun buildSentenceQuestions(
    rows: List<SentenceRow>,
    kinds: List<SKind>,
    wordPool: List<String>,
    seed: Long = System.nanoTime(),
): List<SQuestion> {
    val rnd = kotlin.random.Random(seed)
    val allTr = rows.map { it.translation }.distinct()
    return rows.mapIndexedNotNull { i, r ->
        val toks = tokensOf(r)
        val kind = kinds[(i + rnd.nextInt(kinds.size)) % kinds.size]
        when (kind) {
            SKind.ORDER -> {
                val tail = toks.takeLastWhile { isPunct(it) }
                val body = toks.dropLast(tail.size)
                // Gộp các từ quá vụn để bài không quá dài: tối đa 8 mảnh.
                val pieces = mergePieces(body, 8)
                if (pieces.size < 3 || pieces.distinct().size < 2) null
                else SQuestion(kind, r, tokens = pieces, tail = tail.joinToString(""))
            }
            SKind.FILL, SKind.LISTEN_FILL -> {
                val idx = toks.indexOf(r.word)
                if (idx < 0) return@mapIndexedNotNull null
                val others = wordPool.filter { it != r.word && it !in toks && it.length == r.word.length }
                    .distinct().shuffled(rnd).take(3)
                    .let { if (it.size < 3) (it + wordPool.filter { w -> w != r.word && w !in toks && w !in it }.shuffled(rnd)).take(3) else it }
                if (others.size < 3) return@mapIndexedNotNull null
                val opts = (others + r.word).shuffled(rnd)
                val blank = toks.mapIndexed { j, t -> if (j == idx) "＿＿" else t }.joinToString("")
                SQuestion(kind, r, options = opts, answer = opts.indexOf(r.word), blanked = blank)
            }
            SKind.PASSAGE_LISTEN, SKind.PASSAGE_READ -> null
            SKind.LISTEN, SKind.MEANING -> {
                val others = allTr.filter { it != r.translation }.shuffled(rnd).take(3)
                if (others.size < 3) return@mapIndexedNotNull null
                val opts = (others + r.translation).shuffled(rnd)
                SQuestion(kind, r, options = opts, answer = opts.indexOf(r.translation))
            }
        }
    }
}

/** Gộp các từ liền nhau (ưu tiên từ một chữ) đến khi còn tối đa [max] mảnh. */
private fun mergePieces(tokens: List<String>, max: Int): List<String> {
    val out = tokens.toMutableList()
    while (out.size > max) {
        var best = 0
        var bestLen = Int.MAX_VALUE
        for (i in 0 until out.size - 1) {
            val l = out[i].length + out[i + 1].length
            if (l < bestLen) { bestLen = l; best = i }
        }
        out[best] = out[best] + out[best + 1]
        out.removeAt(best + 1)
    }
    return out
}

/** Kiểm tra đáp án sắp xếp: đúng khi ghép lại trùng câu gốc. */
fun orderCorrect(q: SQuestion, picked: List<String>) =
    picked.joinToString("") == q.tokens.joinToString("")

suspend fun loadSentenceQuestions(repo: Repository, rows: List<SentenceRow>, kinds: List<SKind>): List<SQuestion> {
    val levels = rows.map { it.level }.distinct()
    val pool = levels.flatMap { repo.levelWords(it, 120) }.map { it.hanzi }
    return buildSentenceQuestions(rows, kinds, pool)
}

/**
 * Hiển thị một câu hỏi mức câu.
 * [reveal] = hiện đáp án đúng/sai sau khi trả lời (luyện tập); false = chế độ thi.
 * [onAnswer] nhận kết quả đúng/sai (một lần).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SentenceQuestionView(
    q: SQuestion,
    answered: Boolean,
    chosen: Int,
    reveal: Boolean,
    onAnswer: (choice: Int, correct: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val speaker = LocalContainer.current.speaker
    val cs = MaterialTheme.colorScheme
    LaunchedEffect(q) {
        if (q.kind == SKind.LISTEN || q.kind == SKind.LISTEN_FILL) speaker.speak(q.row.zh)
    }
    LaunchedEffect(q.passageId) {
        if (q.kind == SKind.PASSAGE_LISTEN) speaker.speakDialogue(q.passage)
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(q.kind.title, style = MaterialTheme.typography.labelLarge, color = cs.primary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        val showAnswer = answered && reveal
        when (q.kind) {
            SKind.LISTEN, SKind.LISTEN_FILL -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(onClick = { speaker.speak(q.row.zh) }, modifier = Modifier.size(80.dp)) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Nghe lại", modifier = Modifier.size(40.dp))
                    }
                    TextButton(onClick = { speaker.speak(q.row.zh, slow = true) }) { Text("Nghe chậm") }
                }
                if (q.kind == SKind.LISTEN_FILL) {
                    Spacer(Modifier.height(12.dp))
                    Text(q.blanked, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                }
                if (showAnswer) {
                    Spacer(Modifier.height(12.dp))
                    Text(q.row.zh, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    PinyinText(q.row.pinyin, style = MaterialTheme.typography.bodyMedium)
                    if (q.kind == SKind.LISTEN_FILL) Text(q.row.translation, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                }
            }
            SKind.MEANING -> {
                Text(q.row.zh, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp), textAlign = TextAlign.Center)
                if (showAnswer) PinyinText(q.row.pinyin, style = MaterialTheme.typography.bodyMedium)
            }
            SKind.FILL -> {
                Text(q.blanked, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp), textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                if (reveal || answered) Text(q.row.translation, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                if (showAnswer) PinyinText(q.row.pinyin, style = MaterialTheme.typography.bodyMedium)
            }
            SKind.PASSAGE_LISTEN, SKind.PASSAGE_READ -> {
                if (q.kind == SKind.PASSAGE_LISTEN) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalIconButton(onClick = { speaker.speakDialogue(q.passage) }, modifier = Modifier.size(72.dp)) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Nghe lại", modifier = Modifier.size(36.dp))
                        }
                        Text("Nghe lại", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(12.dp))
                }
                if (q.kind == SKind.PASSAGE_READ || showAnswer) {
                    Surface(shape = RoundedCornerShape(14.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            q.row.zh.split(NL).forEach { Text(it, style = MaterialTheme.typography.titleMedium) }
                            if (showAnswer) Text(q.row.translation, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Text(q.prompt, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            }
            SKind.ORDER -> {
                OrderView(q, answered, reveal, onAnswer)
                return@Column
            }
        }
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            q.options.forEachIndexed { i, opt ->
                val target = when {
                    !answered -> Color.Transparent
                    !reveal -> if (i == chosen) cs.primary.copy(alpha = 0.15f) else Color.Transparent
                    i == q.answer -> Color(0xFF2E7D32).copy(alpha = 0.18f)
                    i == chosen -> cs.error.copy(alpha = 0.18f)
                    else -> Color.Transparent
                }
                val bg by animateColorAsState(target, label = "opt")
                OutlinedButton(
                    onClick = { if (!answered) onAnswer(i, i == q.answer) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = bg, contentColor = cs.onSurface),
                ) {
                    val chinese = q.kind == SKind.FILL || q.kind == SKind.LISTEN_FILL
                    Text(
                        opt,
                        style = if (chinese) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderView(q: SQuestion, answered: Boolean, reveal: Boolean, onAnswer: (Int, Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    // Trộn các mảnh một lần cho mỗi câu; picked = chỉ số mảnh đã chọn theo thứ tự.
    val shuffled = remember(q) {
        var s = q.tokens.indices.shuffled()
        var tries = 0
        while (s.map { q.tokens[it] } == q.tokens && tries++ < 10) s = q.tokens.indices.shuffled()
        s
    }
    val picked = remember(q) { mutableStateListOf<Int>() }
    Text(q.row.translation, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    Spacer(Modifier.height(16.dp))
    // Dòng câu trả lời
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
    ) {
        FlowRow(
            Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            picked.forEach { idx ->
                Chip(q.tokens[idx], enabled = !answered, onClick = { picked.remove(idx) })
            }
            if (picked.size == q.tokens.size && q.tail.isNotEmpty()) Text(q.tail, style = MaterialTheme.typography.headlineSmall)
        }
    }
    Spacer(Modifier.height(16.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shuffled.forEach { idx ->
            val used = idx in picked
            Chip(q.tokens[idx], enabled = !answered && !used, faded = used, onClick = { picked.add(idx) })
        }
    }
    Spacer(Modifier.height(20.dp))
    if (!answered) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { picked.clear() }, enabled = picked.isNotEmpty()) { Text("Xếp lại") }
            Button(
                onClick = { onAnswer(0, orderCorrect(q, picked.map { q.tokens[it] })) },
                enabled = picked.size == q.tokens.size,
            ) { Text("Kiểm tra") }
        }
    } else if (reveal) {
        val ok = orderCorrect(q, picked.map { q.tokens[it] })
        Text(
            if (ok) "Chính xác!" else "Chưa đúng. Câu đúng:",
            color = if (ok) Color(0xFF2E7D32) else cs.error, style = MaterialTheme.typography.titleMedium,
        )
        Text(q.row.zh, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        PinyinText(q.row.pinyin, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Chip(text: String, enabled: Boolean, faded: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = if (faded) cs.surfaceContainer else cs.secondaryContainer,
        modifier = Modifier.border(1.dp, if (faded) cs.outlineVariant else Color.Transparent, RoundedCornerShape(10.dp)),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.headlineSmall,
            color = if (faded) Color.Transparent else cs.onSecondaryContainer,
        )
    }
}
