package vn.hoctiengtrung.ui.stats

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
import androidx.compose.material3.LinearProgressIndicator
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

    val total = states.sumOf { it.n }
    val mature = states.filter { it.state == Fsrs.STATE_REVIEW }.sumOf { it.n }
    val learning = states.filter { it.state == Fsrs.STATE_LEARNING || it.state == Fsrs.STATE_RELEARNING }.sumOf { it.n }
    val reviews30 = days.sumOf { it.total }
    val correct30 = days.sumOf { it.correct }

    Scaffold(topBar = { BackTopBar("Thống kê", onBack = { nav.back() }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile("🔥 $streak", "ngày liên tiếp", Modifier.weight(1f))
                Tile("$total", "từ đã học", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile("$mature", "đã thuộc (ôn tập)", Modifier.weight(1f))
                Tile(if (reviews30 == 0) "—" else "${correct30 * 100 / reviews30}%", "nhớ đúng (30 ngày)", Modifier.weight(1f))
            }
            if (learning > 0) Text("Đang học: $learning từ", style = MaterialTheme.typography.bodySmall)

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

@Composable
private fun Tile(value: String, label: String, modifier: Modifier) {
    SectionCard(modifier) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ActivityChart(days: List<DayCount>) {
    val byDay = days.associateBy { it.day }
    val today = LocalDate.now()
    val values = (29 downTo 0).map { byDay[today.minusDays(it.toLong()).toString()] }
    val max = values.maxOfOrNull { it?.total ?: 0 }?.coerceAtLeast(1) ?: 1
    val bar = MaterialTheme.colorScheme.secondary
    val miss = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
    val base = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(140.dp)) {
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
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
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
