package vn.hoctiengtrung.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.PathItem
import vn.hoctiengtrung.reminder.levelName
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.IconCircle
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.LocalSettings
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.TtsWarning
import java.time.LocalTime

@Composable
fun HomeScreen(nav: Nav) {
    val repo = LocalContainer.current.repository
    val settings = LocalSettings.current
    val dueFlow = remember { repo.dueCount() }
    val due by dueFlow.collectAsState(initial = 0)
    val streak by remember { repo.streak() }.collectAsState(initial = 0)
    val reviewsToday by remember { repo.reviewsToday() }.collectAsState(initial = 0)
    val newToday by remember { repo.newToday() }.collectAsState(initial = 0)
    val flags by remember { repo.flags() }.collectAsState(initial = emptyMap())
    val progress by remember { repo.lessonProgress() }.collectAsState(initial = emptyList())
    var next by remember { mutableStateOf<PathItem?>(null) }
    LaunchedEffect(progress, flags) { next = repo.nextItem() }

    val greeting = when (LocalTime.now().hour) {
        in 4..10 -> "Chào buổi sáng"
        in 11..13 -> "Chào buổi trưa"
        in 14..17 -> "Chào buổi chiều"
        else -> "Chào buổi tối"
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("$greeting 👋", style = MaterialTheme.typography.headlineSmall)
                Text("加油！ Jiāyóu! — Cố lên!", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("$streak", style = MaterialTheme.typography.titleLarge)
                Text(" ngày", style = MaterialTheme.typography.bodySmall)
            }
        }

        TtsWarning()

        val xp by remember { repo.xp() }.collectAsState(initial = null)
        xp?.let { x ->
            SectionCard(onClick = { nav.go(vn.hoctiengtrung.ui.Routes.STATS) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Cấp ${x.level} · ${x.title}", style = MaterialTheme.typography.titleMedium)
                        Text("${x.total} XP · hôm nay +${x.today} XP", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("⭐", style = MaterialTheme.typography.headlineSmall)
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(progress = { x.intoLevel.toFloat() / x.levelSize }, modifier = Modifier.fillMaxWidth())
                Text("Còn ${x.levelSize - x.intoLevel} XP lên cấp ${x.level + 1}", style = MaterialTheme.typography.labelSmall)
            }
        }

        // Mục tiêu hôm nay
        SectionCard(container = MaterialTheme.colorScheme.primaryContainer) {
            Text("Hôm nay", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.height(8.dp))
            val goal = settings.newPerDay.coerceAtLeast(1)
            Text("Từ mới: $newToday / $goal", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            LinearProgressIndicator(
                progress = { (newToday.toFloat() / goal).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            )
            Text("Đã ôn: $reviewsToday lượt · Còn cần ôn: $due từ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { nav.tab(Routes.REVIEW) }, enabled = due > 0, modifier = Modifier.weight(1f)) {
                    Text(if (due > 0) "Ôn tập ($due)" else "Không có từ cần ôn")
                }
            }
        }

        // Học tiếp
        val pinyinDone = flags.containsKey("pinyin_done")
        if (!pinyinDone) {
            SectionCard(onClick = { nav.go(Routes.PINYIN) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconCircle(Icons.Filled.RecordVoiceOver, MaterialTheme.colorScheme.onTertiaryContainer, MaterialTheme.colorScheme.tertiaryContainer)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Bước 1: Nhập môn Pinyin", style = MaterialTheme.typography.titleMedium)
                        Text("Mới bắt đầu? Hãy học cách đọc pinyin và 4 thanh điệu trước.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        val goalReached = newToday >= settings.newPerDay
        next?.let { n ->
            // Đã đủ số từ mới hôm nay: vẫn cho học bài ngữ pháp / bài đọc, còn bài từ vựng thì khuyên để mai.
            val rest = goalReached && n is PathItem.Vocab
            SectionCard(
                onClick = { nav.go(Routes.item(n)) },
                container = if (rest) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconCircle(
                        when (n) {
                            is PathItem.Grammar -> Icons.Filled.AccountTree
                            is PathItem.Reading -> Icons.AutoMirrored.Filled.Article
                            else -> Icons.AutoMirrored.Filled.MenuBook
                        },
                        MaterialTheme.colorScheme.onSecondaryContainer, MaterialTheme.colorScheme.secondaryContainer,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                rest -> "Đã đủ $newToday từ mới hôm nay 🎯"
                                !pinyinDone -> "Bước 2: Học theo lộ trình"
                                else -> "Học tiếp"
                            },
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary,
                        )
                        when (n) {
                            is PathItem.Vocab -> {
                                Text("${levelName(n.level)} · Bài ${n.lesson}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (rest) "Nên ôn tập rồi để mai học tiếp — học dồn sẽ làm số từ cần ôn tăng vọt."
                                    else "${n.wordCount} từ mới, kèm kiểm tra cuối bài",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            is PathItem.Grammar -> {
                                Text("Ngữ pháp · ${n.title}", style = MaterialTheme.typography.titleMedium)
                                Text("${levelName(n.level)} · giải thích, ví dụ, bài tập sắp xếp câu", style = MaterialTheme.typography.bodySmall)
                            }
                            is PathItem.Reading -> {
                                Text("Bài đọc · ${n.title}", style = MaterialTheme.typography.titleMedium)
                                Text("${levelName(n.level)} · ${n.titleZh} · đọc hiểu, nghe, câu hỏi", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    FilledTonalButton(onClick = { nav.go(Routes.item(n)) }) { Text(if (rest) "Vẫn học" else "Học") }
                }
            }
        }

        Text("Luyện tập", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTile("Trắc nghiệm", Icons.Filled.Quiz, Modifier.weight(1f)) { nav.go(Routes.QUIZ) }
            QuickTile("Luyện viết", Icons.Filled.Draw, Modifier.weight(1f)) { nav.go(Routes.writing("")) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTile("Luyện câu", Icons.Filled.Reorder, Modifier.weight(1f)) { nav.go(Routes.SENTENCES) }
            QuickTile("Thi thử HSK", Icons.Filled.EmojiEvents, Modifier.weight(1f)) { nav.go(Routes.EXAM) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTile("Luyện nói", Icons.Filled.Mic, Modifier.weight(1f)) { nav.go(Routes.SPEAKING) }
            QuickTile("Viết câu", Icons.Filled.EditNote, Modifier.weight(1f)) { nav.go(Routes.SENTENCE_WRITING) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTile("Pinyin", Icons.Filled.RecordVoiceOver, Modifier.weight(1f)) { nav.go(Routes.PINYIN) }
            QuickTile("Thêm từ mới", Icons.Filled.Add, Modifier.weight(1f)) { nav.go(Routes.addWord()) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTile("Từ của tôi", Icons.Filled.Style, Modifier.weight(1f)) { nav.go(Routes.MY_WORDS) }
            QuickTile("Bài đọc", Icons.AutoMirrored.Filled.Article, Modifier.weight(1f)) { nav.go(Routes.READINGS) }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun QuickTile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    SectionCard(modifier = modifier, onClick = onClick) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    var perDay by remember { mutableFloatStateOf(10f) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Text("学中文", style = MaterialTheme.typography.displayMedium.copy(fontSize = 56.sp), color = MaterialTheme.colorScheme.primary)
        Text("Học Tiếng Trung", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Lộ trình từ con số 0 theo chuẩn HSK 3.0 mới nhất (cấp 1 → 9, gần 11.000 từ), nghĩa tiếng Việt, âm Hán Việt, phát âm chuẩn và ôn tập thông minh FSRS.",
            style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
        )
        SectionCard {
            Text("Cách học", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            listOf(
                "1. Học Pinyin & thanh điệu — nền móng để đọc đúng.",
                "2. Mỗi ngày học số từ mới bạn chọn bên dưới, theo thứ tự HSK 1 → 9.",
                "3. Ôn tập mỗi ngày: app tự nhắc đúng lúc bạn sắp quên.",
                "4. Luyện viết chữ, trắc nghiệm, và tự thêm từ gặp ngoài đời.",
            ).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
        }
        SectionCard {
            Text("Số từ mới mỗi ngày: ${perDay.toInt()}", style = MaterialTheme.typography.titleMedium)
            Slider(value = perDay, onValueChange = { perDay = it }, valueRange = 5f..30f, steps = 4)
            Text("Người mới nên chọn 10 từ/ngày. Có thể đổi trong Cài đặt.", style = MaterialTheme.typography.bodySmall)
        }
        TtsWarning()
        Button(
            onClick = {
                if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                scope.launch {
                    container.settings.update { it.copy(newPerDay = perDay.toInt(), onboarded = true) }
                    onDone()
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Bắt đầu học") }
    }
}
