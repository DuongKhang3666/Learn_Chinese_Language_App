package vn.hoctiengtrung.ui.quiz

import vn.hoctiengtrung.ui.components.PlayIconButton
import vn.hoctiengtrung.ui.components.HanziTiles
import vn.hoctiengtrung.ui.components.AnswerOption
import vn.hoctiengtrung.ui.theme.extraColors
import vn.hoctiengtrung.ui.components.rememberAnswerHaptic
import vn.hoctiengtrung.ui.components.answerMotion
import vn.hoctiengtrung.ui.components.AnswerMark
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import vn.hoctiengtrung.data.StudyItem
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.theme.HanziDisplay

enum class QType(val title: String) {
    HANZI_TO_MEANING("Chọn nghĩa đúng"),
    MEANING_TO_HANZI("Chọn chữ Hán đúng"),
    LISTEN_TO_HANZI("Nghe và chọn chữ Hán"),
    HANZI_TO_PINYIN("Chọn cách đọc đúng"),
}

data class Question(val item: StudyItem, val type: QType, val options: List<StudyItem>) {
    val answerIndex get() = options.indexOfFirst { it.key == item.key }
}

/** Rút gọn nghĩa để làm đáp án: lấy 1–2 nghĩa đầu. */
fun shortMeaning(m: String): String =
    m.split(';').map { it.trim() }.filter { it.isNotEmpty() }.take(2).joinToString("; ").let {
        if (it.length > 60) it.take(57) + "…" else it
    }

fun buildQuestions(
    targets: List<StudyItem>,
    pool: List<StudyItem>,
    types: List<QType> = QType.entries,
    seed: Long = System.nanoTime(),
): List<Question> {
    val rnd = kotlin.random.Random(seed)
    return targets.mapIndexed { i, item ->
        buildQuestion(item, types[(i + rnd.nextInt(types.size)) % types.size], pool, rnd)
    }
}

/**
 * Một câu hỏi. Đáp án nhiễu ưu tiên từ có cùng số chữ (khó đoán hơn); câu chọn cách đọc dùng
 * cùng âm khác thanh để luyện thanh điệu.
 */
fun buildQuestion(item: StudyItem, type: QType, pool: List<StudyItem>, rnd: kotlin.random.Random = kotlin.random.Random): Question {
    if (type == QType.HANZI_TO_PINYIN) {
        val variants = toneVariants(item.pinyin, item.hanzi).shuffled(rnd).take(3)
        if (variants.size == 3) {
            val fakes = variants.mapIndexed { k, p -> item.copy(key = "tone:$k", pinyin = p) }
            return Question(item, type, (fakes + item).shuffled(rnd))
        }
    }
    val others = pool.filter {
        it.hanzi != item.hanzi && shortMeaning(it.meaning) != shortMeaning(item.meaning) && it.pinyin != item.pinyin
    }.distinctBy { it.hanzi }.shuffled(rnd).sortedBy { kotlin.math.abs(it.hanzi.length - item.hanzi.length) }.take(3)
    return Question(item, type, (others + item).shuffled(rnd))
}

/** Một dòng "chữ, pinyin, nghĩa" trong bảng báo sai. */
@Composable
fun WordLine(item: StudyItem) = Text("${item.hanzi} ${item.pinyin}: ${shortMeaning(item.meaning)}", style = MaterialTheme.typography.bodyLarge)

/** Hiển thị một câu hỏi trắc nghiệm. [chosen] = -1 khi chưa chọn. */
@Composable
fun QuestionView(q: Question, chosen: Int, onChoose: (Int) -> Unit, modifier: Modifier = Modifier) {
    val speaker = LocalContainer.current.speaker
    LaunchedEffect(q) {
        if (q.type == QType.LISTEN_TO_HANZI) speaker.speak(q.item.hanzi)
    }
    val haptic = rememberAnswerHaptic()
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(q.type.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
        when (q.type) {
            QType.HANZI_TO_MEANING, QType.HANZI_TO_PINYIN -> {
                HanziTiles(q.item.hanzi)
                if (q.type == QType.HANZI_TO_MEANING && chosen >= 0) PinyinText(q.item.pinyin)
            }
            QType.MEANING_TO_HANZI -> Text(
                shortMeaning(q.item.meaning), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
            )
            QType.LISTEN_TO_HANZI -> PlayIconButton({ speaker.speak(q.item.hanzi) }, size = 96.dp, label = "Nghe lại")
        }
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            q.options.forEachIndexed { i, opt ->
                AnswerOption(
                    mark = when {
                        chosen < 0 -> AnswerMark.NONE
                        i == q.answerIndex -> AnswerMark.CORRECT
                        i == chosen -> AnswerMark.WRONG
                        else -> AnswerMark.NONE
                    },
                    dim = chosen >= 0 && i != q.answerIndex && i != chosen, enabled = chosen < 0,
                    onClick = { haptic(i == q.answerIndex); onChoose(i) },
                ) {
                    when (q.type) {
                        QType.HANZI_TO_MEANING -> Text(shortMeaning(opt.meaning), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        QType.HANZI_TO_PINYIN -> PinyinText(opt.pinyin, colored = false)
                        else -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(opt.hanzi, style = MaterialTheme.typography.headlineSmall)
                            if (chosen >= 0) PinyinText(opt.pinyin, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
