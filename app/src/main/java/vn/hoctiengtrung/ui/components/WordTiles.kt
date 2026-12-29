package vn.hoctiengtrung.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import vn.hoctiengtrung.ui.theme.extraColors
import kotlin.math.max
import kotlin.math.roundToInt

// Bài ghép từ: khung câu ở trên, các ô chữ ở dưới. Bản web: web/src/ui/tiles.tsx + data/tiles.ts (giữ 1:1).
// Mỗi từ là MỘT ô suốt cả bài, chỉ đổi vị trí vẽ: chạm thì bay vào / ra, kéo thì đi theo ngón tay.

class Flow(val at: List<Offset>, val rows: Int)

/** Xếp các ô bề rộng [w] thành hàng rộng tối đa [max]. [rowH] = chiều cao một hàng gồm cả khe. */
fun flow(w: List<Float>, max: Float, gap: Float, rowH: Float, center: Boolean): Flow {
    val at = mutableListOf<Offset>()
    var rows = 0
    var i = 0
    while (i < w.size) {
        var end = i + 1
        var width = w[i]
        while (end < w.size && width + gap + w[end] <= max) width += gap + w[end++]
        var x = if (center) max(0f, (max - width) / 2) else 0f
        while (i < end) { at += Offset(x, rows * rowH); x += w[i++] + gap }
        rows++
    }
    return Flow(at, rows)
}

/** Thả ô có tâm ở ([cx], [cy]) thì chen vào vị trí thứ mấy trong hàng ô [w] (xếp từ trái). */
fun dropAt(w: List<Float>, max: Float, gap: Float, rowH: Float, cx: Float, cy: Float): Int {
    flow(w, max, gap, rowH, false).at.forEachIndexed { k, p ->
        if (cy < p.y || (cy < p.y + rowH && cx < p.x + w[k] / 2)) return k
    }
    return w.size
}

private class Drag(val i: Int, val order: List<Int>)

/** Chỗ của một ô. Lúc kéo thì vẽ theo [finger], buông ra thì [at] bay tiếp từ đó. */
private class Tile {
    var at: Animatable<Offset, AnimationVector2D>? = null
    var finger by mutableStateOf(Offset.Zero)
    var follow by mutableStateOf(false)
    var held = false
    private var dropped = false
    private var target = Offset.Zero

    val now: Offset get() = if (follow) finger else at?.value ?: target

    fun grab() { finger = now; held = true; follow = true }
    fun drop() { held = false; dropped = true }

    fun goTo(p: Offset, scope: CoroutineScope) {
        // Lần đặt chỗ đầu tiên không được bay từ góc màn hình ra.
        val a = at ?: Animatable(p, Offset.VectorConverter).also { at = it; target = p }
        if (held || (p == target && !dropped)) return
        target = p
        val from = dropped
        dropped = false
        scope.launch {
            if (from) { a.snapTo(finger); follow = false }
            a.animateTo(p, spring(.84f, 480f, Offset(.5f, .5f)))
        }
    }
}

/** Số đo của lần dựng gần nhất, để tính chỗ thả. */
private class Geo { var w = emptyList<Float>(); var h = 0f; var inner = 0f; var trayH = 0f; var pad = 0f; var gap = 0f }

/**
 * [picked] = chỉ số các từ trong khung, theo thứ tự. [bank] = thứ tự các ô ở dưới.
 * [tail] = dấu cuối câu, hiện khi đã ghép đủ. [showBank] = false: thu phần dưới lại (đã chấm xong).
 * [onPick]: gọi khi một từ vừa được đưa vào khung.
 */
@Composable
fun WordTiles(
    tokens: List<String>, picked: List<Int>, onPicked: (List<Int>) -> Unit, modifier: Modifier = Modifier,
    bank: List<Int> = tokens.indices.toList(), onPick: (Int) -> Unit = {}, enabled: Boolean = true, showBank: Boolean = true,
    hint: String? = null, tail: String = "",
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val tiles = remember(tokens) { List(tokens.size) { Tile() } }
    val geo = remember { Geo() }
    var drag by remember(tokens) { mutableStateOf<Drag?>(null) }
    var top by remember(tokens) { mutableIntStateOf(-1) }
    val nowPicked by rememberUpdatedState(picked)
    val nowOnPicked by rememberUpdatedState(onPicked)
    val nowOnPick by rememberUpdatedState(onPick)
    val order = drag?.order ?: picked
    val full = tail.isNotEmpty() && order.size == tokens.size
    val open by animateFloatAsState(if (showBank) 1f else 0f, tween(Motion.SLOW, easing = Motion.out), label = "bank")
    val hinted by animateFloatAsState(if (order.isEmpty()) 1f else 0f, tween(Motion.MID), label = "hint")
    val tailed by animateFloatAsState(if (full) 1f else 0f, tween(Motion.MID), label = "tail")
    val haptic = LocalHapticFeedback.current
    val haptics by rememberUpdatedState(LocalSettings.current.haptics)

    // Chấm bài trong lúc tay kia còn giữ một ô: bỏ lượt kéo, ô về chỗ cũ.
    LaunchedEffect(enabled) { if (!enabled) drag?.let { tiles[it.i].drop(); drag = null } }

    fun toggle(i: Int) {
        top = i
        if (i in nowPicked) nowOnPicked(nowPicked - i) else { nowOnPicked(nowPicked + i); nowOnPick(i) }
    }
    fun move(i: Int, by: Offset) {
        val t = tiles[i]
        t.finger += by
        val cy = t.finger.y + geo.h / 2
        val rest = (drag?.order ?: nowPicked) - i
        val next = if (cy > geo.trayH + geo.pad / 2) rest else rest.toMutableList().apply {
            add(dropAt(rest.map { geo.w[it] }, geo.inner, geo.gap, geo.h + geo.gap, t.finger.x + geo.w[i] / 2 - geo.pad, cy - geo.pad), i)
        }
        if (drag?.i != i || next != drag?.order) drag = Drag(i, next)
    }
    fun drop(i: Int, keep: Boolean) {
        val o = drag?.takeIf { it.i == i }?.order
        tiles[i].drop()
        drag = null
        if (!keep || o == null || o == nowPicked) return
        val fresh = i !in nowPicked
        nowOnPicked(o)
        if (fresh) nowOnPick(i)
    }

    Layout(
        contents = listOf(
            { Tray() },
            { bank.forEach { Box(Modifier.graphicsLayer { alpha = open }.border(1.5.dp, cs.outlineVariant, RoundedCornerShape(12.dp))) } },
            { if (hint != null) Text(hint, Modifier.graphicsLayer { alpha = hinted }, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center) },
            { if (tail.isNotEmpty()) Text(tail, Modifier.graphicsLayer { alpha = tailed }, style = MaterialTheme.typography.headlineSmall) },
            {
                tokens.forEachIndexed { i, text ->
                    key(i) {
                        val placed = i in order
                        Box(
                            Modifier.graphicsLayer { alpha = if (placed) 1f else open }.semantics { selected = placed }.pointerInput(tokens, enabled) {
                                if (enabled) detectDragGestures(
                                    onDragStart = {
                                        if (drag == null) {
                                            tiles[i].grab()
                                            top = i
                                            if (haptics) haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                            drag = Drag(i, nowPicked)
                                        }
                                    },
                                    onDrag = { c, by -> c.consume(); if (drag?.i == i) move(i, by) },
                                    onDragEnd = { if (drag?.i == i) drop(i, true) },
                                    onDragCancel = { if (drag?.i == i) drop(i, false) },
                                )
                            },
                        ) { WordToken(text, { toggle(i) }, enabled, placed, lifted = drag?.i == i) }
                    }
                }
            },
        ),
        modifier = modifier.fillMaxWidth(),
    ) { (tray, slots, hints, tails, words), constraints ->
        // Đọc ở đây để buông tay là dựng lại, kể cả khi thứ tự không đổi.
        drag
        val pad = 14.dp.toPx()
        val gap = 8.dp.toPx()
        val width = constraints.maxWidth
        val inner = width - 2 * pad
        val ps = words.map { it.measure(Constraints(maxWidth = inner.roundToInt())) }
        val w = ps.map { it.width.toFloat() }
        val h = (ps.maxOfOrNull { it.height } ?: 0).toFloat()
        val rowH = h + gap
        val tailP = tails.map { it.measure(Constraints()) }.firstOrNull()
        val up = flow(order.map { w[it] } + if (full && tailP != null) listOf(tailP.width.toFloat()) else emptyList(), inner, gap, rowH, false)
        val down = flow(bank.map { w[it] }, inner, gap, rowH, true)
        // Khung cao sẵn bằng phần ô ở dưới, nên đưa từ vào không đẩy cả màn hình xuống.
        val trayH = maxOf(1, up.rows, down.rows) * rowH - gap + 2 * pad
        val bankY = trayH + 16.dp.toPx()
        geo.w = w; geo.h = h; geo.inner = inner; geo.trayH = trayH; geo.pad = pad; geo.gap = gap

        val inset = Offset(pad, pad)
        ps.indices.forEach { i ->
            val k = order.indexOf(i)
            tiles[i].goTo(if (k >= 0) inset + up.at[k] else Offset(pad, bankY) + down.at[bank.indexOf(i)], scope)
        }
        val trayP = tray.first().measure(Constraints.fixed(width, trayH.roundToInt()))
        val slotP = slots.mapIndexed { n, m -> m.measure(Constraints.fixed(ps[bank[n]].width, (h - 4.dp.toPx()).roundToInt())) }
        val hintP = hints.map { it.measure(Constraints(maxWidth = inner.roundToInt())) }.firstOrNull()
        val height = trayH + (bankY + down.rows * rowH - gap - trayH) * open
        layout(width, height.roundToInt()) {
            trayP.place(0, 0)
            slotP.forEachIndexed { n, p -> p.place((pad + down.at[n].x).roundToInt(), (bankY + down.at[n].y).roundToInt()) }
            hintP?.place((width - hintP.width) / 2, ((trayH - hintP.height) / 2).roundToInt())
            if (full && tailP != null) (inset + up.at[order.size]).let { tailP.place(it.x.roundToInt(), (it.y + (h - tailP.height) / 2).roundToInt()) }
            // Chỉ đọc vị trí lúc vẽ: mỗi khung hình không phải dựng hay đo lại gì.
            ps.forEachIndexed { i, p ->
                p.placeWithLayer(0, 0, zIndex = if (drag?.i == i) 3f else if (i == top) 2f else 1f) {
                    val at = tiles[i].now
                    translationX = at.x
                    translationY = at.y
                }
            }
        }
    }
}

/** Khung nét đứt chứa câu đang ghép. */
@Composable
private fun Tray() {
    val line = extraColors.grid
    Box(
        Modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).drawBehind {
            drawRoundRect(
                line, cornerRadius = CornerRadius(16.dp.toPx()),
                style = Stroke(3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
            )
        },
    )
}

/** Một ô chữ. [placed]: đang ở trong khung câu, [lifted]: đang được kéo. */
@Composable
private fun WordToken(text: String, onClick: () -> Unit, enabled: Boolean, placed: Boolean, lifted: Boolean) {
    val cs = MaterialTheme.colorScheme
    val spec = tween<androidx.compose.ui.graphics.Color>(Motion.MID)
    val fill by animateColorAsState(if (placed) cs.primaryContainer else cs.surfaceContainerLowest, spec, label = "fill")
    val ink by animateColorAsState(if (placed) cs.onPrimaryContainer else cs.onSurface, spec, label = "ink")
    val line by animateColorAsState(if (placed) cs.primary else cs.outlineVariant, spec, label = "line")
    val lift by animateFloatAsState(if (lifted) 1f else 0f, tween(Motion.FAST, easing = Motion.out), label = "lift")
    PressSurface(
        onClick, Modifier.graphicsLayer { scaleX = 1 + .07f * lift; scaleY = scaleX; shadowElevation = 10.dp.toPx() * lift; shape = RoundedCornerShape(12.dp) },
        enabled, RoundedCornerShape(12.dp), container = fill, contentColor = ink, edge = line, border = BorderStroke(1.5.dp, line),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp), minHeight = 44.dp,
    ) { Text(text, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal) }
}
