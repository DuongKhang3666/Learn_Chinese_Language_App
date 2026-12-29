package vn.hoctiengtrung.ui.grammar

import vn.hoctiengtrung.ui.components.rememberFolds
import vn.hoctiengtrung.data.splitRound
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
import vn.hoctiengtrung.data.content.GrammarEntity
import vn.hoctiengtrung.data.content.LessonInfo
import vn.hoctiengtrung.data.grammarFlag
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.FoldGroup
import vn.hoctiengtrung.ui.components.FoldItem
import vn.hoctiengtrung.ui.components.LevelChips
import vn.hoctiengtrung.ui.components.LevelProgressCard
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.MarkBox
import vn.hoctiengtrung.ui.components.foldGroups
import vn.hoctiengtrung.ui.components.rememberFold
import vn.hoctiengtrung.ui.components.rememberLevel

/** Mục lục ngữ pháp: cấp HSK → chặng trên lộ trình. Bản web: GrammarList trong screens/Grammar.tsx (giữ 1:1). */
@Composable
fun GrammarListScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    var all by remember { mutableStateOf<Pair<List<GrammarEntity>, List<LessonInfo>>?>(null) }
    val flags by remember { repo.flags() }.collectAsState(initial = null)
    LaunchedEffect(Unit) { all = repo.grammarAll() to repo.lessons() }
    val pick = rememberLevel()
    val level = pick.level
    val rows = remember(all, level) { all?.first.orEmpty().filter { it.level == level } }
    val units = remember(rows) {
        val at = all?.second.orEmpty().filter { it.level == level }.associateBy { it.lesson }
        rows.groupBy { g -> (at[g.afterLesson] ?: at.getValue(1)).let { it.unitNo to it.unit } }.toList()
    }
    val f = flags
    fun isDone(g: GrammarEntity) = f != null && grammarFlag(g.id) in f
    val next = if (f == null) null else rows.firstOrNull { !isDone(it) }
    val open = rememberFold(level, if (rows.isEmpty() || f == null) null else units.firstOrNull { next in it.second }?.first?.first?.toString() ?: "-")
    val groups = units.map { (u, gs) ->
        FoldGroup(u.first.toString(), splitRound(u.second)?.second ?: u.second, { MarkBox(u.first.toString()) }, gs.size, gs.count(::isDone), gs.map { g ->
            FoldItem("g:${g.id}", g.title, g.pattern, isDone(g), "Đã học") { nav.go(Routes.grammar(g.id)) }
        }, splitRound(u.second)?.first)
    }
    Scaffold(topBar = { BackTopBar("Ngữ pháp", onBack = { nav.back() }) }) { padding ->
        if (rows.isEmpty() || f == null) return@Scaffold
        val done = rows.count(::isDone)
        val families = rememberFolds(level) { listOfNotNull(units.firstOrNull { next in it.second }?.first?.second?.let(::splitRound)?.first) }
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { LevelChips(level) { pick.pick(it) } }
            item {
                LevelProgressCard("${levelName(level)}: đã học $done/${rows.size} bài", "", done, rows.size, next?.let { "Học tiếp: ${it.title}" }) {
                    next?.let { nav.go(Routes.grammar(it.id)) }
                }
            }
            foldGroups(level, groups, open, families)
        }
    }
}
