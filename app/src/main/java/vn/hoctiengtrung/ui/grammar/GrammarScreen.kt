package vn.hoctiengtrung.ui.grammar

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import vn.hoctiengtrung.data.PathItem
import vn.hoctiengtrung.data.content.GrammarEntity
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.SpeakButton
import vn.hoctiengtrung.ui.components.TtsWarning

/** Câu ví dụ ngữ pháp; [tokens] là các từ để làm bài sắp xếp (không gồm dấu câu cuối). */
data class GrammarExample(val zh: String, val tokens: List<String>, val punct: String, val pinyin: String, val vi: String)

private val PUNCT_ONLY = Regex("^[\\p{P}\\p{S}]+$")

fun parseExamples(json: String): List<GrammarExample> = runCatching {
    val arr = JSONArray(json)
    (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        val parts = o.getString("zh").trim().split(Regex("\\s+"))
        // Dấu câu không đưa vào bài sắp xếp, chỉ các từ.
        val tokens = parts.filterNot { it.matches(PUNCT_ONLY) }
        GrammarExample(parts.joinToString(""), tokens, "", o.optString("py"), o.optString("vi"))
    }
}.getOrDefault(emptyList())

/** Hiển thị văn bản có **in đậm**. */
@Composable
private fun RichText(text: String) {
    val parts = text.split("**")
    Text(
        buildAnnotatedString {
            parts.forEachIndexed { i, p -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(p) } else append(p) }
        },
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
fun GrammarScreen(nav: Nav, id: Int) {
    val repo = LocalContainer.current.repository
    val scope = rememberCoroutineScope()
    var g by remember { mutableStateOf<GrammarEntity?>(null) }
    var examples by remember { mutableStateOf<List<GrammarExample>>(emptyList()) }
    var practicing by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var next by remember { mutableStateOf<PathItem?>(null) }

    LaunchedEffect(id) {
        g = repo.grammar(id)
        examples = g?.let { parseExamples(it.examples) } ?: emptyList()
    }

    Scaffold(topBar = { BackTopBar(g?.let { "Ngữ pháp · ${levelName(it.level)}" } ?: "Ngữ pháp", onBack = { nav.back() }) }) { padding ->
        val gr = g
        if (gr == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                finished -> {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Spacer(Modifier.height(24.dp))
                        Text("🎉", style = MaterialTheme.typography.displayLarge)
                        Text("Hoàn thành: ${gr.title}", style = MaterialTheme.typography.titleLarge)
                        SectionCard(container = MaterialTheme.colorScheme.secondaryContainer) {
                            Text("Ghi nhớ", style = MaterialTheme.typography.labelLarge)
                            Text(gr.pattern, style = MaterialTheme.typography.titleMedium)
                        }
                        next?.let { n ->
                            Button(onClick = { nav.back(); nav.go(Routes.item(n)) }, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    when (n) {
                                        is PathItem.Vocab -> "Tiếp theo: ${levelName(n.level)} · Bài ${n.lesson}"
                                        is PathItem.Grammar -> "Tiếp theo: Ngữ pháp · ${n.title}"
                                    },
                                    maxLines = 1,
                                )
                            }
                        }
                        OutlinedButton(onClick = { finished = false; practicing = false }, modifier = Modifier.fillMaxWidth()) { Text("Xem lại bài") }
                        OutlinedButton(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth()) { Text("Xong") }
                    }
                }
                practicing -> OrderingPractice(examples) {
                    scope.launch {
                        repo.completeGrammar(gr.id)
                        next = repo.nextItem()
                        finished = true
                    }
                }
                else -> {
                    TtsWarning()
                    Text(gr.title, style = MaterialTheme.typography.headlineSmall)
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer).padding(16.dp),
                    ) {
                        Text(gr.pattern, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    gr.body.split("\n").filter { it.isNotBlank() }.forEach { RichText(it.trim()) }
                    Text("Ví dụ", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                    SectionCard {
                        examples.forEachIndexed { i, ex ->
                            if (i > 0) HorizontalDivider(Modifier.padding(vertical = 10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(ex.zh, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp))
                                    PinyinText(ex.pinyin, style = MaterialTheme.typography.bodyMedium)
                                    Text(ex.vi, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                SpeakButton(ex.zh, size = 40.dp)
                            }
                        }
                    }
                    Button(
                        onClick = { practicing = true },
                        enabled = examples.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) { Text("Luyện tập: sắp xếp câu") }
                }
            }
        }
    }
}

/** Bài tập: chạm các từ theo đúng thứ tự để tạo thành câu. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderingPractice(examples: List<GrammarExample>, onDone: () -> Unit) {
    val speaker = LocalContainer.current.speaker
    // Chỉ dùng câu có từ 3 phần trở lên cho bài sắp xếp.
    val items = remember(examples) { examples.filter { it.tokens.size >= 3 }.ifEmpty { examples } }
    var index by remember { mutableIntStateOf(0) }
    var mistakes by remember { mutableIntStateOf(0) }
    val ex = items.getOrNull(index) ?: run { LaunchedEffect(Unit) { onDone() }; return }
    val pool = remember(index) {
        var s = ex.tokens.withIndex().shuffled()
        var tries = 0
        while (s.map { it.index } == ex.tokens.indices.toList() && tries++ < 5 && ex.tokens.size > 1) s = ex.tokens.withIndex().shuffled()
        s
    }
    val chosen = remember(index) { mutableStateListOf<Int>() }
    var checked by remember(index) { mutableStateOf<Boolean?>(null) }

    LinearProgressIndicator(progress = { (index + 1f) / items.size }, modifier = Modifier.fillMaxWidth())
    Text("Câu ${index + 1}/${items.size} · Sắp xếp thành câu đúng", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    SectionCard {
        Text(ex.vi, style = MaterialTheme.typography.titleMedium)
    }
    // Câu đang ghép
    Box(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            chosen.forEach { i ->
                val token = ex.tokens[i]
                OutlinedButton(onClick = { if (checked == null) chosen.remove(i) }) { Text(token, style = MaterialTheme.typography.titleLarge) }
            }
        }
    }
    // Các từ còn lại
    FlowRow(
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        pool.forEach { (i, token) ->
            if (i !in chosen) {
                Button(onClick = { if (checked == null) { chosen.add(i); speaker.speak(token) } }) {
                    Text(token, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
    when (checked) {
        null -> Button(
            onClick = {
                val built = chosen.joinToString("") { ex.tokens[it] }
                val ok = built == ex.tokens.joinToString("")
                checked = ok
                if (!ok) mistakes++
                speaker.speak(ex.zh)
            },
            enabled = chosen.size == ex.tokens.size,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Kiểm tra") }
        else -> {
            SectionCard(container = if (checked == true) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer) {
                Text(if (checked == true) "Chính xác! 👍" else "Chưa đúng. Câu đúng là:", style = MaterialTheme.typography.titleSmall)
                Text(ex.zh, style = MaterialTheme.typography.titleLarge)
                PinyinText(ex.pinyin, style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (checked == false) TextButton(onClick = { chosen.clear(); checked = null }) { Text("Thử lại") }
                Button(onClick = { index++ }, modifier = Modifier.weight(1f)) {
                    Text(if (index + 1 < items.size) "Câu tiếp" else "Hoàn thành")
                }
            }
        }
    }
}
