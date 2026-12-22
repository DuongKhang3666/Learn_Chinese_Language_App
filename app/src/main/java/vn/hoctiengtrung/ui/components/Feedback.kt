package vn.hoctiengtrung.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vn.hoctiengtrung.ui.theme.extraColors
import kotlin.math.cos
import kotlin.math.sin

// Chuyển động và rung khi trả lời / hoàn thành bài. Compose tự bỏ chuyển động khi máy bật "Xoá ảnh động",
// và rung theo cài đặt "Phản hồi khi chạm" của máy; trong app tắt được ở Cài đặt.

/** Rung nhẹ theo kết quả trả lời: đúng = một nhịp, sai = nhịp báo lỗi. */
@Composable
fun rememberAnswerHaptic(): (Boolean) -> Unit {
    val haptic = LocalHapticFeedback.current
    val enabled = LocalSettings.current.haptics
    return remember(haptic, enabled) {
        { ok -> if (enabled) haptic.performHapticFeedback(if (ok) HapticFeedbackType.Confirm else HapticFeedbackType.Reject) }
    }
}

enum class AnswerMark { NONE, CORRECT, WRONG }

/** Đáp án đúng nảy nhẹ, đáp án sai lắc ngang. */
fun Modifier.answerMotion(mark: AnswerMark): Modifier = composed {
    val scale = remember { Animatable(1f) }
    val shift = remember { Animatable(0f) }
    LaunchedEffect(mark) {
        when (mark) {
            AnswerMark.CORRECT -> scale.animateTo(1f, keyframes { durationMillis = 300; 1.04f at 120 })
            AnswerMark.WRONG -> shift.animateTo(0f, keyframes { durationMillis = 350; -8f at 70; 8f at 140; -6f at 210; 6f at 280 })
            AnswerMark.NONE -> { scale.snapTo(1f); shift.snapTo(0f) }
        }
    }
    graphicsLayer { scaleX = scale.value; scaleY = scale.value; translationX = shift.value * density }
}

/**
 * Con dấu đỏ đóng xuống ở màn hoàn thành (cùng kiểu với biểu tượng app). [party] = false (chưa đạt): ô vàng "加油".
 * Bản web: Celebrate trong ui/feedback.tsx.
 */
@Composable
fun Celebrate(seal: String = "完成", party: Boolean = true) {
    val haptic = LocalHapticFeedback.current
    val enabled = LocalSettings.current.haptics
    val drop = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        drop.animateTo(1f, tween(if (party) 300 else 280, easing = if (party) FastOutLinearInEasing else Motion.spring))
        if (enabled) haptic.performHapticFeedback(if (party) HapticFeedbackType.LongPress else HapticFeedbackType.Confirm)
        if (party) burst.animateTo(1f, tween(600, easing = LinearOutSlowInEasing))
    }
    val x = extraColors
    val soft = MaterialTheme.colorScheme.tertiaryContainer
    Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
        if (party) Canvas(Modifier.size(150.dp)) {
            val t = burst.value
            if (t <= 0f || t >= 1f) return@Canvas
            rotate(-6f) {
                val s = 108.dp.toPx() * (1 + .5f * t)
                drawRoundRect(x.seal, center - Offset(s / 2, s / 2), Size(s, s), CornerRadius(20.dp.toPx()), Stroke(3.dp.toPx()), alpha = .7f * (1 - t))
            }
            repeat(10) { i ->
                val r = (70 + i % 3 * 12).dp.toPx() * t
                drawCircle(x.seal, 3.5.dp.toPx() * (1 - t * .6f), center + Offset(cos(i * .63f) * r, sin(i * .63f) * r), alpha = 1 - t)
            }
        }
        val text = if (party) seal else "加油"
        Box(
            Modifier.size(108.dp).graphicsLayer {
                val k = drop.value
                alpha = k.coerceIn(0f, 1f)
                val s = if (party) 2.3f - 1.3f * k else .86f + .14f * k
                scaleX = s; scaleY = s
                rotationZ = if (party) 4f - 10f * k else 0f
            }.clip(RoundedCornerShape(16.dp)).background(if (party) x.seal else soft).drawBehind {
                if (party) {
                    val g = 5.dp.toPx()
                    drawRoundRect(Color.White.copy(alpha = .85f), Offset(g, g), Size(size.width - 2 * g, size.height - 2 * g), CornerRadius(12.dp.toPx()), Stroke(2.dp.toPx()))
                }
            }.clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            // Con dấu xếp chữ theo cột dọc.
            Text(
                text.toList().joinToString("\n"), color = if (party) Color.White else MaterialTheme.colorScheme.tertiary, textAlign = TextAlign.Center,
                style = TextStyle(fontSize = with(LocalDensity.current) { 39.dp.toSp() }, lineHeight = with(LocalDensity.current) { 43.dp.toSp() }, fontWeight = FontWeight.Bold),
            )
        }
    }
}
