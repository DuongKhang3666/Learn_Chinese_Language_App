package vn.hoctiengtrung.ui.more

import vn.hoctiengtrung.ui.theme.extraColors
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.clickable
import vn.hoctiengtrung.ui.components.SectionTitle
import vn.hoctiengtrung.ui.components.IconCircle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Reorder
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
import androidx.compose.ui.Alignment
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
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Thêm", style = MaterialTheme.typography.headlineSmall)
        Group(
            nav, "Của tôi", cs.tertiary, cs.tertiaryContainer,
            Item(Icons.AutoMirrored.Filled.ShowChart, "Thống kê", "Chuỗi ngày học, số từ đã thuộc, huy hiệu", Routes.STATS),
            Item(Icons.Filled.Warning, "Từ hay quên", "Ôn riêng hoặc tạm ẩn từ đã quên nhiều lần", Routes.LEECHES),
            Item(Icons.Filled.Bookmarks, "Từ của tôi", "Từ bạn tự thêm khi gặp ngoài đời", Routes.MY_WORDS),
        )
        Group(
            nav, "Từ và chữ", cs.primary, cs.primaryContainer,
            Item(Icons.AutoMirrored.Filled.Label, "Từ vựng theo chủ đề", "Ăn uống, công việc, cảm xúc… của mọi cấp", Routes.TOPICS),
            Item(Icons.Filled.Quiz, "Trắc nghiệm", "Ôn nhanh bằng câu hỏi nhiều lựa chọn", Routes.QUIZ),
            Item(Icons.Filled.Draw, "Luyện viết chữ", "Xem thứ tự nét và viết theo", Routes.writing("")),
            Item(Icons.Filled.RecordVoiceOver, "Nhập môn Pinyin", "Thanh điệu, thanh mẫu, vận mẫu, luyện nghe", Routes.PINYIN),
        )
        Group(
            nav, "Câu và bài", x.ok, x.okContainer,
            Item(Icons.AutoMirrored.Filled.Article, "Bài đọc", "Đoạn văn, hội thoại theo cấp, có câu hỏi", Routes.READINGS),
            Item(Icons.Filled.Reorder, "Luyện câu", "Sắp xếp câu, điền từ, nghe hiểu, đọc hiểu", Routes.SENTENCES),
            Item(Icons.Filled.EditNote, "Viết câu", "Dịch Việt → Trung và đặt câu, có chấm điểm", Routes.SENTENCE_WRITING),
            Item(Icons.Filled.Mic, "Luyện nói", "Đọc to câu mẫu, máy chấm từng chữ", Routes.SPEAKING),
        )
        Group(
            nav, "Thi và cài đặt", x.plum, x.plumContainer,
            Item(Icons.Filled.EmojiEvents, "Thi thử HSK", "Đề theo cấu trúc HSK mới, tính giờ, chấm điểm", Routes.EXAM),
            Item(Icons.Filled.Settings, "Cài đặt", "Giọng đọc, nhắc học, sao lưu, giao diện", Routes.SETTINGS),
        )
    }
}

@Composable
private fun Group(nav: Nav, title: String, tint: Color, bg: Color, vararg items: Item) {
    SectionTitle(title)
    SectionCard(padding = PaddingValues(vertical = 4.dp)) {
        items.forEachIndexed { i, it ->
            if (i > 0) HorizontalDivider()
            Row(
                Modifier.fillMaxWidth().clickable { nav.go(it.route) }.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                IconCircle(it.icon, tint, bg)
                Column(Modifier.weight(1f)) {
                    Text(it.title, style = MaterialTheme.typography.titleMedium)
                    Text(it.sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
