package vn.hoctiengtrung.ui.components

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
