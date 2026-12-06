package vn.hoctiengtrung.data

/**
 * Điểm kinh nghiệm (XP) và cấp độ người học — tính hoàn toàn từ dữ liệu đã có (nhật ký ôn, bài đã xong),
 * không lưu riêng nên không ảnh hưởng file sao lưu. Bản web: web/src/data/xp.ts (giữ công thức giống hệt).
 */
object Xp {
    const val PER_REVIEW = 2
    const val PER_LESSON = 20
    const val PER_GRAMMAR = 15
    const val PER_READING = 25

    fun total(reviews: Int, lessons: Int, grammar: Int, readings: Int) =
        reviews * PER_REVIEW + lessons * PER_LESSON + grammar * PER_GRAMMAR + readings * PER_READING

    /** XP cần để đạt cấp [level]: 0, 100, 300, 600, 1000… */
    fun forLevel(level: Int) = 50 * level * (level - 1)

    fun level(xp: Int): Int {
        var l = 1
        while (forLevel(l + 1) <= xp) l++
        return l
    }

    fun title(level: Int) = when {
        level < 5 -> "新手 · Tân thủ"
        level < 10 -> "学徒 · Học trò"
        level < 20 -> "学者 · Học giả"
        level < 35 -> "达人 · Cao thủ"
        else -> "大师 · Đại sư"
    }
}

data class XpInfo(val total: Int, val today: Int) {
    val level get() = Xp.level(total)
    val title get() = Xp.title(level)
    val intoLevel get() = total - Xp.forLevel(level)
    val levelSize get() = Xp.forLevel(level + 1) - Xp.forLevel(level)
}
