package vn.hoctiengtrung.ui.reading

import vn.hoctiengtrung.ui.theme.extraColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import vn.hoctiengtrung.data.content.ReadingEntity
import vn.hoctiengtrung.data.readingFlag
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.ClickableRow
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.SectionCard

/** Danh sách mọi bài đọc, chia theo cấp HSK. */
@Composable
fun ReadingListScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    var list by remember { mutableStateOf<List<ReadingEntity>>(emptyList()) }
    val flags by remember { repo.flags() }.collectAsState(initial = emptyMap())
    LaunchedEffect(Unit) { list = repo.readingsAll() }
    val byLevel = remember(list) { list.groupBy { it.level } }

    Scaffold(topBar = { BackTopBar("Bài đọc", onBack = { nav.back() }) }) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val done = list.count { readingFlag(it.id) in flags }
                Text(
                    "Đã đọc $done/${list.size} bài. Mỗi bài chỉ dùng từ đã học đến vị trí đó trên lộ trình, kèm câu hỏi đọc hiểu.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(byLevel.keys.sorted(), key = { it }) { level ->
                val rs = byLevel[level].orEmpty()
                SectionCard(padding = PaddingValues(vertical = 8.dp)) {
                    Text(
                        "${levelName(level)} · ${rs.count { readingFlag(it.id) in flags }}/${rs.size}",
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    rs.forEachIndexed { i, r ->
                        if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        ClickableRow(onClick = { nav.go(Routes.reading(r.id)) }) {
                            Column(Modifier.weight(1f)) {
                                Text(r.titleZh, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${r.title} · sau bài ${r.afterLesson}",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (readingFlag(r.id) in flags) {
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Đã đọc", tint = extraColors.ok)
                            }
                        }
                    }
                }
            }
        }
    }
}
