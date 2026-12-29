package vn.hoctiengtrung.data

import vn.hoctiengtrung.data.content.ReadingEntity

// Thể loại bài đọc (cột readings.kind, gán ở tools/curated/reading_kinds.tsv). Bản web: data/readings.ts (giữ 1:1).

class ReadingKind(val code: String, val label: String, val icon: String)

val READING_KINDS = listOf(
    ReadingKind("talk", "Hội thoại", "💬"),
    ReadingKind("home", "Gia đình, bạn bè", "🏡"),
    ReadingKind("daily", "Sinh hoạt hằng ngày", "☀"),
    ReadingKind("study", "Học hành, công việc", "🎓"),
    ReadingKind("series", "Truyện nhiều phần", "📚"),
    ReadingKind("fable", "Ngụ ngôn, bài học", "💡"),
    ReadingKind("culture", "Văn hoá Trung Quốc", "🀄"),
    ReadingKind("life", "Đời sống và suy ngẫm", "🧠"),
    ReadingKind("world", "Khoa học, kinh tế, xã hội", "📰"),
    ReadingKind("debate", "Tranh luận, phỏng vấn", "🎤"),
)

/** Chia bài của một cấp theo thể loại, giữ thứ tự trên lộ trình; thể loại không có bài thì bỏ. */
fun readingGroups(rows: List<ReadingEntity>): List<Pair<ReadingKind, List<ReadingEntity>>> =
    READING_KINDS.map { k -> k to rows.filter { it.kind == k.code } }.filter { it.second.isNotEmpty() }
