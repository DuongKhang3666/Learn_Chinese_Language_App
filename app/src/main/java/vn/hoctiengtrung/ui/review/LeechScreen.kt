package vn.hoctiengtrung.ui.review

import vn.hoctiengtrung.ui.components.rowMotion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.Repository
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.LevelChips
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard

/** Từ hay quên: quên từ [Repository.LEECH_LAPSES] lần trở lên, cùng các thẻ đang tạm ẩn. */
@Composable
fun LeechScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    val list by remember { repo.leeches() }.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val levels = list.orEmpty().map { it.second.level }.distinct().sorted()
    var pick by rememberSaveable { mutableIntStateOf(0) }
    // Chỉ lọc theo cấp khi có từ của nhiều cấp.
    val level = if (pick in levels) pick else 0

    Scaffold(topBar = { BackTopBar("Từ hay quên", onBack = { nav.back() }) }) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    "Những từ bạn đã quên từ ${Repository.LEECH_LAPSES} lần trở lên. Mẹo: xem nghĩa từng chữ và âm Hán Việt, " +
                        "đọc to câu ví dụ, tự đặt một câu với từ, hoặc luyện viết. Từ quá khó có thể tạm ẩn khỏi lịch ôn.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val l = list
            if (l != null && l.isEmpty()) item {
                Text("Chưa có từ nào hay quên.", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
            }
            if (levels.size > 1) item { LevelChips(level, listOf(0) + levels) { pick = it } }
            items(l.orEmpty().filter { level == 0 || it.second.level == level }, key = { it.first.key }) { (card, item) ->
                SectionCard(rowMotion(), onClick = { nav.go(Routes.word(item.hanzi)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.hanzi, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.width(96.dp))
                        Column(Modifier.weight(1f)) {
                            PinyinText(item.pinyin, style = MaterialTheme.typography.bodyLarge)
                            Text(item.meaning, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                            Text(
                                (if (card.suspended) "Đang tạm ẩn · " else "") + "Quên ${card.lapses} lần",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (card.suspended) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { scope.launch { repo.setSuspended(card.key, !card.suspended) } }) {
                            Text(if (card.suspended) "Bỏ ẩn" else "Tạm ẩn")
                        }
                        OutlinedButton(onClick = { scope.launch { repo.reviewNow(card.key) } }) { Text("Ôn ngay") }
                    }
                }
            }
        }
    }
}
