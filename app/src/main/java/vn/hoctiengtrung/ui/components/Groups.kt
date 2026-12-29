package vn.hoctiengtrung.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import vn.hoctiengtrung.ui.theme.extraColors

// Danh sách chia nhóm, mở từng nhóm một. Bản web: ui/groups.tsx

class FoldGroup(val key: String, val title: String, val mark: @Composable () -> Unit, val total: Int, val done: Int, val rows: List<FoldRow>)
class FoldRow(val title: String, val sub: String, val done: Boolean, val doneLabel: String, val go: () -> Unit)

/**
 * Nhóm đang mở: chỉ một nhóm, nhớ khi sang màn khác rồi quay lại. Rỗng = chưa chọn, "-" = đóng hết.
 * [first] = nhóm mở sẵn khi mới vào hoặc vừa đổi cấp (nhóm chứa bài nên học tiếp); null khi chưa có dữ liệu.
 */
@Composable
fun rememberFold(level: Int, first: String?): MutableState<String> {
    val open = rememberSaveable(level) { mutableStateOf("") }
    LaunchedEffect(level, first) { if (open.value.isEmpty() && first != null) open.value = first }
    return open
}

fun LazyListScope.foldGroups(level: Int, groups: List<FoldGroup>, open: MutableState<String>) {
    items(groups, key = { "$level-${it.key}" }) { g ->
        val on = open.value == g.key
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        SectionCard(padding = PaddingValues(0.dp)) {
            ClickableRow({ open.value = if (on) "-" else g.key }) {
                g.mark()
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(g.title, style = MaterialTheme.typography.titleMedium)
                    Text(if (g.done > 0) "Đã xong ${g.done}/${g.total} bài" else "${g.total} bài", style = MaterialTheme.typography.bodySmall, color = muted)
                }
                if (g.done == g.total) Icon(Icons.Filled.Check, contentDescription = "Đã xong hết", tint = extraColors.ok, modifier = Modifier.padding(end = 8.dp))
                Chevron(on)
            }
            Reveal(if (on) g else null) {
                Column(Modifier.fillMaxWidth()) {
                    g.rows.forEach { r ->
                        HorizontalDivider()
                        ClickableRow(r.go, Modifier.padding(start = 8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(r.title, style = MaterialTheme.typography.titleMedium)
                                if (r.sub.isNotEmpty()) Text(r.sub, style = MaterialTheme.typography.bodySmall, color = muted)
                            }
                            if (r.done) Icon(Icons.Filled.Check, contentDescription = r.doneLabel, tint = extraColors.ok)
                        }
                    }
                }
            }
        }
    }
}

/** Thẻ đầu danh sách: đã xong bao nhiêu bài của cấp và nút sang bài nên học tiếp. */
@Composable
fun LevelProgressCard(title: String, note: String, done: Int, total: Int, next: String?, onNext: () -> Unit) {
    SectionCard {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LinearProgressIndicator({ if (total == 0) 0f else done.toFloat() / total }, Modifier.fillMaxWidth().padding(vertical = 10.dp))
        if (next != null) Button(onNext, Modifier.fillMaxWidth()) { Text(next, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
    }
}

/** Ô vuông có số hoặc chữ, đứng đầu dòng thay cho hình. */
@Composable
fun MarkBox(text: String) {
    val cs = MaterialTheme.colorScheme
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = cs.primary, maxLines = 1)
    }
}
