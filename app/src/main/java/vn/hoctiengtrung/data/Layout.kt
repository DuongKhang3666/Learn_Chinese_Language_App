package vn.hoctiengtrung.data

import vn.hoctiengtrung.data.user.FlagEntity
import vn.hoctiengtrung.data.user.LessonProgressEntity
import java.text.Normalizer
import kotlin.math.roundToInt

/*
 * Chuyển tiến độ bài học khi nội dung giáo trình được xếp lại (đề cương HSK 2025: từ đổi cấp, bài theo chủ đề).
 * Logic thuần, bản web ở web/src/data/layout.ts. Thẻ ôn tập lưu theo chữ nên không bị ảnh hưởng.
 */

/** Cờ đánh dấu tiến độ đã theo cách xếp bài mới; giá trị = thời điểm chuyển. */
const val LAYOUT_FLAG = "layout_topics"

/** Số bài từ vựng "hụt" sau khi chuyển, cộng bù vào XP để điểm không bị tụt. */
const val LESSON_BONUS_FLAG = "xp_lessons"

class LessonWords(val level: Int, val lesson: Int, val words: List<String>)

class Remapped(val lessons: List<LessonProgressEntity>, val flags: List<FlagEntity>)

/**
 * Bài mới coi là xong khi mọi từ của nó đã có thẻ ôn ([addedAt]: chữ → lúc thêm thẻ).
 * [bonus] = phần bù của lần chuyển trước (nếu có). Tiến độ cũ được giữ lại dưới dạng cờ "old:<cấp>-<bài>:<điểm>".
 */
fun remapLessons(old: List<LessonProgressEntity>, addedAt: Map<String, Long>, layout: List<LessonWords>, bonus: Long = 0): Remapped {
    if (old.isEmpty()) return Remapped(emptyList(), emptyList())
    val score = old.map { it.bestScore }.average().roundToInt()
    val lessons = layout
        .filter { l -> l.words.isNotEmpty() && l.words.all { it in addedAt } }
        .map { l -> LessonProgressEntity(l.level, l.lesson, l.words.maxOf { addedAt.getValue(it) }, score) }
    return Remapped(
        lessons,
        old.map { FlagEntity("old:${it.level}-${it.lesson}:${it.bestScore}", it.completedAt) } +
            FlagEntity(LESSON_BONUS_FLAG, bonus + maxOf(0, old.size - lessons.size)),
    )
}

/**
 * Mục học tiếp theo: mục chưa học đầu tiên sau bài TỪ VỰNG học xa nhất kể từ khi có cách xếp bài hiện tại ([since]).
 * Chỉ tính bài từ vựng: đọc thử một bài đọc hay ngữ pháp ở cấp cao không làm lộ trình nhảy theo.
 * Nhờ vậy bài mới chèn vào đoạn đã qua không kéo người học quay lại, và vài mục đã học từ trước nay nằm ở
 * cấp cao không làm nhảy cóc. Chưa học gì từ [since] thì bắt đầu ở bài từ vựng chưa xong đầu tiên.
 * [doneAt] trả về thời điểm học xong, hoặc null.
 */
fun <T> nextAfterFrontier(path: List<T>, since: Long, isVocab: (T) -> Boolean, doneAt: (T) -> Long?): T? {
    val last = path.indexOfLast { isVocab(it) && (doneAt(it) ?: Long.MIN_VALUE) > since }
    if (last < 0) return path.firstOrNull { isVocab(it) && doneAt(it) == null } ?: path.firstOrNull { doneAt(it) == null }
    return path.drop(last + 1).firstOrNull { doneAt(it) == null } ?: path.firstOrNull { doneAt(it) == null }
}

/** Bỏ dấu tiếng Việt, chữ thường, các từ cách nhau một dấu cách (khớp cột searchText trong content.db). */
fun toSearchText(s: String): String {
    val n = Normalizer.normalize(s.lowercase().replace("đ", "d"), Normalizer.Form.NFD)
    return n.replace(Regex("\\p{M}+"), "").split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.joinToString(" ")
}
