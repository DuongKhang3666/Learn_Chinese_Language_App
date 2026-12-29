package vn.hoctiengtrung.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.hoctiengtrung.ui.theme.extraColors

// Danh sách chia nhóm, mở từng nhóm. Bản web: ui/groups.tsx

/** Các phần đang mở của một trang: mở và đóng riêng từng phần để chỗ đang đọc không bị nhảy. */
class Folds(private val open: MutableState<List<String>>, private val save: (List<String>) -> Unit) {
    operator fun contains(key: String) = key in open.value
    /** [also]: các phần con mở theo khi mở phần này. */
    fun toggle(key: String, also: List<String> = emptyList()) {
        open.value = if (key in open.value) open.value - key else open.value + key + also
        save(open.value)
    }
}

/** Nhớ khi sang màn khác rồi quay lại. [keys] đổi (cấp HSK…) thì tính lại phần mở sẵn [init]. */
@Composable
fun rememberFolds(vararg keys: Any?, save: (List<String>) -> Unit = {}, init: () -> List<String> = { emptyList() }): Folds =
    Folds(rememberSaveable(*keys) { mutableStateOf(init()) }, save)

/** Dòng tiêu đề bấm để xổ nội dung ngay bên dưới. Dùng trong thẻ có padding 0 hoặc lồng trong một FoldRow khác. */
@Composable
fun FoldRow(
    title: String, sub: String, on: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, done: Boolean = false,
    mark: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
) {
    ClickableRow(onToggle, modifier) {
        mark?.invoke()
        Column(Modifier.weight(1f).padding(start = if (mark != null) 12.dp else 0.dp, end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (done) Icon(Icons.Filled.Check, contentDescription = "Đã xong hết", tint = extraColors.ok, modifier = Modifier.padding(end = 8.dp))
        Chevron(on)
    }
    Reveal(if (on) Unit else null) { Column(Modifier.fillMaxWidth(), content = content) }
}

/** Một phần của trang gập thành một thẻ. [pad]: nội dung là chữ, nút… nên cần lề. */
@Composable
fun FoldCard(
    title: String, sub: String, on: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, done: Boolean = false, pad: Boolean = false,
    mark: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
) = SectionCard(modifier, padding = PaddingValues(0.dp)) {
    FoldRow(title, sub, on, onToggle, done = done, mark = mark) {
        if (pad) Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp), content = content) else content()
    }
}

class FoldGroup(val key: String, val title: String, val mark: @Composable () -> Unit, val total: Int, val done: Int, val rows: List<FoldItem>, /** Nhóm lớn chứa nhóm này ("Vòng 2"). */ val family: String? = null)
class FoldItem(val id: String, val title: String, val sub: String, val done: Boolean, val doneLabel: String, val go: () -> Unit)

/**
 * Nhóm đang mở: mỗi lúc một nhóm, nhớ khi sang màn khác rồi quay lại. Rỗng = chưa chọn, "-" = đóng hết.
 * [first] = nhóm mở sẵn khi mới vào hoặc vừa đổi cấp (nhóm chứa bài nên học tiếp); null khi chưa có dữ liệu.
 */
@Composable
fun rememberFold(level: Int, first: String?): MutableState<String> {
    val open = rememberSaveable(level) { mutableStateOf("") }
    LaunchedEffect(level, first) { if (open.value.isEmpty() && first != null) open.value = first }
    return open
}

private fun progressText(done: Int, total: Int) = if (done > 0) "Đã xong $done/$total bài" else "$total bài"

/** [families]: các nhóm lớn đang mở, chỉ cần khi nhóm có family. */
fun LazyListScope.foldGroups(level: Int, groups: List<FoldGroup>, open: MutableState<String>, families: Folds? = null) {
    items(groups.groupBy { it.family ?: it.key }.toList(), key = { "$level-${it.first}" }) { (key, gs) ->
        SectionCard(swapMotion(), padding = PaddingValues(0.dp)) {
            if (gs[0].family == null || families == null) gs.forEach { GroupRow(it, open) }
            else {
                val total = gs.sumOf { it.total }
                val done = gs.sumOf { it.done }
                FoldRow(key, "${gs.size} chặng, ${progressText(done, total).lowercase()}", key in families, { families.toggle(key) }, done = done == total) {
                    gs.forEach { g -> HorizontalDivider(); GroupRow(g, open, Modifier.padding(start = 8.dp)) }
                }
            }
        }
    }
}

@Composable
private fun GroupRow(g: FoldGroup, open: MutableState<String>, modifier: Modifier = Modifier) {
    val on = open.value == g.key
    FoldRow(g.title, progressText(g.done, g.total), on, { open.value = if (on) "-" else g.key }, modifier, g.done == g.total, g.mark) {
        g.rows.forEach { r ->
            HorizontalDivider()
            ClickableRow(r.go, Modifier.padding(start = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(r.title, style = MaterialTheme.typography.titleMedium)
                    if (r.sub.isNotEmpty()) Text(r.sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Tick(r.id, r.done, r.doneLabel)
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
