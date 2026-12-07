package vn.hoctiengtrung.ui.review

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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.LessonRef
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
import vn.hoctiengtrung.ui.theme.LocalRatingColors

class ReviewVM(private val repo: Repository) : ViewModel() {
    private val queue = ArrayDeque<Pair<CardEntity, StudyItem>>()
    var current by mutableStateOf<Pair<CardEntity, StudyItem>?>(null); private set
    var revealed by mutableStateOf(false)
    var loading by mutableStateOf(true); private set
    var doneCount by mutableIntStateOf(0); private set
    var remaining by mutableIntStateOf(0); private set
    var previews by mutableStateOf<List<Long>>(emptyList()); private set
    var next by mutableStateOf<LessonRef?>(null); private set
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
            next = repo.nextLesson()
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

    fun rate(rating: Int) {
        val (card, item) = current ?: return
        viewModelScope.launch {
            val updated = repo.rate(card, rating)
            lastRated = card to item
            doneCount++
            // Thẻ còn trong bước học (vài phút) được hỏi lại ngay trong phiên này.
            if (updated.due - System.currentTimeMillis() < 20 * Fsrs.MIN_MS) {
                val pos = minOf(queue.size, 3 + (queue.size / 3))
                queue.add(pos, updated to item)
            }
            advance()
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
    val speaker = container.speaker
    val scope = rememberCoroutineScope()
    var modeMenu by remember { mutableStateOf(false) }
    // Quay lại tab sau khi học bài mới: nạp lại hàng đợi nếu đang trống.
    LaunchedEffect(Unit) { if (!vm.loading && vm.current == null) vm.reload() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Ôn tập", style = MaterialTheme.typography.headlineSmall)
                if (!vm.loading) Text(
                    "Còn ${vm.remaining} · Đã ôn ${vm.doneCount}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (vm.lastRated != null) {
                IconButton(onClick = { vm.undo() }) { Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Hoàn tác") }
            }
            Box {
                TextButton(onClick = { modeMenu = true }) { Text(settings.reviewMode.label) }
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
        when {
            vm.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            cur == null -> Finished(vm, nav)
            else -> {
                val (card, item) = cur
                val mode = effectiveMode(settings.reviewMode, item.key, card.reps)
                LaunchedEffect(item.key, card.reps, vm.revealed) {
                    val front = !vm.revealed
                    val shouldSpeak = when (mode) {
                        ReviewMode.LISTEN -> front
                        else -> !front && settings.autoPlayAudio
                    }
                    if (shouldSpeak) speaker.speak(item.hanzi)
                }
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
                        .clickable(remember { MutableInteractionSource() }, null, enabled = !settings.typePinyin) { vm.revealed = true },
                ) {
                    TtsWarning(Modifier.padding(bottom = 12.dp))
                    SectionCard(Modifier.heightIn(min = 320.dp)) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (!vm.revealed) {
                                Spacer(Modifier.height(48.dp))
                                Front(item, mode, vm.hint, onHint = { vm.hint = true }) { speaker.speak(item.hanzi) }
                                Spacer(Modifier.height(48.dp))
                                if (!settings.typePinyin) Text("Chạm để xem đáp án", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
                            } else {
                                vm.typed?.let { TypedResult(it.first, it.second, item.pinyin) }
                                WordDetails(item, Modifier.fillMaxWidth(), onWrite = { nav.go(Routes.writing(it)) })
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
                if (!vm.revealed && settings.typePinyin) {
                    PinyinInput(item.key) { text ->
                        vm.typed = if (text.isBlank()) null else text to checkPinyin(text, item.pinyin)
                        vm.revealed = true
                    }
                } else if (!vm.revealed) {
                    Button(
                        onClick = { vm.revealed = true },
                        modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
                    ) { Text("Hiện đáp án") }
                } else {
                    RatingButtons(vm.previews) { vm.rate(it) }
                }
            }
        }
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
        ReviewMode.LISTEN -> FilledTonalIconButton(onClick = onSpeak, modifier = Modifier.size(96.dp)) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Nghe lại", modifier = Modifier.size(48.dp))
        }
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
        PinyinVerdict.OK -> "✓ Đúng: $input" to Color(0xFF2E7D32)
        PinyinVerdict.TONE -> "Đúng âm, sai thanh: $input → $target · nên chọn Khó hoặc Quên" to Color(0xFFE65100)
        PinyinVerdict.WRONG -> "✗ Bạn gõ: $input → $target · nên chọn Quên" to MaterialTheme.colorScheme.error
    }
    Text(text, color = color, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
}

@Composable
private fun RatingButtons(previews: List<Long>, onRate: (Int) -> Unit) {
    val rc = LocalRatingColors.current
    val labels = listOf("Quên", "Khó", "Được", "Dễ")
    val colors = listOf(rc.again, rc.hard, rc.good, rc.easy)
    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            Button(
                onClick = { onRate(i + 1) },
                modifier = Modifier.weight(1f).height(64.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors[i], contentColor = Color.White),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.titleSmall)
                    previews.getOrNull(i)?.let { Text(Fsrs.formatInterval(it), style = MaterialTheme.typography.labelSmall) }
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
        Text(if (vm.doneCount > 0) "🎉" else "☕", style = MaterialTheme.typography.displayLarge)
        Text(
            if (vm.doneCount > 0) "Xong! Bạn đã ôn ${vm.doneCount} lượt." else "Chưa có từ nào cần ôn",
            style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
        )
        Text(
            "App sẽ nhắc bạn khi có từ sắp quên. Trong lúc chờ, hãy học thêm từ mới hoặc luyện tập.",
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        vm.next?.let { n ->
            Button(onClick = { nav.go(Routes.lesson(n.level, n.lesson)) }, modifier = Modifier.fillMaxWidth()) {
                Text("Học bài mới: ${levelName(n.level)} · Bài ${n.lesson}")
            }
        }
        OutlinedButton(onClick = { nav.go(Routes.QUIZ) }, modifier = Modifier.fillMaxWidth()) { Text("Làm trắc nghiệm") }
        TextButton(onClick = { vm.reload() }) { Text("Kiểm tra lại") }
    }
}
