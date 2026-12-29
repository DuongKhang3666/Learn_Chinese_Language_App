package vn.hoctiengtrung.ui.quiz

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import vn.hoctiengtrung.data.StudyItem
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.practice.DrillScreen
import vn.hoctiengtrung.ui.practice.SetRun

/** Một bài trắc nghiệm từ vựng; mode = "mix" hoặc tên một dạng trong [QType]. Bản web: VocabRun trong screens/Quiz.tsx. */
@Composable
fun VocabRunScreen(nav: Nav, run: SetRun, items: suspend () -> List<StudyItem>) {
    val repo = LocalContainer.current.repository
    val types = if (run.mode == "mix") QType.entries else listOf(QType.valueOf(run.mode))
    DrillScreen<Question>(
        nav, run.store, run.title,
        make = {
            val words = items()
            val levels = words.map { it.level }.distinct().filter { it > 0 }.ifEmpty { listOf(1) }
            buildQuestions(words, words + levels.flatMap { repo.levelWords(it, 40) }, types)
        },
        view = { q, chosen, answer -> QuestionView(q, chosen, onChoose = { answer(it, it == q.answerIndex) }) },
        explain = { q, ok -> if (!ok) WordLine(q.item) },
        review = { q ->
            Text(q.item.hanzi, style = MaterialTheme.typography.titleLarge)
            PinyinText(q.item.pinyin)
            Text(q.item.meaning, style = MaterialTheme.typography.bodyMedium)
        },
        onDone = { correct, total -> run.finish(Math.round(correct * 100f / total)) },
        next = run.next, silent = true,
    )
}
