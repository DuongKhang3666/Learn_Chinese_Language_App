package vn.hoctiengtrung.ui.review

import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import vn.hoctiengtrung.ui.components.PhaseContent
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import vn.hoctiengtrung.ui.components.countUp
import vn.hoctiengtrung.ui.components.PressSurface
import vn.hoctiengtrung.ui.components.PlayIconButton
import vn.hoctiengtrung.ui.components.Motion
import vn.hoctiengtrung.ui.components.LinearProgressIndicator
import vn.hoctiengtrung.ui.components.HanziTiles
import vn.hoctiengtrung.ui.theme.extraColors
import vn.hoctiengtrung.ui.components.Celebrate
import vn.hoctiengtrung.data.PathItem
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import vn.hoctiengtrung.ui.components.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.ReviewMode
import vn.hoctiengtrung.data.Repository
import vn.hoctiengtrung.data.StudyItem
import vn.hoctiengtrung.data.user.CardEntity
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.srs.Fsrs
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.HanziFace
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.LocalSettings
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.TtsWarning
import vn.hoctiengtrung.ui.components.WordDetails
import vn.hoctiengtrung.ui.quiz.shortMeaning
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import vn.hoctiengtrung.ui.quiz.PinyinVerdict
import vn.hoctiengtrung.ui.quiz.checkPinyin
import vn.hoctiengtrung.ui.quiz.effectiveMode

class ReviewVM(private val repo: Repository) : ViewModel() {
    private val queue = ArrayDeque<Pair<CardEntity, StudyItem>>()
    var current by mutableStateOf<Pair<CardEntity, StudyItem>?>(null); private set
    var revealed by mutableStateOf(false)
    var loading by mutableStateOf(true); private set
    var doneCount by mutableIntStateOf(0); private set
    var remaining by mutableIntStateOf(0); private set
    var previews by mutableStateOf<List<Long>>(emptyList()); private set
    var next by mutableStateOf<PathItem?>(null); private set
    /** Lần đánh giá gần nhất (thẻ trước khi đánh giá) để Hoàn tác. */
    var lastRated by mutableStateOf<Pair<CardEntity, StudyItem>?>(null); private set
    /** Kết quả gõ pinyin của thẻ hiện tại (null = chưa gõ). */
    var typed by mutableStateOf<Pair<String, PinyinVerdict>?>(null)
    var hint by mutableStateOf(false)
    private var fsrs: Fsrs? = null

    init { reload() }

    fun reload() {
        viewModelScope.launch {
            loading = true
            fsrs = repo.fsrs()
            queue.clear()
            queue.addAll(repo.dueQueue())
            next = repo.nextItem()
            lastRated = null
            advance()
            loading = false
        }
    }

    private fun advance() {
        current = queue.removeFirstOrNull()
        remaining = queue.size + if (current != null) 1 else 0
        revealed = false
        typed = null
        hint = false
        previews = current?.let { fsrs?.preview(it.first, System.currentTimeMillis()) } ?: emptyList()
    }

    /** Lần đổi thẻ gần nhất là Hoàn tác: thẻ quay về từ bên trái thay vì thẻ mới lên. */
    var undone by mutableStateOf(false); private set
    private var saving = false

    fun rate(rating: Int) {
        val (card, item) = current ?: return
        // Nút đánh giá còn mờ dần một nhịp sau khi bấm: bấm đúp không được tính cho thẻ sau.
        if (!revealed || saving) return
        saving = true
        viewModelScope.launch {
            val updated = repo.rate(card, rating)
            lastRated = card to item
            undone = false
            doneCount++
            // Thẻ còn trong bước học (vài phút) được hỏi lại ngay trong phiên này.
            if (updated.due - System.currentTimeMillis() < 20 * Fsrs.MIN_MS) {
                val pos = minOf(queue.size, 3 + (queue.size / 3))
                queue.add(pos, updated to item)
            }
            advance()
            saving = false
        }
    }

    /** Hoàn tác: trả thẻ về như trước khi đánh giá và hỏi lại thẻ đó. */
    fun undo() {
        val (before, item) = lastRated ?: return
        viewModelScope.launch {
            repo.undo(before)
            queue.removeAll { it.first.key == before.key }
            current?.let { queue.addFirst(it) }
            queue.addFirst(before to item)
            lastRated = null
            undone = true
            doneCount = (doneCount - 1).coerceAtLeast(0)
            advance()
        }
    }
}

@Composable
fun ReviewScreen(nav: Nav) {
    val container = LocalContainer.current
    val vm: ReviewVM = viewModel { ReviewVM(container.repository) }
    val settings = LocalSettings.current
    val scope = rememberCoroutineScope()
    var modeMenu by remember { mutableStateOf(false) }
    // Quay lại tab sau khi học bài mới: nạp lại hàng đợi nếu đang trống.
    LaunchedEffect(Unit) { if (!vm.loading && vm.current == null) vm.reload() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Ôn tập", style = MaterialTheme.typography.headlineSmall)
                if (!vm.loading) Text(
                    "Còn ${vm.remaining}, đã ôn ${vm.doneCount}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (vm.lastRated != null) {
                IconButton(onClick = { vm.undo() }) { Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Hoàn tác") }
            }
            Box {
                TextButton(onClick = { modeMenu = true }) { Text(settings.reviewMode.label); Icon(Icons.Filled.ExpandMore, contentDescription = null) }
                DropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                    ReviewMode.entries.forEach { m ->
                        DropdownMenuItem(
                            text = { Text(m.label) },
                            leadingIcon = { if (m == settings.reviewMode) Icon(Icons.Filled.Check, null) },
                            onClick = {
                                modeMenu = false
                                scope.launch { container.settings.update { it.copy(reviewMode = m) } }
                            },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Gõ pinyin trước khi xem đáp án") },
                        leadingIcon = { Checkbox(checked = settings.typePinyin, onCheckedChange = null) },
                        onClick = {
                            modeMenu = false
                            scope.launch { container.settings.update { it.copy(typePinyin = !it.typePinyin) } }
                        },
                    )
                }
            }
        }

        val cur = vm.current
        if (cur != null && vm.doneCount > 0) LinearProgressIndicator(
            { vm.doneCount.toFloat() / (vm.doneCount + vm.remaining) }, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
        )
        PhaseContent(if (vm.loading) "loading" else if (cur == null) "done" else "card", Modifier.weight(1f)) { stage ->
            when (stage) {
                "loading" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                "done" -> Finished(vm, nav)
                else -> CardStage(vm, nav)
            }
        }
    }
}

/** Những gì thẻ đang hiện; giữ riêng để thẻ vừa đánh giá vẫn nguyên vẹn trong lúc trượt ra. */
private data class Shown(val card: CardEntity, val item: StudyItem, val revealed: Boolean, val typed: Pair<String, PinyinVerdict>?, val remaining: Int) {
    val key get() = "${item.key}-${card.reps}-${card.due}"
}

@Composable
private fun CardStage(vm: ReviewVM, nav: Nav) {
    val settings = LocalSettings.current
    val speaker = LocalContainer.current.speaker
    val last = remember { arrayOfNulls<Shown>(1) }
    val shown = vm.current?.let { (c, i) -> Shown(c, i, vm.revealed, vm.typed, vm.remaining) } ?: last[0] ?: return
    last[0] = shown
    val mode = effectiveMode(settings.reviewMode, shown.item.key, shown.card.reps)
    LaunchedEffect(shown.item.key, shown.card.reps, vm.revealed) {
        val front = !vm.revealed
        val shouldSpeak = when (mode) {
            ReviewMode.LISTEN -> front
            else -> !front && settings.autoPlayAudio
        }
        if (shouldSpeak && vm.current != null) speaker.speak(shown.item.hanzi)
    }
    Column(Modifier.fillMaxSize()) {
        TtsWarning(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
        // Thẻ vừa đánh giá trượt ra bên trái, thẻ sau từ dưới xấp nhô lên; Hoàn tác thì ngược lại. Mỗi thẻ tự cuộn từ đầu.
        AnimatedContent(
            shown, Modifier.weight(1f), contentKey = { it.key }, label = "card",
            transitionSpec = {
                val t = if (vm.undone) (slideInHorizontally(tween(Motion.SLOW, easing = Motion.out)) { -it / 2 } + fadeIn(tween(Motion.MID))) togetherWith
                    (slideOutVertically(tween(Motion.MID)) { it / 40 } + fadeOut(tween(Motion.FAST)))
                else (slideInVertically(tween(Motion.SLOW, easing = Motion.out)) { it / 40 } + scaleIn(tween(Motion.SLOW, easing = Motion.out), initialScale = .95f) + fadeIn(tween(Motion.MID))) togetherWith
                    (slideOutHorizontally(tween(Motion.MID)) { -it / 2 } + fadeOut(tween(Motion.MID)))
                t.apply { targetContentZIndex = -vm.doneCount.toFloat() }
            },
        ) { s ->
            val m = effectiveMode(settings.reviewMode, s.item.key, s.card.reps)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
                    .clickable(remember { MutableInteractionSource() }, null, enabled = !settings.typePinyin && s.key == shown.key) { vm.revealed = true },
            ) {
                ReviewCard(if (s.key == shown.key) s.remaining else 1, s.revealed) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!s.revealed) {
                            Spacer(Modifier.height(48.dp))
                            Front(s.item, m, vm.hint, onHint = { vm.hint = true }) { speaker.speak(s.item.hanzi) }
                            Spacer(Modifier.height(48.dp))
                            if (!settings.typePinyin) Text("Chạm để xem đáp án", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
                        } else {
                            s.typed?.let { TypedResult(it.first, it.second, s.item.pinyin) }
                            WordDetails(s.item, Modifier.fillMaxWidth(), onWrite = { nav.go(Routes.writing(it)) })
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
        AnimatedContent(
            if (vm.revealed) "rate" else if (settings.typePinyin) "type" else "show", label = "footer",
            transitionSpec = { fadeIn(tween(Motion.FAST, delayMillis = 40)) togetherWith fadeOut(tween(60)) },
        ) { foot ->
            when (foot) {
                "rate" -> RatingButtons(vm.previews) { vm.rate(it) }
                "type" -> PinyinInput(shown.item.key) { text ->
                    vm.typed = if (text.isBlank()) null else text to checkPinyin(text, shown.item.pinyin)
                    vm.revealed = true
                }
                else -> Button(
                    onClick = { vm.revealed = true },
                    modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
                ) { Text("Hiện đáp án") }
            }
        }
    }
}

/** Thẻ ôn: lật khi xem đáp án; mép các thẻ phía sau cho biết còn bao nhiêu. */
@Composable
private fun ReviewCard(remaining: Int, revealed: Boolean, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val turn = remember(revealed) { Animatable(if (revealed) 0f else 1f) }
    LaunchedEffect(revealed) { turn.animateTo(1f, tween(Motion.SLOW, easing = Motion.out)) }
    val behind = (remaining - 1).coerceIn(0, 2)
    Box(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        for (n in behind downTo 1) Box(
            Modifier.matchParentSize().offset(y = (7 * n).dp).padding(horizontal = (14 * n).dp).alpha(if (n == 1) .85f else .55f)
                .background(cs.surfaceContainerLowest, RoundedCornerShape(20.dp)).border(1.dp, cs.outlineVariant, RoundedCornerShape(20.dp)),
        )
        Box(Modifier.graphicsLayer {
            val t = turn.value
            cameraDistance = 14f * density; rotationY = -80f * (1 - t); alpha = .3f + .7f * t
        }) { SectionCard(Modifier.heightIn(min = 320.dp)) { content() } }
    }
}

@Composable
private fun Front(item: StudyItem, mode: ReviewMode, hint: Boolean, onHint: () -> Unit, onSpeak: () -> Unit) {
    when (mode) {
        ReviewMode.VI_TO_ZH -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(shortMeaning(item.meaning), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text("${item.hanzi.length} chữ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
            if (hint) {
                Text(
                    if (item.hanViet.isNotBlank()) "Hán Việt: ${item.hanViet.uppercase()}" else "Bắt đầu bằng: ${item.pinyin.take(1)}…",
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary,
                )
            } else {
                TextButton(onClick = onHint) { Text("Gợi ý") }
            }
        }
        ReviewMode.ZH_TO_VI, ReviewMode.MIXED -> HanziFace(item)
        ReviewMode.LISTEN -> PlayIconButton(onSpeak, size = 96.dp, label = "Nghe lại")
    }
}

@Composable
private fun PinyinInput(key: String, onSubmit: (String) -> Unit) {
    var text by remember(key) { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        OutlinedTextField(
            value = text, onValueChange = { text = it },
            label = { Text("Gõ pinyin (vd: hao3 hoặc hao)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSubmit(text) }),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { onSubmit("") }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Không nhớ") }
            Button(onClick = { onSubmit(text) }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Kiểm tra") }
        }
    }
}

@Composable
private fun TypedResult(input: String, verdict: PinyinVerdict, target: String) {
    val (text, color) = when (verdict) {
        PinyinVerdict.OK -> "✓ Đúng: $input" to extraColors.ok
        PinyinVerdict.TONE -> "Đúng âm, sai thanh: $input → $target · nên chọn Khó hoặc Quên" to extraColors.hard
        PinyinVerdict.WRONG -> "✗ Bạn gõ: $input → $target · nên chọn Quên" to MaterialTheme.colorScheme.error
    }
    Text(text, color = color, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
}

/** Bốn mức nhớ: nền nhạt, chữ đậm, để mắt vẫn ở thẻ chứ không ở nút. */
@Composable
private fun RatingButtons(previews: List<Long>, onRate: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val x = extraColors
    val kinds = listOf(
        Triple("Quên", cs.error, cs.errorContainer), Triple("Khó", x.hard, x.hardContainer),
        Triple("Được", x.ok, x.okContainer), Triple("Dễ", cs.primary, cs.primaryContainer),
    )
    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        kinds.forEachIndexed { i, (label, fg, bg) ->
            PressSurface(
                { onRate(i + 1) }, Modifier.weight(1f).height(66.dp), container = bg, contentColor = fg, edge = lerp(bg, fg, .3f),
                contentPadding = PaddingValues(4.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.titleSmall)
                    previews.getOrNull(i)?.let { Text(Fsrs.formatInterval(it), style = MaterialTheme.typography.labelMedium) }
                }
            }
        }
    }
}

@Composable
private fun Finished(vm: ReviewVM, nav: Nav) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        if (vm.doneCount > 0) Celebrate() else HanziTiles("休息")
        Text(
            if (vm.doneCount > 0) "Xong! Bạn đã ôn ${countUp(vm.doneCount)} lượt." else "Chưa có từ nào cần ôn",
            style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
        )
        Text(
            "App sẽ nhắc bạn khi có từ sắp quên. Trong lúc chờ, hãy học thêm từ mới hoặc luyện tập.",
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        vm.next?.let { n ->
            Button(onClick = { nav.go(Routes.item(n)) }, modifier = Modifier.fillMaxWidth()) {
                Text("Học tiếp: ${Routes.label(n)}", maxLines = 1)
            }
        }
        OutlinedButton(onClick = { nav.go(Routes.QUIZ) }, modifier = Modifier.fillMaxWidth()) { Text("Làm trắc nghiệm") }
        TextButton(onClick = { vm.reload() }) { Text("Kiểm tra lại") }
    }
}
