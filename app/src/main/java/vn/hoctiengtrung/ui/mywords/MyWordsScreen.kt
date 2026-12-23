package vn.hoctiengtrung.ui.mywords

import vn.hoctiengtrung.ui.components.Reveal
import vn.hoctiengtrung.ui.components.rowMotion
import vn.hoctiengtrung.ui.theme.extraColors
import vn.hoctiengtrung.reminder.levelName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import vn.hoctiengtrung.ui.components.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import vn.hoctiengtrung.data.user.CustomWordEntity
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.ClickableRow
import vn.hoctiengtrung.ui.components.EmptyState
import vn.hoctiengtrung.ui.components.LevelBadge
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.SpeakButton

@Composable
fun MyWordsScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    val words by remember { repo.customWords() }.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    var toDelete by remember { mutableStateOf<CustomWordEntity?>(null) }

    Scaffold(
        topBar = { BackTopBar("Từ của tôi", onBack = { nav.back() }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nav.go(Routes.addWord()) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Thêm từ") },
            )
        },
    ) { padding ->
        val list = words ?: return@Scaffold
        if (list.isEmpty()) {
            Column(Modifier.padding(padding)) {
                EmptyState(
                    "Chưa có từ nào",
                    "Gặp từ mới khi xem phim, đọc truyện hay đi du lịch? Thêm vào đây, app sẽ đưa vào lịch ôn tập cho bạn.",
                )
            }
        }
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            items(list, key = { it.id }) { w ->
                Column(rowMotion()) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(w.simplified, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.width(96.dp))
                    Column(Modifier.weight(1f)) {
                        PinyinText(w.pinyin, style = MaterialTheme.typography.bodyLarge)
                        Text(w.meaning, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                        if (w.note.isNotBlank()) Text(w.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    }
                    SpeakButton(w.simplified, size = 36.dp)
                    IconButton(onClick = { toDelete = w }) { Icon(Icons.Filled.Delete, contentDescription = "Xoá") }
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }

    toDelete?.let { w ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Xoá \"${w.simplified}\"?") },
            text = { Text("Từ này và lịch ôn của nó sẽ bị xoá.") },
            confirmButton = { TextButton(onClick = { scope.launch { repo.deleteCustom(w.id) }; toDelete = null }) { Text("Xoá") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Huỷ") } },
        )
    }
}

@Composable
fun AddWordScreen(nav: Nav, initial: String) {
    val repo = LocalContainer.current.repository
    val scope = rememberCoroutineScope()
    var hanzi by rememberSaveable { mutableStateOf(initial) }
    var pinyin by rememberSaveable { mutableStateOf("") }
    var meaning by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var addReview by rememberSaveable { mutableStateOf(true) }
    var suggestion by remember { mutableStateOf<SearchHit?>(null) }
    var suggestions by remember { mutableStateOf<List<SearchHit>>(emptyList()) }

    LaunchedEffect(hanzi) {
        delay(300)
        suggestion = repo.suggest(hanzi)
        suggestions = if (hanzi.isNotBlank()) repo.search(hanzi).take(5) else emptyList()
        suggestion?.let { s ->
            if (pinyin.isBlank()) pinyin = s.pinyin
            if (meaning.isBlank()) meaning = s.meaning
        }
    }

    Scaffold(topBar = { BackTopBar("Thêm từ mới", onBack = { nav.back() }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Nhập chữ Hán (có thể dùng bàn phím viết tay hoặc pinyin của Gboard). App tự điền pinyin và nghĩa từ từ điển — bạn có thể sửa lại.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(hanzi, { hanzi = it }, label = { Text("Chữ Hán / pinyin / nghĩa *") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
            Reveal(suggestions.takeIf { it.isNotEmpty() && suggestion?.hanzi != hanzi.trim() }) { list ->
                SectionCard {
                    Text("Có phải bạn muốn tìm?", style = MaterialTheme.typography.labelLarge)
                    list.forEach { s ->
                        ClickableRow(onClick = { hanzi = s.hanzi; pinyin = s.pinyin; meaning = s.meaning }) {
                            Text(s.hanzi, style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(80.dp))
                            Column(Modifier.weight(1f)) {
                                PinyinText(s.pinyin, style = MaterialTheme.typography.bodyMedium)
                                Text(s.meaning, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                            s.level?.let { LevelBadge(it) }
                        }
                    }
                }
            }
            OutlinedTextField(pinyin, { pinyin = it }, label = { Text("Pinyin") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
            OutlinedTextField(meaning, { meaning = it }, label = { Text("Nghĩa *") }, modifier = Modifier.fillMaxWidth(), minLines = 2, shape = RoundedCornerShape(14.dp))
            OutlinedTextField(note, { note = it }, label = { Text("Ghi chú (gặp ở đâu, câu ví dụ…)") }, modifier = Modifier.fillMaxWidth(), minLines = 2, shape = RoundedCornerShape(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(addReview, { addReview = it })
                Text("Thêm vào lịch ôn tập")
            }
            Spacer(Modifier.height(4.dp))
            val hit = suggestion
            if (hit?.level != null && hit.hanzi == hanzi.trim()) {
                Text(
                    "Từ này có trong giáo trình ${levelName(hit.level)} — bạn có thể thêm thẳng vào ôn tập (kèm ví dụ, nét viết).",
                    style = MaterialTheme.typography.bodySmall, color = extraColors.ok,
                )
                Button(onClick = { scope.launch { repo.addToReview(repo.wordKey(hit.hanzi)); nav.back() } }, modifier = Modifier.fillMaxWidth()) {
                    Text("Thêm từ giáo trình vào ôn tập")
                }
            }
            Button(
                onClick = { scope.launch { repo.addCustom(hanzi, pinyin, meaning, note, addReview); nav.back() } },
                enabled = hanzi.isNotBlank() && meaning.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Lưu vào Từ của tôi") }
        }
    }
}
