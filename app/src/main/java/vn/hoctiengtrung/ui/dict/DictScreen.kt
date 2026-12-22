package vn.hoctiengtrung.ui.dict

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import vn.hoctiengtrung.ui.components.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.SearchHit
import vn.hoctiengtrung.data.StudyItem
import vn.hoctiengtrung.data.content.CharEntity
import vn.hoctiengtrung.data.content.DictEntity
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.EmptyState
import vn.hoctiengtrung.ui.components.LevelBadge
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.SectionTitle
import vn.hoctiengtrung.ui.components.SpeakButton
import vn.hoctiengtrung.ui.components.WordDetails

@Composable
fun DictScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        if (query.isBlank()) { results = emptyList(); return@LaunchedEffect }
        delay(250)
        searching = true
        results = repo.search(query)
        searching = false
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text("Tra từ", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(16.dp, 8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text("Chữ Hán, pinyin (nihao) hoặc tiếng Việt") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, contentDescription = "Xoá") }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        if (searching) Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.Center) {
            CircularProgressIndicator(Modifier.width(24.dp))
        }
        if (query.isBlank()) {
            EmptyState(
                "Từ điển Trung – Việt",
                "Hơn 120.000 mục từ, tra được bằng chữ Hán, pinyin hoặc nghĩa tiếng Việt, gõ có dấu hay không dấu đều được. Hoạt động hoàn toàn offline.",
            )
        } else if (results.isEmpty() && !searching) {
            EmptyState("Không tìm thấy", "Thử gõ pinyin không dấu, ví dụ \"xuexi\" cho 学习.")
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(results, key = { it.hanzi + "#" + (it.dictId ?: 0) }) { hit ->
                SearchRow(hit) { nav.go(Routes.word(hit.hanzi)) }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}

@Composable
private fun SearchRow(hit: SearchHit, onClick: () -> Unit) {
    vn.hoctiengtrung.ui.components.ClickableRow(onClick) {
        Text(hit.hanzi, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.width(96.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PinyinText(hit.pinyin, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                hit.level?.let { LevelBadge(it) }
            }
            Text(hit.meaning, style = MaterialTheme.typography.bodySmall, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Chi tiết một từ: nghĩa, ví dụ, từng chữ, thêm vào ôn tập. */
@Composable
fun WordScreen(nav: Nav, hanzi: String) {
    val container = LocalContainer.current
    val repo = container.repository
    val scope = rememberCoroutineScope()
    var item by remember { mutableStateOf<StudyItem?>(null) }
    var dictEntries by remember { mutableStateOf<List<DictEntity>>(emptyList()) }
    var chars by remember { mutableStateOf<List<CharEntity>>(emptyList()) }
    var inReview by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(hanzi) {
        val w = repo.wordBySimplified(hanzi)
        dictEntries = repo.dictExact(hanzi)
        item = if (w != null) repo.item(repo.wordKey(hanzi)) else null
        chars = repo.chars(hanzi)
        inReview = repo.isInReview(repo.wordKey(hanzi))
        loaded = true
    }

    Scaffold(topBar = { BackTopBar(hanzi, onBack = { nav.back() }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!loaded) return@Column
            val it = item
            if (it != null) {
                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { LevelBadge(it.level) }
                    WordDetails(it, Modifier.fillMaxWidth(), onWrite = { t -> nav.go(Routes.writing(t)) })
                }
                if (inReview) {
                    OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Check, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Đã có trong lịch ôn tập")
                    }
                } else {
                    Button(onClick = { scope.launch { repo.addToReview(it.key); inReview = true } }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Thêm vào ôn tập")
                    }
                }
            } else {
                SectionCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(hanzi, style = vn.hoctiengtrung.ui.theme.HanziDisplay)
                        SpeakButton(hanzi)
                    }
                }
                Button(onClick = { nav.go(Routes.addWord(hanzi)) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Thêm vào Từ của tôi")
                }
            }
            if (dictEntries.isNotEmpty()) {
                SectionTitle("Từ điển")
                SectionCard {
                    dictEntries.forEachIndexed { i, d ->
                        if (i > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PinyinText(d.pinyin, style = MaterialTheme.typography.titleMedium)
                            if (d.traditional != d.simplified) Text("  · phồn thể ${d.traditional}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(d.meaningVi.replace("; ", "\n• ").let { s -> "• $s" }, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (chars.size > 1 || (chars.size == 1 && item == null)) {
                SectionTitle("Từng chữ")
            }
            if (chars.isNotEmpty()) {
                chars.forEach { ch ->
                    SectionCard(onClick = { nav.go(Routes.writing(ch.ch)) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(ch.ch, style = MaterialTheme.typography.displaySmall, modifier = Modifier.width(72.dp))
                            Column(Modifier.weight(1f)) {
                                PinyinText(ch.pinyin, style = MaterialTheme.typography.titleSmall)
                                if (ch.hanViet.isNotBlank()) Text("Hán Việt: ${ch.hanViet.uppercase()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                                Text(ch.meaningVi, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                            }
                            Text("Viết ›", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
