package vn.hoctiengtrung.ui.reading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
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
import vn.hoctiengtrung.data.readingGroups
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.FoldGroup
import vn.hoctiengtrung.ui.components.FoldItem
import vn.hoctiengtrung.ui.components.LevelChips
import vn.hoctiengtrung.ui.components.LevelProgressCard
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.Pic
import vn.hoctiengtrung.ui.components.foldGroups
import vn.hoctiengtrung.ui.components.rememberFold
import vn.hoctiengtrung.ui.components.rememberLevel

/** Bài đọc: chọn cấp HSK, rồi mở từng thể loại. Bản web: ReadingList trong screens/Reading.tsx (giữ 1:1). */
@Composable
fun ReadingListScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    var all by remember { mutableStateOf<List<ReadingEntity>>(emptyList()) }
    val flags by remember { repo.flags() }.collectAsState(initial = null)
    LaunchedEffect(Unit) { all = repo.readingsAll() }
    val pick = rememberLevel()
    val level = pick.level
    val rows = remember(all, level) { all.filter { it.level == level } }
    val f = flags
    fun isRead(r: ReadingEntity) = f != null && readingFlag(r.id) in f
    val next = if (f == null) null else rows.firstOrNull { !isRead(it) }
    val open = rememberFold(level, if (rows.isEmpty() || f == null) null else next?.kind ?: "-")
    val groups = readingGroups(rows).map { (k, rs) ->
        FoldGroup(k.code, k.label, { Pic(k.icon, 40.dp) }, rs.size, rs.count(::isRead), rs.map { r ->
            FoldItem(readingFlag(r.id), r.titleZh, "${r.title}, sau bài ${r.afterLesson}", isRead(r), "Đã đọc") { nav.go(Routes.reading(r.id)) }
        })
    }
    Scaffold(topBar = { BackTopBar("Bài đọc", onBack = { nav.back() }) }) { padding ->
        if (rows.isEmpty() || f == null) return@Scaffold
        val done = rows.count(::isRead)
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { LevelChips(level) { pick.pick(it) } }
            item {
                LevelProgressCard("${levelName(level)}: đã đọc $done/${rows.size} bài", "Mỗi bài chỉ dùng từ đã học đến vị trí đó trên lộ trình.", done, rows.size, next?.let { "Đọc tiếp: ${it.title}" }) {
                    next?.let { nav.go(Routes.reading(it.id)) }
                }
            }
            foldGroups(level, groups, open)
        }
    }
}
