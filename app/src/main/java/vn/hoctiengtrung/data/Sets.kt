package vn.hoctiengtrung.data

import org.json.JSONArray
import vn.hoctiengtrung.data.content.GrammarEntity
import vn.hoctiengtrung.data.content.LessonInfo
import vn.hoctiengtrung.data.content.SentenceRef
import vn.hoctiengtrung.data.content.SentenceRow

// Chia câu của một cấp HSK thành các bài cố định. Bản web: data/sets.ts (giữ 1:1, chung số liệu thử "sets" trong vectors.json).
// Điểm từng bài nằm trong bảng flags: "<công cụ>:<cấp>-<cách chia><nhóm>-<số bài>" = phần trăm cao nhất.

/** T = chủ đề, C = từ loại, U = chặng trên lộ trình, P = cặp thanh (Luyện thanh điệu để mã thanh "24" vào cột pos). */
enum class SetBy(val label: String) { T("Chủ đề"), U("Chặng"), C("Từ loại"), P("Cặp thanh") }

const val SET_SIZE = 10
/** Nhóm rất lớn (động từ HSK 7–9) chỉ lấy chừng này bài đầu, là các từ thông dụng hơn. */
const val MAX_SETS = 30
/** Từ vựng thì lấy hết: nhóm lớn nhất khoảng 600 từ. */
const val MAX_WORD_SETS = 80
/** Nhóm ít câu hơn thế này thì bỏ qua. */
const val MIN_GROUP = 5
/** Cấp có nhiều chặng hơn thì không chia theo chặng, danh sách sẽ quá dài. */
const val MAX_UNITS = 24
/** Từ ngần này phần trăm là đạt. */
const val PASS = 70

data class SentenceGroup(val by: SetBy, val key: String, val ids: List<Int>)

/** Bỏ câu trùng; câu đầu tiên của mọi từ đứng trước, rồi đến câu thứ hai, để hai câu cùng từ không nằm cạnh nhau. */
fun orderRefs(refs: List<SentenceRef>): List<SentenceRef> {
    val nth = HashMap<Int, Int>()
    return refs.distinctBy { it.zh }.map { r -> (nth[r.wordId] ?: 0).also { nth[r.wordId] = it + 1 } to r }.sortedBy { it.first }.map { it.second }
}

/** [refs] đã qua [orderRefs]. */
fun groupRefs(refs: List<SentenceRef>, by: SetBy): List<SentenceGroup> {
    val map = LinkedHashMap<String, MutableList<Int>>()
    for (r in refs) when (by) {
        SetBy.T -> listOf(r.topic.toString())
        SetBy.U -> listOf(r.unitNo.toString())
        SetBy.C -> r.pos.split(',')
        SetBy.P -> listOf(r.pos)
    }.forEach { map.getOrPut(it) { ArrayList() } += r.id }
    val keys = if (by == SetBy.C) WORD_CLASSES.map { it.code }.filter { it in map } else map.keys.sortedBy { it.toInt() }
    return keys.map { SentenceGroup(by, it, map.getValue(it)) }.filter { it.ids.size >= MIN_GROUP }
}

fun setByOptions(refs: List<SentenceRef>): List<SetBy> =
    if (refs.distinctBy { it.unitNo }.size <= MAX_UNITS) listOf(SetBy.T, SetBy.U, SetBy.C) else listOf(SetBy.T, SetBy.C)

/** Chia đều thành các bài khoảng [SET_SIZE] câu. */
fun splitSets(ids: List<Int>, max: Int = MAX_SETS): List<List<Int>> {
    val n = minOf(ids.size, max * SET_SIZE)
    val k = maxOf(1, Math.round(n / SET_SIZE.toFloat()))
    return List(k) { i -> ids.subList(i * n / k, (i + 1) * n / k) }
}

fun setFlagKey(tool: String, level: Int, by: SetBy, key: String, no: Int) = "$tool:$level-${by.name}$key-$no"

// ---------------------------------------------------------------- câu ví dụ ngữ pháp

class GrammarSentence(val ref: SentenceRef, val row: SentenceRow, val keys: List<String>)

/** Từ gần nghĩa: không đem ra làm đáp án nhiễu cho nhau, vì có thể cùng đúng. */
private const val NEAR_WORDS =
    "但是 可是 不过 然而 但 却|因为 由于 因|所以 因此 因而 于是 从而|如果 要是 假如 倘若 假使 若|虽然 尽管 虽 固然|即使 哪怕 就算 即便 纵然|很 非常 特别 十分 太 真 挺 极了 相当 格外 更 最|也 还 又 再|刚 刚才 刚刚|一直 从来 始终|常常 经常 往往 总是 常|和 跟 同 与 及 以及 并|给 为 替 对 向 往 朝|在 正在 正 着|吗 吧 呢 啊|不 没 没有 别|会 能 可以 可能 想 要 得 应该 必须|几 多少|了 过 完 好|除了 除 除非|而且 并且 甚至|或者 还是 要么|从 离 自 自从|被 叫 让 由 使 令|不但 不仅 不光 不只|只要 只有 只|大概 大约 左右 上下|比较 比|按照 根据 依照 凭 据|关于 对于 至于|难道 何必 何况|竟然 居然 究竟 到底|一边 一面|越 越来越|的 地 得|个 只 条 张 本 件|这 那 哪|上 下 里 外|起来 下来 下去 出来 上来 过来 上去 出去 过去|就 才 都"
private val NEAR = NEAR_WORDS.split('|').map { it.split(' ') }
fun nearWords(word: String): List<String> = NEAR.filter { word in it }.flatten()

/** Từ HSK 5 ngữ pháp rải mỏng trên nhiều chặng nên gộp theo vòng (6 chặng một vòng). */
const val GRAMMAR_ROUNDS_FROM = 5
fun grammarGroup(level: Int, unitNo: Int) = if (level >= GRAMMAR_ROUNDS_FROM) (unitNo + 5) / 6 else unitNo

/** Các từ tiếng Trung trong công thức: "即使 / 哪怕 + …" → 即使, 哪怕. */
fun patternKeys(pattern: String): List<String> = Regex("[\\u3400-\\u9fff]+").findAll(pattern).map { it.value }.distinct().toList()

/** Mỗi câu ví dụ thành một câu luyện tập; từ bị khoét (word) là từ khoá đầu tiên của công thức có trong câu. id = id bài × 100 + số thứ tự. */
fun grammarSentences(all: List<GrammarEntity>, lessons: List<LessonInfo>): List<GrammarSentence> {
    val unit = lessons.associate { (it.level to it.lesson) to it.unitNo }
    return all.flatMap { g ->
        val keys = patternKeys(g.pattern)
        val unitNo = grammarGroup(g.level, unit[g.level to g.afterLesson] ?: 1)
        val arr = JSONArray(g.examples)
        (0 until arr.length()).map { i ->
            val e = arr.getJSONObject(i)
            val id = g.id * 100 + i
            val toks = e.getString("zh").trim().split(Regex("\\s+"))
            val zh = toks.joinToString("")
            GrammarSentence(
                SentenceRef(id, g.id, 0, "", unitNo, zh),
                SentenceRow(id, zh, e.optString("py"), e.optString("vi"), toks.joinToString(" "), toks.firstOrNull { it in keys }.orEmpty(), "", g.title, g.level),
                keys,
            )
        }
    }
}
