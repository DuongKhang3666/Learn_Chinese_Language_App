package vn.hoctiengtrung.ui.dict

import vn.hoctiengtrung.ui.components.Pic
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import vn.hoctiengtrung.ui.theme.extraColors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import vn.hoctiengtrung.ui.components.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import vn.hoctiengtrung.data.TopicStat
import vn.hoctiengtrung.data.content.WordEntity
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard

// Bản web: web/src/screens/Topics.tsx (giữ 1:1).

/** Hình nhận diện theo id chủ đề (giống web TOPIC_ICONS). */
private val TOPIC_ICONS = "👶 🩺 😊 🎭 🏠 🍜 👕 ✈️ 🌳 🎓 💼 💰 🔬 📰 🎨 ⚽ 🏙️ ⚖️ 💬 💡 🏃 📈 📏 ⏰ 🧭 🔗 📦 🀄".split(' ')

/** Danh sách chủ đề: số từ và số từ đã học. */
@Composable
fun TopicListScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    var topics by remember { mutableStateOf<List<TopicStat>>(emptyList()) }
    LaunchedEffect(Unit) { topics = repo.topics() }
    Scaffold(topBar = { BackTopBar("Từ vựng theo chủ đề", onBack = { nav.back() }) }) { padding ->
        LazyVerticalGrid(
            GridCells.Adaptive(160.dp), Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (topics.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Toàn bộ từ của mọi cấp HSK chia theo ${topics.size} chủ đề. Chọn một chủ đề để xem từ của từng cấp.", style = MaterialTheme.typography.bodyLarge)
            }
            items(topics, key = { it.id }) { t ->
                SectionCard(onClick = { nav.go(Routes.topic(t.id)) }, padding = PaddingValues(14.dp)) {
                    Pic(TOPIC_ICONS.getOrNull(t.id - 1) ?: "📘", 44.dp)
                    Text(t.name, style = MaterialTheme.typography.titleSmall, minLines = 2, modifier = Modifier.padding(top = 4.dp))
                    Text("${t.learned}/${t.total} từ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LinearProgressIndicator({ if (t.total == 0) 0f else t.learned.toFloat() / t.total }, Modifier.fillMaxWidth().padding(top = 6.dp))
                }
            }
        }
    }
}

/** Từ của một chủ đề, lọc theo cấp. */
@Composable
fun TopicScreen(nav: Nav, id: Int) {
    val repo = LocalContainer.current.repository
    var name by remember { mutableStateOf("") }
    var words by remember { mutableStateOf<List<WordEntity>>(emptyList()) }
    var learned by remember { mutableStateOf<Set<String>>(emptySet()) }
    var level by rememberSaveable { mutableIntStateOf(0) }
    var hide by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(id) {
        name = repo.topics().firstOrNull { it.id == id }?.name ?: "Chủ đề"
        learned = repo.learnedWordKeys()
        words = repo.topicWords(id)
        if (level == 0) level = words.minOfOrNull { it.level } ?: 1
    }
    fun isLearned(w: WordEntity) = repo.wordKey(w.simplified) in learned
    val all = remember(words, level) { words.filter { it.level == level } }
    val shown = if (hide) all.filterNot(::isLearned) else all
    Scaffold(topBar = { BackTopBar(name, onBack = { nav.back() }) }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    words.map { it.level }.distinct().sorted().forEach { l -> FilterChip(selected = level == l, onClick = { level = l }, label = { Text(levelName(l)) }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${all.size} từ, đã học ${all.count(::isLearned)}", modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilterChip(selected = hide, onClick = { hide = !hide }, label = { Text("Ẩn từ đã học") })
                }
                if (words.isNotEmpty() && shown.isEmpty()) Text("Bạn đã học hết từ của chủ đề này ở cấp ${levelName(level)}.", modifier = Modifier.padding(vertical = 16.dp))
            }
            items(shown, key = { it.id }) { w ->
                Row(Modifier.fillMaxWidth().clickable { nav.go(Routes.word(w.simplified)) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(w.simplified, style = MaterialTheme.typography.titleLarge, modifier = Modifier.widthIn(min = 84.dp).padding(end = 12.dp))
                    Column(Modifier.weight(1f)) {
                        PinyinText(w.pinyin)
                        Text(w.meaningVi, style = MaterialTheme.typography.bodySmall)
                    }
                    if (isLearned(w)) Icon(Icons.Filled.Check, contentDescription = "Đã học", tint = extraColors.ok)
                }
                HorizontalDivider()
            }
        }
    }
}
