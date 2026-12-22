package vn.hoctiengtrung.data.user

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Thẻ ôn tập (FSRS). key: "w:<wordId>" cho từ giáo trình, "c:<customId>" cho từ tự thêm.
 * state: 0 = mới, 1 = đang học, 2 = ôn tập, 3 = học lại.
 */
@Entity(tableName = "cards", indices = [Index("due")])
data class CardEntity(
    @PrimaryKey val key: String,
    val due: Long,
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val state: Int = 0,
    val step: Int = 0,
    val lastReview: Long = 0,
    val addedAt: Long = System.currentTimeMillis(),
    val suspended: Boolean = false,
)

@Entity(tableName = "review_logs", indices = [Index("day"), Index("cardKey")])
data class ReviewLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardKey: String,
    /** 1 = Quên, 2 = Khó, 3 = Được, 4 = Dễ. */
    val rating: Int,
    val reviewedAt: Long,
    /** Ngày địa phương dạng yyyy-MM-dd. */
    val day: String,
    /** Trạng thái thẻ trước lần ôn này. */
    val stateBefore: Int,
    val scheduledDays: Double,
)

@Entity(tableName = "custom_words")
data class CustomWordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val simplified: String,
    val pinyin: String,
    val meaning: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "lesson_progress", primaryKeys = ["level", "lesson"])
data class LessonProgressEntity(
    val level: Int,
    val lesson: Int,
    val completedAt: Long,
    val bestScore: Int,
)

/** Đánh dấu các bài Pinyin / mục đã xem — khóa tự do. */
@Entity(tableName = "flags")
data class FlagEntity(@PrimaryKey val key: String, val value: Long)

data class DayCount(val day: String, val total: Int, val correct: Int)

data class StateCount(val state: Int, val n: Int)

data class RetentionRow(val total: Int, val passed: Int)

@Dao
interface UserDao {
    // ---- Thẻ ----
    @Upsert
    suspend fun upsertCard(card: CardEntity)

    @Upsert
    suspend fun upsertCards(cards: List<CardEntity>)

    @Query("SELECT * FROM cards WHERE `key` = :key")
    suspend fun card(key: String): CardEntity?

    @Query("SELECT * FROM cards WHERE `key` IN (:keys)")
    suspend fun cards(keys: List<String>): List<CardEntity>

    @Query("SELECT * FROM cards WHERE due <= :now AND suspended = 0 ORDER BY due LIMIT :limit")
    suspend fun dueCards(now: Long, limit: Int): List<CardEntity>

    @Query("SELECT COUNT(*) FROM cards WHERE due <= :now AND suspended = 0")
    fun dueCount(now: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM cards WHERE due <= :now AND suspended = 0")
    suspend fun dueCountNow(now: Long): Int

    @Query("SELECT COUNT(*) FROM cards")
    fun cardCount(): Flow<Int>

    @Query("SELECT state, COUNT(*) AS n FROM cards GROUP BY state")
    fun stateCounts(): Flow<List<StateCount>>

    @Query("SELECT `key` FROM cards WHERE `key` LIKE 'w:%'")
    suspend fun wordCardKeys(): List<String>

    @Query("SELECT * FROM cards WHERE state >= 2 AND suspended = 0 ORDER BY RANDOM() LIMIT :n")
    suspend fun randomLearnedCards(n: Int): List<CardEntity>

    @Query("SELECT * FROM cards WHERE suspended = 0 ORDER BY RANDOM() LIMIT :n")
    suspend fun randomCards(n: Int): List<CardEntity>

    @Query("SELECT due FROM cards WHERE due > :from AND due <= :to AND suspended = 0")
    suspend fun dueBetween(from: Long, to: Long): List<Long>

    @Query("DELETE FROM cards WHERE `key` = :key")
    suspend fun deleteCard(key: String)

    /** Từ hay quên (quên từ [minLapses] lần) và thẻ đang tạm ẩn. */
    @Query("SELECT * FROM cards WHERE lapses >= :minLapses OR suspended = 1 ORDER BY lapses DESC, `key`")
    fun leeches(minLapses: Int): Flow<List<CardEntity>>

    @Query("UPDATE cards SET suspended = :suspended WHERE `key` = :key")
    suspend fun setSuspended(key: String, suspended: Boolean)

    @Query("UPDATE cards SET due = :due, suspended = 0 WHERE `key` = :key")
    suspend fun setDue(key: String, due: Long)

    /** Xoá lần ôn gần nhất của một thẻ (Hoàn tác). */
    @Query("DELETE FROM review_logs WHERE id = (SELECT id FROM review_logs WHERE cardKey = :key ORDER BY reviewedAt DESC, id DESC LIMIT 1)")
    suspend fun deleteLastLog(key: String)

    /** Lượt ôn thẻ đã thuộc (trạng thái ôn tập) từ [fromDay]: tổng và số lần nhớ được. */
    @Query("SELECT COUNT(*) AS total, COALESCE(SUM(rating > 1), 0) AS passed FROM review_logs WHERE stateBefore = 2 AND day >= :fromDay")
    fun retention(fromDay: String): Flow<RetentionRow>

    @Query("SELECT * FROM cards")
    suspend fun allCards(): List<CardEntity>

    // ---- Nhật ký ôn ----
    @Insert
    suspend fun insertLog(log: ReviewLogEntity)

    @Insert
    suspend fun insertLogs(logs: List<ReviewLogEntity>)

    @Query(
        """SELECT day, COUNT(*) AS total, SUM(CASE WHEN rating > 1 THEN 1 ELSE 0 END) AS correct
           FROM review_logs WHERE day >= :fromDay GROUP BY day ORDER BY day"""
    )
    fun dayCounts(fromDay: String): Flow<List<DayCount>>

    @Query("SELECT DISTINCT day FROM review_logs ORDER BY day DESC LIMIT 400")
    fun activeDays(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM review_logs WHERE day = :day")
    fun reviewsOnDay(day: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM review_logs")
    fun logCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM review_logs WHERE day = :day AND stateBefore = 0")
    fun newOnDay(day: String): Flow<Int>

    @Query("SELECT * FROM review_logs")
    suspend fun allLogs(): List<ReviewLogEntity>

    // ---- Từ tự thêm ----
    @Insert
    suspend fun insertCustom(word: CustomWordEntity): Long

    @Upsert
    suspend fun upsertCustom(word: CustomWordEntity)

    @Query("SELECT * FROM custom_words ORDER BY createdAt DESC")
    fun customWords(): Flow<List<CustomWordEntity>>

    @Query("SELECT * FROM custom_words WHERE id = :id")
    suspend fun custom(id: Long): CustomWordEntity?

    @Query("SELECT * FROM custom_words WHERE id IN (:ids)")
    suspend fun customs(ids: List<Long>): List<CustomWordEntity>

    @Query("DELETE FROM custom_words WHERE id = :id")
    suspend fun deleteCustom(id: Long)

    @Query("SELECT * FROM custom_words")
    suspend fun allCustom(): List<CustomWordEntity>

    // ---- Tiến độ bài học ----
    @Upsert
    suspend fun upsertLesson(p: LessonProgressEntity)

    @Query("SELECT * FROM lesson_progress")
    fun lessonProgress(): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress")
    suspend fun allLessonProgress(): List<LessonProgressEntity>

    // ---- Cờ ----
    @Upsert
    suspend fun setFlag(flag: FlagEntity)

    @Query("SELECT * FROM flags")
    fun flags(): Flow<List<FlagEntity>>

    @Query("SELECT * FROM flags")
    suspend fun allFlags(): List<FlagEntity>

    // ---- Sao lưu / khôi phục ----
    @Query("DELETE FROM cards") suspend fun clearCards()
    @Query("DELETE FROM review_logs") suspend fun clearLogs()
    @Query("DELETE FROM custom_words") suspend fun clearCustom()
    @Query("DELETE FROM lesson_progress") suspend fun clearLessons()
    @Query("DELETE FROM flags") suspend fun clearFlags()

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCustoms(list: List<CustomWordEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertLessons(list: List<LessonProgressEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertFlags(list: List<FlagEntity>)

    /** Thay toàn bộ tiến độ bài từ vựng và thêm cờ (chuyển sang cách xếp bài mới). */
    @Transaction
    suspend fun replaceLessons(lessons: List<LessonProgressEntity>, flags: List<FlagEntity>) {
        clearLessons(); insertLessons(lessons); insertFlags(flags)
    }

    @Transaction
    suspend fun replaceAll(
        cards: List<CardEntity>,
        logs: List<ReviewLogEntity>,
        customs: List<CustomWordEntity>,
        lessons: List<LessonProgressEntity>,
        flags: List<FlagEntity>,
    ) {
        clearCards(); clearLogs(); clearCustom(); clearLessons(); clearFlags()
        upsertCards(cards); insertLogs(logs); insertCustoms(customs); insertLessons(lessons); insertFlags(flags)
    }
}

@Database(
    entities = [
        CardEntity::class, ReviewLogEntity::class, CustomWordEntity::class,
        LessonProgressEntity::class, FlagEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class UserDatabase : RoomDatabase() {
    abstract fun dao(): UserDao

    companion object {
        fun create(context: Context): UserDatabase =
            Room.databaseBuilder(context, UserDatabase::class.java, "user.db").build()
    }
}
