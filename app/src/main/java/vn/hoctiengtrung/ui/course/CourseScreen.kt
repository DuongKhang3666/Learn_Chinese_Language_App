package vn.hoctiengtrung.ui.course

import vn.hoctiengtrung.ui.components.FoldRow
import vn.hoctiengtrung.data.splitRound
import vn.hoctiengtrung.ui.components.Chevron
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.text.font.FontWeight
import vn.hoctiengtrung.ui.components.Ring
import vn.hoctiengtrung.ui.theme.extraColors
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import vn.hoctiengtrung.data.PathItem
import vn.hoctiengtrung.data.grammarFlag
import vn.hoctiengtrung.data.readingFlag
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.IconCircle
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.SectionCard
import java.text.NumberFormat
import java.util.Locale

private val levelDescriptions = mapOf(
    1 to "Nhập môn · chào hỏi, gia đình, giờ giấc, ăn uống, mua sắm",
    2 to "Sơ cấp · trường học, sức khoẻ, đi lại, vui chơi",
    3 to "Sơ cấp · nhà cửa, con người, học hành, công việc, du lịch",
    4 to "Trung cấp · trao đổi đa dạng chủ đề",
    5 to "Trung cấp · đọc báo, phim, diễn đạt quan điểm",
    6 to "Trung cao cấp · thảo luận chuyên sâu",
    7 to "Cao cấp (HSK 7–9) · học thuật, chuyên ngành",
    8 to "Từ thông dụng ngoài đề cương HSK, học thêm nếu thích",
)

/** Một chặng: vài bài từ vựng cùng chủ đề, kèm bài ngữ pháp / bài đọc đứng sau chúng. */
private class PathUnit(val key: String, val no: Int, val title: String, /** Từ HSK 4 các chặng gom thành vòng (HSK 7–9 có 60 chặng). */ val round: String) {
    val items = ArrayList<PathItem>()
}

private fun lessonRange(items: List<PathItem>): String {
    val ls = items.filterIsInstance<PathItem.Vocab>()
    return if (ls.size > 1) "Bài ${ls.first().lesson}–${ls.last().lesson}" else "Bài ${ls.firstOrNull()?.lesson}"
}

private fun unitsOf(items: List<PathItem>): List<PathUnit> {
    val out = ArrayList<PathUnit>()
    items.forEach { p ->
        if (p is PathItem.Vocab && out.lastOrNull()?.no != p.unitNo) {
            val r = splitRound(p.unit)
            out += PathUnit("${p.level}-${p.unitNo}", p.unitNo, r?.second ?: p.unit, r?.first.orEmpty())
        }
        out.lastOrNull()?.items?.add(p)
    }
    return out
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CourseScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    var path by remember { mutableStateOf<List<PathItem>>(emptyList()) }
    var next by remember { mutableStateOf<PathItem?>(null) }
    var learned by remember { mutableStateOf<Map<Pair<Int, Int>, Int>>(emptyMap()) }
    val progress by remember { repo.lessonProgress() }.collectAsState(initial = emptyList())
    val flags by remember { repo.flags() }.collectAsState(initial = emptyMap())
    val done = remember(progress) { progress.map { it.level to it.lesson }.toSet() }
    val flagSet = flags.keys

    // null = theo mục học tiếp; -1 / "" = người dùng đã thu gọn.
    var levelChoice by rememberSaveable { mutableStateOf<Int?>(null) }
    var unitChoice by rememberSaveable { mutableStateOf<String?>(null) }
    var roundChoice by rememberSaveable { mutableStateOf<String?>(null) }
    var scrolled by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val nextRow = remember { BringIntoViewRequester() }

    LaunchedEffect(Unit) { path = repo.path() }
    LaunchedEffect(progress, flags) {
        learned = repo.learnedCounts()
        next = repo.nextItem()
    }
    val byLevel = remember(path) { path.groupBy { it.level }.toSortedMap().mapValues { unitsOf(it.value) } }
    val nextUnit = remember(byLevel, next) { next?.let { n -> byLevel[n.level]?.firstOrNull { n in it.items } } }
    val expanded = levelChoice ?: next?.level ?: 1
    val openUnit = unitChoice ?: nextUnit?.key
    val openRound = roundChoice ?: nextUnit?.takeIf { it.round.isNotEmpty() }?.let { "${next?.level}-${it.round}" }

    // Mở màn hình là thấy ngay chỗ đang học.
    LaunchedEffect(nextUnit) {
        if (scrolled || nextUnit == null) return@LaunchedEffect
        scrolled = true
        listState.scrollToItem(3 + byLevel.keys.indexOf(next?.level ?: 1))
        delay(350)
        runCatching { nextRow.bringIntoView() }
    }

    // Có đủ danh sách rồi mới vẽ, để quay lại từ một bài thì còn đúng chỗ đang xem.
    if (path.isEmpty()) return
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            val words = path.sumOf { if (it is PathItem.Vocab && it.level < 8) it.wordCount else 0 }
            Text("Lộ trình học", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Theo đề cương HSK mới: ${NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi")).format(words)} từ, ${path.count { it is PathItem.Vocab }} bài từ vựng, " +
                    "${path.count { it is PathItem.Grammar }} bài ngữ pháp, ${path.count { it is PathItem.Reading }} bài đọc",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            SectionCard(onClick = { nav.go(Routes.PINYIN) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconCircle(Icons.Filled.RecordVoiceOver, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Nhập môn: Pinyin & thanh điệu", style = MaterialTheme.typography.titleMedium)
                        Text("Thanh mẫu, vận mẫu, 4 thanh, quy tắc biến điệu", style = MaterialTheme.typography.bodySmall)
                    }
                    if (flags.containsKey("pinyin_done")) Icon(Icons.Filled.Check, contentDescription = "Đã học", tint = extraColors.ok)
                }
            }
        }
        item {
            SectionCard(onClick = { nav.go(Routes.TOPICS) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconCircle(Icons.AutoMirrored.Filled.Label, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Từ vựng theo chủ đề", style = MaterialTheme.typography.titleMedium)
                        Text("Xem từ của mọi cấp theo 28 chủ đề: ăn uống, công việc, du lịch…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        items(byLevel.keys.toList(), key = { it }) { level ->
            val units = byLevel[level].orEmpty()
            val all = units.flatMap { it.items }
            val ls = all.filterIsInstance<PathItem.Vocab>()
            val gs = all.filterIsInstance<PathItem.Grammar>()
            val rs = all.filterIsInstance<PathItem.Reading>()
            val open = expanded == level
            SectionCard(padding = PaddingValues(0.dp)) {
                Row(
                    Modifier.fillMaxWidth().clickable { levelChoice = if (open) -1 else level }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val words = ls.sumOf { it.wordCount }
                    val known = ls.sumOf { learned[level to it.lesson] ?: 0 }
                    Ring(known.toFloat() / words.coerceAtLeast(1)) { Text("${known * 100 / words.coerceAtLeast(1)}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(levelName(level), style = MaterialTheme.typography.titleLarge)
                        Text(levelDescriptions[level].orEmpty(), style = MaterialTheme.typography.bodySmall)
                        Text(
                            "$known/$words từ · ${ls.count { (level to it.lesson) in done }}/${ls.size} bài" +
                                (if (gs.isEmpty()) "" else " · ${gs.count { grammarFlag(it.id) in flagSet }}/${gs.size} ngữ pháp") +
                                (if (rs.isEmpty()) "" else " · ${rs.count { readingFlag(it.id) in flagSet }}/${rs.size} bài đọc"),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Chevron(open)
                }
                val unitView: @Composable (PathUnit) -> Unit = { u ->
                    val openU = openUnit == u.key
                    HorizontalDivider()
                    UnitHeader(u, u.items.count { repo.isDone(it, done, flagSet) }, isNext = u === nextUnit, open = openU) {
                        unitChoice = if (openU) "" else u.key
                    }
                    AnimatedVisibility(openU) {
                        Column(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 12.dp)) {
                            u.items.forEachIndexed { i, p ->
                                val isNext = p == next
                                PathRow(
                                    p, repo.isDone(p, done, flagSet), isNext, prevDone = u.items.getOrNull(i - 1)?.let { repo.isDone(it, done, flagSet) },
                                    known = if (p is PathItem.Vocab) learned[p.level to p.lesson] ?: 0 else 0,
                                    modifier = if (isNext) Modifier.bringIntoViewRequester(nextRow) else Modifier,
                                ) { nav.go(Routes.item(p)) }
                            }
                        }
                    }
                }
                AnimatedVisibility(open) {
                    Column {
                        PathLegend()
                        units.groupBy { it.round.ifEmpty { it.key } }.forEach { (name, us) ->
                            if (us[0].round.isEmpty()) unitView(us[0])
                            else {
                                val key = "$level-$name"
                                val items = us.flatMap { it.items }
                                val n = items.count { repo.isDone(it, done, flagSet) }
                                HorizontalDivider()
                                FoldRow(name, "${lessonRange(items)} · ${us.size} chặng · xong $n/${items.size} mục", openRound == key, { roundChoice = if (openRound == key) "" else key }, done = n == items.size) {
                                    Column(Modifier.padding(start = 8.dp)) { us.forEach { unitView(it) } }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Chú thích màu các chấm trên lộ trình. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PathLegend() {
    val cs = MaterialTheme.colorScheme
    FlowRow(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(cs.primary to "Từ vựng", extraColors.gold to "Ngữ pháp", extraColors.plum to "Bài đọc", extraColors.ok to "Đã xong").forEach { (c, t) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(11.dp).clip(CircleShape).background(c))
                Spacer(Modifier.width(6.dp))
                Text(t, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun UnitHeader(u: PathUnit, doneCount: Int, isNext: Boolean, open: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val all = doneCount == u.items.size
    val (bg, fg) = when {
        all -> extraColors.okContainer to extraColors.ok
        isNext -> cs.primary to cs.onPrimary
        else -> cs.surfaceContainerHighest to cs.onSurfaceVariant
    }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) {
            if (all) Icon(Icons.Filled.Check, contentDescription = "Đã xong", tint = fg, modifier = Modifier.size(20.dp))
            else Text("${u.no}", color = fg, style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(u.title.ifEmpty { "Chặng ${u.no}" }, style = MaterialTheme.typography.titleSmall)
            Text("${lessonRange(u.items)} · xong $doneCount/${u.items.size} mục", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        Chevron(open)
    }
}

@Composable
private fun PathRow(p: PathItem, done: Boolean, isNext: Boolean, prevDone: Boolean?, known: Int, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val (dot, dotFg) = when {
        done -> extraColors.ok to extraColors.onOk
        isNext -> cs.primary to cs.onPrimary
        p is PathItem.Grammar -> cs.tertiaryContainer to cs.tertiary
        p is PathItem.Reading -> extraColors.plumContainer to extraColors.plum
        else -> cs.primaryContainer to cs.primary
    }
    val (title, sub) = when (p) {
        is PathItem.Vocab -> p.title.ifEmpty { "Bài ${p.lesson}" } to
            "Bài ${p.lesson} · ${p.wordCount} từ" + if (!done && known > 0) ", đã biết $known" else ""
        is PathItem.Grammar -> p.title to "Ngữ pháp"
        is PathItem.Reading -> p.title to "Bài đọc"
    }
    // Đoạn nối giữa hai bài: đã đi qua thì đổi sang màu ngọc.
    val link = if (prevDone == true) extraColors.ok.copy(alpha = .55f) else cs.surfaceVariant
    if (prevDone != null) Box(
        Modifier.zIndex(1f).padding(start = 28.5.dp).height(4.dp).wrapContentHeight(unbounded = true).size(3.dp, 20.dp).clip(CircleShape).background(link),
    )
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (isNext) cs.primaryContainer else cs.surfaceContainerLowest)
            .clickable(onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(dot), contentAlignment = Alignment.Center) {
            Icon(
                when {
                    done -> Icons.Filled.Check
                    p is PathItem.Grammar -> Icons.Filled.AccountTree
                    p is PathItem.Reading -> Icons.AutoMirrored.Filled.Article
                    else -> Icons.AutoMirrored.Filled.MenuBook
                },
                contentDescription = if (done) "Đã học" else null, tint = dotFg, modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            val fg = if (isNext) cs.onPrimaryContainer else cs.onSurface
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (done) cs.onSurfaceVariant else fg)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = if (isNext) fg else cs.onSurfaceVariant)
        }
        if (isNext) Text(
            "Học tiếp", color = cs.onPrimary, style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(cs.primary).padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
