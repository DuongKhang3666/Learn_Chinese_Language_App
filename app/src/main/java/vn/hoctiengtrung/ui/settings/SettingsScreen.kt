package vn.hoctiengtrung.ui.settings

import vn.hoctiengtrung.ui.components.FoldCard
import vn.hoctiengtrung.ui.components.Folds
import vn.hoctiengtrung.ui.components.rememberFolds
import vn.hoctiengtrung.ui.components.IconCircle
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.School
import vn.hoctiengtrung.ui.components.Segmented
import vn.hoctiengtrung.ui.theme.extraColors
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.size
import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.hoctiengtrung.data.AppSettings
import vn.hoctiengtrung.tts.Speaker
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.LocalSettings
import java.time.LocalDate

/** [part]: phần mở sẵn khi vào từ nơi khác (hoc, giong, dulieu). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(nav: Nav, part: String = "") {
    val container = LocalContainer.current
    val s = LocalSettings.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val speaker = container.speaker
    val ttsStatus by speaker.status.collectAsState()
    val engine by speaker.engineName.collectAsState()
    var pendingImport by remember { mutableStateOf<String?>(null) }

    val networkOnly by speaker.networkOnly.collectAsState()
    val folds = rememberFolds { listOfNotNull(part.ifEmpty { null }) }

    fun update(f: (AppSettings) -> AppSettings) = scope.launch { container.settings.update(f) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = runCatching {
                val json = container.backup.export()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                }
            }.isSuccess
            Toast.makeText(context, if (ok) "Đã sao lưu" else "Sao lưu thất bại", Toast.LENGTH_SHORT).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            pendingImport = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            }
        }
    }

    Scaffold(topBar = { BackTopBar("Cài đặt", onBack = { nav.back() }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Part(folds, "hoc", "Học tập", "${s.newPerDay} từ mới mỗi ngày, mức ghi nhớ ${(s.retention * 100).toInt()}%", Icons.Filled.School) {
                Text("Số từ mới mỗi ngày: ${s.newPerDay}", style = MaterialTheme.typography.bodyLarge)
                Slider(s.newPerDay.toFloat(), { v -> update { it.copy(newPerDay = v.toInt()) } }, valueRange = 5f..40f, steps = 6)
                Text("Mức ghi nhớ mong muốn: ${(s.retention * 100).toInt()}%", style = MaterialTheme.typography.bodyLarge)
                Slider(s.retention, { v -> update { it.copy(retention = (Math.round(v * 100) / 100f)) } }, valueRange = 0.8f..0.95f, steps = 2)
                Text(
                    "Cao hơn = nhớ chắc hơn nhưng phải ôn nhiều hơn. 90% là mức khuyên dùng.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ToggleRow("Hiện âm Hán Việt", s.showHanViet) { v -> update { it.copy(showHanViet = v) } }
                ToggleRow("Tô màu pinyin theo thanh điệu", s.toneColors) { v -> update { it.copy(toneColors = v) } }
                ToggleRow("Rung nhẹ khi trả lời", s.haptics) { v -> update { it.copy(haptics = v) } }
            }

            Part(folds, "giong", "Phát âm", when (ttsStatus) {
                    Speaker.Status.READY -> if (networkOnly) "Giọng đọc đang cần mạng" else "Sẵn sàng, tốc độ ${"%.1f".format(s.ttsRate)}×"
                    Speaker.Status.LOADING -> "Đang khởi động giọng đọc…"
                    Speaker.Status.MISSING_DATA -> "Chưa có giọng tiếng Trung"
                    Speaker.Status.UNAVAILABLE -> "Máy chưa có công cụ đọc văn bản"
                }, Icons.AutoMirrored.Filled.VolumeUp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val ready = ttsStatus == Speaker.Status.READY && !networkOnly
                    if (ttsStatus != Speaker.Status.LOADING) Icon(
                        if (ready) Icons.Filled.CheckCircle else Icons.Filled.Warning, contentDescription = null,
                        tint = if (ready) extraColors.ok else extraColors.hard, modifier = Modifier.padding(end = 8.dp).size(20.dp),
                    )
                Text(
                    when (ttsStatus) {
                        Speaker.Status.READY -> if (networkOnly) "Giọng đọc đang cần mạng · $engine" else "Sẵn sàng · $engine"
                        Speaker.Status.LOADING -> "Đang khởi động giọng đọc…"
                        Speaker.Status.MISSING_DATA -> "Chưa có giọng tiếng Trung"
                        Speaker.Status.UNAVAILABLE -> "Máy chưa có công cụ đọc văn bản"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                )
                }
                ToggleRow("Giọng người thật cho từ vựng", s.humanVoice) { v -> update { it.copy(humanVoice = v) } }
                Text(
                    "Hơn 7.000 từ có bản ghi âm của người bản ngữ. Từ chưa có bản ghi, câu và bài đọc dùng giọng máy.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ToggleRow("Tự động phát âm", s.autoPlayAudio) { v -> update { it.copy(autoPlayAudio = v) } }
                Text("Tốc độ giọng máy: ${"%.1f".format(s.ttsRate)}×", style = MaterialTheme.typography.bodyLarge)
                Slider(s.ttsRate, { v -> update { it.copy(ttsRate = (Math.round(v * 10) / 10f)) } }, valueRange = 0.5f..1.3f, steps = 7)
                val voices by speaker.voices.collectAsState()
                if (voices.size > 1) {
                    Text("Giọng đọc", style = MaterialTheme.typography.bodyLarge)
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.FilterChip(selected = s.ttsVoice.isEmpty(), onClick = { update { it.copy(ttsVoice = "") } }, label = { Text("Tự chọn") })
                        voices.forEach { v ->
                            androidx.compose.material3.FilterChip(
                                selected = s.ttsVoice == v.name,
                                onClick = { update { it.copy(ttsVoice = v.name) }; speaker.setVoice(v.name); speaker.speak("你好，我是你的中文老师。") },
                                label = { Text(v.label) },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { speaker.speak("你好，欢迎学习中文！") }) { Text("Nghe thử") }
                    OutlinedButton(onClick = { if (!speaker.openInstallVoiceData()) speaker.openGoogleTtsInStore() }) { Text("Tải giọng") }
                }
                Spacer(Modifier.padding(2.dp))
                TextButton(onClick = { speaker.openGoogleTtsInStore() }) { Text("Cài \"Dịch vụ lời nói của Google\" (khuyên dùng)") }
                TextButton(onClick = { speaker.openTtsSettings() }) { Text("Mở cài đặt giọng nói của máy") }
            }

            Part(folds, "nhac", "Nhắc học", if (s.reminderEnabled) "Mỗi ngày lúc %02d:%02d".format(s.reminderHour, s.reminderMinute) else "Đang tắt", Icons.Filled.Notifications) {
                ToggleRow("Nhắc học mỗi ngày", s.reminderEnabled) { v ->
                    if (v && Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    update { it.copy(reminderEnabled = v) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Giờ nhắc: %02d:%02d".format(s.reminderHour, s.reminderMinute), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        TimePickerDialog(context, { _, h, m -> update { it.copy(reminderHour = h, reminderMinute = m) } }, s.reminderHour, s.reminderMinute, true).show()
                    }) { Text("Đổi giờ") }
                }
            }

            Part(folds, "giaodien", "Giao diện", THEMES[s.theme], Icons.Filled.Palette) {
                Segmented(THEMES, s.theme) { i -> update { it.copy(theme = i) } }
            }

            Part(folds, "dulieu", "Dữ liệu", "Sao lưu, khôi phục, chuyển sang máy khác", Icons.Filled.Save) {
                Text(
                    "Sao lưu tiến độ ra file để chuyển sang máy mới hoặc phòng khi cài lại app.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedButton(onClick = { exportLauncher.launch("hoctiengtrung-${LocalDate.now()}.json") }) { Text("Sao lưu") }
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("Khôi phục") }
                }
            }

            Part(folds, "nguon", "Nguồn dữ liệu", "Đề cương, từ điển, câu, hình và giọng đọc", Icons.Filled.Info) {
            Text(
                "Đề cương HSK 2025: ofou/hsk (MIT), theo chinesetest.cn · Dữ liệu từ: complete-hsk-vocabulary (MIT) · Từ điển Trung–Việt: CVDICT (CC BY-SA 4.0) · " +
                    "Âm Hán Việt: Wiktionary (CC BY-SA), Unicode Unihan · Câu ví dụ: Tatoeba (CC BY 2.0 FR) · " +
                    "Hình minh hoạ: Fluent Emoji của Microsoft (MIT), ảnh chụp từ Wikimedia Commons (CC0, phạm vi công cộng) · Nét viết: Make Me a Hanzi (Arphic Public License) · Cấu tạo chữ: Make Me a Hanzi, từ Unihan và CJKlib (LGPL) · Giọng người thật: audio-cmn của Yue Tan, Chen Wang, Nicolas Vion, Hugo Lopez (CC BY-SA 4.0) · " +
                    "Cấu trúc đề thi: 汉考国际 (chinesetest.cn), câu hỏi do app tự soạn · Ôn tập: thuật toán FSRS-5.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            }
        }
    }

    pendingImport?.let { json ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Khôi phục tiến độ?") },
            text = { Text("Toàn bộ tiến độ hiện tại trên máy sẽ bị thay bằng dữ liệu trong file sao lưu.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    scope.launch {
                        val msg = runCatching { "Đã khôi phục ${container.backup.import(json).also { container.repository.migrateLayout() }} thẻ" }
                            .getOrElse { "Không đọc được file: ${it.message}" }
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }) { Text("Khôi phục") }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Huỷ") } },
        )
    }
}

private val THEMES = listOf("Theo máy", "Sáng", "Tối")

@Composable
private fun Part(folds: Folds, id: String, title: String, sub: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    FoldCard(title, sub, id in folds, { folds.toggle(id) }, pad = true, mark = { IconCircle(icon, cs.primary, cs.primaryContainer) }, content = content)
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Switch(checked, onChange)
    }
}
