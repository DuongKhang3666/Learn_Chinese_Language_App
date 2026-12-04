package vn.hoctiengtrung.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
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

@Composable
fun MoreScreen(nav: Nav) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Thêm", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 4.dp))
        Entry(Icons.AutoMirrored.Filled.ShowChart, "Thống kê", "Chuỗi ngày học, số từ đã thuộc, dự báo ôn tập") { nav.go(Routes.STATS) }
        Entry(Icons.Filled.Bookmarks, "Từ của tôi", "Những từ bạn tự thêm khi gặp ngoài đời") { nav.go(Routes.MY_WORDS) }
        Entry(Icons.Filled.Quiz, "Trắc nghiệm", "Ôn nhanh bằng câu hỏi nhiều lựa chọn") { nav.go(Routes.QUIZ) }
        Entry(Icons.Filled.Draw, "Luyện viết chữ", "Xem thứ tự nét và tự viết theo") { nav.go(Routes.writing("")) }
        Entry(Icons.Filled.RecordVoiceOver, "Nhập môn Pinyin", "Thanh điệu, thanh mẫu, vận mẫu, luyện nghe") { nav.go(Routes.PINYIN) }
        Entry(Icons.Filled.Settings, "Cài đặt", "Giọng đọc, nhắc học, sao lưu, giao diện") { nav.go(Routes.SETTINGS) }
    }
}

@Composable
private fun Entry(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
