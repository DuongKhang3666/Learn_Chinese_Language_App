package vn.hoctiengtrung.ui.more

import vn.hoctiengtrung.ui.components.FoldCard
import vn.hoctiengtrung.ui.components.rememberFolds
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import vn.hoctiengtrung.data.GuideBlock
import vn.hoctiengtrung.data.parseGuide
import vn.hoctiengtrung.ui.Nav
import vn.hoctiengtrung.ui.Routes
import vn.hoctiengtrung.ui.components.BackTopBar
import vn.hoctiengtrung.ui.components.ClickableRow
import vn.hoctiengtrung.ui.components.IconCircle
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.PinyinText

private val icons = mapOf(
    "start" to Icons.Filled.Flag, "review" to Icons.Filled.Style, "pinyin" to Icons.Filled.GraphicEq, "practice" to Icons.Filled.FitnessCenter,
    "tips" to Icons.Filled.Lightbulb, "backup" to Icons.Filled.Save, "sound" to Icons.AutoMirrored.Filled.VolumeOff,
)
private val tabRoutes = setOf(Routes.HOME, Routes.COURSE, Routes.REVIEW, Routes.DICT, Routes.MORE)

/** Hướng dẫn sử dụng: mỗi phần một dòng, mở và đóng riêng để chỗ đang đọc không bị nhảy. Bản web: screens/Guide.tsx (giữ 1:1). */
@Composable
fun GuideScreen(nav: Nav) {
    val context = LocalContext.current
    val sections = remember { parseGuide(context.assets.open("guide.json").bufferedReader().use { it.readText() }) }
    val folds = rememberFolds { listOf("start") }
    val cs = MaterialTheme.colorScheme
    Scaffold(topBar = { BackTopBar("Hướng dẫn sử dụng", onBack = { nav.back() }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            sections.forEach { s ->
                FoldCard(s.title, s.sub, s.id in folds, { folds.toggle(s.id) }, mark = { IconCircle(icons.getValue(s.id), cs.primary, cs.primaryContainer) }) {
                    HorizontalDivider(Modifier.padding(bottom = 8.dp))
                    s.blocks.forEach { b -> Block(b, nav) }
                }
            }
        }
    }
}

@Composable
private fun Block(b: GuideBlock, nav: Nav) {
    val type = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val text = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    when (b) {
        is GuideBlock.Text -> Text(b.text, text, style = type.bodyLarge)
        is GuideBlock.Steps -> Column(text, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            b.items.forEachIndexed { i, t ->
                Row {
                    Text("${i + 1}.", Modifier.width(24.dp), style = type.bodyLarge)
                    Text(t, style = type.bodyLarge)
                }
            }
        }
        is GuideBlock.Terms -> Column(text, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            b.items.forEach { (name, about) ->
                Column {
                    Text(name, style = type.titleSmall)
                    Text(about, style = type.bodyLarge, color = muted)
                }
            }
        }
        is GuideBlock.Tones -> {
            val speaker = LocalContainer.current.speaker
            b.items.forEach { (hanzi, pinyin, name, about) ->
                HorizontalDivider()
                ClickableRow({ speaker.speakSyllable(pinyin, hanzi) }) {
                    Column(Modifier.width(56.dp).padding(end = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        PinyinText(pinyin)
                        Text(hanzi, style = type.titleMedium)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(name, style = type.titleSmall)
                        Text(about, style = type.bodySmall, color = muted)
                    }
                }
            }
            HorizontalDivider()
        }
        is GuideBlock.Links -> b.items.forEach { (title, sub, route) ->
            HorizontalDivider()
            // Sang tab khác thì đóng màn này, để bấm lại tab Thêm ra danh sách chứ không ra hướng dẫn.
            ClickableRow({ if (route in tabRoutes) { nav.back(); nav.tab(route) } else nav.go(route) }) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = type.titleSmall)
                    if (sub.isNotEmpty()) Text(sub, style = type.bodySmall, color = muted)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = muted)
            }
        }
    }
}
