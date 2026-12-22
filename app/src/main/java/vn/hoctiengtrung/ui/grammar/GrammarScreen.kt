package vn.hoctiengtrung.ui.grammar

import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import vn.hoctiengtrung.ui.components.WordToken
import vn.hoctiengtrung.ui.components.TokenTray
import vn.hoctiengtrung.ui.components.StudyBar
import vn.hoctiengtrung.ui.components.AnswerSheet
import vn.hoctiengtrung.ui.components.Celebrate
import vn.hoctiengtrung.ui.components.rememberAnswerHaptic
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
import vn.hoctiengtrung.ui.components.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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

    if (practicing && !finished) {
        OrderingPractice(g?.title.orEmpty(), examples, onBack = { practicing = false }) {
            scope.launch {
                g?.let { repo.completeGrammar(it.id) }
                next = repo.nextItem()
                finished = true
            }
        }
        return
    }
    Scaffold(
        topBar = { BackTopBar(g?.let { "Ngữ pháp · ${levelName(it.level)}" } ?: "Ngữ pháp", onBack = { nav.back() }) },
        bottomBar = {
            if (!finished && examples.isNotEmpty()) Button(
                onClick = { practicing = true }, modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(58.dp),
            ) { Text("Luyện tập: sắp xếp câu", style = MaterialTheme.typography.titleMedium) }
        },
    ) { padding ->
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
                        Celebrate()
                        Text("Hoàn thành: ${gr.title}", style = MaterialTheme.typography.titleLarge)
                        SectionCard(container = MaterialTheme.colorScheme.tertiaryContainer) {
                            Text("Ghi nhớ", style = MaterialTheme.typography.labelLarge)
                            Text(gr.pattern, style = MaterialTheme.typography.titleMedium)
                        }
                        next?.let { n ->
                            Button(onClick = { nav.back(); nav.go(Routes.item(n)) }, modifier = Modifier.fillMaxWidth()) {
                                Text(Routes.nextLabel(n), maxLines = 1)
                            }
                        }
                        OutlinedButton(onClick = { finished = false; practicing = false }, modifier = Modifier.fillMaxWidth()) { Text("Xem lại bài") }
                        OutlinedButton(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth()) { Text("Xong") }
                    }
                }
                else -> {
                    TtsWarning()
                    Text(gr.title, style = MaterialTheme.typography.headlineSmall)
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.tertiaryContainer).padding(16.dp),
                    ) {
                        Text(gr.pattern, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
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
                }
            }
        }
    }
}

/** Bài tập: chạm các từ theo đúng thứ tự để tạo thành câu. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderingPractice(title: String, examples: List<GrammarExample>, onBack: () -> Unit, onDone: () -> Unit) {
    BackHandler(onBack = onBack)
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
    val haptic = rememberAnswerHaptic()
    var checked by remember(index) { mutableStateOf<Boolean?>(null) }

    val check = {
        val ok = chosen.joinToString("") { ex.tokens[it] } == ex.tokens.joinToString("")
        checked = ok
        haptic(ok)
        if (!ok) mistakes++
        speaker.speak(ex.zh)
    }
    Scaffold(
        topBar = { StudyBar(title, index + 1, items.size, onBack = onBack) },
        bottomBar = {
            val ok = checked
            if (ok == null) Button(
                onClick = check, enabled = chosen.size == ex.tokens.size,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(58.dp),
            ) { Text("Kiểm tra", style = MaterialTheme.typography.titleMedium) }
            else AnswerSheet(ok, if (index + 1 < items.size) "Câu tiếp" else "Hoàn thành", { index++ }) {
                Text(ex.zh, style = MaterialTheme.typography.titleLarge)
                Text(ex.pinyin, style = MaterialTheme.typography.bodyMedium)
                if (!ok) Text(
                    "Xếp lại câu này", style = MaterialTheme.typography.labelLarge, textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable { chosen.clear(); checked = null }.padding(vertical = 8.dp),
                )
            }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Sắp xếp thành câu đúng", style = MaterialTheme.typography.titleMedium)
            SectionCard { Text(ex.vi, style = MaterialTheme.typography.titleMedium) }
            TokenTray { chosen.forEach { i -> key(i) { WordToken(ex.tokens[i], { chosen.remove(i) }, enabled = checked == null, placed = true) } } }
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pool.forEach { (i, token) ->
                    WordToken(token, { chosen.add(i); speaker.speak(token) }, enabled = checked == null, used = i in chosen)
                }
            }
        }
    }
}
