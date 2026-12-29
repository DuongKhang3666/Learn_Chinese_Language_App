package vn.hoctiengtrung.ui.quiz

import vn.hoctiengtrung.data.ReviewMode
import java.text.Normalizer

/** Chiều hỏi thực tế của một thẻ: chế độ Trộn đổi chiều theo thẻ và theo số lần đã ôn. */
fun effectiveMode(mode: ReviewMode, key: String, reps: Int): ReviewMode {
    if (mode != ReviewMode.MIXED) return mode
    val modes = listOf(ReviewMode.ZH_TO_VI, ReviewMode.VI_TO_ZH, ReviewMode.LISTEN)
    return modes[(key.sumOf { it.code } + reps) % modes.size]
}

private const val MARK_1 = '̄'
private const val MARK_2 = '́'
private const val MARK_3 = '̌'
private const val MARK_4 = '̀'
private const val DIAERESIS = '̈'
private val MARKS = charArrayOf(MARK_1, MARK_2, MARK_3, MARK_4)

/** Tách pinyin thành chuỗi chữ cái không dấu (ü = v) và dãy thanh (dấu thanh hoặc số 1–4). */
private class Parsed(val letters: String, val tones: List<Int>, val hasTone: Boolean)

private fun parse(s: String): Parsed {
    val letters = StringBuilder()
    val tones = mutableListOf<Int>()
    var hasTone = false
    Normalizer.normalize(s.lowercase().replace("u:", "ü"), Normalizer.Form.NFD).forEach { c ->
        val m = MARKS.indexOf(c)
        when {
            m >= 0 -> { tones += m + 1; hasTone = true }
            c == DIAERESIS -> if (letters.isNotEmpty() && letters.last() == 'u') letters.setCharAt(letters.length - 1, 'v')
            c in '1'..'5' -> { if (c != '5') tones += c - '0'; hasTone = true }
            c in 'a'..'z' -> letters.append(c)
        }
    }
    return Parsed(letters.toString(), tones, hasTone)
}

enum class PinyinVerdict { OK, TONE, WRONG }

/**
 * So pinyin người học gõ với pinyin đúng. Không gõ thanh (không dấu, không số) thì chỉ so chữ cái;
 * gõ thanh (bằng số "hao3" hoặc dấu) thì so cả thanh, thanh nhẹ bỏ qua.
 */
fun checkPinyin(input: String, target: String): PinyinVerdict {
    val a = parse(input)
    val b = parse(target)
    if (a.letters.isEmpty() || a.letters != b.letters) return PinyinVerdict.WRONG
    if (!a.hasTone || a.tones == b.tones) return PinyinVerdict.OK
    return PinyinVerdict.TONE
}

private fun sandhi(p: String) =
    Normalizer.normalize(p, Normalizer.Form.NFC).replace(Regex("y[íì]"), "yī").replace("bú", "bù")

/**
 * Các cách đọc cùng âm khác thanh (đổi thanh của một âm tiết), dùng làm đáp án nhiễu.
 * Bỏ những cách trùng với biến điệu khi nói (nǐ hǎo → ní hǎo, 一半 → yíbàn) vì nghe cũng đúng.
 */
fun toneVariants(pinyin: String, hanzi: String = ""): List<String> {
    val d = Normalizer.normalize(pinyin, Normalizer.Form.NFD)
    val out = LinkedHashSet<String>()
    d.forEachIndexed { i, c ->
        val m = MARKS.indexOf(c)
        if (m < 0) return@forEachIndexed
        val next = d.drop(i + 1).firstOrNull { it in MARKS }
        MARKS.forEachIndexed { j, other ->
            if (j != m && !(m == 2 && j == 1 && next == c)) out += Normalizer.normalize(d.substring(0, i) + other + d.substring(i + 1), Normalizer.Form.NFC)
        }
    }
    out -= Normalizer.normalize(pinyin, Normalizer.Form.NFC)
    if (hanzi.length < 2 || hanzi.none { it in "一不" }) return out.toList()
    return out.filter { sandhi(it) != sandhi(pinyin) }
}
