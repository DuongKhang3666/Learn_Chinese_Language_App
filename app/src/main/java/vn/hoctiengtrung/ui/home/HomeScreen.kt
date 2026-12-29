package vn.hoctiengtrung.ui.home

import kotlin.math.roundToInt
import vn.hoctiengtrung.ui.components.pop
import vn.hoctiengtrung.ui.components.rememberJust
import vn.hoctiengtrung.ui.components.rememberSeen
import androidx.compose.foundation.layout.systemBarsPadding
import vn.hoctiengtrung.data.user.DayCount
import androidx.compose.runtime.SideEffect
import java.time.LocalDate
import vn.hoctiengtrung.ui.theme.extraColors
import vn.hoctiengtrung.data.Repository
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import vn.hoctiengtrung.ui.components.Zi
import vn.hoctiengtrung.ui.components.SectionTitle
import vn.hoctiengtrung.ui.components.Ring
import vn.hoctiengtrung.ui.components.PressSurface
import vn.hoctiengtrung.ui.components.IconCircle
import vn.hoctiengtrung.data.XpInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Style
import vn.hoctiengtrung.ui.components.Button
import vn.hoctiengtrung.ui.components.FilledTonalButton
import androidx.compose.material3.Icon
import vn.hoctiengtrung.ui.components.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.PathItem
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.LocalSettings
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.TtsWarning
import java.time.LocalTime

@Composable
fun HomeScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    val settings = LocalSettings.current
    val dueFlow = remember { repo.dueCount() }
    val due by dueFlow.collectAsState(initial = Last.due)
    val streak by remember { repo.streak() }.collectAsState(initial = Last.streak)
    val reviewsToday by remember { repo.reviewsToday() }.collectAsState(initial = Last.reviewsToday)
    val newToday by remember { repo.newToday() }.collectAsState(initial = Last.newToday)
    val flags by remember { repo.flags() }.collectAsState(initial = Last.flags)
    val progress by remember { repo.lessonProgress() }.collectAsState(initial = emptyList())
    var next by remember { mutableStateOf(Last.next) }
    LaunchedEffect(progress, flags) { next = nextInfo(repo) }
    SideEffect { Last.due = due; Last.streak = streak; Last.reviewsToday = reviewsToday; Last.newToday = newToday; Last.flags = flags; Last.next = next }

    val greeting = when (LocalTime.now().hour) {
        in 4..10 -> "Chào buổi sáng"
        in 11..13 -> "Chào buổi trưa"
        in 14..17 -> "Chào buổi chiều"
        else -> "Chào buổi tối"
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(greeting, style = MaterialTheme.typography.headlineSmall)
                Text("加油！Jiāyóu! Cố lên!", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val cs = MaterialTheme.colorScheme
            Row(
                Modifier.clip(CircleShape).background(cs.tertiaryContainer).clickable { nav.go(Routes.STATS) }.padding(horizontal = 14.dp, vertical = 9.dp)
                    .clearAndSetSemantics { contentDescription = "Chuỗi $streak ngày học liên tiếp" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = if (reviewsToday > 0) Color(0xFFE07A00) else cs.tertiary, modifier = Modifier.size(22.dp))
                Text(" $streak", style = MaterialTheme.typography.titleMedium, color = cs.onTertiaryContainer)
                Text(" ngày", style = MaterialTheme.typography.bodySmall, color = cs.onTertiaryContainer)
            }
        }

        val pinyinDone = flags.containsKey("pinyin_done")
        next?.let { NextCard(it, nav, newToday, newToday >= settings.newPerDay, due, pinyinDone) }

        val xp by remember { repo.xp() }.collectAsState(initial = Last.xp)
        val days by remember { repo.dayCounts(7) }.collectAsState(initial = Last.days)
        SideEffect { Last.xp = xp; Last.days = days }
        TodayCard(nav, newToday, settings.newPerDay.coerceAtLeast(1), due, xp, days?.filter { it.total > 0 }?.map { it.day }?.toSet())

        TtsWarning()

        val cs = MaterialTheme.colorScheme
        val x = extraColors
        SectionTitle("Luyện tập")
        // Màu theo kỹ năng: lam = từ và chữ, ngọc = câu và bài.
        SectionCard(padding = PaddingValues(horizontal = 6.dp, vertical = 12.dp)) {
            Row {
                Tool("Trắc nghiệm", Icons.Filled.Quiz, cs.primary, cs.primaryContainer) { nav.go(Routes.QUIZ) }
                Tool("Viết chữ", Icons.Filled.Draw, cs.primary, cs.primaryContainer) { nav.go(Routes.writing("")) }
                Tool("Pinyin", Icons.Filled.RecordVoiceOver, cs.primary, cs.primaryContainer) { nav.go(Routes.PINYIN) }
                Tool("Từ của tôi", Icons.Filled.Style, cs.primary, cs.primaryContainer) { nav.go(Routes.MY_WORDS) }
            }
            Spacer(Modifier.height(4.dp))
            Row {
                Tool("Luyện câu", Icons.Filled.Reorder, x.ok, x.okContainer) { nav.go(Routes.SENTENCES) }
                Tool("Viết câu", Icons.Filled.EditNote, x.ok, x.okContainer) { nav.go(Routes.SENTENCE_WRITING) }
                Tool("Luyện nói", Icons.Filled.Mic, x.ok, x.okContainer) { nav.go(Routes.SPEAKING) }
                Tool("Bài đọc", Icons.AutoMirrored.Filled.Article, x.ok, x.okContainer) { nav.go(Routes.READINGS) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WideTile("Thi thử HSK", Icons.Filled.EmojiEvents, x.plum, x.plumContainer, Modifier.weight(1f)) { nav.go(Routes.EXAM) }
            WideTile("Thêm từ mới", Icons.Filled.Add, cs.tertiary, cs.tertiaryContainer, Modifier.weight(1f)) { nav.go(Routes.addWord()) }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Mục học tiếp, số từ trong bài đã biết từ trước và chữ Hán đại diện hiện trong ô ở góc thẻ. */
private data class NextInfo(val item: PathItem, val known: Int, val ch: String)

/** Số liệu lần trước: quay lại Trang chủ thì vẽ đủ ngay, không nháy số 0 và giữ được chỗ đang cuộn. */
private object Last {
    var due = 0
    var streak = 0
    var reviewsToday = 0
    var newToday = 0
    var flags: Map<String, Long> = emptyMap()
    var next: NextInfo? = null
    var xp: XpInfo? = null
    var days: List<DayCount>? = null
}

private suspend fun nextInfo(repo: Repository): NextInfo? = repo.nextItem()?.let { p ->
    val text = when (p) {
        is PathItem.Vocab -> repo.sampleWord(p.level, p.lesson)
        is PathItem.Grammar -> p.title
        is PathItem.Reading -> p.titleZh
    }
    val ch = text.firstOrNull { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN } ?: '学'
    NextInfo(p, if (p is PathItem.Vocab) repo.learnedInLesson(p.level, p.lesson) else 0, ch.toString())
}

/** Việc nên làm tiếp: một nút lớn duy nhất ở đầu trang. */
@Composable
private fun NextCard(info: NextInfo, nav: Nav, newToday: Int, goalReached: Boolean, due: Int, pinyinDone: Boolean) {
    val (n, known, ch) = info
    val open = { nav.go(Routes.item(n)) }
    val rest = goalReached && n is PathItem.Vocab
    when {
        // Đã đủ từ mới mà còn từ cần ôn: việc chính là ôn tập, học thêm thành nút phụ.
        rest && due > 0 -> HeroCard(
            "复", "Đã đủ $newToday từ mới hôm nay", "Ôn $due từ đến hạn",
            "Ôn xong rồi mai học tiếp: học dồn sẽ làm số từ cần ôn tăng vọt.",
            "Ôn tập ngay", { nav.tab(Routes.REVIEW) }, "Vẫn học bài mới", open,
        )
        !pinyinDone && n is PathItem.Vocab && n.level == 1 && n.lesson == 1 -> HeroCard(
            "音", "Bắt đầu từ đây", "Nhập môn Pinyin", "Cách đọc pinyin và 4 thanh điệu, nền móng để phát âm đúng.",
            "Học Pinyin", { nav.go(Routes.PINYIN) }, "Tôi biết rồi, vào bài 1", open,
        )
        else -> HeroCard(
            ch, "${levelName(n.level)}, " + when (n) {
                is PathItem.Vocab -> "bài ${n.lesson}"
                is PathItem.Grammar -> "ngữ pháp"
                is PathItem.Reading -> "bài đọc"
            },
            when (n) {
                is PathItem.Vocab -> n.title.ifEmpty { "Bài ${n.lesson}" }
                is PathItem.Grammar -> n.title
                is PathItem.Reading -> n.title
            },
            when {
                rest -> "Đã đủ từ mới hôm nay. Học thêm hay để mai đều được."
                n is PathItem.Vocab -> "${n.wordCount - known} từ mới" + (if (known > 0) ", $known từ đã biết" else "") + ", có kiểm tra cuối bài"
                n is PathItem.Grammar -> "Giải thích, ví dụ, bài tập sắp xếp câu"
                else -> "Đọc hiểu, nghe, trả lời câu hỏi"
            },
            if (rest) "Học thêm" else "Học tiếp", open,
        )
    }
}

@Composable
private fun HeroCard(
    ch: String, label: String, title: String, sub: String,
    action: String, onAction: () -> Unit,
    second: String? = null, onSecond: () -> Unit = {},
) {
    val x = extraColors
    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.fillMaxWidth().background(x.heroEdge, shape).padding(bottom = 4.dp).background(x.hero, shape).padding(20.dp)) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                        Text(title, style = MaterialTheme.typography.headlineSmall)
                        Text(sub, style = MaterialTheme.typography.bodyMedium)
                    }
                    Zi(ch, 76.dp, grid = Color.White.copy(alpha = .45f), container = Color.White.copy(alpha = .1f), color = Color.White)
                }
                Spacer(Modifier.height(16.dp))
                PressSurface(
                    onAction, Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(18.dp),
                    container = Color.White, contentColor = Color(0xFF1F3F98), edge = Color(0xFFB9C9F5),
                ) { Text(action, style = MaterialTheme.typography.titleMedium) }
                if (second != null) TextButton(
                    onClick = onSecond, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                ) { Text(second) }
            }
        }
    }
}

/** Hôm nay: vòng từ mới, số từ cần ôn, bảy ngày gần nhất và cấp độ. [active] = những ngày có ôn tập. */
@Composable
private fun TodayCard(nav: Nav, newToday: Int, goal: Int, due: Int, xp: XpInfo?, active: Set<String>?) {
    val cs = MaterialTheme.colorScheme
    val muted = cs.onSurfaceVariant
    val gold = extraColors.gold
    // Vừa học xong quay lại: vòng và số chạy từ lần xem trước tới số mới.
    val learned = rememberSeen("new", newToday.toFloat())
    val waiting = rememberSeen("due", due.toFloat())
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Ring(learned / goal, size = 92.dp, width = 10.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val num = "${learned.roundToInt()}/$goal"
                    // "12/10" trở lên dùng chữ nhỏ hơn để không chạm vòng.
                    Text(num, style = if (num.length > 4) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("từ mới", style = MaterialTheme.typography.labelSmall, color = muted)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${waiting.roundToInt()}", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.alignByBaseline())
                    Text(" từ cần ôn", style = MaterialTheme.typography.bodyMedium, color = muted, modifier = Modifier.alignByBaseline())
                }
                if (due > 0) FilledTonalButton(onClick = { nav.tab(Routes.REVIEW) }, modifier = Modifier.fillMaxWidth()) { Text("Ôn tập") }
                else Text("Chưa có từ nào đến hạn. Từ sắp quên sẽ hiện ở đây.", style = MaterialTheme.typography.bodySmall, color = muted)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Mở thống kê") { nav.go(Routes.STATS) }.padding(vertical = 4.dp),
        ) {
            val today = LocalDate.now()
            (6 downTo 0).forEach { back ->
                val d = today.minusDays(back.toLong())
                val hit = active != null && d.toString() in active
                val just = rememberJust("day$d", hit, ready = active != null)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        Modifier.pop(just, from = 1f).size(34.dp).then(if (back == 0) Modifier.border(2.dp, gold, CircleShape) else Modifier).padding(3.dp)
                            .background(if (hit) gold else cs.surfaceContainerHighest, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { if (hit) Icon(Icons.Filled.Check, contentDescription = "Có học", tint = Color(0xFF3A2300), modifier = Modifier.size(18.dp).pop(just)) }
                    Text(
                        if (d.dayOfWeek.value == 7) "CN" else "T${d.dayOfWeek.value + 1}", style = MaterialTheme.typography.labelSmall,
                        color = if (back == 0) cs.onSurface else muted, fontWeight = if (back == 0) FontWeight.Bold else null,
                    )
                }
            }
        }
        xp?.let {
            HorizontalDivider(Modifier.padding(top = 10.dp))
            Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Mở thống kê") { nav.go(Routes.STATS) }.padding(top = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Cấp ${it.level}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text(
                        (if (it.today > 0) "+${it.today} XP hôm nay, " else "") + "còn ${it.levelSize - it.intoLevel} XP lên cấp ${it.level + 1}",
                        style = MaterialTheme.typography.bodySmall, color = muted,
                    )
                }
                val into = rememberSeen("xp", it.intoLevel.toFloat() / it.levelSize.coerceAtLeast(1))
                LinearProgressIndicator({ into }, Modifier.fillMaxWidth().padding(top = 8.dp), color = gold, height = 8.dp)
            }
        }
    }
}

/** Công cụ luyện tập: biểu tượng trong ô màu, chữ ở dưới. */
@Composable
private fun RowScope.Tool(label: String, icon: ImageVector, tint: Color, bg: Color, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        IconCircle(icon, tint, bg, 48.dp)
        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}

@Composable
private fun WideTile(label: String, icon: ImageVector, tint: Color, bg: Color, modifier: Modifier, onClick: () -> Unit) {
    SectionCard(modifier = modifier, onClick = onClick, padding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconCircle(icon, tint, bg)
            Text(label, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    var perDay by remember { mutableFloatStateOf(10f) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Row(
            Modifier.background(extraColors.hero, RoundedCornerShape(26.dp)).padding(10.dp).clearAndSetSemantics { },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) { "学中文".forEach { Zi("$it", 84.dp, grid = Color.White.copy(alpha = .4f), container = Color.Transparent, color = Color.White) } }
        Text("Học Tiếng Trung", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Lộ trình từ con số 0 theo đề cương HSK mới (thi từ 2026, cấp 1 → 9, gần 11.000 từ), nghĩa tiếng Việt, âm Hán Việt, phát âm chuẩn và ôn tập thông minh FSRS.",
            style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
        )
        SectionCard {
            Text("Cách học", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            listOf(
                "1. Học Pinyin & thanh điệu, nền móng để đọc đúng.",
                "2. Mỗi ngày học số từ mới bạn chọn bên dưới, theo thứ tự HSK 1 → 9.",
                "3. Ôn tập mỗi ngày: app tự nhắc đúng lúc bạn sắp quên.",
                "4. Luyện viết chữ, trắc nghiệm, và tự thêm từ gặp ngoài đời.",
            ).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
            Text("Xem kỹ hơn lúc nào cũng được: tab Thêm, mục Hướng dẫn sử dụng.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        }
        SectionCard {
            Text("Số từ mới mỗi ngày: ${perDay.toInt()}", style = MaterialTheme.typography.titleMedium)
            Slider(value = perDay, onValueChange = { perDay = it }, valueRange = 5f..30f, steps = 4)
            Text("Người mới nên chọn 10 từ/ngày. Có thể đổi trong Cài đặt.", style = MaterialTheme.typography.bodySmall)
        }
        TtsWarning()
        Button(
            onClick = {
                if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                scope.launch {
                    container.settings.update { it.copy(newPerDay = perDay.toInt(), onboarded = true) }
                    onDone()
                }
            },
            modifier = Modifier.fillMaxWidth().height(58.dp),
        ) { Text("Bắt đầu học", style = MaterialTheme.typography.titleMedium) }
    }
}
