package vn.hoctiengtrung.data

import vn.hoctiengtrung.ui.practice.readingsOf
import vn.hoctiengtrung.ui.practice.sentencePinyin
import vn.hoctiengtrung.data.content.RadicalEntity
import vn.hoctiengtrung.data.content.ExtraEntity
import vn.hoctiengtrung.data.content.WordBrief
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import vn.hoctiengtrung.data.content.CharEntity
import vn.hoctiengtrung.data.content.ContentDatabase
import vn.hoctiengtrung.data.content.DictEntity
import vn.hoctiengtrung.data.content.ExampleEntity
import vn.hoctiengtrung.data.content.LessonInfo
import vn.hoctiengtrung.data.content.LevelCount
import vn.hoctiengtrung.data.content.ReadingEntity
import vn.hoctiengtrung.data.content.WordEntity
import vn.hoctiengtrung.data.user.CardEntity
import vn.hoctiengtrung.data.user.CustomWordEntity
import vn.hoctiengtrung.data.user.FlagEntity
import vn.hoctiengtrung.data.user.LessonProgressEntity
import vn.hoctiengtrung.data.user.ReviewLogEntity
import vn.hoctiengtrung.data.user.UserDatabase
import vn.hoctiengtrung.srs.Fsrs
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Một mục học thống nhất cho từ giáo trình và từ tự thêm. */
data class StudyItem(
    val key: String,
    val hanzi: String,
    val pinyin: String,
    val hanViet: String,
    val meaning: String,
    val meaningEn: String = "",
    val level: Int = 0,
    val wordId: Int? = null,
    val customId: Long? = null,
)

/** Kết quả tra từ: từ giáo trình (có cấp HSK) hoặc mục từ điển. */
data class SearchHit(
    val hanzi: String,
    val pinyin: String,
    val meaning: String,
    val level: Int?,
    val dictId: Int?,
    /** Mã từ loại, chỉ có ở từ giáo trình. */
    val pos: String = "",
)


/** Một mục trên lộ trình: bài từ vựng, bài ngữ pháp hoặc bài đọc. */
sealed interface PathItem {
    val level: Int

    data class Vocab(
        override val level: Int, val lesson: Int, val wordCount: Int,
        val title: String = "", val unitNo: Int = 0, val unit: String = "",
    ) : PathItem
    data class Grammar(override val level: Int, val id: Int, val afterLesson: Int, val title: String) : PathItem
    data class Reading(override val level: Int, val id: Int, val afterLesson: Int, val title: String, val titleZh: String) : PathItem
}

fun grammarFlag(id: Int) = "g:$id"
fun readingFlag(id: Int) = "r:$id"

/** Cờ đánh dấu đã tự viết xong một chữ (lưu thời điểm, đi kèm file sao lưu). */
fun writingFlag(ch: String) = "wr:$ch"

/** Cờ đánh dấu đã trả lời đúng một bộ thủ. */
fun radicalFlag(no: Int) = "bt:$no"

/** Một chữ trong mục lục luyện viết, xếp theo lần đầu xuất hiện trong lộ trình HSK. */
data class WritingChar(
    val ch: String,
    val pinyin: String,
    val hanViet: String,
    val meaning: String,
    val strokes: Int,
    val level: Int,
    val lesson: Int,
    /** Cấp phải viết tay được theo đề cương (0 = không yêu cầu). */
    val writeLevel: Int = 0,
)

data class LevelProgress(val level: Int, val total: Int, val learned: Int)

class TopicStat(val id: Int, val name: String, val total: Int, val learned: Int)

class Repository(
    private val content: ContentDatabase,
    private val user: UserDatabase,
    private val settings: SettingsRepository,
) {
    private val c = content.dao()
    private val u = user.dao()

    // ------------------------------------------------------------------ chuyển đổi

    fun wordKey(simplified: String) = "w:$simplified"
    fun customKey(id: Long) = "c:$id"

    private fun WordEntity.toItem() = StudyItem(
        key = wordKey(simplified), hanzi = simplified, pinyin = pinyin, hanViet = hanViet,
        meaning = meaningVi.ifBlank { meaningEn }, meaningEn = meaningEn, level = level, wordId = id,
    )

    private fun CustomWordEntity.toItem() = StudyItem(
        key = customKey(id), hanzi = simplified, pinyin = pinyin, hanViet = "",
        meaning = meaning, customId = id,
    )

    suspend fun itemsFor(keys: List<String>): Map<String, StudyItem> {
        val wordSimps = keys.filter { it.startsWith("w:") }.map { it.substring(2) }
        val customIds = keys.filter { it.startsWith("c:") }.mapNotNull { it.substring(2).toLongOrNull() }
        val out = HashMap<String, StudyItem>()
        wordSimps.chunked(900).forEach { chunk ->
            c.wordsBySimplified(chunk).forEach { out[wordKey(it.simplified)] = it.toItem() }
        }
        if (customIds.isNotEmpty()) u.customs(customIds).forEach { out[customKey(it.id)] = it.toItem() }
        return out
    }

    suspend fun item(key: String): StudyItem? = itemsFor(listOf(key))[key]

    // ------------------------------------------------------------------ giáo trình

    suspend fun lessons(): List<LessonInfo> = c.lessons()
    suspend fun levelCounts(): List<LevelCount> = c.levelCounts()
    suspend fun lessonWords(level: Int, lesson: Int): List<StudyItem> = (if (level == WORK_LEVEL) workWords(lesson) else c.lessonWords(level, lesson)).map { it.toItem() }

    /** Từ của một bài Đi làm, theo thứ tự biên soạn. */
    private suspend fun workWords(id: Int): List<WordEntity> {
        val words = c.extra("wk", id)?.situation()?.words.orEmpty()
        val found = c.wordsBySimplified(words).associateBy { it.simplified }
        return words.mapNotNull { found[it] }
    }
    fun lessonProgress(): Flow<List<LessonProgressEntity>> = u.lessonProgress()

    private var pathCache: List<PathItem>? = null

    /** Toàn bộ lộ trình: mỗi cấp gồm các bài từ vựng, xen bài ngữ pháp rồi bài đọc theo afterLesson. */
    suspend fun path(): List<PathItem> = pathCache ?: run {
        migrateLayout()
        val grammar = c.grammarAll().groupBy { it.level to it.afterLesson }
        val readings = c.readingsAll().groupBy { it.level to it.afterLesson }
        val out = ArrayList<PathItem>()
        c.lessons().forEach { l ->
            out += PathItem.Vocab(l.level, l.lesson, l.wordCount, l.title, l.unitNo, l.unit)
            grammar[l.level to l.lesson]?.forEach { g -> out += PathItem.Grammar(g.level, g.id, g.afterLesson, g.title) }
            readings[l.level to l.lesson]?.forEach { r -> out += PathItem.Reading(r.level, r.id, r.afterLesson, r.title, r.titleZh) }
        }
        out.also { pathCache = it }
    }

    fun isDone(item: PathItem, lessonsDone: Set<Pair<Int, Int>>, flags: Set<String>): Boolean = when (item) {
        is PathItem.Vocab -> (item.level to item.lesson) in lessonsDone
        is PathItem.Grammar -> grammarFlag(item.id) in flags
        is PathItem.Reading -> readingFlag(item.id) in flags
    }

    /** Mục học tiếp theo, xem [nextAfterFrontier]. */
    /** Cấp HSK của mục học tiếp theo; dùng làm lựa chọn mặc định ở các màn luyện tập. */
    suspend fun currentLevel(): Int = nextItem()?.level ?: 1

    suspend fun nextItem(): PathItem? {
        val path = path()
        val lessons = u.allLessonProgress().associate { (it.level to it.lesson) to it.completedAt }
        val flags = u.allFlags().associate { it.key to it.value }
        return nextAfterFrontier(path, flags[LAYOUT_FLAG] ?: 0, { it is PathItem.Vocab }) {
            when (it) {
                is PathItem.Vocab -> lessons[it.level to it.lesson]
                is PathItem.Grammar -> flags[grammarFlag(it.id)]
                is PathItem.Reading -> flags[readingFlag(it.id)]
            }
        }
    }

    private val migrateLock = Mutex()

    /**
     * Tiến độ lưu theo cách xếp bài cũ (bản trước 2.0, hoặc file sao lưu cũ) thì chuyển sang bài mới, một lần duy nhất.
     * Chạy khi mở lộ trình lần đầu và sau khi khôi phục sao lưu.
     */
    suspend fun migrateLayout() = migrateLock.withLock {
        val flags = u.allFlags().associate { it.key to it.value }
        if (LAYOUT_FLAG in flags) return@withLock
        val words = c.wordPositions().groupBy({ it.level to it.lesson }, { it.simplified })
        val layout = c.lessons().map { LessonWords(it.level, it.lesson, words[it.level to it.lesson].orEmpty()) }
        val addedAt = u.allCards().filter { it.key.startsWith("w:") && it.state != Fsrs.STATE_NEW }.associate { it.key.substring(2) to it.addedAt }
        val r = remapLessons(u.allLessonProgress(), addedAt, layout, flags[LESSON_BONUS_FLAG] ?: 0)
        u.replaceLessons(r.lessons, r.flags + FlagEntity(LAYOUT_FLAG, System.currentTimeMillis()))
    }

    /** Khoá các từ (trong [keys]) đã có thẻ ôn và đã học ít nhất một lần. */
    suspend fun learnedKeys(keys: List<String>): Set<String> =
        u.cards(keys).filter { it.state != Fsrs.STATE_NEW }.map { it.key }.toSet()

    /** Số từ của một bài đã học từ trước (ở bài khác, hoặc tự thêm). */
    suspend fun learnedInLesson(level: Int, lesson: Int): Int = learnedKeys(c.lessonWords(level, lesson).map { wordKey(it.simplified) }).size

    /** Từ chưa học đầu tiên của bài, làm hình đại diện cho bài ở Trang chủ. */
    suspend fun sampleWord(level: Int, lesson: Int): String {
        val words = c.lessonWords(level, lesson).map { it.simplified }
        val learned = learnedKeys(words.map(::wordKey))
        return (words.firstOrNull { wordKey(it) !in learned } ?: words.firstOrNull()).orEmpty()
    }

    /** Số từ đã học của từng bài (cấp, bài) → số từ. */
    suspend fun learnedCounts(): Map<Pair<Int, Int>, Int> {
        val learned = learnedWordKeys()
        return c.wordPositions().filter { wordKey(it.simplified) in learned }.groupingBy { it.level to it.lesson }.eachCount()
    }

    // ---------------------------------------------------------------- Chủ đề và đề thi thử

    /** Chủ đề kèm số từ và số từ đã học; [level] = 0 là mọi cấp. Chủ đề không có từ ở cấp đó thì bỏ. */
    suspend fun topics(level: Int = 0): List<TopicStat> {
        val learned = learnedWordKeys()
        val words = c.wordTopics().filter { level == 0 || it.level == level }.groupBy { it.topic }
        return c.topics().map { t ->
            val ws = words[t.id].orEmpty()
            TopicStat(t.id, t.name, ws.size, ws.count { wordKey(it.simplified) in learned })
        }.filter { it.total > 0 }
    }


    @Volatile private var briefCache: List<WordBrief>? = null

    /** Mọi từ vựng, theo cấp rồi theo thứ tự lộ trình. Nội dung không đổi nên giữ lại dùng chung. */
    suspend fun wordBriefs(): List<WordBrief> = briefCache ?: c.wordBriefs().also { briefCache = it }
    suspend fun learnedWordKeys(): Set<String> = u.allCards().filter { it.state != Fsrs.STATE_NEW }.map { it.key }.toSet()
    private var radicalCache: List<RadicalEntity>? = null
    /** 214 bộ thủ; nội dung không đổi nên chỉ đọc một lần. */
    suspend fun radicals(): List<RadicalEntity> = radicalCache ?: c.radicals().also { radicalCache = it }
    /** Bộ thủ có trong chữ của một cấp → số chữ. */
    suspend fun radicalsAt(level: Int): Map<Int, Int> = c.radicalLevels().filter { it.level == level }.associate { it.radical to it.n }
    suspend fun radicalCounts(): Map<Int, Int> = c.radicalCounts().associate { it.radical to it.n }
    suspend fun charsOfRadical(no: Int) = c.charsOfRadical(no)
    suspend fun charsOfSound(part: String) = c.charsOfSound(part)
    suspend fun wordsWith(ch: String, n: Int) = c.wordsWith(ch, n)
    suspend fun extras(kind: String): List<ExtraEntity> = c.extras(kind)
    suspend fun extra(kind: String, id: Int): ExtraEntity? = c.extra(kind, id)
    suspend fun confusing(word: String): List<ExtraEntity> = c.confusing(word)
    suspend fun exams() = c.exams()
    suspend fun exam(id: Int) = c.exam(id)

    suspend fun grammar(id: Int) = c.grammar(id)
    suspend fun grammarAll() = c.grammarAll()

    suspend fun completeGrammar(id: Int) = setFlag(grammarFlag(id))

    suspend fun reading(id: Int): ReadingEntity? = c.reading(id)
    suspend fun readingsAll(): List<ReadingEntity> = c.readingsAll()
    suspend fun completeReading(id: Int) = setFlag(readingFlag(id))

    suspend fun lessonInfo(level: Int, lesson: Int): LessonInfo? =
        if (level == WORK_LEVEL) c.extra("wk", lesson)?.let { LessonInfo(level, lesson, 0, "", it.title, 0) }
        else c.lessons().firstOrNull { it.level == level && it.lesson == lesson }

    suspend fun isLessonDone(level: Int, lesson: Int) =
        if (level == WORK_LEVEL) u.allFlags().any { it.key == workWordsFlag(lesson) }
        else u.allLessonProgress().any { it.level == level && it.lesson == lesson }

    /**
     * Hoàn thành bài học. Kết quả kiểm tra cuối bài được dùng làm lần ôn đầu tiên:
     * trả lời đúng -> "Được", sai -> "Quên" (sẽ được hỏi lại sớm).
     */
    suspend fun completeLesson(level: Int, lesson: Int, results: Map<String, Boolean>, score: Int) {
        val now = System.currentTimeMillis()
        val fsrs = fsrs()
        val existing = u.cards(results.keys.toList()).associateBy { it.key }
        for ((key, correct) in results) {
            val card = existing[key]
            if (card != null && card.state != Fsrs.STATE_NEW) continue
            rateInternal(fsrs, card ?: CardEntity(key = key, due = now), if (correct) 3 else 1, now)
        }
        if (level == WORK_LEVEL) return saveSetScore(workWordsFlag(lesson), score)
        val old = u.allLessonProgress().firstOrNull { it.level == level && it.lesson == lesson }
        u.upsertLesson(LessonProgressEntity(level, lesson, now, maxOf(score, old?.bestScore ?: 0)))
    }

    // ------------------------------------------------------------------ ôn tập

    suspend fun fsrs() = Fsrs(desiredRetention = settings.current().retention.toDouble())

    fun dueCount(): Flow<Int> = u.dueCount(System.currentTimeMillis())
    suspend fun dueCountNow(): Int = u.dueCountNow(System.currentTimeMillis())

    /**
     * Hàng đợi ôn: thẻ đang trong bước học (tính theo phút) đi trước theo giờ đến hạn, thẻ ôn theo ngày
     * được xáo trộn để không nhớ theo thứ tự trong bài.
     */
    suspend fun dueQueue(limit: Int = 300): List<Pair<CardEntity, StudyItem>> {
        val (learning, review) = u.dueCards(System.currentTimeMillis(), limit).partition { it.state == Fsrs.STATE_LEARNING || it.state == Fsrs.STATE_RELEARNING }
        val cards = learning + review.shuffled()
        val items = itemsFor(cards.map { it.key })
        return cards.mapNotNull { card -> items[card.key]?.let { card to it } }
    }

    /** Hoàn tác lần đánh giá vừa rồi: trả thẻ về trạng thái trước và xoá dòng nhật ký. */
    suspend fun undo(before: CardEntity) {
        u.upsertCard(before)
        u.deleteLastLog(before.key)
    }

    // ------------------------------------------------------------------ từ hay quên

    fun leeches(): Flow<List<Pair<CardEntity, StudyItem>>> = u.leeches(LEECH_LAPSES).map { cards ->
        val items = itemsFor(cards.map { it.key })
        cards.mapNotNull { c -> items[c.key]?.let { c to it } }
    }

    suspend fun setSuspended(key: String, suspended: Boolean) = u.setSuspended(key, suspended)

    /** Đưa thẻ vào hàng ôn ngay (và bỏ tạm ẩn). */
    suspend fun reviewNow(key: String) = u.setDue(key, System.currentTimeMillis())

    /** Tỉ lệ nhớ thực tế 30 ngày qua (lượt ôn thẻ đã thuộc không bấm "Quên"). */
    fun retention(): Flow<vn.hoctiengtrung.data.user.RetentionRow> = u.retention(LocalDate.now().minusDays(29).toString())

    suspend fun card(key: String): CardEntity? = u.card(key)

    suspend fun rate(card: CardEntity, rating: Int): CardEntity {
        val now = System.currentTimeMillis()
        return rateInternal(fsrs(), card, rating, now)
    }

    private suspend fun rateInternal(fsrs: Fsrs, card: CardEntity, rating: Int, now: Long): CardEntity {
        val result = fsrs.review(card, rating, now)
        var updated = result.card
        if (updated.state == Fsrs.STATE_REVIEW) updated = updated.copy(due = roundToDayStart(fuzz(updated.due, now)))
        u.upsertCard(updated)
        u.insertLog(
            ReviewLogEntity(
                cardKey = card.key, rating = rating, reviewedAt = now, day = today(),
                stateBefore = card.state, scheduledDays = result.scheduledDays,
            )
        )
        return updated
    }

    /**
     * Lệch ngẫu nhiên khoảng ôn từ 3 ngày trở lên (±5%, ít nhất ±1 ngày) để các từ học cùng bài
     * không đến hạn cùng một ngày, giống "fuzz" của Anki.
     */
    private fun fuzz(due: Long, now: Long): Long {
        val days = ((due - now) / Fsrs.DAY_MS.toDouble()).let { kotlin.math.round(it).toInt() }
        if (days < 3) return due
        val delta = maxOf(1, kotlin.math.round(days * 0.05).toInt())
        return due + (-delta..delta).random() * Fsrs.DAY_MS
    }

    /** Thẻ đến hạn ôn tính theo ngày (từ 4 giờ sáng), giống Anki. */
    private fun roundToDayStart(due: Long): Long {
        val zone = ZoneId.systemDefault()
        val dt = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(due), zone)
        val dayStart = dt.toLocalDate().atTime(4, 0)
        val start = if (dt.isBefore(dayStart)) dayStart.minusDays(1) else dayStart
        return start.atZone(zone).toInstant().toEpochMilli()
    }

    suspend fun addToReview(key: String): Boolean {
        if (u.card(key) != null) return false
        u.upsertCard(CardEntity(key = key, due = System.currentTimeMillis()))
        return true
    }

    suspend fun isInReview(key: String) = u.card(key) != null

    suspend fun removeFromReview(key: String) = u.deleteCard(key)

    // ------------------------------------------------------------------ luyện tập / quiz

    /** Các từ đã học để làm câu hỏi; nếu chưa đủ thì lấy từ HSK 1. */
    suspend fun practicePool(n: Int): List<StudyItem> {
        val cards = u.randomCards(n)
        val items = itemsFor(cards.map { it.key }).values.toMutableList()
        if (items.size < 4) {
            items += c.randomWords(1, n - items.size).map { it.toItem() }
        }
        return items.distinctBy { it.hanzi }
    }

    /** Câu biên soạn (đã tách từ) của một cấp, độ dài vừa với cấp đó. */
    suspend fun sentences(level: Int, n: Int): List<vn.hoctiengtrung.data.content.SentenceRow> =
        c.randomSentences(level, level, maxSentenceLen(level), n)

    private val refCache = java.util.concurrent.ConcurrentHashMap<Int, List<vn.hoctiengtrung.data.content.SentenceRef>>()

    /** Câu của một cấp, xếp sẵn để chia bài. */
    suspend fun sentenceRefs(level: Int): List<vn.hoctiengtrung.data.content.SentenceRef> =
        refCache[level] ?: orderRefs(c.sentenceRefs(level, maxSentenceLen(level))).also { refCache[level] = it }

    private val wordRefCache = java.util.concurrent.ConcurrentHashMap<Int, List<vn.hoctiengtrung.data.content.SentenceRef>>()

    /** Mọi từ của một cấp, để chia bài trắc nghiệm. */
    suspend fun wordRefs(level: Int) = wordRefCache[level] ?: c.wordRefs(level).also { wordRefCache[level] = it }
    private val toneRefCache = java.util.concurrent.ConcurrentHashMap<Int, List<vn.hoctiengtrung.data.content.SentenceRef>>()
    /** Từ chấm được thanh điệu của một cấp; cột pos là mã thanh ("24"). */
    suspend fun toneRefs(level: Int) = toneRefCache[level] ?: c.toneRefs(level).mapNotNull { w ->
        toneItem(w.zh, w.pinyin)?.let { vn.hoctiengtrung.data.content.SentenceRef(w.id, w.id, w.topic, it.joinToString(""), w.unitNo, w.zh) }
    }.also { toneRefCache[level] = it }

    suspend fun wordsById(ids: List<Int>): List<StudyItem> = c.words(ids).map { it.toItem() }

    @Volatile private var grammarCache: List<GrammarSentence>? = null
    /** Câu ví dụ của mọi bài ngữ pháp, kèm từ khoá của mẫu câu. */
    suspend fun grammarSentences(): List<GrammarSentence> = grammarCache ?: grammarSentences(c.grammarAll(), c.lessons()).also { grammarCache = it }
    suspend fun grammarRefs(level: Int) = orderRefs(grammarSentences().filter { it.row.level == level }.map { it.ref })
    /** Câu của những bài ngữ pháp đã học. */
    suspend fun learnedGrammar(n: Int): List<GrammarSentence> {
        val flags = u.allFlags().mapTo(HashSet()) { it.key }
        return grammarSentences().filter { grammarFlag(it.ref.wordId) in flags }.shuffled().take(n)
    }

    suspend fun sentencesById(ids: List<Int>) = if (ids.isEmpty()) emptyList() else c.sentencesById(ids)

    /** Lưu điểm cao nhất của một bài luyện câu (khoá: [setFlagKey]). */
    suspend fun saveSetScore(key: String, percent: Int) {
        val best = u.allFlags().firstOrNull { it.key == key }?.value ?: -1
        if (percent > best) u.setFlag(FlagEntity(key, percent.toLong()))
    }

    /** Câu của những từ đã có trong ôn tập; thiếu thì bù bằng câu HSK 1. */
    suspend fun learnedSentences(n: Int): List<vn.hoctiengtrung.data.content.SentenceRow> {
        val words = u.randomCards(400).map { it.key }.filter { it.startsWith("w:") }.map { it.substring(2) }
        val rows = if (words.isEmpty()) emptyList() else words.chunked(400).flatMap { c.sentencesFor(it, 24, n) }
        return (rows + if (rows.size < n) c.randomSentences(1, 1, 14, n - rows.size) else emptyList())
            .shuffled().distinctBy { it.zh }.take(n)
    }

    fun maxSentenceLen(level: Int) = when (level) { 1 -> 12; 2 -> 14; 3 -> 16; 4 -> 20; else -> 26 }

    suspend fun levelWords(level: Int, n: Int): List<StudyItem> =
        c.randomWordsAt(level, n).map { it.toItem() }

    suspend fun distractors(level: Int, n: Int): List<StudyItem> =
        c.randomWords(if (level == WORK_LEVEL) 4 else level, n).map { it.toItem() }

    // ------------------------------------------------------------------ tra từ / chi tiết

    suspend fun search(raw: String): List<SearchHit> {
        val q = raw.trim()
        if (q.isEmpty()) return emptyList()
        val hasHan = q.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN }
        val plain = toPlainPinyin(q)
        val hits = LinkedHashMap<String, SearchHit>()
        // Từ giáo trình đứng trước mục từ điển; gõ có dấu khớp đúng dấu trước, gõ không dấu ("hoc sinh") khớp cột đã bỏ dấu.
        val p = if (hasHan) "\u0001" else plain
        val prefix = hasHan || plain.isNotEmpty()
        val words = if (hasHan || q.length < 2) "" else toSearchText(q)
        val accented = words.isNotEmpty() && words != q.lowercase()
        if (prefix) c.searchWordsPrefix(q, p).forEach { hits.putIfAbsent(it.simplified, it.toHit()) }
        if (accented) c.searchWordsMeaning(q).forEach { hits.putIfAbsent(it.simplified, it.toHit()) }
        if (words.isNotEmpty()) c.searchWordsPlain(words).forEach { hits.putIfAbsent(it.simplified, it.toHit()) }
        if (prefix) c.searchDictPrefix(q, p).forEach { hits.putIfAbsent(it.simplified, it.toHit(null)) }
        if (accented) c.searchDictMeaning(q).forEach { hits.putIfAbsent(it.simplified, it.toHit(null)) }
        if (words.isNotEmpty()) c.searchDictPlain(words).forEach { hits.putIfAbsent(it.simplified, it.toHit(null)) }
        return hits.values.take(100)
    }

    private fun WordEntity.toHit() = SearchHit(simplified, pinyin, meaningVi.ifBlank { meaningEn }, level, null, pos)
    private fun DictEntity.toHit(level: Int?) = SearchHit(simplified, pinyin, meaningVi, level, id)

    suspend fun wordBySimplified(s: String): WordEntity? = c.wordBySimplified(s)
    suspend fun dictExact(s: String): List<DictEntity> = c.dictExact(s)
    suspend fun examples(wordId: Int): List<ExampleEntity> = c.examples(wordId)
    suspend fun chars(text: String): List<CharEntity> {
        val list = text.filter { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN }
            .map { it.toString() }.distinct()
        if (list.isEmpty()) return emptyList()
        val found = c.chars(list).associateBy { it.ch }
        return list.mapNotNull { found[it] }
    }

    suspend fun charInfo(ch: String): CharEntity? = c.charInfo(ch)

    /** Các cách đọc của từng chữ Hán có trong [text]. */
    suspend fun readings(text: String): Map<Char, List<String>> = readingsOf(chars(text))
    /** Các từ của câu chấm được thanh điệu. */
    suspend fun sentenceTones(zh: String, seg: String, pinyin: String): List<ToneChunk> = toneChunks(seg, sentencePinyin(zh, pinyin, readings(zh)))

    // ------------------------------------------------------------------ luyện viết

    @Volatile private var writingIndexCache: List<WritingChar>? = null

    /** Mọi chữ có dữ liệu nét, theo thứ tự xuất hiện đầu tiên trong các bài HSK. */
    suspend fun writingIndex(): List<WritingChar> {
        writingIndexCache?.let { return it }
        val rows = c.writingChars().associateBy { it.ch }
        val out = LinkedHashMap<String, WritingChar>()
        for (w in c.wordPositions()) {
            var i = 0
            while (i < w.simplified.length) {
                val cp = w.simplified.codePointAt(i)
                val ch = String(Character.toChars(cp))
                i += Character.charCount(cp)
                if (ch in out) continue
                val r = rows[ch] ?: continue
                out[ch] = WritingChar(ch, r.pinyin, r.hanViet, r.meaningVi, r.strokeCount, w.level, w.lesson, r.writeLevel)
            }
        }
        return out.values.toList().also { writingIndexCache = it }
    }

    /** Các chữ nằm trong những từ giáo trình đã đưa vào ôn tập. */
    suspend fun learnedChars(): Set<String> =
        u.allCards().asSequence().filter { it.key.startsWith("w:") }
            .flatMap { k -> k.key.removePrefix("w:").map { it.toString() } }.toSet()

    /** Gợi ý pinyin/nghĩa khi người dùng tự thêm từ. */
    suspend fun suggest(hanzi: String): SearchHit? {
        val s = hanzi.trim()
        if (s.isEmpty()) return null
        c.wordBySimplified(s)?.let { return it.toHit() }
        return c.dictExact(s).firstOrNull()?.toHit(null)
    }

    // ------------------------------------------------------------------ từ của tôi

    fun customWords(): Flow<List<CustomWordEntity>> = u.customWords()

    suspend fun addCustom(simplified: String, pinyin: String, meaning: String, note: String, addToReview: Boolean): Long {
        val id = u.insertCustom(CustomWordEntity(simplified = simplified.trim(), pinyin = pinyin.trim(), meaning = meaning.trim(), note = note.trim()))
        if (addToReview) this.addToReview(customKey(id))
        return id
    }

    suspend fun deleteCustom(id: Long) {
        u.deleteCustom(id)
        u.deleteCard(customKey(id))
    }

    // ------------------------------------------------------------------ thống kê

    fun stateCounts() = u.stateCounts()
    fun cardCount() = u.cardCount()
    fun dayCounts(days: Int) = u.dayCounts(LocalDate.now().minusDays(days.toLong() - 1).toString())
    fun reviewsToday() = u.reviewsOnDay(today())
    fun newToday() = u.newOnDay(today())

    /** Chuỗi ngày học liên tiếp (tính cả hôm nay nếu đã học, nếu không thì tính đến hôm qua). */
    fun streak(): Flow<Int> = u.activeDays().map { days ->
        val set = days.toSet()
        var d = LocalDate.now()
        if (d.toString() !in set) d = d.minusDays(1)
        var n = 0
        while (d.toString() in set) { n++; d = d.minusDays(1) }
        n
    }

    fun levelProgress(): Flow<List<LevelProgress>> = combine(u.cardCount(), u.lessonProgress()) { _, _ -> Unit }
        .map {
            val learned = u.wordCardKeys().map { it.substring(2) }
            val byLevel = HashMap<Int, Int>()
            learned.chunked(900).forEach { chunk ->
                c.levelCountsFor(chunk).forEach { byLevel[it.level] = (byLevel[it.level] ?: 0) + it.total }
            }
            c.levelCounts().map { LevelProgress(it.level, it.total, byLevel[it.level] ?: 0) }
        }

    suspend fun forecast(days: Int): List<Int> {
        val now = System.currentTimeMillis()
        val dues = u.dueBetween(now, now + days * Fsrs.DAY_MS)
        val out = IntArray(days)
        dues.forEach { d -> out[((d - now) / Fsrs.DAY_MS).toInt().coerceIn(0, days - 1)]++ }
        return out.toList()
    }

    // ------------------------------------------------------------------ cờ

    /** XP tổng và XP hôm nay (xem [Xp]). */
    fun xp(): Flow<XpInfo> {
        val today = LocalDate.now().toString()
        val start = LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        return combine(u.logCount(), u.reviewsOnDay(today), u.lessonProgress(), u.flags()) { logs, logsToday, lessons, flags ->
            val g = flags.filter { it.key.startsWith("g:") }
            val r = flags.filter { it.key.startsWith("r:") }
            val bonus = flags.firstOrNull { it.key == LESSON_BONUS_FLAG }?.value?.toInt() ?: 0
            XpInfo(
                total = Xp.total(logs, lessons.size + bonus, g.size, r.size),
                today = Xp.total(logsToday, lessons.count { it.completedAt >= start }, g.count { it.value >= start }, r.count { it.value >= start }),
            )
        }
    }

    fun flags(): Flow<Map<String, Long>> = u.flags().map { l -> l.associate { it.key to it.value } }
    suspend fun setFlag(key: String) = u.setFlag(FlagEntity(key, System.currentTimeMillis()))

    companion object {
        /** Quên từ ngần này lần thì coi là "từ hay quên". */
        const val LEECH_LAPSES = 3

        fun today(): String = LocalDate.now().toString()

        fun toPlainPinyin(s: String): String {
            val n = Normalizer.normalize(s.lowercase().replace("ü", "v"), Normalizer.Form.NFD)
            return n.filter { it in 'a'..'z' }
        }
    }
}
