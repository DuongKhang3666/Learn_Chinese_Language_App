package vn.hoctiengtrung.ui.components

import vn.hoctiengtrung.ui.theme.extraColors
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.composed
import androidx.compose.ui.Alignment
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate

// Chuyển cảnh dùng chung. Bản web: khối "chuyển động" trong styles.css và ui/motion.tsx.
// Nội dung cũ còn được vẽ thêm khoảng 100ms: bên trong phải dùng tham số được đưa vào, đừng đọc thẳng trạng thái mới.

/** Sang câu sau: trượt vào từ phải, câu cũ ra bên trái; lùi lại thì ngược chiều. */
fun stepTransform(forward: Boolean): ContentTransform {
    val dir = if (forward) 1 else -1
    return (slideInHorizontally(tween(Motion.SLOW, easing = Motion.out)) { it / 5 * dir } + fadeIn(tween(Motion.MID))) togetherWith
        (slideOutHorizontally(tween(Motion.MID)) { -it / 5 * dir } + fadeOut(tween(Motion.FAST)))
}

/** Đổi chặng trong cùng một màn (chọn đề → làm bài → kết quả): chặng cũ mờ đi, chặng mới hiện lên tại chỗ. */
@Composable
fun <T> PhaseContent(phase: T, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    AnimatedContent(
        phase, modifier, label = "phase",
        transitionSpec = {
            (fadeIn(tween(Motion.MID, delayMillis = 60)) + scaleIn(tween(Motion.SLOW, delayMillis = 60, easing = Motion.out), initialScale = .97f)) togetherWith
                fadeOut(tween(90)) using SizeTransform(clip = false)
        },
    ) { content(it) }
}

/** Một thẻ trong trang được thay bằng thẻ kế tiếp (câu luyện nói, câu luyện viết). */
@Composable
fun <T> NextContent(value: T, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    AnimatedContent(
        value, modifier, label = "next",
        transitionSpec = { stepTransform(true) using SizeTransform(clip = false) { _, _ -> tween(Motion.MID, easing = Motion.out) } },
    ) { content(it) }
}

/** Khối mở ra khi [value] khác null và thu lại khi thành null; lúc thu lại vẫn giữ nội dung cuối. */
@Composable
fun <T : Any> Reveal(value: T?, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val last = remember { arrayOfNulls<Any>(1) }
    if (value != null) last[0] = value
    AnimatedVisibility(
        value != null, modifier,
        enter = expandVertically(tween(Motion.MID, easing = Motion.out)) + fadeIn(tween(Motion.MID)),
        exit = shrinkVertically(tween(Motion.MID, easing = Motion.out)) + fadeOut(tween(Motion.FAST)),
    ) {
        @Suppress("UNCHECKED_CAST")
        (last[0] as T?)?.let { content(it) }
    }
}

/** Chỗ của bảng đáp án ở bottomBar: sang câu sau thì bảng hạ xuống thay vì biến mất. [sheet] = null: không có bảng. */
@Composable
fun SheetSlot(sheet: (@Composable () -> Unit)?) {
    val last = remember { arrayOfNulls<@Composable () -> Unit>(1) }
    if (sheet != null) last[0] = sheet
    AnimatedVisibility(sheet != null, enter = EnterTransition.None, exit = slideOutVertically(tween(Motion.MID)) { it }) { last[0]?.invoke() }
}

/**
 * Giá trị của câu đang làm; khi câu không còn là câu hiện tại ([live] = false) thì giữ giá trị cuối cùng,
 * để câu đang trượt đi vẫn nguyên dấu đúng / sai chứ không bị xoá trắng giữa chừng.
 */
@Composable
fun <T> held(live: Boolean, value: T): T {
    val last = remember { mutableListOf(value) }
    if (live) last[0] = value
    return last[0]
}

/** Dòng trong danh sách: xoá thì mờ đi, các dòng còn lại dồn chỗ êm. */
fun LazyItemScope.rowMotion(): Modifier = Modifier.animateItem(
    fadeInSpec = tween(Motion.MID),
    placementSpec = tween(Motion.SLOW, easing = Motion.out),
    fadeOutSpec = tween(Motion.FAST),
)

/** Mũi tên mở / thu, xoay theo trạng thái. */
@Composable
fun Chevron(open: Boolean) {
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(Motion.MID, easing = Motion.out), label = "chevron")
    Icon(Icons.Filled.ExpandMore, contentDescription = if (open) "Thu gọn" else "Mở rộng", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.rotate(turn))
}

/** Dòng của danh sách đổi theo cấp HSK: dòng cũ mờ đi, dòng mới hiện dần. Không động tới vị trí để nhóm đang mở ra không bị trễ. */
fun LazyItemScope.swapMotion(): Modifier = Modifier.animateItem(fadeInSpec = tween(Motion.SLOW, easing = Motion.out), placementSpec = null, fadeOutSpec = tween(Motion.FAST))

/**
 * Danh sách thay theo lựa chọn ở trên nó (cấp HSK, cách chia nhóm): chọn mục đứng sau thì vào từ phải, đứng trước thì từ trái;
 * [fade]: chỉ hiện dần tại chỗ. [on] = thứ tự của lựa chọn, [value] = dữ liệu của lựa chọn đó (bản cũ còn vẽ thêm một nhịp).
 */
@Composable
fun <T> Swap(on: Int, value: T, modifier: Modifier = Modifier, fade: Boolean = false, content: @Composable (T) -> Unit) {
    AnimatedContent(
        on to value, modifier, label = "swap", contentKey = { it.first },
        transitionSpec = {
            val dir = if (targetState.first > initialState.first) 1 else -1
            val enter = fadeIn(tween(Motion.SLOW, easing = Motion.out))
            (if (fade) enter else enter + slideInHorizontally(tween(Motion.SLOW, easing = Motion.out)) { it / 16 * dir }) togetherWith
                fadeOut(tween(Motion.FAST)) using SizeTransform(clip = false) { _, _ -> tween(Motion.SLOW, easing = Motion.out) }
        },
    ) { content(it.second) }
}

/** Số của lần xem trước, theo tên. */
private val shownBefore = HashMap<String, Float>()

/** Con số chạy từ lần xem trước tới số mới: học xong quay lại thấy mình vừa tiến thêm. Lần đầu mở app thì hiện đủ ngay. */
@Composable
fun rememberSeen(id: String, value: Float): Float {
    val known = remember { shownBefore[id] }
    val a = remember { Animatable(known ?: value) }
    LaunchedEffect(value) {
        if (known == null) a.snapTo(value)
        else if (a.value != value) { delay(260); a.animateTo(value, tween(700, easing = Motion.out)) }
        shownBefore[id] = value
    }
    return a.value
}

/** Những mục đã từng thấy là chưa xong. */
private val undone = HashSet<String>()

/**
 * true khi mục vừa xong kể từ lần thấy trước (kể cả đã sang màn khác làm bài rồi quay lại): để dấu xong nảy lên đúng một lần.
 * [ready] = đã đọc xong tiến độ; chưa xong thì đừng ghi nhận "chưa làm".
 */
@Composable
fun rememberJust(id: String, done: Boolean, ready: Boolean = true): Boolean {
    val just = remember(id, done) { done && undone.remove(id) }
    SideEffect { if (ready && !done) undone.add(id) }
    return just
}

/** Nảy lên một lần khi [just]. [from] = cỡ lúc bắt đầu: 0 cho dấu xong, 1 cho cả ô. */
fun Modifier.pop(just: Boolean, from: Float = 0f): Modifier = composed {
    if (!just) return@composed Modifier
    val s = remember { Animatable(from) }
    LaunchedEffect(Unit) {
        delay(260)
        if (from == 1f) s.animateTo(1f, keyframes { durationMillis = 420; 1.08f at 160 }) else s.animateTo(1f, tween(420, easing = Motion.spring))
    }
    graphicsLayer { scaleX = s.value; scaleY = s.value }
}

/** Dấu đã xong ở cuối dòng danh sách. [id] = khoá tiến độ của mục. */
@Composable
fun Tick(id: String, done: Boolean, label: String, modifier: Modifier = Modifier) {
    val just = rememberJust(id, done)
    if (done) Icon(Icons.Filled.Check, contentDescription = label, tint = extraColors.ok, modifier = modifier.pop(just))
}

/** Các từ nằm ở chỗ trống ＿＿ của [text], tìm trong câu đủ [full]; null khi hai câu không khớp. Bản web: data/cloze.ts */
fun clozeFills(text: String, full: String): List<String>? =
    Regex(text.split("＿＿").joinToString("(.+?)", "^", "$") { Regex.escape(it) }).find(full)?.groupValues?.drop(1)

/** Câu có chỗ trống: trả lời xong ([full] = câu đủ chữ) thì từ đúng rơi vào chỗ trống. */
@Composable
fun Cloze(text: String, full: String?, style: TextStyle) {
    val fills = remember(text, full) { full?.let { clozeFills(text, it) } }
    val a = remember(text) { Animatable(if (full == null) 0f else 1f) }
    LaunchedEffect(full) { if (full != null) a.animateTo(1f, tween(Motion.SLOW, easing = Motion.spring)) }
    if (fills == null) return Text(full ?: text, style = style, textAlign = TextAlign.Center)
    val ink = MaterialTheme.colorScheme.primary
    Text(
        buildAnnotatedString {
            text.split("＿＿").forEachIndexed { i, p ->
                if (i > 0) withStyle(SpanStyle(ink.copy(alpha = a.value.coerceIn(0f, 1f)), fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline, baselineShift = BaselineShift((a.value - 1f) * .45f))) { append(fills[i - 1]) }
                append(p)
            }
        },
        style = style, textAlign = TextAlign.Center,
    )
}

/** Thanh chọn một trong vài lựa chọn: ô nền trượt sang chỗ mới. [selected] = -1: chưa chọn gì. */
@Composable
fun Segmented(labels: List<String>, selected: Int, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val at by animateFloatAsState(selected.coerceAtLeast(0).toFloat(), tween(Motion.SLOW, easing = Motion.out), label = "pill")
    val shown by animateFloatAsState(if (selected < 0) 0f else 1f, tween(Motion.MID), label = "pillAlpha")
    val pill = cs.surfaceContainerLowest
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cs.surfaceContainerHighest).drawBehind {
            val g = 4.dp.toPx()
            val w = (size.width - g * (labels.size + 1)) / labels.size
            val r = CornerRadius(11.dp.toPx())
            val o = Offset(g + at * (w + g), g)
            drawRoundRect(Color.Black.copy(alpha = .1f * shown), o + Offset(0f, 1.dp.toPx()), Size(w, size.height - 2 * g), r)
            drawRoundRect(pill.copy(alpha = shown), o, Size(w, size.height - 2 * g), r)
        }.padding(4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { i, t ->
            val on = i == selected
            val ink by animateColorAsState(if (on) cs.primary else cs.onSurface, tween(Motion.MID), label = "pillInk")
            Box(
                Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(11.dp)).selectable(on, role = Role.RadioButton) { onPick(i) }.padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) { Text(t, color = ink, style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.SemiBold else null, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}
