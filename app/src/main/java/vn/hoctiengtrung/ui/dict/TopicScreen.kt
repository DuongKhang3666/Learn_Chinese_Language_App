package vn.hoctiengtrung.ui.dict

import vn.hoctiengtrung.ui.components.FoldCard
import vn.hoctiengtrung.ui.components.rememberFolds
import vn.hoctiengtrung.data.topicFamily
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.LazyColumn
import vn.hoctiengtrung.ui.components.Pic
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import vn.hoctiengtrung.ui.components.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import vn.hoctiengtrung.data.TopicStat
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.ALL_LEVELS
import vn.hoctiengtrung.ui.components.LevelChips
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.SectionCard

// Bản web: web/src/screens/Topics.tsx (giữ 1:1).

/** Hình nhận diện theo id chủ đề (giống web TOPIC_ICONS). */
private val TOPIC_ICONS = "👶 🩺 😊 🎭 🏠 🍜 👕 ✈️ 🌳 🎓 💼 💰 🔬 📰 🎨 ⚽ 🏙️ ⚖️ 💬 💡 🏃 📈 📏 ⏰ 🧭 🔗 📦 🀄".split(' ')
internal fun topicIcon(id: Int) = TOPIC_ICONS.getOrNull(id - 1) ?: "📘"

/** Danh sách chủ đề: số từ và số từ đã học. */
@Composable
fun TopicListScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    var topics by remember { mutableStateOf<List<TopicStat>>(emptyList()) }
    // Mở đầu bằng mọi cấp; mục này để tra từ nên không theo cấp đang luyện.
    var level by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(level) { topics = repo.topics(level) }
    Scaffold(topBar = { BackTopBar("Từ vựng theo chủ đề", onBack = { nav.back() }) }) { padding ->
        if (topics.isEmpty()) return@Scaffold
        val folds = rememberFolds { listOf(topicFamily(1)) }
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text("Chọn cấp HSK rồi chọn chủ đề để xem các từ của chủ đề đó.", style = MaterialTheme.typography.bodyLarge) }
            item { LevelChips(level, listOf(0) + ALL_LEVELS) { level = it } }
            items(topics.groupBy { topicFamily(it.id) }.toList(), key = { it.first }) { (name, ts) ->
                FoldCard(name, ts.joinToString("; ") { it.name }, name in folds, { folds.toggle(name) }, pad = true, mark = { Pic(topicIcon(ts[0].id), 40.dp) }) {
                    BoxWithConstraints {
                        val cols = (maxWidth / 150.dp).toInt().coerceIn(2, 4)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ts.chunked(cols).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    row.forEach { t -> TopicTile(t, Modifier.weight(1f)) { nav.go(Routes.topic(t.id, level)) } }
                                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopicTile(t: TopicStat, modifier: Modifier, onClick: () -> Unit) {
    SectionCard(modifier, onClick, MaterialTheme.colorScheme.surfaceContainerLow, PaddingValues(14.dp)) {
        Pic(topicIcon(t.id), 44.dp)
        Text(t.name, style = MaterialTheme.typography.titleSmall, minLines = 2, modifier = Modifier.padding(top = 4.dp))
        Text("${t.learned}/${t.total} từ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LinearProgressIndicator({ if (t.total == 0) 0f else t.learned.toFloat() / t.total }, Modifier.fillMaxWidth().padding(top = 6.dp))
    }
}
