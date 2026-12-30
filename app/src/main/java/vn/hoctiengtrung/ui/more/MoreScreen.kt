package vn.hoctiengtrung.ui.more

import vn.hoctiengtrung.ui.components.FoldCard
import vn.hoctiengtrung.ui.components.Folds
import vn.hoctiengtrung.ui.components.rememberFolds
import vn.hoctiengtrung.ui.components.rememberPickPrefs
import vn.hoctiengtrung.ui.components.ClickableRow
import androidx.compose.material.icons.filled.Person
import vn.hoctiengtrung.ui.theme.extraColors
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.layout.PaddingValues
import vn.hoctiengtrung.ui.components.IconCircle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.SectionCard

private class Item(val icon: ImageVector, val title: String, val sub: String, val route: String)

@Composable
fun MoreScreen(nav: Nav) {
    val cs = MaterialTheme.colorScheme
    val x = extraColors
    val prefs = rememberPickPrefs()
    // Nhóm hay dùng mở sẵn cho lần sau.
    val folds = rememberFolds(save = { prefs.edit().putStringSet("fold_more", it.toSet()).apply() }) { prefs.getStringSet("fold_more", null).orEmpty().toList() }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Thêm", style = MaterialTheme.typography.headlineSmall)
        Group(
            nav, folds, "Của tôi", Icons.Filled.Person, cs.tertiary, cs.tertiaryContainer,
            Item(Icons.AutoMirrored.Filled.ShowChart, "Thống kê", "Chuỗi ngày học, số từ đã thuộc, huy hiệu", Routes.STATS),
            Item(Icons.Filled.Warning, "Từ hay quên", "Ôn riêng hoặc tạm ẩn từ đã quên nhiều lần", Routes.LEECHES),
            Item(Icons.Filled.Bookmarks, "Từ của tôi", "Từ bạn tự thêm khi gặp ngoài đời", Routes.MY_WORDS),
        )
        Group(
            nav, folds, "Từ và chữ", Icons.AutoMirrored.Filled.MenuBook, cs.primary, cs.primaryContainer,
            Item(Icons.AutoMirrored.Filled.Label, "Từ vựng theo chủ đề", "Ăn uống, công việc, cảm xúc… của mọi cấp", Routes.TOPICS),
            Item(Icons.Filled.Quiz, "Trắc nghiệm", "Mọi từ của từng cấp chia thành bài 10 từ, nhớ điểm", Routes.QUIZ),
            Item(Icons.Filled.Category, "Bộ thủ", "214 bộ, chữ cùng bộ và bài luyện", Routes.RADICALS),
            Item(Icons.AutoMirrored.Filled.CallSplit, "Từ dễ nhầm", "以为 hay 认为? 200 nhóm từ gần nghĩa", Routes.CONFUSE_LIST),
            Item(Icons.AutoMirrored.Filled.MenuBook, "Ngữ pháp", "Mục lục theo cấp HSK, từng chặng một", Routes.GRAMMARS),
            Item(Icons.Filled.Draw, "Luyện viết chữ", "Xem thứ tự nét và viết theo", Routes.writing("")),
            Item(Icons.Filled.RecordVoiceOver, "Nhập môn Pinyin", "Thanh điệu, thanh mẫu, vận mẫu, luyện nghe", Routes.PINYIN),
        )
        Group(
            nav, folds, "Đọc và viết câu", Icons.Filled.EditNote, x.ok, x.okContainer,
            Item(Icons.AutoMirrored.Filled.Article, "Bài đọc", "341 bài theo cấp HSK và thể loại, có câu hỏi", Routes.READINGS),
            Item(Icons.Filled.Reorder, "Luyện câu", "Theo cấp HSK, chủ đề: sắp xếp, điền từ, nghe, đọc", Routes.SENTENCES),
            Item(Icons.AutoMirrored.Filled.Rule, "Bài tập ngữ pháp", "Điền từ, sắp xếp, đọc, nghe theo từng chặng", Routes.GRAMMAR_PRACTICE),
            Item(Icons.Filled.SearchOff, "Tìm chỗ sai", "314 câu mắc lỗi thường gặp, kèm lý do", Routes.MISTAKE_TOPICS),
            Item(Icons.Filled.EditNote, "Viết câu", "Theo cấp HSK, chủ đề: ghép gợi ý, dịch, đặt câu", Routes.SENTENCE_WRITING),
        )
        Group(
            nav, folds, "Nghe và nói", Icons.Filled.Headphones, x.ok, x.okContainer,
            Item(Icons.Filled.Headphones, "Nghe đoạn văn", "341 bài nghe theo cấp HSK và thể loại, có câu hỏi", Routes.LISTENS),
            Item(Icons.Filled.Hearing, "Nghe chép", "Theo cấp HSK, chủ đề: nghe rồi viết lại câu", Routes.DICTATION),
            Item(Icons.Filled.Work, "Tiếng Trung đi làm", "30 hội thoại, 302 từ: nhận ca, báo lỗi máy, giục hàng", Routes.WORK),
            Item(Icons.Filled.Forum, "Tình huống giao tiếp", "94 hội thoại HSK 1 đến 7–9, app nghe và đáp lại", Routes.SITUATIONS),
            Item(Icons.Filled.RecordVoiceOver, "Luyện nói", "Theo cấp HSK, chủ đề: đọc to, máy chấm từng chữ", Routes.SPEAKING),
            Item(Icons.Filled.GraphicEq, "Luyện thanh điệu", "Đo cao độ giọng bạn, thấy ngay sai thanh nào", Routes.TONES),
        )
        Group(
            nav, folds, "Thi thử", Icons.Filled.EmojiEvents, x.plum, x.plumContainer,
            Item(Icons.Filled.EmojiEvents, "Thi thử HSK", "Đề theo cấu trúc HSK mới, tính giờ, chấm điểm", Routes.EXAM),
            Item(Icons.Filled.Mic, "Thi nói", "12 đề HSK 3–6: tính giờ, ghi âm, tự chấm", Routes.SPEAK_EXAMS),
        )
        SectionCard(padding = PaddingValues(0.dp)) {
            ItemRow(Item(Icons.Filled.Settings, "Cài đặt", "Giọng đọc, nhắc học, sao lưu, giao diện", Routes.SETTINGS), cs.primary, cs.primaryContainer, nav)
            HorizontalDivider()
            ItemRow(Item(Icons.AutoMirrored.Filled.HelpOutline, "Hướng dẫn sử dụng", "Học mỗi ngày thế nào, nên luyện mục nào", Routes.GUIDE), cs.primary, cs.primaryContainer, nav)
        }
    }
}

/** Mỗi nhóm một dòng, bấm thì xổ ra các mục. */
@Composable
private fun Group(nav: Nav, folds: Folds, title: String, icon: ImageVector, tint: Color, bg: Color, vararg items: Item) {
    FoldCard(title, items.joinToString(", ") { it.title }, title in folds, { folds.toggle(title) }, mark = { IconCircle(icon, tint, bg) }) {
        items.forEach { HorizontalDivider(); ItemRow(it, tint, bg, nav, Modifier.padding(start = 8.dp)) }
    }
}

@Composable
private fun ItemRow(item: Item, tint: Color, bg: Color, nav: Nav, modifier: Modifier = Modifier) {
    ClickableRow({ nav.go(item.route) }, modifier) {
        IconCircle(item.icon, tint, bg)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            Text(item.sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
