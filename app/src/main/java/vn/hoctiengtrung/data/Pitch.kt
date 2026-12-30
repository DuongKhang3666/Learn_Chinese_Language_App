package vn.hoctiengtrung.data

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import org.json.JSONArray
import org.json.JSONObject
import vn.hoctiengtrung.ui.practice.isHan
import vn.hoctiengtrung.ui.practice.toneOf
import java.text.Normalizer

// Đo cao độ giọng nói rồi so thanh điệu. Port 1:1 từ web: data/pitch.ts (vector "pitch").
// Không dùng nhận giọng nói: máy đo thẳng tần số cơ bản nên nói sai thanh là thấy, và chạy không cần mạng.

/** Tần số lấy mẫu khi phân tích; mỗi khung cách nhau 10 ms. */
const val RATE = 16000
private const val HOP = 160
private const val WIN = 400
private const val LAG_MIN = 36 // 444 Hz
private const val LAG_MAX = 246 // 65 Hz
private const val CANDS = 4
private const val VOICED = 0.36

private fun log2(x: Double) = ln(x) / ln(2.0)

/** [st] cao độ từng khung, tính bằng nửa cung (12·log2(Hz/55)), 0 = không có thanh; [amp] độ to từng khung. */
class Track(val st: DoubleArray, val amp: DoubleArray)

private class Cand(val p: Double, val g: Double)

/** Dò cao độ: tự tương quan chuẩn hoá, giữ vài ứng viên mỗi khung rồi chọn đường liền mạch nhất (Viterbi) để không nhảy quãng tám. */
fun track(x: FloatArray): Track {
    val n = max(0, Math.floorDiv(x.size - WIN - LAG_MAX, HOP) + 1)
    val amp = DoubleArray(n)
    for (f in 0 until n) {
        var e = 0.0
        for (i in f * HOP until f * HOP + WIN) e += x[i].toDouble() * x[i]
        amp[f] = sqrt(e / WIN)
    }
    val st = DoubleArray(n)
    if (n == 0) return Track(st, amp)
    val loud = amp.max()
    val r = DoubleArray(LAG_MAX + 2)
    val cands = List(n) { f ->
        val list = arrayListOf(Cand(0.0, VOICED))
        if (amp[f] > loud * 0.03) {
            val s = f * HOP
            var e0 = 0.0
            var e1 = 0.0
            for (i in 0 until WIN) { e0 += x[s + i].toDouble() * x[s + i]; e1 += x[s + LAG_MIN - 1 + i].toDouble() * x[s + LAG_MIN - 1 + i] }
            for (l in LAG_MIN - 1..LAG_MAX) {
                var c = 0.0
                for (i in 0 until WIN) c += x[s + i].toDouble() * x[s + i + l]
                r[l] = c / sqrt(e0 * e1 + 1e-9)
                e1 += at(x, s + l + WIN).let { it * it } - x[s + l].toDouble() * x[s + l]
            }
            val peaks = ArrayList<Cand>()
            for (l in LAG_MIN until LAG_MAX) {
                if (r[l] < 0.3 || r[l] < r[l - 1] || r[l] <= r[l + 1]) continue
                val d = r[l - 1] - 2 * r[l] + r[l + 1]
                val lag = l + if (d < 0) 0.5 * (r[l - 1] - r[l + 1]) / d else 0.0
                // Trễ dài gấp đôi cũng khớp gần bằng: trừ nhẹ để ưu tiên chu kỳ ngắn nhất.
                peaks += Cand(12 * log2(RATE / lag / 55), r[l] - 0.06 * log2(lag / LAG_MIN))
            }
            list += peaks.sortedByDescending { it.g }.take(CANDS)
        }
        list
    }
    var score = DoubleArray(cands[0].size) { cands[0][it].g }
    val back = ArrayList<IntArray>(n).apply { add(IntArray(cands[0].size)) }
    for (f in 1 until n) {
        val bk = IntArray(cands[f].size)
        score = DoubleArray(cands[f].size) { i ->
            val p = cands[f][i].p
            var best = -1e9
            cands[f - 1].forEachIndexed { j, c ->
                val cost = if (p != 0.0 && c.p != 0.0) 0.05 * abs(p - c.p) else if (p != 0.0 || c.p != 0.0) 0.12 else 0.0
                val v = score[j] - cost
                if (v > best) { best = v; bk[i] = j }
            }
            best + cands[f][i].g
        }
        back += bk
    }
    var k = score.indices.maxBy { score[it] }
    for (f in n - 1 downTo 0) { st[f] = cands[f][k].p; k = back[f][k] }
    return Track(st, amp)
}

private fun at(x: FloatArray, i: Int): Double = if (i < x.size) x[i].toDouble() else 0.0

// ====================================================================== Quãng giọng của người học

/** Tần suất cao độ đã nói, ô 0,5 nửa cung. Lần nói cũ nhạt dần nên quãng giọng tự theo người đang dùng máy. */
const val RANGE_BINS = 120
private const val FADE = 0.92

private fun median(a: List<Double>) = a.sorted()[a.size shr 1]

fun addRange(hist: List<Double>, t: Track): List<Double> {
    val v = t.st.filter { it > 0 }
    if (v.size < 8) return hist
    val mid = median(v)
    val keep = v.filter { abs(it - mid) < 12 }
    val out = DoubleArray(RANGE_BINS) { (hist.getOrNull(it) ?: 0.0) * FADE }
    keep.forEach { out[min(RANGE_BINS - 1, floor(it * 2).toInt())] += 1.0 / keep.size }
    return out.toList()
}

/** (giữa giọng, nửa quãng giọng) tính bằng nửa cung. */
fun rangeOf(hist: List<Double>): Pair<Double, Double> {
    val total = hist.sum()
    fun at(q: Double): Double {
        var s = 0.0
        hist.forEachIndexed { i, h -> if (h > 0 && s + h >= q * total) return (i + (q * total - s) / h) / 2; s += h }
        return hist.size / 2.0
    }
    return at(0.5) to max(3.0, (at(0.9) - at(0.1)) / 2)
}

// ====================================================================== Chấm thanh

/** [m] trung bình: 5 điểm cao độ + phần có thanh; [p] ma trận 6×6. */
class Gauss(val m: DoubleArray, val p: DoubleArray, val l: Double)
class ToneModel(val one: List<Gauss>, val first: List<Gauss>, val second: List<List<Gauss>>)

fun parseToneModel(json: String): ToneModel {
    fun nums(a: JSONArray) = DoubleArray(a.length()) { a.getDouble(it) }
    fun list(a: JSONArray) = List(a.length()) { i -> a.getJSONObject(i).let { Gauss(nums(it.getJSONArray("m")), nums(it.getJSONArray("p")), it.getDouble("l")) } }
    val o = JSONObject(json)
    val s = o.getJSONArray("second")
    return ToneModel(list(o.getJSONArray("one")), list(o.getJSONArray("first")), List(s.length()) { list(s.getJSONArray(it)) })
}

/** [x] cao độ theo quãng giọng: 0 = giữa giọng, 1 = cao, -1 = thấp. */
class Contour(val x: DoubleArray, val voiced: BooleanArray, val loud: DoubleArray)

/** Cắt lấy phần có tiếng, bỏ khung lạc, kéo dài đoạn hạ nhanh khi giọng khàn đi (cuối thanh 4). */
fun contour(t: Track, range: Pair<Double, Double>): Contour? {
    val (mid, half) = range
    val n = t.st.size
    val idx = t.st.indices.filter { t.st[it] > 0 }
    if (idx.size < 8) return null
    val top = max(idx.maxOf { t.amp[it] }, 1e-9)
    val amp = DoubleArray(n) { min(1.0, t.amp[it] / top) }
    val med = median(idx.map { t.st[it] })
    val runs = ArrayList<ArrayList<Int>>()
    idx.forEachIndexed { k, i ->
        if (k == 0 || i - idx[k - 1] > 1 || abs(t.st[i] - t.st[idx[k - 1]]) > 4) runs.add(ArrayList())
        runs.last().add(i)
    }
    val good = runs.filter { r -> r.size >= 4 && abs(r.sumOf { t.st[it] } / r.size - med) < 9 }
    if (good.isEmpty()) return null
    val voiced = BooleanArray(n)
    val y = DoubleArray(n)
    good.forEach { r -> r.forEach { voiced[it] = true; y[it] = t.st[it] } }
    val low = mid - 1.4 * half
    for (r in good) {
        val e = r.last()
        var slope = (t.st[e] - t.st[r[r.size - 4]]) / 3
        if (slope > -0.25) continue
        slope = max(slope, -1.5)
        var v = t.st[e]
        for (k in e + 1 until min(n, e + 9)) {
            if (voiced[k] || amp[k] < 0.15) break
            v = if (v < low) v else max(low, v + slope)
            y[k] = v
        }
    }
    val known = y.indices.filter { y[it] > 0 }
    val from = known.first()
    var to = known.last()
    // Hơi cuối âm (tiếng to mà không đo được cao độ) vẫn thuộc âm tiết, nhưng không quá 0,3 giây.
    val limit = min(n, to + 30)
    while (to + 1 < limit && amp[to + 1] > 0.12) to++
    var k = 0
    val x = DoubleArray(to - from + 1) { j ->
        val i = from + j
        while (k + 1 < known.size && known[k + 1] <= i) k++
        val a = known[k]
        val b = known[min(k + 1, known.size - 1)]
        val v = if (b > a) y[a] + (y[b] - y[a]) * (i - a) / (b - a) else y[a]
        (v - mid) / half
    }
    return Contour(x, voiced.copyOfRange(from, to + 1), amp.copyOfRange(from, to + 1))
}

private val GRID = doubleArrayOf(0.05, 0.25, 0.45, 0.65, 0.85)
private const val MIN_LEN = 6

private fun features(c: Contour, s: Int, e: Int): DoubleArray {
    var act = 0
    var v = 0
    for (i in s until e) if (c.loud[i] > 0.12) { act++; if (c.voiced[i]) v++ }
    return DoubleArray(6) { j ->
        if (j == 5) return@DoubleArray v / max(1, act).toDouble()
        val p = s + GRID[j] * (e - s - 1)
        val i = floor(p).toInt()
        c.x[i] + (c.x[min(i + 1, c.x.size - 1)] - c.x[i]) * (p - i)
    }
}

private fun likelihood(f: DoubleArray, g: Gauss): Double {
    var q = 0.0
    for (i in 0 until 6) for (j in 0 until 6) q += (f[i] - g.m[i]) * g.p[i * 6 + j] * (f[j] - g.m[j])
    return g.l - 0.5 * q
}

/** Các cách lệch giọng được bỏ qua: nói cao/thấp hơn thường lệ, lên xuống mạnh/nhẹ hơn. */
private class Shift(val o: Double, val s: Double, val cost: Double)
private val SHIFTS = (-4..4).flatMap { k -> listOf(0.75, 1.0, 1.33).map { s -> Shift(k * 0.2, s, -0.5 * (k * 0.2 / 0.3).pow(2) - 0.5 * (ln(s) / 0.25).pow(2)) } }
private fun shifted(f: DoubleArray, v: Shift) = DoubleArray(6) { if (it < 5) (f[it] + v.o) * v.s else f[it] }

/** [score] điểm khớp của thanh 1–4; âm tiết nằm ở đoạn [from, to) của đường cao độ. */
class ToneGuess(val score: DoubleArray, val from: Int, val to: Int)

/** Điểm khớp từng thanh cho từ 1 hoặc 2 âm tiết. [neutral] = âm sau là thanh nhẹ (chỉ chấm âm đầu). */
fun guessTones(c: Contour, count: Int, neutral: Boolean, model: ToneModel): List<ToneGuess>? {
    val n = c.x.size
    if (count == 1) {
        if (n < MIN_LEN) return null
        val f = features(c, 0, n)
        return listOf(ToneGuess(DoubleArray(4) { t -> SHIFTS.maxOf { likelihood(shifted(f, it), model.one[t]) + it.cost } }, 0, n))
    }
    if (n < 20) return null
    val second = if (neutral) 5 else 4
    val best = Array(4) { DoubleArray(second) { -1e9 } }
    val cut = Array(4) { IntArray(second) { n shr 1 } }
    for (k in max(MIN_LEN, floor(n * 0.2).toInt())..min(n - MIN_LEN, floor(n * 0.8).toInt())) {
        // Ranh giới hai âm tiết hay nằm ở chỗ nhỏ tiếng, không có thanh.
        val edge = (-2 * c.loud[k] - if (c.voiced[k]) 1 else 0) * 1.5
        val fa = features(c, 0, k)
        val fb = features(c, k, n)
        for (s in SHIFTS) {
            val a = shifted(fa, s)
            val b = shifted(fb, s)
            val la = DoubleArray(4) { likelihood(a, model.first[it]) }
            val lb = List(2) { m -> DoubleArray(second) { likelihood(b, model.second[m][it]) } }
            for (i in 0 until 4) for (j in 0 until second) {
                val v = la[i] + lb[if (i < 2) 0 else 1][j] + s.cost + edge
                if (v > best[i][j]) { best[i][j] = v; cut[i][j] = k }
            }
        }
    }
    var bi = 0
    var bj = 0
    for (i in 0 until 4) for (j in 0 until second) if (best[i][j] > best[bi][bj]) { bi = i; bj = j }
    val at = cut[bi][bj]
    return listOf(
        ToneGuess(DoubleArray(4) { best[it].max() }, 0, at),
        ToneGuess(DoubleArray(4) { j -> if (neutral) 0.0 else best.maxOf { it[j] } }, at, n),
    )
}

const val T_WRONG = 0
const val T_OK = 1
/** Nằm giữa hai thanh: máy không dám chắc, nói rõ như vậy thay vì chấm bừa. */
const val T_UNSURE = 2

data class ToneMark(val want: Int, val heard: Int, val state: Int)

fun judge(g: ToneGuess, want: Int): ToneMark {
    val top = g.score.max()
    val gap = top - g.score[want - 1]
    return ToneMark(want, g.score.indexOfFirst { it == top } + 1, if (gap <= 1.5) T_OK else if (gap <= 3) T_UNSURE else T_WRONG)
}

/** Thanh thật sự phát ra: hai thanh 3 liền nhau thì âm đầu đọc thanh 2. 5 = thanh nhẹ. */
fun spokenTones(tones: List<Int>) = if (tones == listOf(3, 3)) listOf(2, 3) else tones

/** Thanh của từ 1–2 âm tiết; null = không chấm được (dài hơn, đọc nhẹ ngay từ đầu, hoặc có 一 / 不 đổi thanh theo chữ sau). */
fun toneItem(zh: String, pinyin: String): List<Int>? {
    val syl = pinyin.trim().split(Regex("\\s+"))
    val n = zh.codePointCount(0, zh.length)
    if (n > 2 || syl.size != n || (n == 2 && zh.any { it == '一' || it == '不' })) return null
    return syl.map(::toneOf).takeIf { it[0] != 5 }
}

/** Tên nhóm luyện thanh: "2" → Thanh 2, "24" → Thanh 2 + thanh 4. */
fun toneGroupName(key: String) = key.mapIndexed { i, c -> "${if (i == 0) "Thanh" else "thanh"} ${if (c == '5') "nhẹ" else c}" }.joinToString(" + ")

/** Điểm của một từ: đúng = 1, chưa chắc = nửa điểm, sai = 0 (thang 100). */
fun toneScore(marks: List<ToneMark>) = Math.round(marks.sumOf { if (it.state == T_OK) 2 else if (it.state == T_UNSURE) 1 else 0 as Int } * 50f / max(1, marks.size))

/** Đường mẫu của một thanh (5 điểm, cùng thang với [Contour]) để vẽ cạnh giọng người học. */
fun toneShape(model: ToneModel, tones: List<Int>): List<List<Double>> =
    if (tones.size == 1) listOf(model.one[tones[0] - 1].m.take(5))
    else listOf(model.first[tones[0] - 1].m.take(5), model.second[if (tones[0] < 3) 0 else 1][tones[1] - 1].m.take(5))

// ---------------------------------------------------------------- lúc nào thì ngừng ghi

enum class ClipState { WAIT, SPEAKING, END, SILENT }

/** [levels] = độ to từng khúc ghi, dài [step] ms mỗi khúc. END: nói xong rồi im lặng; SILENT: chờ mãi không nghe thấy gì. */
fun clipState(levels: List<Double>, step: Double): ClipState {
    val heard = levels.filter { it > 0 }
    if (heard.isEmpty()) return if (levels.size * step > 5000) ClipState.SILENT else ClipState.WAIT
    val floor = max(0.002, heard.min())
    val limit = max(floor * 3, heard.max() * 0.15)
    val loud = levels.indices.filter { levels[it] > limit }
    if (loud.size * step < 100) return if (levels.size * step > 5000) ClipState.SILENT else ClipState.WAIT
    return if ((levels.size - 1 - loud.last()) * step >= 700 || levels.size * step > 6000) ClipState.END else ClipState.SPEAKING
}

// ---------------------------------------------------------------- tách câu thành từng từ để chấm thanh

private val ACCENT = listOf("", "\u0304", "\u0301", "\u030C", "\u0300")

/** "hao3" → "hǎo", "nv3" → "nǚ". Dấu đặt ở a, e, rồi o của "ou", còn lại ở nguyên âm cuối. */
fun markTone(py: String): String {
    val t = toneOf(py)
    val s = if (py.lastOrNull() in '0'..'9') py.dropLast(1) else py
    if (t > 4) return s.replace('v', 'ü')
    var at = s.indexOf('a')
    if (at < 0) at = s.indexOf('e')
    if (at < 0) at = s.indexOf("ou")
    if (at < 0) at = s.indexOfLast { it in "iouv" }
    if (at < 0) return s
    return Normalizer.normalize((s.substring(0, at + 1) + ACCENT[t] + s.substring(at + 1)).replace('v', 'ü'), Normalizer.Form.NFC)
}

/** [at] = vị trí chữ đầu tiên trong các chữ Hán của câu. */
data class ToneChunk(val zh: String, val pinyin: String, val tones: List<Int>, val at: Int)

/** Câu đã tách từ + pinyin từng chữ (sentencePinyin) → các từ 1–2 âm tiết chấm được thanh. Từ dài thì cắt đôi. */
fun toneChunks(seg: String, py: List<String>): List<ToneChunk> {
    val out = ArrayList<ToneChunk>()
    var at = 0
    for (tok in seg.split(' ')) {
        val han = tok.filter(::isHan)
        for (i in han.indices step 2) {
            val zh = han.substring(i, min(i + 2, han.length))
            val p = py.drop(at + i).take(zh.length)
            // 一, 不 đổi thanh theo chữ đứng sau nên không tách ra chấm riêng.
            val tones = if (p.isNotEmpty() && zh.none { it == '一' || it == '不' }) toneItem(zh, p.joinToString(" ")) else null
            if (tones != null && out.none { it.zh == zh }) out += ToneChunk(zh, p.joinToString(" ", transform = ::markTone), tones, at + i)
        }
        at += han.length
    }
    return out
}
