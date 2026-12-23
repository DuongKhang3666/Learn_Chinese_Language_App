package vn.hoctiengtrung.ui.writing

import vn.hoctiengtrung.ui.components.Motion
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.Spacer
import android.graphics.Matrix
import android.graphics.PathMeasure
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.core.graphics.PathParser
import kotlinx.coroutines.delay
import org.json.JSONObject
import kotlin.math.hypot
import kotlin.math.max

/**
 * Dữ liệu nét chữ từ Make Me a Hanzi: mỗi nét là một đường SVG (hình nét) và một
 * đường trung tuyến (median) dùng để vẽ hoạt ảnh và chấm điểm. Hệ toạ độ 1024×1024,
 * trục y lật ngược (y' = 900 − y).
 */
class StrokeData(val strokes: List<android.graphics.Path>, val medians: List<List<Offset>>) {
    companion object {
        fun parse(json: String): StrokeData? = runCatching {
            val o = JSONObject(json)
            val flip = Matrix().apply { setScale(1f, -1f); postTranslate(0f, 900f) }
            val s = o.getJSONArray("s")
            val m = o.getJSONArray("m")
            val paths = (0 until s.length()).map { i ->
                PathParser.createPathFromPathData(s.getString(i)).apply { transform(flip) }
            }
            val medians = (0 until m.length()).map { i ->
                val arr = m.getJSONArray(i)
                (0 until arr.length()).map { j ->
                    val p = arr.getJSONArray(j)
                    Offset(p.getDouble(0).toFloat(), 900f - p.getDouble(1).toFloat())
                }
            }
            StrokeData(paths, medians)
        }.getOrNull()
    }
}

private fun scaled(path: android.graphics.Path, scale: Float): Path {
    val p = android.graphics.Path(path)
    p.transform(Matrix().apply { setScale(scale, scale) })
    return p.asComposePath()
}

private fun medianPath(points: List<Offset>, scale: Float): android.graphics.Path {
    val p = android.graphics.Path()
    points.forEachIndexed { i, o -> if (i == 0) p.moveTo(o.x * scale, o.y * scale) else p.lineTo(o.x * scale, o.y * scale) }
    return p
}

private val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))

/** Vẽ khung ô chữ (米字格). */
private fun DrawScope.grid(color: Color) {
    val w = size.width
    drawRect(color, style = Stroke(2f))
    drawLine(color, Offset(w / 2, 0f), Offset(w / 2, w), 1.5f, pathEffect = dash)
    drawLine(color, Offset(0f, w / 2), Offset(w, w / 2), 1.5f, pathEffect = dash)
    drawLine(color, Offset(0f, 0f), Offset(w, w), 1f, pathEffect = dash)
    drawLine(color, Offset(w, 0f), Offset(0f, w), 1f, pathEffect = dash)
}

/** Hoạt ảnh thứ tự nét. Đổi [playKey] để phát lại. */
@Composable
fun StrokeAnimation(
    data: StrokeData,
    playKey: Int,
    inkColor: Color,
    outlineColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier,
) {
    var current by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(playKey, data) {
        current = 0
        for (i in data.strokes.indices) {
            current = i
            progress.snapTo(0f)
            val len = medianLength(data.medians[i])
            progress.animateTo(1f, tween(durationMillis = (250 + len * 0.9f).toInt().coerceAtMost(1100), easing = LinearEasing))
            delay(120)
        }
        current = data.strokes.size
    }
    // Phóng nét theo cỡ khung một lần rồi giữ lại; mỗi khung hình chỉ còn việc vẽ.
    Spacer(modifier.fillMaxWidth().aspectRatio(1f).drawWithCache {
        val scale = size.width / 1024f
        val shapes = data.strokes.map { scaled(it, scale) }
        val lines = data.medians.map { PathMeasure(medianPath(it, scale), false) }
        val pen = Stroke(width = 120f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val partial = android.graphics.Path()
        onDrawBehind {
            grid(gridColor)
            shapes.forEach { drawPath(it, outlineColor) }
            for (i in 0 until minOf(current, shapes.size)) drawPath(shapes[i], inkColor)
            if (current < shapes.size) {
                partial.rewind()
                lines[current].getSegment(0f, lines[current].length * progress.value, partial, true)
                clipPath(shapes[current]) { drawPath(partial.asComposePath(), inkColor, style = pen) }
            }
        }
    })
}

private fun medianLength(points: List<Offset>): Float =
    points.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum()

private fun resample(points: List<Offset>, n: Int = 16): List<Offset> {
    if (points.size < 2) return List(n) { points.firstOrNull() ?: Offset.Zero }
    val total = medianLength(points)
    if (total == 0f) return List(n) { points.first() }
    val step = total / (n - 1)
    val out = mutableListOf(points.first())
    var acc = 0f
    var i = 1
    var prev = points.first()
    while (i < points.size && out.size < n) {
        val cur = points[i]
        val d = hypot(cur.x - prev.x, cur.y - prev.y)
        if (acc + d >= step && d > 0f) {
            val t = (step - acc) / d
            val q = Offset(prev.x + t * (cur.x - prev.x), prev.y + t * (cur.y - prev.y))
            out += q
            prev = q
            acc = 0f
        } else {
            acc += d
            prev = cur
            i++
        }
    }
    while (out.size < n) out += points.last()
    return out
}

/** So khớp nét người dùng vẽ (toạ độ 1024) với trung tuyến của nét cần viết. */
fun strokeMatches(user: List<Offset>, median: List<Offset>): Boolean {
    if (user.isEmpty()) return false
    val medLen = medianLength(median)
    val userLen = medianLength(user)
    // Nét chấm rất ngắn: chỉ cần đặt bút gần đúng chỗ.
    if (medLen < 120f) {
        val center = median[median.size / 2]
        return hypot(user.first().x - center.x, user.first().y - center.y) < 200f && userLen < 450f
    }
    val a = resample(user)
    val b = resample(median)
    val avg = a.zip(b).map { (p, q) -> hypot(p.x - q.x, p.y - q.y) }.average()
    val startOk = hypot(a.first().x - b.first().x, a.first().y - b.first().y) < 220f
    val endOk = hypot(a.last().x - b.last().x, a.last().y - b.last().y) < 220f
    val dirOk = (a.last().x - a.first().x) * (b.last().x - b.first().x) + (a.last().y - a.first().y) * (b.last().y - b.first().y) > 0
    val lenOk = userLen > medLen * 0.35f && userLen < max(medLen * 2.5f, 300f)
    return avg < 170.0 && startOk && endOk && dirOk && lenOk
}

/**
 * Bảng luyện viết: người học vẽ từng nét theo đúng thứ tự.
 * Sai 3 lần ở một nét thì nét đó được gợi ý nhấp nháy.
 */
@Composable
fun StrokeQuiz(
    data: StrokeData,
    resetKey: Int,
    showOutline: Boolean,
    inkColor: Color,
    outlineColor: Color,
    hintColor: Color,
    userColor: Color,
    gridColor: Color,
    onProgress: (done: Int, mistakes: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var done by remember(resetKey, data) { mutableIntStateOf(0) }
    var mistakes by remember(resetKey, data) { mutableIntStateOf(0) }
    var missesThisStroke by remember(resetKey, data) { mutableIntStateOf(0) }
    val drawing = remember(resetKey, data) { mutableStateListOf<Offset>() }
    var hint by remember(resetKey, data) { mutableStateOf(false) }
    // Nét vừa viết đúng: nét mẫu hiện dần lên thay chỗ nét tay.
    val settle = remember(resetKey, data, done) { Animatable(if (done > 0) 0f else 1f) }
    LaunchedEffect(settle) { settle.animateTo(1f, tween(Motion.MID)) }

    LaunchedEffect(hint) {
        if (hint) { delay(900); hint = false }
    }

    Spacer(
        modifier.fillMaxWidth().aspectRatio(1f).pointerInput(resetKey, data) {
            // Tự bắt cảm ứng (thay vì detectDragGestures) để: nhận cả nét chấm rất ngắn,
            // và không để khung cuộn của màn hình "cướp" nét vẽ dọc.
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                drawing.clear()
                drawing.add(down.position)
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.pressed) drawing.add(change.position)
                    change.consume()
                    if (!change.pressed) break
                }
                if (done < data.strokes.size) {
                    val k = 1024f / size.width
                    val pts = drawing.map { Offset(it.x * k, it.y * k) }
                    val enough = pts.size >= 2 || data.medians[done].let { medianLength(it) < 120f }
                    if (enough && strokeMatches(if (pts.size == 1) pts + pts else pts, data.medians[done])) {
                        done++
                        missesThisStroke = 0
                    } else {
                        mistakes++
                        missesThisStroke++
                        if (missesThisStroke >= 3) hint = true
                    }
                    onProgress(done, mistakes)
                }
                drawing.clear()
            }
        }.drawWithCache {
            val scale = size.width / 1024f
            val shapes = data.strokes.map { scaled(it, scale) }
            val pen = Stroke(width = 56f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
            onDrawBehind {
                grid(gridColor)
                if (showOutline) shapes.forEach { drawPath(it, outlineColor) }
                for (i in 0 until done) drawPath(shapes[i], inkColor, alpha = if (i == done - 1) settle.value else 1f)
                if (hint && done < shapes.size) drawPath(shapes[done], hintColor)
                if (drawing.size > 1) {
                    val p = Path()
                    drawing.forEachIndexed { i, o -> if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y) }
                    drawPath(p, userColor, style = pen)
                }
            }
        },
    )
}
