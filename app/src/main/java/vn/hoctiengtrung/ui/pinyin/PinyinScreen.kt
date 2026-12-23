package vn.hoctiengtrung.ui.pinyin

import vn.hoctiengtrung.ui.components.StepContent
import vn.hoctiengtrung.ui.theme.extraColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import vn.hoctiengtrung.ui.components.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import vn.hoctiengtrung.ui.components.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText
import vn.hoctiengtrung.ui.components.SectionCard
import vn.hoctiengtrung.ui.components.TtsWarning
import vn.hoctiengtrung.ui.theme.LocalToneColors

/** Một âm mẫu: ký hiệu pinyin, chữ ví dụ, cách đọc ví dụ, mẹo phát âm cho người Việt. */
private data class Sound(val symbol: String, val hanzi: String, val example: String, val tip: String)

private val tones = listOf(
    Sound("ā (thanh 1)", "妈", "mā", "Cao và đều, giữ giọng ngang ở mức cao — như hát một nốt cao. Gần thanh ngang tiếng Việt nhưng cao hơn."),
    Sound("á (thanh 2)", "麻", "má", "Đi lên từ giữa lên cao — như khi hỏi lại \"hả?\". Gần dấu sắc."),
    Sound("ǎ (thanh 3)", "马", "mǎ", "Xuống thấp rồi lên — gần dấu hỏi. Trong lời nói nhanh thường chỉ đọc phần thấp."),
    Sound("à (thanh 4)", "骂", "mà", "Rơi mạnh từ cao xuống thấp, dứt khoát — như ra lệnh. Gần dấu huyền nhưng mạnh và ngắn."),
    Sound("a (thanh nhẹ)", "吗", "ma", "Ngắn, nhẹ, không nhấn — thường gặp ở trợ từ (吗, 的, 了)."),
)

private val initials = listOf(
    Sound("b", "爸", "bà", "Như \"p\" tiếng Việt, không bật hơi."),
    Sound("p", "怕", "pà", "\"p\" bật hơi mạnh (để tờ giấy trước miệng sẽ rung)."),
    Sound("m", "妈", "mā", "Như \"m\"."),
    Sound("f", "发", "fā", "Như \"ph\"."),
    Sound("d", "大", "dà", "Như \"t\" tiếng Việt, không bật hơi."),
    Sound("t", "他", "tā", "Như \"th\", bật hơi."),
    Sound("n", "你", "nǐ", "Như \"n\"."),
    Sound("l", "来", "lái", "Như \"l\"."),
    Sound("g", "哥", "gē", "Như \"c/k\", không bật hơi."),
    Sound("k", "看", "kàn", "\"k\" bật hơi (gần \"kh\" nhẹ)."),
    Sound("h", "好", "hǎo", "Giữa \"h\" và \"kh\"."),
    Sound("j", "家", "jiā", "Gần \"ch\", mặt lưỡi áp vòm, không bật hơi."),
    Sound("q", "去", "qù", "Như \"j\" nhưng bật hơi (gần \"ch\" bật hơi)."),
    Sound("x", "小", "xiǎo", "Gần \"x\" tiếng Việt, môi dẹt."),
    Sound("zh", "中", "zhōng", "Như \"tr\" — uốn lưỡi, không bật hơi."),
    Sound("ch", "吃", "chī", "Như \"tr\" uốn lưỡi, bật hơi."),
    Sound("sh", "是", "shì", "Như \"s\" uốn lưỡi (s nặng, đầu lưỡi cong lên)."),
    Sound("r", "日", "rì", "Uốn lưỡi, gần \"r\" nhẹ / \"gi\"."),
    Sound("z", "在", "zài", "\"ch\" đầu lưỡi thẳng (như \"ts\"), không bật hơi."),
    Sound("c", "菜", "cài", "\"ts\" bật hơi — điểm dễ sai: KHÔNG đọc như \"c\" tiếng Việt."),
    Sound("s", "三", "sān", "Như \"x\" tiếng Việt."),
    Sound("y", "一", "yī", "Bán nguyên âm, như \"i/d\" nhẹ."),
    Sound("w", "我", "wǒ", "Bán nguyên âm, như \"u/qu\" nhẹ."),
)

private val finals = listOf(
    Sound("a", "啊", "ā", "Như \"a\"."),
    Sound("o", "哦", "ó", "Như \"ô\" hơi kéo về \"ua\"."),
    Sound("e", "饿", "è", "Như \"ơ\" (lưỡi lùi sau) — không phải \"e\"."),
    Sound("i", "衣", "yī", "Như \"i\". Sau z/c/s/zh/ch/sh/r đọc thành \"ư\"."),
    Sound("u", "五", "wǔ", "Như \"u\"."),
    Sound("ü", "鱼", "yú", "Môi tròn, đọc \"i\" — gần \"uy\" nhưng không tách. Sau j/q/x/y viết là u."),
    Sound("ai", "爱", "ài", "Như \"ai\"."),
    Sound("ei", "黑", "hēi", "Như \"ây\"."),
    Sound("ao", "好", "hǎo", "Như \"ao\"."),
    Sound("ou", "走", "zǒu", "Như \"âu\"."),
    Sound("an", "安", "ān", "Như \"an\"."),
    Sound("en", "很", "hěn", "Như \"ân\"."),
    Sound("ang", "忙", "máng", "Như \"ang\"."),
    Sound("eng", "冷", "lěng", "Như \"âng\"."),
    Sound("ong", "东", "dōng", "Như \"ung\"."),
    Sound("er", "二", "èr", "\"ơ\" rồi uốn lưỡi — như \"ơr\"."),
    Sound("ia", "家", "jiā", "Như \"i-a\" lướt nhanh."),
    Sound("ie", "谢", "xiè", "Như \"iê\"."),
    Sound("iao", "小", "xiǎo", "Như \"i-ao\"."),
    Sound("iu", "六", "liù", "Như \"iêu\" (viết tắt của iou)."),
    Sound("ian", "天", "tiān", "Như \"iên\" — KHÔNG đọc \"i-an\"."),
    Sound("in", "心", "xīn", "Như \"in\"."),
    Sound("iang", "想", "xiǎng", "Như \"i-ang\"."),
    Sound("ing", "星", "xīng", "Như \"inh\"."),
    Sound("iong", "熊", "xióng", "Như \"i-ung\"."),
    Sound("ua", "花", "huā", "Như \"oa\"."),
    Sound("uo", "我", "wǒ", "Như \"uô\"."),
    Sound("uai", "快", "kuài", "Như \"oai\"."),
    Sound("ui", "对", "duì", "Như \"uây\" (viết tắt của uei)."),
    Sound("uan", "晚", "wǎn", "Như \"oan\"."),
    Sound("un", "春", "chūn", "Như \"uân\" (viết tắt của uen)."),
    Sound("uang", "光", "guāng", "Như \"oang\"."),
    Sound("üe", "学", "xué", "Như \"uê\" tròn môi."),
    Sound("üan", "远", "yuǎn", "Như \"oen\" tròn môi."),
    Sound("ün", "云", "yún", "Như \"uyn\" tròn môi."),
)

private data class Rule(val title: String, val body: String, val examples: List<Pair<String, String>>)

private val rules = listOf(
    Rule("Hai thanh 3 liền nhau", "Thanh 3 đứng trước một thanh 3 khác sẽ đọc thành thanh 2 (vẫn viết dấu thanh 3).",
        listOf("你好" to "nǐ hǎo → ní hǎo", "很好" to "hěn hǎo → hén hǎo")),
    Rule("Biến điệu của 不 (bù)", "不 đứng trước thanh 4 đọc thành bú.",
        listOf("不是" to "bù shì → bú shì", "不对" to "bù duì → bú duì")),
    Rule("Biến điệu của 一 (yī)", "Trước thanh 4 đọc yí; trước thanh 1, 2, 3 đọc yì; đứng một mình hoặc đếm số đọc yī.",
        listOf("一个" to "yī gè → yí gè", "一天" to "yī tiān → yì tiān", "第一" to "dì yī")),
    Rule("Viết dấu thanh ở đâu?", "Ưu tiên a > o = e > i, u, ü; với iu và ui thì đặt dấu ở chữ cái sau.",
        listOf("好" to "hǎo", "对" to "duì", "六" to "liù")),
)

/** Bộ luyện nghe phân biệt thanh: cùng âm, 4 thanh. */
private val toneSets = listOf(
    listOf("妈" to "mā", "麻" to "má", "马" to "mǎ", "骂" to "mà"),
    listOf("八" to "bā", "拔" to "bá", "把" to "bǎ", "爸" to "bà"),
    listOf("汤" to "tāng", "糖" to "táng", "躺" to "tǎng", "烫" to "tàng"),
    listOf("诗" to "shī", "十" to "shí", "使" to "shǐ", "是" to "shì"),
    listOf("衣" to "yī", "姨" to "yí", "椅" to "yǐ", "亿" to "yì"),
    listOf("灰" to "huī", "回" to "huí", "毁" to "huǐ", "会" to "huì"),
    listOf("书" to "shū", "熟" to "shú", "鼠" to "shǔ", "树" to "shù"),
    listOf("通" to "tōng", "同" to "tóng", "桶" to "tǒng", "痛" to "tòng"),
)

@Composable
fun PinyinScreen(nav: Nav) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val titles = listOf("Thanh điệu", "Thanh mẫu", "Vận mẫu", "Quy tắc", "Luyện nghe")
    val repo = LocalContainer.current.repository
    val flags by remember { repo.flags() }.collectAsState(initial = emptyMap())
    val scope = rememberCoroutineScope()

    Scaffold(topBar = { BackTopBar("Nhập môn Pinyin", onBack = { nav.back() }) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                titles.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
            }
            // Mỗi thẻ tự cuộn từ đầu, trượt theo chiều trái / phải của thẻ vừa chọn.
            StepContent(tab, Modifier.weight(1f)) { shown -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TtsWarning()
                when (shown) {
                    0 -> {
                        Intro("Tiếng Trung có 4 thanh điệu và 1 thanh nhẹ. Cùng một âm \"ma\" nhưng khác thanh là khác nghĩa: 妈 mẹ, 麻 cây gai, 马 ngựa, 骂 mắng.")
                        tones.forEach { SoundCard(it) }
                    }
                    1 -> {
                        Intro("Thanh mẫu là phụ âm đầu. Chú ý các cặp bật hơi / không bật hơi: b–p, d–t, g–k, j–q, zh–ch, z–c.")
                        SoundGrid(initials)
                    }
                    2 -> {
                        Intro("Vận mẫu là phần vần. Các vần dễ đọc sai: e (đọc \"ơ\"), ian (đọc \"iên\"), ü (tròn môi).")
                        SoundGrid(finals)
                    }
                    3 -> rules.forEach { RuleCard(it) }
                    4 -> ToneListening()
                }
                Spacer(Modifier.height(8.dp))
                if (!flags.containsKey("pinyin_done")) {
                    Button(onClick = { scope.launch { repo.setFlag("pinyin_done") } }, modifier = Modifier.fillMaxWidth()) {
                        Text("Tôi đã nắm được Pinyin — vào học từ vựng")
                    }
                }
            } }
        }
    }
}

@Composable
private fun Intro(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SoundCard(s: Sound) {
    val speaker = LocalContainer.current.speaker
    SectionCard(onClick = { speaker.speakSyllable(s.example, s.hanzi, slowTts = true) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.widthIn(min = 72.dp)) {
                PinyinText(s.symbol.substringBefore(" "), style = MaterialTheme.typography.headlineMedium)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(s.symbol, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("${s.hanzi}  ${s.example}", style = MaterialTheme.typography.titleMedium)
                Text(s.tip, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Nghe", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoundGrid(list: List<Sound>) {
    val speaker = LocalContainer.current.speaker
    var selected by remember { mutableStateOf<Sound?>(null) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        list.forEach { s ->
            OutlinedButton(onClick = { selected = s; speaker.speakSyllable(s.example, s.hanzi, slowTts = true) }) {
                Text(s.symbol, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
    selected?.let { s ->
        SectionCard(container = extraColors.okContainer, onClick = { speaker.speakSyllable(s.example, s.hanzi, slowTts = true) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.symbol, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.widthIn(min = 72.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.hanzi, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(8.dp))
                        PinyinText(s.example)
                    }
                    Text(s.tip, style = MaterialTheme.typography.bodyMedium)
                }
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Nghe lại")
            }
        }
    }
}

@Composable
private fun RuleCard(r: Rule) {
    val speaker = LocalContainer.current.speaker
    SectionCard {
        Text(r.title, style = MaterialTheme.typography.titleMedium)
        Text(r.body, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 4.dp))
        r.examples.forEach { (zh, py) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(zh, style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(72.dp))
                Text(py, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { speaker.speak(zh) }) { Text("Nghe") }
            }
        }
    }
}

@Composable
private fun ToneListening() {
    val speaker = LocalContainer.current.speaker
    val toneColors = LocalToneColors.current
    var round by remember { mutableIntStateOf(0) }
    var answer by remember { mutableIntStateOf(-1) }
    var score by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    val set = remember(round) { toneSets.random() }
    val target = remember(round) { (0..3).random() }
    LaunchedEffect(round) { answer = -1; speaker.speakSyllable(set[target].second, set[target].first) }

    Intro("Nghe và đoán thanh điệu. Đúng $score/$total.")
    SectionCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            OutlinedButton(onClick = { speaker.speakSyllable(set[target].second, set[target].first) }) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Nghe lại")
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (0..3).forEach { i ->
                    val (zh, py) = set[i]
                    OutlinedButton(
                        onClick = {
                            if (answer < 0) {
                                answer = i; total++
                                if (i == target) score++
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Thanh ${i + 1}", color = toneColors.of(i + 1), style = MaterialTheme.typography.labelLarge)
                            if (answer >= 0) {
                                Text(zh, style = MaterialTheme.typography.titleLarge)
                                Text(py, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            if (answer >= 0) {
                Spacer(Modifier.height(12.dp))
                Text(
                    if (answer == target) "Chính xác!" else "Chưa đúng — đó là thanh ${target + 1}: ${set[target].first} ${set[target].second}",
                    color = if (answer == target) extraColors.ok else MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { round++ }) { Text("Câu tiếp") }
            }
        }
    }
}
