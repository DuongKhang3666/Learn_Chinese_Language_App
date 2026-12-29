package vn.hoctiengtrung.data

// Gom danh sách dài thành nhóm mở / đóng. Bản web: data/folds.ts (giữ 1:1).

/** Nhóm lớn của 28 chủ đề: tên và id chủ đề cuối cùng của nhóm. Trùng với GROUPS trong tools/topic_lessons.py. */
private val TOPIC_FAMILIES = listOf(
    "Con người, cảm xúc" to 4, "Đời sống hằng ngày" to 9, "Học tập, công việc" to 13,
    "Văn hoá, xã hội" to 18, "Giao tiếp, hành động" to 22, "Mô tả, nối ý" to 28,
)
fun topicFamily(id: Int): String = (TOPIC_FAMILIES.firstOrNull { id <= it.second } ?: TOPIC_FAMILIES.last()).first

/** Tên chặng từ HSK 4: "Vòng 2 · Ăn uống" → (Vòng 2, Ăn uống). Chặng của HSK 1–3 không có vòng → null. */
fun splitRound(unit: String): Pair<String, String>? {
    val i = unit.indexOf(" · ")
    return if (unit.startsWith("Vòng ") && i > 0) unit.substring(0, i) to unit.substring(i + 3) else null
}

/** Danh sách từ chừng này dòng trở xuống thì để nguyên, không chia. */
const val FOLD_FROM = 16

/** Chia đều [n] dòng thành các đoạn không quá [size], để đoạn cuối không bị lẻ vài dòng: chỉ số tính từ 0. */
fun evenRanges(n: Int, size: Int): List<IntRange> {
    val k = maxOf(1, (n + size - 1) / size)
    return List(k) { i -> i * n / k until (i + 1) * n / k }
}
