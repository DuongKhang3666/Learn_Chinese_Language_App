package vn.hoctiengtrung.ui.practice

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/*
 * Đề thi thử theo cấu trúc HSK mới: kiểu dữ liệu và chấm điểm. Đề do tools/exams.py tạo từ tools/curated/exam_*.txt.
 * Logic thuần, bản web: web/src/data/exam.ts (giữ 1:1).
 */

/** Từng (từ, pinyin); đề HSK 3 trở lên không có pinyin thì chỉ một phần tử với pinyin rỗng. */
data class ExamText(val tokens: List<Pair<String, String>>, val ruby: Boolean) {
    val plain get() = tokens.joinToString("") { it.first }
}

data class ExamItem(
    /** Câu hỏi / vế trái. */ val q: ExamText?,
    /** Câu hỏi được đọc lên (phần Nghe). */ val spoken: String?,
    /** Lời thoại riêng của câu (phần Nghe, dạng nối). */ val audio: List<Pair<String, String>>,
    /** Các lựa chọn; rỗng = chọn trong ngân hàng của nhóm. */ val options: List<ExamText>,
    /** Chỉ số đáp án đúng. */ val right: Int,
    /** Đáp án chữ / bài mẫu. */ val sample: String?,
    /** Từ bắt buộc dùng. */ val words: String?,
    /** Số chữ tối thiểu (0 = không yêu cầu). */ val minChars: Int,
)

data class ExamGroup(val audio: List<Pair<String, String>>, val text: List<ExamText>, val bank: List<ExamText>, val items: List<ExamItem>)
/** [kind]: pick, judge, match, order, type, short, write, speak. */
data class ExamPart(val kind: String, val hint: String, val groups: List<ExamGroup>)
data class ExamPaperSection(val name: String, val minutes: Int, val parts: List<ExamPart>)

const val EXAM_PASS = 60
fun isSelfGraded(kind: String) = kind == "short" || kind == "write" || kind == "speak"
/** Khoá trả lời "phần.dạng.nhóm.câu". */
fun itemKey(s: Int, p: Int, g: Int, i: Int) = "$s.$p.$g.$i"

/** Trọng số trong một phần: bài văn > viết câu, nói > câu trắc nghiệm. */
fun examWeight(kind: String, it: ExamItem) = when (kind) { "write" -> if (it.minChars > 0) 5 else 2; "speak" -> 3; else -> 1 }

private val PUNCT = Regex("[\\s，。、！？；：“”‘’《》（）,.!?;:'\"()]")
private fun bare(s: String) = s.replace(PUNCT, "")

/** Bài làm khớp đáp án (gõ chữ, trả lời ngắn): bỏ qua dấu câu và khoảng trắng. */
fun sameText(answer: String, key: String) = bare(answer).isNotEmpty() && bare(answer) == bare(key)

/** Điểm một câu 0..1 ([answer] là Int hoặc String); câu tự chấm chưa chấm: trả lời ngắn khớp đáp án thì được điểm, còn lại 0. */
fun itemScore(kind: String, it: ExamItem, answer: Any?, self: Double?): Double {
    val textOk = answer is String && sameText(answer, it.sample.orEmpty())
    return when {
        isSelfGraded(kind) -> self ?: if (kind == "short" && textOk) 1.0 else 0.0
        kind == "type" -> if (textOk) 1.0 else 0.0
        else -> if (answer == it.right) 1.0 else 0.0
    }
}

/** Điểm 0..100 của từng phần thi. */
fun paperScores(sections: List<ExamPaperSection>, answers: Map<String, Any>, self: Map<String, Double>): List<Int> =
    sections.mapIndexed { si, s ->
        var got = 0.0
        var all = 0
        s.parts.forEachIndexed { pi, p -> p.groups.forEachIndexed { gi, g -> g.items.forEachIndexed { ii, it ->
            val key = itemKey(si, pi, gi, ii)
            val w = examWeight(p.kind, it)
            all += w
            got += w * itemScore(p.kind, it, answers[key], self[key])
        } } }
        if (all == 0) 0 else (got * 100 / all).roundToInt()
    }

fun averageScore(scores: List<Int>) = if (scores.isEmpty()) 0 else (scores.sum().toDouble() / scores.size).roundToInt()
fun ExamPaperSection.countItems() = parts.sumOf { p -> p.groups.sumOf { it.items.size } }
/** Số chữ Hán đã viết. */
fun hanCount(s: String) = s.count { it in '㐀'..'鿿' }

// ---------------------------------------------------------------- Đọc JSON

private fun <T> JSONArray?.map(f: (JSONArray, Int) -> T): List<T> = if (this == null) emptyList() else (0 until length()).map { f(this, it) }
private fun pairs(a: JSONArray?) = a.map { x, i -> x.getJSONArray(i).let { it.getString(0) to it.optString(1) } }
private fun text(v: Any?): ExamText? = when (v) {
    is String -> ExamText(listOf(v to ""), ruby = false)
    is JSONArray -> ExamText(pairs(v), ruby = true)
    else -> null
}
private fun texts(a: JSONArray?) = a.map { x, i -> text(x.get(i))!! }

fun parseExam(json: String): List<ExamPaperSection> = JSONArray(json).map { sections, si ->
    val s = sections.getJSONObject(si)
    ExamPaperSection(s.getString("n"), s.getInt("m"), s.getJSONArray("p").map { parts, pi ->
        val p = parts.getJSONObject(pi)
        ExamPart(p.getString("k"), p.getString("h"), p.getJSONArray("g").map { groups, gi ->
            val g = groups.getJSONObject(gi)
            ExamGroup(pairs(g.optJSONArray("a")), texts(g.optJSONArray("t")), texts(g.optJSONArray("b")), g.getJSONArray("i").map { items, ii -> item(items.getJSONObject(ii)) })
        })
    })
}

private fun item(o: JSONObject) = ExamItem(
    q = text(o.opt("q")),
    spoken = o.opt("s") as? String,
    audio = pairs(o.optJSONArray("a")),
    options = texts(o.optJSONArray("o")),
    right = o.optInt("r", -1),
    sample = o.opt("x") as? String,
    words = o.opt("w") as? String,
    minChars = o.optInt("n", 0),
)
