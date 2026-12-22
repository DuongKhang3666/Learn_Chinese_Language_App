package vn.hoctiengtrung.ui.stats

import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import vn.hoctiengtrung.ui.components.Pic
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.State
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import vn.hoctiengtrung.ui.components.Motion
import vn.hoctiengtrung.ui.theme.extraColors
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import vn.hoctiengtrung.ui.components.LinearProgressIndicator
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import vn.hoctiengtrung.data.user.DayCount
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.srs.Fsrs
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.SectionTitle
import java.time.LocalDate

@Composable
fun StatsScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    val streak by remember { repo.streak() }.collectAsState(initial = 0)
    val states by remember { repo.stateCounts() }.collectAsState(initial = emptyList())
    val days by remember { repo.dayCounts(30) }.collectAsState(initial = emptyList())
    val levels by remember { repo.levelProgress() }.collectAsState(initial = emptyList())
    var forecast by remember { mutableStateOf<List<Int>>(emptyList()) }
    LaunchedEffect(Unit) { forecast = repo.forecast(14) }
    val flags by remember { repo.flags() }.collectAsState(initial = emptyMap())
    val ret by remember { repo.retention() }.collectAsState(initial = vn.hoctiengtrung.data.user.RetentionRow(0, 0))
    val leeches by remember { repo.leeches() }.collectAsState(initial = emptyList())
    val target = (vn.hoctiengtrung.ui.components.LocalSettings.current.retention * 100).toInt()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val examPassed = remember { val p = ctx.getSharedPreferences("exam", android.content.Context.MODE_PRIVATE); (1..7).filter { p.getInt("best_$it", -1) >= 60 } }

    val total = states.sumOf { it.n }
    val mature = states.filter { it.state == Fsrs.STATE_REVIEW }.sumOf { it.n }
    val learning = states.filter { it.state == Fsrs.STATE_LEARNING || it.state == Fsrs.STATE_RELEARNING }.sumOf { it.n }

    Scaffold(topBar = { BackTopBar("Thống kê", onBack = { nav.back() }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile("$streak", "ngày liên tiếp", Modifier.weight(1f))
                Tile("$total", "từ đã học", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile("$mature", "đã thuộc (ôn tập)", Modifier.weight(1f))
                Tile(if (ret.total == 0) "—" else "${ret.passed * 100 / ret.total}%", "tỉ lệ nhớ (30 ngày)", Modifier.weight(1f))
            }
            if (learning > 0) Text("Đang học: $learning từ", style = MaterialTheme.typography.bodySmall)
            SectionCard {
                Text(retentionAdvice(ret.total, ret.passed, target), style = MaterialTheme.typography.bodyMedium)
            }
            if (leeches.isNotEmpty()) SectionCard(onClick = { nav.go(vn.hoctiengtrung.ui.Routes.LEECHES) }) {
                Text("${leeches.size} từ hay quên", style = MaterialTheme.typography.titleSmall)
                Text("Xem danh sách, ôn riêng hoặc tạm ẩn", style = MaterialTheme.typography.bodySmall)
            }

            SectionTitle("Thành tích")
            SectionCard {
                val badges = achievements(total, mature, streak, flags.keys.count { it.startsWith("g:") }, flags.keys.count { it.startsWith("r:") }, examPassed)
                Text("Đã mở ${badges.count { it.done }}/${badges.size} huy hiệu", style = MaterialTheme.typography.labelLarge)
                badges.forEach { b ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Box(Modifier.width(44.dp).height(34.dp), contentAlignment = Alignment.CenterStart) {
                            if (b.done) Pic(b.icon, 32.dp)
                            else Icon(Icons.Filled.Lock, contentDescription = "Chưa mở", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp).size(20.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(b.title, style = MaterialTheme.typography.titleSmall, color = if (b.done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(b.desc, style = MaterialTheme.typography.bodySmall)
                            if (!b.done) LinearProgressIndicator(progress = { b.progress }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                        }
                    }
                }
            }

            SectionTitle("Lượt ôn 30 ngày qua")
            SectionCard { ActivityChart(days) }

            SectionTitle("Dự báo số từ cần ôn (14 ngày tới)")
            SectionCard { ForecastChart(forecast) }

            SectionTitle("Tiến độ theo cấp")
            SectionCard {
                levels.forEach { lp ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(levelName(lp.level), style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(80.dp))
                        Column(Modifier.weight(1f)) {
                            LinearProgressIndicator(progress = { lp.learned.toFloat() / lp.total.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                            Text("${lp.learned}/${lp.total} từ", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

/** Cột biểu đồ mọc lên từ đáy khi mở màn. */
@Composable
private fun growUp(): State<Float> {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(500, easing = Motion.out)) }
    return a.asState()
}

@Composable
private fun Tile(value: String, label: String, modifier: Modifier) {
    SectionCard(modifier) {
        Text(value, style = MaterialTheme.typography.headlineMedium)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ActivityChart(days: List<DayCount>) {
    val byDay = days.associateBy { it.day }
    val today = LocalDate.now()
    val values = (29 downTo 0).map { byDay[today.minusDays(it.toLong()).toString()] }
    val max = values.maxOfOrNull { it?.total ?: 0 }?.coerceAtLeast(1) ?: 1
    val bar = extraColors.ok
    val miss = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
    val base = MaterialTheme.colorScheme.outlineVariant
    val up by growUp()
    Canvas(Modifier.fillMaxWidth().height(140.dp).graphicsLayer { scaleY = up; transformOrigin = TransformOrigin(.5f, 1f) }) {
        val w = size.width / values.size
        drawLine(base, Offset(0f, size.height), Offset(size.width, size.height), 2f)
        values.forEachIndexed { i, d ->
            if (d == null || d.total == 0) return@forEachIndexed
            val h = size.height * d.total / max
            val hc = size.height * d.correct / max
            val x = i * w + w * 0.15f
            drawRoundRect(miss, Offset(x, size.height - h), Size(w * 0.7f, h - hc), CornerRadius(4f))
            drawRoundRect(bar, Offset(x, size.height - hc), Size(w * 0.7f, hc), CornerRadius(4f))
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text("30 ngày trước", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
        Text("Hôm nay", style = MaterialTheme.typography.labelSmall)
    }
    Row(Modifier.padding(top = 4.dp)) {
        Legend(bar, "Nhớ"); Spacer(Modifier.width(12.dp)); Legend(miss, "Quên")
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row {
        Canvas(Modifier.width(12.dp).height(12.dp).padding(top = 2.dp)) { drawRect(color) }
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ForecastChart(values: List<Int>) {
    if (values.isEmpty()) return
    val max = values.max().coerceAtLeast(1)
    val bar = MaterialTheme.colorScheme.primary
    val up by growUp()
    Canvas(Modifier.fillMaxWidth().height(120.dp).graphicsLayer { scaleY = up; transformOrigin = TransformOrigin(.5f, 1f) }) {
        val w = size.width / values.size
        values.forEachIndexed { i, v ->
            if (v == 0) return@forEachIndexed
            val h = size.height * v / max
            drawRoundRect(bar, Offset(i * w + w * 0.15f, size.height - h), Size(w * 0.7f, h), CornerRadius(4f))
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text("Ngày mai", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
        Text("Tổng: ${values.sum()} lượt", style = MaterialTheme.typography.labelSmall)
    }
}

data class Badge(val icon: String, val title: String, val desc: String, val value: Int, val goal: Int) {
    val done get() = value >= goal
    val progress get() = (value.toFloat() / goal).coerceIn(0f, 1f)
}

/** Huy hiệu tính từ dữ liệu sẵn có (không lưu riêng). Bản web: screens/Stats.tsx achievements(). */
fun achievements(words: Int, mature: Int, streak: Int, grammar: Int, readings: Int, examPassed: List<Int>): List<Badge> =
    listOf(10, 100, 500, 1000, 2500, 5000).map { Badge("📚", "Học $it từ", "Đã học $words/$it từ", words, it) } +
        listOf(100, 1000, 3000).map { Badge("🧠", "Thuộc $it từ", "Từ ở trạng thái ôn tập: $mature/$it", mature, it) } +
        listOf(3, 7, 30, 100, 365).map { Badge("🔥", "Chuỗi $it ngày", "Chuỗi hiện tại: $streak/$it ngày", streak, it) } +
        listOf(10, 50, 200).map { Badge("📐", "$it bài ngữ pháp", "Đã xong $grammar/$it", grammar, it) } +
        listOf(5, 20, 50).map { Badge("📖", "$it bài đọc", "Đã xong $readings/$it", readings, it) } +
        (1..7).map { l -> Badge("🏆", "Đậu thi thử ${levelName(l)}", if (l in examPassed) "Đạt từ 60 điểm" else "Chưa đạt", if (l in examPassed) 1 else 0, 1) }

/**
 * Lời khuyên theo tỉ lệ nhớ thực tế (lượt ôn thẻ đã thuộc không bấm "Quên") so với mức mong muốn.
 */
fun retentionAdvice(total: Int, passed: Int, target: Int): String {
    if (total < 30) return "Tỉ lệ nhớ thực tế: cần ít nhất 30 lượt ôn từ đã thuộc để đánh giá (hiện có $total). Mục tiêu: $target%."
    val r = passed * 100 / total
    return "Tỉ lệ nhớ thực tế 30 ngày: $r% (mục tiêu $target%). " + when {
        r < target - 5 -> "Thấp hơn mục tiêu — nên giảm số từ mới mỗi ngày và ôn đều đặn hơn."
        r > target + 4 -> "Cao hơn mục tiêu — bạn có thể tăng số từ mới mỗi ngày."
        else -> "Đúng nhịp, cứ giữ như hiện tại."
    }
}
