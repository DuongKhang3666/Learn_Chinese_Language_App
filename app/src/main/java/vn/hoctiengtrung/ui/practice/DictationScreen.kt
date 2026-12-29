package vn.hoctiengtrung.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vn.hoctiengtrung.data.Dictation
import vn.hoctiengtrung.data.dictations
import vn.hoctiengtrung.data.sameSound
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.components.Button
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.OutlinedButton
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.PlayIconButton
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.TokenTray
import vn.hoctiengtrung.ui.components.WordToken

// Nghe chép chính tả. Bản web: screens/Dictation.tsx (giữ 1:1). [mode]: "tiles" = ghép từ, "type" = gõ cả câu.

@Composable
fun DictationRunScreen(nav: Nav, run: SetRun) {
    val typo = MaterialTheme.typography
    DrillScreen<Dictation>(
        nav, run.store, run.title,
        make = { dictations(run.rows()) },
        view = { q, chosen, answer -> DictationView(q, run.mode, chosen >= 0) { answer(0, it) } },
        explain = { q, _ -> Text(q.vi) },
        review = { q ->
            Text(q.zh, style = typo.titleMedium)
            PinyinText(q.pinyin, style = typo.bodyMedium)
            Text(q.vi, style = typo.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        onDone = { correct, total -> run.finish(Math.round(correct * 100f / total)) },
        next = run.next,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DictationView(q: Dictation, mode: String, answered: Boolean, onAnswer: (Boolean) -> Unit) {
    val speaker = LocalContainer.current.speaker
    var picked by remember(q) { mutableStateOf(emptyList<Int>()) }
    var text by remember(q) { mutableStateOf("") }
    LaunchedEffect(q) { if (!answered) speaker.speak(q.zh) }
    val got = if (mode == "tiles") picked.joinToString("") { q.tiles[it] } else text
    val typo = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    fun result() = matchScore(sameSound(q.zh), sameSound(got), emptyMap(), byPinyin = false)

    SectionCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Nghe và viết lại câu", style = typo.labelLarge, color = muted)
            PlayIconButton({ speaker.speak(q.zh) }, size = 84.dp, label = "Nghe câu")
            OutlinedButton(onClick = { speaker.speak(q.zh, slow = true) }) { Text("Nghe chậm") }
        }
    }
    if (answered) {
        SectionCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Câu đúng, chữ đỏ là chữ bạn thiếu hoặc viết khác", style = typo.labelLarge, textAlign = TextAlign.Center)
                val (flags, score) = result()
                ColoredSentence(q.zh, flags)
                PinyinText(q.pinyin, style = typo.bodyLarge.copy(textAlign = TextAlign.Center))
                if (got.isNotBlank() && score < 100 && flags.all { it == M_OK }) {
                    Text("Đủ chữ của câu, nhưng bạn viết thừa chữ khác.", style = typo.bodyMedium, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                }
                Text("Bạn viết: ${got.ifBlank { "chưa viết gì" }}", style = typo.bodyMedium, color = muted, textAlign = TextAlign.Center)
            }
        }
        return
    }
    if (mode == "tiles") {
        TokenTray {
            if (picked.isEmpty()) Text("Chạm các từ bên dưới", style = typo.bodyMedium, color = muted)
            picked.forEach { i -> WordToken(q.tiles[i], onClick = { picked = picked - i }, placed = true) }
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            q.tiles.forEachIndexed { i, t -> WordToken(t, onClick = { if (i !in picked) picked = picked + i }, used = i in picked) }
        }
    } else {
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text("Gõ câu bạn nghe được") }, minLines = 2, textStyle = typo.headlineSmall)
    }
    Button(onClick = { onAnswer(result().second == 100) }, enabled = got.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Kiểm tra") }
}
