package vn.hoctiengtrung.ui.components

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import vn.hoctiengtrung.ui.theme.extraColors

// Bộ thành phần dùng chung. Bản web: ui/components.tsx, ui/feedback.tsx và styles.css.
// Button, FilledTonalButton, OutlinedButton, LinearProgressIndicator ở đây thay cho bản của Material
// (cùng tham số): import từ package này, không import từ material3.

/** Chuyển động: chạm 90–120ms, đổi trạng thái 220ms, đổi màn 280ms. */
object Motion {
    const val MID = 220
    const val SLOW = 280
    val out = CubicBezierEasing(.2f, .8f, .2f, 1f)
    val spring = CubicBezierEasing(.34f, 1.56f, .64f, 1f)
}

private val EDGE = 4.dp

/** Khối bấm có gờ dưới, lún xuống khi bấm: tay cảm được "đã bấm" trước cả khi màn hình đổi. */
@Composable
fun PressSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(16.dp),
    container: Color,
    contentColor: Color,
    edge: Color,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    minHeight: Dp = 48.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val down by animateDpAsState(if (pressed) EDGE else 0.dp, tween(90), label = "press")
    Box(modifier, propagateMinConstraints = true) {
        Box(Modifier.matchParentSize().padding(top = EDGE).background(edge, shape))
        Row(
            Modifier.padding(bottom = EDGE).offset { androidx.compose.ui.unit.IntOffset(0, down.roundToPx()) }
                .clip(shape).background(container).then(if (border != null) Modifier.border(border, shape) else Modifier)
                .clickable(source, androidx.compose.material3.ripple(), enabled, role = Role.Button, onClick = onClick)
                .defaultMinSize(minHeight = minHeight).padding(contentPadding),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
            }
        }
    }
}

@Composable
fun Button(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = RoundedCornerShape(16.dp),
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val bg = MaterialTheme.colorScheme.background
    val c = if (enabled) colors.containerColor else colors.containerColor.copy(alpha = .45f).compositeOver(bg)
    PressSurface(onClick, modifier, enabled, shape, c, if (enabled) colors.contentColor else colors.contentColor.copy(alpha = .75f), lerp(c, Color(0xFF0A1433), .28f), null, contentPadding, content = content)
}

@Composable
fun FilledTonalButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = RoundedCornerShape(16.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val a = if (enabled) 1f else .5f
    PressSurface(
        onClick, modifier, enabled, shape, cs.primaryContainer.copy(alpha = a).compositeOver(cs.background), cs.onPrimaryContainer.copy(alpha = a),
        lerp(cs.primaryContainer, cs.primary, .28f).copy(alpha = a).compositeOver(cs.background), null, contentPadding, content = content,
    )
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = RoundedCornerShape(16.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    PressSurface(
        onClick, modifier, enabled, shape, cs.surfaceContainerLowest, if (enabled) cs.primary else cs.onSurfaceVariant.copy(alpha = .5f),
        cs.outlineVariant, BorderStroke(1.5.dp, cs.outlineVariant), contentPadding, content = content,
    )
}

/** Thanh tiến độ: dày, bo tròn, chạy mượt tới giá trị mới, đủ 100% thì chuyển màu ngọc. */
@Composable
fun LinearProgressIndicator(progress: () -> Float, modifier: Modifier = Modifier, color: Color = Color.Unspecified, height: Dp = 10.dp) {
    val p = progress().coerceIn(0f, 1f)
    val v by animateFloatAsState(p, tween(450, easing = Motion.out), label = "progress")
    val fill = if (color != Color.Unspecified) color else if (p >= 1f) extraColors.ok else MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.height(height).semantics { progressBarRangeInfo = ProgressBarRangeInfo(p, 0f..1f) }) {
        val r = size.height / 2
        drawLine(track, Offset(r, r), Offset(size.width - r, r), size.height, StrokeCap.Round)
        if (v > 0f) drawLine(fill, Offset(r, r), Offset(r + (size.width - 2 * r) * v, r), size.height, StrokeCap.Round)
    }
}

/** Vòng tròn tiến độ, nội dung ở giữa. */
@Composable
fun Ring(value: Float, size: Dp = 56.dp, width: Dp = 7.dp, color: Color = Color.Unspecified, content: @Composable () -> Unit) {
    val p = value.coerceIn(0f, 1f)
    val v by animateFloatAsState(p, tween(600, easing = Motion.out), label = "ring")
    val fill = if (color != Color.Unspecified) color else if (p >= 1f) extraColors.ok else MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize().padding(width / 2)) {
            drawArc(track, 0f, 360f, false, style = Stroke(width.toPx()))
            if (v > 0f) drawArc(fill, -90f, 360f * v, false, style = Stroke(width.toPx(), cap = StrokeCap.Round))
        }
        content()
    }
}

/** Một chữ Hán trong ô 田字格 như giấy tập viết: ô chuẩn giúp thấy rõ tỉ lệ và vị trí từng nét. */
@Composable
fun Zi(ch: String, size: Dp, grid: Color = extraColors.grid, container: Color = MaterialTheme.colorScheme.surfaceContainerLowest, color: Color = MaterialTheme.colorScheme.onSurface) {
    val shape = RoundedCornerShape(size * .1f)
    Box(
        Modifier.size(size).clip(shape).background(container).drawBehind {
            val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
            drawLine(grid, Offset(0f, center.y), Offset(this.size.width, center.y), 1.dp.toPx(), pathEffect = dash)
            drawLine(grid, Offset(center.x, 0f), Offset(center.x, this.size.height), 1.dp.toPx(), pathEffect = dash)
        }.border(1.5.dp, grid, shape),
        contentAlignment = Alignment.Center,
    ) {
        // Cỡ chữ theo ô (dp), không theo cỡ chữ hệ thống, để chữ không tràn khỏi ô.
        val fs = with(androidx.compose.ui.platform.LocalDensity.current) { (size * .74f).toSp() }
        Text(ch, color = color, maxLines = 1, softWrap = false, style = TextStyle(fontSize = fs, lineHeight = fs, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)))
    }
}

/** Chữ Hán lớn, mỗi chữ một ô. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HanziTiles(text: String, modifier: Modifier = Modifier, small: Boolean = false) {
    val units = remember(text) { text.codePoints().toArray().map { String(Character.toChars(it)) } }
    val size = when { units.size > 4 -> 54.dp; units.size == 4 -> 70.dp; units.size == 3 || small -> 88.dp; units.size == 2 -> 104.dp; else -> 136.dp }
    FlowRow(
        modifier.clearAndSetSemantics { contentDescription = text },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { units.forEach { Zi(it, size) } }
}

/** Nút loa: vòng sóng lan ra khi bấm. */
@Composable
fun PlayIconButton(onPlay: () -> Unit, modifier: Modifier = Modifier, size: Dp = 44.dp, label: String = "Phát âm") {
    var plays by remember { mutableIntStateOf(0) }
    val wave = remember { Animatable(1f) }
    LaunchedEffect(plays) { if (plays > 0) { wave.snapTo(0f); wave.animateTo(1f, tween(900, easing = Motion.out)) } }
    val cs = MaterialTheme.colorScheme
    Box(
        modifier.size(size).drawBehind {
            listOf(0f, .2f).forEach { lag ->
                val t = ((wave.value - lag) / (1f - lag)).coerceIn(0f, 1f)
                if (wave.value < 1f && t > 0f) drawCircle(cs.primary, this.size.minDimension / 2 * (1 + .5f * t), alpha = .7f * (1 - t), style = Stroke(2.dp.toPx()))
            }
        }.clip(CircleShape).background(cs.primaryContainer).clickable(role = Role.Button) { onPlay(); plays++ },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = label, tint = cs.primary, modifier = Modifier.size(size * .48f)) }
}

/** Một lựa chọn trắc nghiệm. Đúng nảy nhẹ, sai lắc; có dấu ✓ / ✗ để không chỉ phân biệt bằng màu. */
@Composable
fun AnswerOption(
    mark: AnswerMark, dim: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, picked: Boolean = false, enabled: Boolean = true,
    start: Boolean = false, content: @Composable RowScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val x = extraColors
    val bg by animateColorAsState(
        when { mark == AnswerMark.CORRECT -> x.okContainer; mark == AnswerMark.WRONG -> cs.errorContainer; picked -> cs.primaryContainer; else -> cs.surfaceContainerLowest },
        tween(Motion.MID), label = "opt",
    )
    val line = when { mark == AnswerMark.CORRECT -> x.ok; mark == AnswerMark.WRONG -> cs.error; picked -> cs.primary; else -> cs.outlineVariant }
    val fg = when { mark == AnswerMark.CORRECT -> x.onOkContainer; mark == AnswerMark.WRONG -> cs.onErrorContainer; picked -> cs.onPrimaryContainer; else -> cs.onSurface }
    val view = remember { BringIntoViewRequester() }
    // Đáp án đúng không được nằm khuất sau bảng kết quả.
    LaunchedEffect(mark) { if (mark == AnswerMark.CORRECT && !start) { delay(Motion.SLOW.toLong()); view.bringIntoView() } }
    val alpha by animateFloatAsState(if (dim) .5f else 1f, tween(Motion.MID), label = "dim")
    PressSurface(
        onClick, modifier.bringIntoViewRequester(view).answerMotion(mark).graphicsLayer { this.alpha = alpha }.fillMaxWidth(), enabled,
        container = bg, contentColor = fg, edge = line, border = BorderStroke(1.5.dp, line), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp), minHeight = 56.dp,
    ) {
        if (!start) Box(Modifier.size(24.dp))
        Row(
            Modifier.weight(1f).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (start) Arrangement.Start else Arrangement.Center,
        ) { ProvideTextStyle(MaterialTheme.typography.bodyLarge) { content() } }
        Box(Modifier.size(24.dp)) { if (mark != AnswerMark.NONE) PopIcon(mark == AnswerMark.CORRECT) }
    }
}

@Composable
private fun PopIcon(ok: Boolean, tint: Color = if (ok) extraColors.ok else MaterialTheme.colorScheme.error) {
    val s = remember { Animatable(0f) }
    LaunchedEffect(Unit) { s.animateTo(1f, tween(Motion.SLOW, easing = Motion.spring)) }
    Icon(
        if (ok) Icons.Filled.Check else Icons.Filled.Close, contentDescription = if (ok) "Đúng" else "Sai", tint = tint,
        modifier = Modifier.graphicsLayer { scaleX = s.value; scaleY = s.value },
    )
}

/** Bảng đúng / sai trượt lên từ cuối màn, kèm nút đi tiếp. Đặt ở bottomBar của Scaffold. */
@Composable
fun AnswerSheet(ok: Boolean, next: String, onNext: () -> Unit, content: (@Composable () -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    val x = extraColors
    val up = remember { Animatable(1f) }
    LaunchedEffect(Unit) { up.animateTo(0f, tween(Motion.SLOW, easing = Motion.out)) }
    val fg = if (ok) x.onOkContainer else cs.onErrorContainer
    val main = if (ok) x.ok else cs.error
    Column(
        Modifier.fillMaxWidth().graphicsLayer { translationY = size.height * up.value }
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(if (ok) x.okContainer else cs.errorContainer)
            .navigationBarsPadding().padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides fg) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(main), contentAlignment = Alignment.Center) { PopIcon(ok, if (ok) x.okContainer else cs.errorContainer) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (ok) "Chính xác!" else "Chưa đúng", style = MaterialTheme.typography.titleLarge)
                    content?.invoke()
                }
            }
            Button(
                onClick = onNext, modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = main, contentColor = if (ok) x.onOk else cs.onError),
            ) { Text(next, style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** Thanh trên khi đang làm bài: chỉ còn nút thoát và tiến độ để không phân tâm. */
@Composable
fun StudyBar(title: String, step: Int, total: Int, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).statusBarsPadding().height(60.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.Filled.Close, contentDescription = "Thoát: $title") }
        LinearProgressIndicator(progress = { step.toFloat() / total.coerceAtLeast(1) }, modifier = Modifier.weight(1f), height = 12.dp)
        Text(
            "$step/$total", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        actions()
    }
}

/** Nội dung từng câu / từng thẻ: câu sau trượt vào từ phải, câu trước từ trái, luôn bắt đầu ở đầu trang. */
@Composable
fun StepContent(step: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit) {
    AnimatedContent(
        step, modifier.fillMaxSize(), label = "step",
        transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            (slideInHorizontally(tween(Motion.SLOW, easing = Motion.out)) { it / 5 * dir } + fadeIn(tween(Motion.MID))) togetherWith
                (slideOutHorizontally(tween(Motion.MID)) { -it / 5 * dir } + fadeOut(tween(120)))
        },
    ) { i -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) { content(i) } }
}

/** Mảnh từ trong bài sắp xếp câu. [used] = đã đưa lên câu, chỗ cũ để trống. */
@Composable
fun WordToken(text: String, onClick: () -> Unit, enabled: Boolean = true, placed: Boolean = false, used: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    val line = if (placed) cs.primary else cs.outlineVariant
    val grow = remember { Animatable(if (used) 1f else .86f) }
    LaunchedEffect(used) { grow.animateTo(1f, tween(Motion.MID, easing = Motion.spring)) }
    PressSurface(
        onClick, Modifier.graphicsLayer { scaleX = grow.value; scaleY = grow.value }, enabled && !used, RoundedCornerShape(12.dp),
        container = if (used) cs.background else if (placed) cs.primaryContainer else cs.surfaceContainerLowest,
        contentColor = if (used) Color.Transparent else if (placed) cs.onPrimaryContainer else cs.onSurface,
        edge = if (used) Color.Transparent else line, border = BorderStroke(1.5.dp, line), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp), minHeight = 44.dp,
    ) { Text(text, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal) }
}

/** Khung nét đứt chứa câu đang ghép. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TokenTray(content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val line = extraColors.grid
    FlowRow(
        Modifier.fillMaxWidth().heightIn(min = 76.dp).clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainerLow).drawBehind {
            drawRoundRect(
                line, cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
                style = Stroke(3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
            )
        }.padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

/** Số đếm tăng dần tới giá trị ở màn kết quả. */
@Composable
fun countUp(value: Int): Int {
    val n = remember { Animatable(0f) }
    LaunchedEffect(value) { n.animateTo(value.toFloat(), tween(700, easing = FastOutSlowInEasing)) }
    return Math.round(n.value)
}
