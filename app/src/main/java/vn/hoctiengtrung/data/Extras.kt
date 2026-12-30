package vn.hoctiengtrung.data

import org.json.JSONArray
import org.json.JSONObject
import vn.hoctiengtrung.data.content.ExtraEntity
import vn.hoctiengtrung.data.content.SentenceRow

// Nội dung luyện thêm (bảng extras). Bản web: web/src/data/extras.ts (giữ 1:1).
// Khoá tiến độ: "cf:<id>", "er:<id>", "st:<id>", "wk:<id>" (đóng vai), "wv:<id>" (điểm bài từ), "sp:<id>", nằm trong file sao lưu.

data class Line(val zh: String, val pinyin: String, val vi: String)

/** "他 是 学生 。" → "他是学生。" */
fun joinSeg(seg: String) = seg.replace(" ", "")

val ExtraEntity.flag get() = "$kind:$id"

private inline fun <T> JSONArray.list(item: JSONArray.(Int) -> T): List<T> = (0 until length()).map { i -> item(i) }
private fun JSONArray.strings() = list { getString(it) }
private fun JSONArray.line() = Line(getString(0), getString(1), getString(2))

// ---------------------------------------------------------------- từ dễ nhầm

data class ConfuseWord(val word: String, val pinyin: String, val use: String, val examples: List<Line>)
data class ConfuseBlank(val sentence: String, val answer: String, val options: List<String>, val zh: String, val pinyin: String, val vi: String)
data class Confuse(val tip: String, val words: List<ConfuseWord>, val notes: List<String>, val blanks: List<ConfuseBlank>, val grammar: List<Int>)

fun ExtraEntity.confuse(): Confuse = JSONObject(data).run {
    Confuse(
        getString("tip"),
        getJSONArray("w").list { getJSONObject(it) }.map { w -> ConfuseWord(w.getString("w"), w.getString("py"), w.getString("d"), w.getJSONArray("ex").list { getJSONArray(it).line() }) },
        getJSONArray("n").strings(),
        getJSONArray("q").list { getJSONObject(it) }.map { q -> ConfuseBlank(q.getString("s"), q.getString("a"), q.getJSONArray("o").strings(), q.getString("zh"), q.getString("py"), q.getString("vi")) },
        getJSONArray("g").list { getInt(it) },
    )
}

data class FillQuestion(val group: ExtraEntity, val tip: String, val before: String, val zh: String, val pinyin: String, val vi: String, val options: List<String>, val answer: Int)

fun fillQuestions(groups: List<ExtraEntity>): List<FillQuestion> = groups.flatMap { g ->
    val d = g.confuse()
    d.blanks.map { q ->
        val options = q.options.shuffled()
        FillQuestion(g, d.tip, q.sentence.split("___").joinToString("＿＿") { joinSeg(it) }, joinSeg(q.zh), q.pinyin, q.vi, options, options.indexOf(q.answer))
    }
}

// ---------------------------------------------------------------- câu sai

/** [words] = các từ của câu sai, [bad] = vị trí sai; [zh] = câu đúng. */
data class Mistake(val words: List<String>, val bad: List<Int>, val zh: String, val pinyin: String, val vi: String, val note: String)

fun ExtraEntity.mistake(): Mistake = JSONObject(data).run {
    Mistake(getJSONArray("w").strings(), getJSONArray("b").list { getInt(it) }, getString("zh"), getString("py"), getString("vi"), getString("n"))
}

fun isPunct(t: String) = t.none { it in '\u3400'..'\u9fff' || it in '0'..'9' }

// ---------------------------------------------------------------- hội thoại, đề nói

data class Turn(val who: String, val zh: String, val pinyin: String, val vi: String)

/** [lines] = lời thoại, [key] = mẫu câu. Vai B là người học. Chỉ có ở lộ trình Đi làm: nhóm bài [group] và các từ của bài [words]. */
data class Situation(val icon: String, val scene: String, val a: String, val b: String, val lines: List<Turn>, val key: List<Line>, val group: String, val words: List<String>)

fun ExtraEntity.situation(): Situation = JSONObject(data).run {
    Situation(
        getString("icon"), getString("scene"), getString("a"), getString("b"),
        getJSONArray("l").list { getJSONArray(it) }.map { Turn(it.getString(0), it.getString(1), it.getString(2), it.getString(3)) },
        getJSONArray("k").list { getJSONArray(it).line() },
        optString("g"), optJSONArray("w")?.strings().orEmpty(),
    )
}

/** Một lượt đóng vai: máy nói các câu của [a], rồi người học nói câu [b] (null khi A nói câu cuối). */
data class RoleTurn(val a: List<Turn>, val b: Turn?)

fun turnsOf(lines: List<Turn>): List<RoleTurn> {
    val out = ArrayList<RoleTurn>()
    var a = ArrayList<Turn>()
    for (l in lines) if (l.who == "A") a += l else { out += RoleTurn(a, l); a = ArrayList() }
    if (a.isNotEmpty()) out += RoleTurn(a, null)
    return out
}

/** Từ ngần này điểm thì coi như nói được câu, hội thoại đi tiếp. */
const val TURN_PASS = 60

/** Bài của lộ trình Đi làm dùng chung màn học từ với cấp số 0; điểm bài kiểm tra ở cờ này. */
const val WORK_LEVEL = 0
fun workWordsFlag(id: Int) = "wv:$id"

/** Một phần của đề nói; [kind]: repeat, photo, retell, story, answer. */
data class SpeakItem(val kind: String, val pics: List<String>, val question: Line?, val zh: String, val pinyin: String, val vi: String)

fun ExtraEntity.speakItems(): List<SpeakItem> = JSONArray(data).list { getJSONObject(it) }.map { o ->
    SpeakItem(
        o.getString("t"), o.optJSONArray("p")?.strings().orEmpty(),
        if (o.has("q")) Line(o.getString("q"), o.getString("qpy"), o.getString("qvi")) else null,
        o.getString("zh"), o.getString("py"), o.getString("vi"),
    )
}

/** Tên phần và việc cần làm. */
fun speakLabel(kind: String): Pair<String, String> = when (kind) {
    "repeat" -> "Nghe và nhắc lại" to "Nghe một lần rồi nói lại cả câu."
    "photo" -> "Tả tranh" to "Nói một, hai câu về bức tranh."
    "retell" -> "Nghe và kể lại" to "Nghe một lần rồi kể lại nội dung bằng lời của bạn."
    "story" -> "Kể chuyện theo tranh" to "Nhìn các tranh theo thứ tự và kể thành một câu chuyện."
    else -> "Trả lời câu hỏi" to "Nói ý kiến của bạn, có lý do và ví dụ."
}

/** Phần nghe trước rồi mới nói. */
fun isListen(kind: String) = kind == "repeat" || kind == "retell"

/** Giây chuẩn bị, giây nói theo cấu trúc phần nói của HSK mới. */
fun speakTimes(level: Int, kind: String): Pair<Int, Int> = when (kind) {
    "repeat" -> 0 to 10
    "photo" -> 5 to 15
    "retell" -> 0 to (if (level <= 4) 40 else 90)
    "story" -> 180 to 120
    else -> when (level) { 3 -> 180 to 90; 4 -> 210 to 120; else -> 210 to 150 }
}

/** Điểm tối đa của từng câu, cộng lại đủ 100. Cách chia này của app, đề thật không công bố. */
fun speakPoints(level: Int, kind: String): Int = if (level >= 4) 20 else when (kind) { "repeat" -> 5; "photo" -> 6; else -> 15 }

/** [grades]: 0 = chưa được, 1 = tạm, 2 = tốt; thiếu thì tính 0. */
fun speakScore(level: Int, kinds: List<String>, grades: List<Int?>): Int =
    (kinds.withIndex().sumOf { (i, k) -> speakPoints(level, k) * (grades.getOrNull(i) ?: 0) } + 1) / 2

// ---------------------------------------------------------------- nghe chép

data class Dictation(val zh: String, val pinyin: String, val vi: String, val words: List<String>, val tiles: List<String>)

/** tiles = các từ của câu trộn với vài từ lấy ở câu khác. */
fun dictations(rows: List<SentenceRow>): List<Dictation> {
    val all = rows.map { r -> r.seg.split(' ').filter { it.isNotEmpty() && !isPunct(it) } }
    return rows.mapIndexed { i, r ->
        val words = all[i]
        val extra = all.filterIndexed { j, _ -> j != i }.flatten().shuffled().distinct().filter { it !in words }.take(if (words.size > 6) 3 else 2)
        Dictation(r.zh, r.pinyin, r.translation, words, (words + extra).shuffled())
    }
}

/** 他, 她, 它 đọc giống hệt nhau nên khi nghe chép coi là một. */
fun sameSound(s: String) = s.replace('她', '他').replace('它', '他')
