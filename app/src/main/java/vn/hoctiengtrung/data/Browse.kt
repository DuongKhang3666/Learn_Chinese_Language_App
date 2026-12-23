package vn.hoctiengtrung.data

import vn.hoctiengtrung.data.content.WordBrief

// Kho từ vựng: lọc và chia nhóm. Bản web: web/src/data/browse.ts (giữ 1:1, chung số liệu thử "browse" trong vectors.json).

/** Từ loại; [code] là mã trong cột words.pos (tools/word_class.py). */
class WordClass(val code: String, val label: String, val sample: String)

val WORD_CLASSES = listOf(
    WordClass("n", "Danh từ", "人 书 家"),
    WordClass("v", "Động từ", "吃 看 去"),
    WordClass("a", "Tính từ", "大 好 贵"),
    WordClass("d", "Phó từ", "很 都 不"),
    WordClass("q", "Lượng từ", "个 本 张"),
    WordClass("m", "Số từ", "一 十 百"),
    WordClass("r", "Đại từ", "我 你 这"),
    WordClass("o", "Động từ năng nguyện", "能 会 想"),
    WordClass("t", "Từ chỉ thời gian", "今天 早上"),
    WordClass("f", "Phương hướng, nơi chốn", "上 里 旁边"),
    WordClass("p", "Giới từ", "在 从 把"),
    WordClass("c", "Liên từ", "和 但是"),
    WordClass("u", "Trợ từ", "的 了 吗"),
    WordClass("e", "Thán từ, tượng thanh", "啊 哈哈"),
    WordClass("k", "Tiền tố, hậu tố", "第 们 化"),
    WordClass("i", "Thành ngữ, cụm bốn chữ", "一心一意"),
    WordClass("l", "Cụm từ", "没关系"),
)

/** "n,v" → "Danh từ, động từ". */
fun classLabel(pos: String): String = pos.split(',').mapNotNull { c -> WORD_CLASSES.firstOrNull { it.code == c }?.label }
    .mapIndexed { i, s -> if (i == 0) s else s.replaceFirstChar { it.lowercase() } }.joinToString(", ")

/** 0 / rỗng = không lọc theo tiêu chí đó. */
data class WordFilter(val level: Int = 0, val cls: String = "", val topic: Int = 0) {
    fun matches(w: WordBrief) = (level == 0 || w.level == level) && (cls.isEmpty() || cls in w.classes) && (topic == 0 || w.topic == topic)
}

enum class GroupBy(val label: String) { LEVEL("Cấp"), CLASS("Từ loại"), TOPIC("Chủ đề"), LETTER("A–Z") }

/** [key]: số cấp, mã từ loại, số chủ đề hoặc chữ cái đầu của pinyin. */
class WordGroup(val by: GroupBy, val key: String, val words: List<WordBrief>)

/** Nhóm nhiều hơn chừng này từ thì không trải ra mà mở thành màn riêng để chia nhỏ tiếp. */
const val GROUP_LIMIT = 40

/** Các cách chia nhóm còn ý nghĩa với bộ lọc đang chọn; cách đầu tiên là mặc định. */
fun groupOptions(f: WordFilter): List<GroupBy> = buildList {
    if (f.level == 0) add(GroupBy.LEVEL)
    if (f.cls.isEmpty()) add(GroupBy.CLASS)
    if (f.topic == 0) add(GroupBy.TOPIC)
    add(GroupBy.LETTER)
}

/** Chia nhóm, giữ thứ tự từ như trong lộ trình. Từ có nhiều từ loại nằm ở mọi nhóm từ loại của nó. */
fun groupWords(words: List<WordBrief>, by: GroupBy): List<WordGroup> {
    val map = LinkedHashMap<String, MutableList<WordBrief>>()
    fun put(k: String, w: WordBrief) { map.getOrPut(k) { mutableListOf() }.add(w) }
    words.forEach { w ->
        when (by) {
            GroupBy.LEVEL -> put(w.level.toString(), w)
            GroupBy.CLASS -> w.classes.forEach { put(it, w) }
            GroupBy.TOPIC -> put(w.topic.toString(), w)
            GroupBy.LETTER -> put(w.pinyinPlain.take(1).uppercase(), w)
        }
    }
    val keys = when (by) {
        GroupBy.LEVEL, GroupBy.TOPIC -> map.keys.sortedBy { it.toInt() }
        GroupBy.CLASS -> WORD_CLASSES.map { it.code }.filter { it in map }
        GroupBy.LETTER -> map.keys.sorted()
    }
    return keys.map { k -> WordGroup(by, k, map.getValue(k).let { ws -> if (by == GroupBy.LETTER) ws.sortedBy { it.pinyinPlain } else ws }) }
}

/** Bộ lọc hẹp hơn khi mở một nhóm lớn thành màn riêng. */
fun WordFilter.narrow(g: WordGroup): WordFilter = when (g.by) {
    GroupBy.LEVEL -> copy(level = g.key.toInt())
    GroupBy.CLASS -> copy(cls = g.key)
    GroupBy.TOPIC -> copy(topic = g.key.toInt())
    GroupBy.LETTER -> this
}
