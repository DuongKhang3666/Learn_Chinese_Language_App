package vn.hoctiengtrung.data.content

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Dữ liệu nội dung (chỉ đọc), được tạo sẵn bởi tools/build_content.py và đóng gói
 * trong assets/content.db. Tách riêng khỏi dữ liệu người dùng để có thể thay
 * bộ từ vựng mới mà không mất tiến độ học.
 */

/** Một từ trong giáo trình HSK 3.0. level: 1..6, 7 = HSK 7–9. */
@Entity(
    tableName = "words",
    indices = [
        Index("level", "lesson"),
        Index("simplified"),
        Index("pinyinPlain"),
    ],
)
data class WordEntity(
    @PrimaryKey val id: Int,
    val simplified: String,
    val traditional: String,
    /** Pinyin có dấu thanh, ví dụ "nǐ hǎo". */
    val pinyin: String,
    /** Pinyin không dấu, không khoảng trắng, chữ thường — dùng để tìm kiếm. */
    val pinyinPlain: String,
    val hanViet: String,
    val meaningVi: String,
    val meaningEn: String,
    val pos: String,
    val level: Int,
    val lesson: Int,
    val orderInLevel: Int,
)

@Entity(tableName = "examples", indices = [Index("wordId")])
data class ExampleEntity(
    @PrimaryKey val id: Int,
    val wordId: Int,
    val zh: String,
    val pinyin: String,
    val translation: String,
    /** "vi" hoặc "en". */
    val lang: String,
    /** Câu đã tách từ (cách nhau dấu cách) — chỉ có ở câu biên soạn tay; rỗng với câu Tatoeba. */
    @ColumnInfo(defaultValue = "") val seg: String,
)

/** Câu ví dụ kèm từ đích, dùng cho bài tập mức câu và đề thi thử. */
data class SentenceRow(
    val id: Int,
    val zh: String,
    val pinyin: String,
    val translation: String,
    val seg: String,
    val word: String,
    val wordPinyin: String,
    val wordMeaning: String,
    val level: Int,
)

/** Dữ liệu một chữ Hán: âm Hán Việt và nét viết (JSON từ Make Me a Hanzi). */
@Entity(tableName = "chars")
data class CharEntity(
    @PrimaryKey val ch: String,
    val hanViet: String,
    val pinyin: String,
    val meaningVi: String,
    @ColumnInfo(defaultValue = "") val strokes: String,
)

/** Từ điển Trung–Việt CVDICT (toàn bộ, dùng cho tra từ / thêm từ tự do). */
@Entity(
    tableName = "dict",
    indices = [Index("simplified"), Index("traditional"), Index("pinyinPlain")],
)
data class DictEntity(
    @PrimaryKey val id: Int,
    val simplified: String,
    val traditional: String,
    val pinyin: String,
    val pinyinPlain: String,
    val meaningVi: String,
)

/**
 * Một bài ngữ pháp, chèn vào lộ trình sau bài từ vựng [afterLesson] của cấp [level].
 * examples: JSON [{"zh":"我 是 学生 。","py":"Wǒ shì xuésheng.","vi":"..."}] — chữ Hán tách từ bằng
 * dấu cách để làm bài tập sắp xếp câu.
 */
@Entity(tableName = "grammar", indices = [Index("level")])
data class GrammarEntity(
    @PrimaryKey val id: Int,
    val level: Int,
    val afterLesson: Int,
    val orderNo: Int,
    val title: String,
    val pattern: String,
    val body: String,
    val examples: String,
)

/**
 * Bài đọc ngắn, chèn vào lộ trình sau bài từ vựng [afterLesson] (sau các bài ngữ pháp cùng chỗ).
 * body: JSON [{"t":[["我","wǒ"],["是","shì"],["。",""]],"vi":"…","sp":[["小明","Xiǎo Míng"]]}] — mỗi phần tử
 * là một đoạn văn (hoặc một lượt thoại, sp = người nói), t = các từ kèm pinyin.
 * questions: JSON [{"q":"…","o":["…","…"],"a":0}] — câu hỏi đọc hiểu, a = chỉ số đáp án đúng.
 */
@Entity(tableName = "readings", indices = [Index("level")])
data class ReadingEntity(
    @PrimaryKey val id: Int,
    val level: Int,
    val afterLesson: Int,
    val orderNo: Int,
    val title: String,
    val titleZh: String,
    val body: String,
    val questions: String,
)

data class LessonInfo(val level: Int, val lesson: Int, val wordCount: Int)

data class LevelCount(val level: Int, val total: Int)

/** Chữ có dữ liệu nét (số nét = số đường "M " trong JSON của Make Me a Hanzi). */
data class WritingCharRow(val ch: String, val pinyin: String, val hanViet: String, val meaningVi: String, val strokeCount: Int)

data class WordPosRow(val simplified: String, val level: Int, val lesson: Int)

@Dao
interface ContentDao {
    @Query("SELECT level, lesson, COUNT(*) AS wordCount FROM words GROUP BY level, lesson ORDER BY level, lesson")
    suspend fun lessons(): List<LessonInfo>

    @Query("SELECT level, COUNT(*) AS total FROM words GROUP BY level ORDER BY level")
    suspend fun levelCounts(): List<LevelCount>

    @Query("SELECT * FROM words WHERE level = :level AND lesson = :lesson ORDER BY orderInLevel")
    suspend fun lessonWords(level: Int, lesson: Int): List<WordEntity>

    @Query("SELECT * FROM words WHERE id = :id")
    suspend fun word(id: Int): WordEntity?

    @Query("SELECT * FROM words WHERE id IN (:ids)")
    suspend fun words(ids: List<Int>): List<WordEntity>

    @Query("SELECT * FROM words WHERE simplified = :s LIMIT 1")
    suspend fun wordBySimplified(s: String): WordEntity?

    @Query("SELECT * FROM words WHERE simplified IN (:list)")
    suspend fun wordsBySimplified(list: List<String>): List<WordEntity>

    @Query("SELECT level, COUNT(*) AS total FROM words WHERE simplified IN (:list) GROUP BY level")
    suspend fun levelCountsFor(list: List<String>): List<LevelCount>

    @Query("SELECT * FROM words WHERE level <= :maxLevel ORDER BY RANDOM() LIMIT :n")
    suspend fun randomWords(maxLevel: Int, n: Int): List<WordEntity>

    @Query("SELECT * FROM words WHERE level = :level ORDER BY RANDOM() LIMIT :n")
    suspend fun randomWordsAt(level: Int, n: Int): List<WordEntity>

    @Query("SELECT * FROM examples WHERE wordId = :wordId ORDER BY id")
    suspend fun examples(wordId: Int): List<ExampleEntity>

    @Query(
        """SELECT e.id, e.zh, e.pinyin, e.translation, e.seg, w.simplified AS word, w.pinyin AS wordPinyin,
           w.meaningVi AS wordMeaning, w.level FROM examples e JOIN words w ON w.id = e.wordId
           WHERE e.seg != '' AND w.level BETWEEN :minLevel AND :maxLevel AND length(e.zh) <= :maxLen
           ORDER BY RANDOM() LIMIT :n"""
    )
    suspend fun randomSentences(minLevel: Int, maxLevel: Int, maxLen: Int, n: Int): List<SentenceRow>

    @Query(
        """SELECT e.id, e.zh, e.pinyin, e.translation, e.seg, w.simplified AS word, w.pinyin AS wordPinyin,
           w.meaningVi AS wordMeaning, w.level FROM examples e JOIN words w ON w.id = e.wordId
           WHERE e.seg != '' AND w.simplified IN (:list) AND length(e.zh) <= :maxLen ORDER BY RANDOM() LIMIT :n"""
    )
    suspend fun sentencesFor(list: List<String>, maxLen: Int, n: Int): List<SentenceRow>

    @Query("SELECT * FROM chars WHERE ch = :ch")
    suspend fun charInfo(ch: String): CharEntity?

    @Query("SELECT * FROM chars WHERE ch IN (:chs)")
    suspend fun chars(chs: List<String>): List<CharEntity>

    @Query(
        """SELECT * FROM words WHERE simplified LIKE :q || '%' OR traditional LIKE :q || '%'
           OR pinyinPlain LIKE :plain || '%' ORDER BY length(simplified), level LIMIT 30"""
    )
    suspend fun searchWordsPrefix(q: String, plain: String): List<WordEntity>

    @Query("SELECT * FROM words WHERE meaningVi LIKE '%' || :q || '%' ORDER BY level, length(simplified) LIMIT 40")
    suspend fun searchWordsMeaning(q: String): List<WordEntity>

    @Query(
        """SELECT * FROM dict WHERE simplified LIKE :q || '%' OR traditional LIKE :q || '%'
           OR pinyinPlain LIKE :plain || '%' ORDER BY length(simplified), id LIMIT 40"""
    )
    suspend fun searchDictPrefix(q: String, plain: String): List<DictEntity>

    @Query("SELECT * FROM dict WHERE meaningVi LIKE '%' || :q || '%' ORDER BY length(simplified), id LIMIT 40")
    suspend fun searchDictMeaning(q: String): List<DictEntity>

    @Query("SELECT * FROM dict WHERE simplified = :s OR traditional = :s ORDER BY id")
    suspend fun dictExact(s: String): List<DictEntity>

    @Query("SELECT * FROM dict WHERE id = :id")
    suspend fun dictEntry(id: Int): DictEntity?

    @Query(
        "SELECT ch, pinyin, hanViet, meaningVi, (length(strokes) - length(replace(strokes, '\"M ', ''))) / 3 AS strokeCount " +
            "FROM chars WHERE strokes != ''"
    )
    suspend fun writingChars(): List<WritingCharRow>

    @Query("SELECT simplified, level, lesson FROM words ORDER BY level, lesson, orderInLevel")
    suspend fun wordPositions(): List<WordPosRow>

    @Query("SELECT * FROM grammar ORDER BY level, afterLesson, orderNo")
    suspend fun grammarAll(): List<GrammarEntity>

    @Query("SELECT * FROM grammar WHERE id = :id")
    suspend fun grammar(id: Int): GrammarEntity?

    @Query("SELECT * FROM readings ORDER BY level, afterLesson, orderNo")
    suspend fun readingsAll(): List<ReadingEntity>

    @Query("SELECT * FROM readings WHERE id = :id")
    suspend fun reading(id: Int): ReadingEntity?
}

@Database(
    entities = [WordEntity::class, ExampleEntity::class, CharEntity::class, DictEntity::class, GrammarEntity::class,
        ReadingEntity::class],
    version = ContentDatabase.VERSION,
    exportSchema = true,
)
abstract class ContentDatabase : RoomDatabase() {
    abstract fun dao(): ContentDao

    companion object {
        /** Tăng số này mỗi khi tạo lại assets/content.db để app chép bản mới. */
        const val VERSION = 10

        fun create(context: Context): ContentDatabase =
            Room.databaseBuilder(context, ContentDatabase::class.java, "content.db")
                .createFromAsset("content.db")
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
