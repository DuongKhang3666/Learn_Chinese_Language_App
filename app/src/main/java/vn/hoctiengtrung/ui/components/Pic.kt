package vn.hoctiengtrung.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Hình minh hoạ đóng gói sẵn trong assets/pic (tạo bằng tools/build_pics.py).
// Emoji trong dữ liệu chỉ là mã gọi hình nên máy nào cũng hiện giống nhau. "@tên" = ảnh chụp.
// Bản web: web/src/ui/pic.tsx (giữ 1:1).

private val PIC = Regex(
    "@[a-z0-9-]+|[\\x{1F000}-\\x{1FAFF}\\u2600-\\u2604\\u2607-\\u26FF\\u2705\\u2708-\\u270D\\u231A\\u23F0\\u2744\\u27A1\\u2B05-\\u2B07\\u2B50]" +
        "[\\uFE0F\\x{1F3FB}-\\x{1F3FF}]*(?:\\u200D[\\x{1F000}-\\x{1FAFF}\\u2600-\\u27BF]\\uFE0F?)*",
)
private val PHOTO = Regex("@[a-z0-9-]+")

fun hasPic(t: String) = PIC.containsMatchIn(t)
fun isPhoto(t: String) = PHOTO.matches(t)
/** Chỉ gồm hình, không kèm chữ. */
fun picOnly(t: String) = hasPic(t) && PIC.replace(t, "").isBlank()
/** Cỡ hình trong ô đáp án: càng nhiều hình càng nhỏ. */
fun tileSize(t: String): Dp = if (isPhoto(t)) 220.dp else when (PIC.findAll(t).count()) { 1 -> 68.dp; 2 -> 38.dp; else -> 26.dp }
fun picCode(e: String): String =
    if (e.startsWith("@")) e.drop(1) else e.codePoints().toArray().filter { it != 0xFE0F }.joinToString("-") { it.toString(16) }

private val cache = LruCache<String, ImageBitmap>(60)

private fun load(context: Context, code: String): ImageBitmap? = cache.get(code) ?: runCatching {
    context.assets.open("pic/$code.webp").use { BitmapFactory.decodeStream(it) }.asImageBitmap()
}.getOrNull()?.also { cache.put(code, it) }

/** Một hình; thiếu file thì hiện emoji của máy. [size] là cỡ hình, với ảnh chụp là cỡ tối đa. */
@Composable
fun Pic(e: String, size: Dp = 44.dp, modifier: Modifier = Modifier, description: String? = null) {
    val context = LocalContext.current
    val image = remember(e) { load(context, picCode(e)) }
    when {
        image == null -> Text(if (isPhoto(e)) "🖼️" else e, fontSize = (size.value * .75f).sp, lineHeight = size.value.sp, modifier = modifier)
        isPhoto(e) -> Image(image, description, modifier.widthIn(max = size).aspectRatio(1f).clip(RoundedCornerShape(12.dp)))
        else -> Image(image, description, modifier.size(size))
    }
}

/** Chuỗi có hình xen chữ, xuống dòng theo \n. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PicText(t: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        t.split('\n').forEach { line ->
            val gap = if (size < 40.dp) 3.dp else 6.dp
            FlowRow(horizontalArrangement = Arrangement.spacedBy(gap, if (size < 40.dp) Alignment.CenterHorizontally else Alignment.Start), verticalArrangement = Arrangement.spacedBy(gap), itemVerticalAlignment = Alignment.CenterVertically) {
                var at = 0
                PIC.findAll(line).forEach { m ->
                    line.substring(at, m.range.first).trim().let { if (it.isNotEmpty()) Text(it, fontSize = 18.sp) }
                    Pic(m.value, size, description = "Hình")
                    at = m.range.last + 1
                }
                line.substring(at).trim().let { if (it.isNotEmpty()) Text(it, fontSize = 18.sp) }
            }
        }
    }
}
