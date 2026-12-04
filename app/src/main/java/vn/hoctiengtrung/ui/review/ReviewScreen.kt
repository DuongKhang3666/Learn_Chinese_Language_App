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
    private var fsrs: Fsrs? = null

    init { reload() }

    fun reload() {
        viewModelScope.launch {
            loading = true
            fsrs = repo.fsrs()
            queue.clear()
            queue.addAll(repo.dueQueue())
            next = repo.nextLesson()
            advance()
            loading = false
        }
    }

    private fun advance() {
        current = queue.removeFirstOrNull()
        remaining = queue.size + if (current != null) 1 else 0
        revealed = false
        previews = current?.let { fsrs?.preview(it.first, System.currentTimeMillis()) } ?: emptyList()
    }

    fun rate(rating: Int) {
        val (card, item) = current ?: return
        viewModelScope.launch {
            val updated = repo.rate(card, rating)
            doneCount++
            // Thẻ còn trong bước học (vài phút) được hỏi lại ngay trong phiên này.
            if (updated.due - System.currentTimeMillis() < 20 * Fsrs.MIN_MS) {
                val pos = minOf(queue.size, 3 + (queue.size / 3))
                queue.add(pos, updated to item)
            }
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
            Box {
                TextButton(onClick = { modeMenu = true }) { Text(settings.reviewMode.label) }
                DropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                    ReviewMode.entries.forEach { m ->
                        DropdownMenuItem(text = { Text(m.label) }, onClick = {
                            modeMenu = false
                            scope.launch { container.settings.update { it.copy(reviewMode = m) } }
                        })
                    }
                }
            }
        }

        val cur = vm.current
        when {
            vm.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            cur == null -> Finished(vm, nav)
            else -> {
                val (_, item) = cur
                LaunchedEffect(item.key, vm.revealed) {
                    val front = !vm.revealed
                    val shouldSpeak = when (settings.reviewMode) {
                        ReviewMode.LISTEN -> front
                        else -> !front && settings.autoPlayAudio
                    }
                    if (shouldSpeak) speaker.speak(item.hanzi)
                }
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
                        .clickable(remember { MutableInteractionSource() }, null) { vm.revealed = true },
                ) {
                    TtsWarning(Modifier.padding(bottom = 12.dp))
                    SectionCard(Modifier.heightIn(min = 320.dp)) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (!vm.revealed) {
                                Spacer(Modifier.height(48.dp))
                                Front(item, settings.reviewMode) { speaker.speak(item.hanzi) }
                                Spacer(Modifier.height(48.dp))
                                Text("Chạm để xem đáp án", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
                            } else {
                                WordDetails(item, Modifier.fillMaxWidth(), onWrite = { nav.go(Routes.writing(it)) })
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
                if (!vm.revealed) {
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
private fun Front(item: StudyItem, mode: ReviewMode, onSpeak: () -> Unit) {
    when (mode) {
        ReviewMode.ZH_TO_VI -> HanziFace(item)
        ReviewMode.VI_TO_ZH -> Text(
            shortMeaning(item.meaning), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
        )
        ReviewMode.LISTEN -> FilledTonalIconButton(onClick = onSpeak, modifier = Modifier.size(96.dp)) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Nghe lại", modifier = Modifier.size(48.dp))
        }
    }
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
