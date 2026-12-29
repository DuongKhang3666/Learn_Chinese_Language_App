package vn.hoctiengtrung.data

import org.json.JSONArray
import vn.hoctiengtrung.data.content.RadicalEntity

// Bộ thủ và cấu tạo chữ. Bản web: web/src/data/radicals.ts (giữ 1:1).

/** Bộ có từ ngần này chữ trong đề cương thì xếp vào nhóm "Hay gặp". */
const val COMMON_RADICAL = 20

/** Các dạng của bộ: dạng gốc trước, rồi các biến thể hiện được (人 亻). Dạng ngoài khối chữ Hán thường nhiều máy không có phông. */
fun RadicalEntity.shown(): List<String> = listOf(ch) + forms.filter { it.length == 1 && it[0] in '\u4e00'..'\u9fff' }

/** "人 (亻)" */
fun RadicalEntity.label(): String = shown().let { f -> if (f.size > 1) "${f[0]} (${f.drop(1).joinToString(" ")})" else f[0] }

/** Một phần của chữ; [role]: "s" = gợi nghĩa, "p" = gợi âm, "" = phần khác. */
data class CharPart(val c: String, val role: String, val pinyin: String, val hanViet: String, val meaning: String)

fun parseParts(json: String): List<CharPart> {
    if (json.isEmpty()) return emptyList()
    val a = JSONArray(json)
    return (0 until a.length()).map { a.getJSONObject(it) }.map { CharPart(it.getString("c"), it.getString("r"), it.getString("py"), it.getString("hv"), it.getString("m")) }
}

fun kindLabel(kind: String): Pair<String, String>? = when (kind) {
    "p" -> "Chữ hình thanh" to "Một phần gợi nghĩa, một phần gợi cách đọc."
    "i" -> "Chữ hội ý" to "Ghép nghĩa của các phần lại với nhau."
    "x" -> "Chữ tượng hình" to "Vẽ lại hình dáng của vật."
    else -> null
}

fun roleLabel(role: String) = when (role) { "s" -> "Gợi nghĩa"; "p" -> "Gợi âm"; else -> "Thành phần" }

enum class RKind { MEANING, GLYPH, IN_CHAR }

/** Một câu hỏi bộ thủ. [prompt] = chữ hiện to (bộ thủ hoặc chữ), [options] = bốn bộ để chọn. */
data class RQuestion(val kind: RKind, val radical: RadicalEntity, val prompt: String, val options: List<RadicalEntity>, val answer: Int)

/** [chars]: vài chữ thuộc từng bộ, dùng cho câu "chữ này thuộc bộ nào". */
fun radicalQuestions(targets: List<RadicalEntity>, all: List<RadicalEntity>, chars: Map<Int, List<String>>): List<RQuestion> =
    targets.mapIndexed { i, r ->
        val own = chars[r.no].orEmpty()
        val kind = if (i % 3 == 2 && own.isNotEmpty()) RKind.IN_CHAR else if (i % 3 == 1) RKind.GLYPH else RKind.MEANING
        val others = all.filter { it.no != r.no && it.meaningVi != r.meaningVi }.shuffled().take(3)
        val options = (others + r).shuffled()
        val prompt = when (kind) { RKind.IN_CHAR -> own.random(); RKind.MEANING -> r.shown().random(); RKind.GLYPH -> r.ch }
        RQuestion(kind, r, prompt, options, options.indexOf(r))
    }
