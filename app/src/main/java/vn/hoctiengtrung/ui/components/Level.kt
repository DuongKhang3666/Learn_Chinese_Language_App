package vn.hoctiengtrung.ui.components

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import vn.hoctiengtrung.reminder.levelName
import kotlin.math.abs

// Chọn cấp HSK, dùng chung cho mọi mục luyện. Bản web: ui/level.tsx

val ALL_LEVELS = (1..7).toList()

/** Cấp gần nhất có trong danh sách. */
fun nearestLevel(want: Int, levels: List<Int>) = levels.minBy { abs(it - want) }

/** Lựa chọn nhớ giữa các lần mở: cấp ("level") và cách làm của từng mục ("mode_lc"…). */
@Composable
fun rememberPickPrefs(): SharedPreferences {
    val ctx = LocalContext.current
    return remember { ctx.getSharedPreferences("pick", Context.MODE_PRIVATE) }
}

class LevelPick(private val state: MutableIntState, private val prefs: SharedPreferences, private val levels: List<Int>) {
    /** 0 = chưa đọc xong tiến độ, màn hình chờ một nhịp rồi mới vẽ danh sách. */
    val level get() = state.intValue.let { if (it == 0) 0 else nearestLevel(it, levels) }
    fun pick(l: Int) { prefs.edit().putInt("level", l).apply(); state.intValue = l }
}

/** Cấp đang chọn: chọn ở một mục thì mục khác cũng mở đúng cấp đó. Chưa chọn lần nào thì theo cấp đang học. */
@Composable
fun rememberLevel(levels: List<Int> = ALL_LEVELS): LevelPick {
    val repo = LocalContainer.current.repository
    val prefs = rememberPickPrefs()
    val state = remember { mutableIntStateOf(prefs.getInt("level", 0)) }
    LaunchedEffect(Unit) { if (state.intValue == 0) state.intValue = repo.currentLevel() }
    return LevelPick(state, prefs, levels)
}

/** 0 trong [levels] = "Mọi cấp". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LevelChips(level: Int, levels: List<Int> = ALL_LEVELS, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        levels.forEach { l -> FilterChip(selected = level == l, onClick = { onPick(l) }, label = { Text(if (l == 0) "Mọi cấp" else levelName(l)) }) }
    }
}
