package vn.hoctiengtrung

import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hoctiengtrung.data.Backup
import vn.hoctiengtrung.data.GroupBy
import vn.hoctiengtrung.data.LessonWords
import vn.hoctiengtrung.data.WordFilter
import vn.hoctiengtrung.data.classLabel
import vn.hoctiengtrung.data.content.WordBrief
import vn.hoctiengtrung.data.groupOptions
import vn.hoctiengtrung.data.groupWords
import vn.hoctiengtrung.data.nextAfterFrontier
import vn.hoctiengtrung.data.remapLessons
import vn.hoctiengtrung.data.toSearchText
import vn.hoctiengtrung.data.user.CardEntity
import vn.hoctiengtrung.data.user.LessonProgressEntity
import vn.hoctiengtrung.data.user.UserDao
import vn.hoctiengtrung.srs.Fsrs
import vn.hoctiengtrung.tts.syllableKey
import vn.hoctiengtrung.ui.practice.averageScore
import vn.hoctiengtrung.ui.practice.hanCount
import vn.hoctiengtrung.ui.practice.paperScores
import vn.hoctiengtrung.ui.practice.parseExam
import vn.hoctiengtrung.ui.practice.sameText
import vn.hoctiengtrung.ui.quiz.checkPinyin
import vn.hoctiengtrung.ui.quiz.toneVariants
import java.io.File
import java.lang.reflect.Proxy

/** Logic dùng chung với bản web: cùng bộ số liệu tools/testdata/vectors.json (xem web/test). */
class LogicTest {
    private val vectors = JSONObject(File("../tools/testdata/vectors.json").readText())

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun JSONArray.arrays() = (0 until length()).map { getJSONArray(it) }
    private fun JSONArray.strings() = (0 until length()).map { getString(it) }
    private fun JSONObject.longs() = keys().asSequence().associateWith { getLong(it) }

    /** JSON → Map/List để so sánh; số đưa về Double (1 và 1.0 là một). */
    private fun plain(v: Any?): Any? = when (v) {
        is JSONObject -> v.keys().asSequence().associateWith { plain(v.get(it)) }
        is JSONArray -> (0 until v.length()).map { plain(v.get(it)) }
        is Number -> v.toDouble()
        else -> v
    }

    private fun newCard(now: Long) = CardEntity(
        key = "w:好", due = now, stability = 0.0, difficulty = 0.0, reps = 0, lapses = 0,
        state = Fsrs.STATE_NEW, step = 0, lastReview = 0, addedAt = now, suspended = false,
    )

    @Test fun `FSRS cho cung lich voi ban web`() {
        vectors.getJSONArray("fsrs").objects().forEach { seq ->
            val f = Fsrs(seq.getDouble("retention"))
            var card = newCard(seq.getLong("start"))
            seq.getJSONArray("steps").objects().forEach { s ->
                card = f.review(card, s.getInt("rating"), s.getLong("at")).card
                assertEquals(s.getLong("due"), card.due)
                assertEquals(s.getInt("state"), card.state)
                assertEquals(s.getInt("step"), card.step)
                assertEquals(s.getInt("lapses"), card.lapses)
                assertEquals(s.getDouble("stability"), card.stability, 1e-6)
                assertEquals(s.getDouble("difficulty"), card.difficulty, 1e-6)
            }
        }
    }

    @Test fun `Cham pinyin go tay`() {
        vectors.getJSONArray("pinyin").arrays().forEach {
            assertEquals("${it.getString(0)} / ${it.getString(1)}", it.getString(2), checkPinyin(it.getString(0), it.getString(1)).name)
        }
        val v = toneVariants("nǐ hǎo")
        assertEquals(6, v.toSet().size)
        assertFalse("nǐ hǎo" in v)
    }

    @Test fun `Bo dau tieng Viet de tra tu`() {
        vectors.getJSONArray("search").arrays().forEach { assertEquals(it.getString(1), toSearchText(it.getString(0))) }
    }

    private fun lessons(a: JSONArray) =
        a.objects().map { LessonProgressEntity(it.getInt("level"), it.getInt("lesson"), it.getLong("completedAt"), it.getInt("bestScore")) }

    @Test fun `Chuyen tien do sang cach xep bai moi`() {
        vectors.getJSONArray("remap").objects().forEach { c ->
            val layout = c.getJSONArray("layout").objects().map { LessonWords(it.getInt("level"), it.getInt("lesson"), it.getJSONArray("words").strings()) }
            val r = remapLessons(lessons(c.getJSONArray("old")), c.getJSONObject("addedAt").longs(), layout)
            assertEquals(c.getString("name"), lessons(c.getJSONArray("lessons")), r.lessons)
            assertEquals(c.getString("name"), c.getJSONArray("flags").objects().map { it.getString("key") to it.getLong("value") }, r.flags.map { it.key to it.value })
        }
    }

    @Test fun `Kho tu vung loc va chia nhom`() {
        val b = vectors.getJSONObject("browse")
        val rows = b.getJSONArray("words")
        val words = (0 until rows.length()).map { rows.getJSONArray(it).let { w -> WordBrief(it + 1, w.getString(0), w.getString(1), w.getString(1), "", w.getInt(2), w.getInt(3), w.getString(4)) } }
        b.getJSONArray("cases").objects().forEach { c ->
            val f = WordFilter(c.getInt("level"), c.getString("cls"), c.getInt("topic"))
            assertEquals(c.getJSONArray("options").strings(), groupOptions(f).map { it.name })
            val want = c.getJSONArray("groups").objects().map { it.getString("key") to it.getJSONArray("words").strings() }
            assertEquals(want, groupWords(words.filter(f::matches), GroupBy.valueOf(c.getString("by"))).map { g -> g.key to g.words.map { it.simplified } })
        }
        assertEquals("Danh từ, động từ", classLabel("n,v"))
    }

    @Test fun `Muc hoc tiep theo`() {
        vectors.getJSONArray("next").objects().forEach { c ->
            val done = c.getJSONObject("done").longs()
            val got = nextAfterFrontier(c.getJSONArray("path").strings(), c.getLong("since"), { it.startsWith("v") }) { done[it] }
            assertEquals(c.getString("name"), if (c.isNull("want")) null else c.getString("want"), got)
        }
    }

    @Test fun `De thi cham diem tung phan`() {
        val x = vectors.getJSONObject("exam")
        val paper = parseExam(x.getJSONArray("paper").toString())
        x.getJSONArray("cases").objects().forEach { c ->
            val answers = c.getJSONObject("answers").let { a -> a.keys().asSequence().associateWith { a.get(it) } }
            val self = c.getJSONObject("self").let { a -> a.keys().asSequence().associateWith { a.getDouble(it) } }
            val scores = paperScores(paper, answers, self)
            assertEquals(c.getString("name"), c.getJSONArray("scores").let { a -> (0 until a.length()).map { a.getInt(it) } }, scores)
            assertEquals(c.getString("name"), c.getInt("average"), averageScore(scores))
        }
        x.getJSONArray("same").arrays().forEach { assertEquals(it.getBoolean(2), sameText(it.getString(0), it.getString(1))) }
        x.getJSONArray("han").arrays().forEach { assertEquals(it.getInt(1), hanCount(it.getString(0))) }
    }

    @Test fun `Khoa am tiet cua ban ghi am`() {
        vectors.getJSONArray("syllables").arrays().forEach { assertEquals(it.getString(1), syllableKey(it.getString(0))) }
    }

    /** UserDao giả: replaceAll ghi vào bộ nhớ, các hàm all… đọc lại. */
    private fun fakeDao(): UserDao {
        val store = arrayOfNulls<Any>(5)
        val reads = listOf("allCards", "allLogs", "allCustom", "allLessonProgress", "allFlags")
        return Proxy.newProxyInstance(javaClass.classLoader, arrayOf(UserDao::class.java)) { _, m, args ->
            when (m.name) {
                "replaceAll" -> { repeat(5) { store[it] = args[it] }; Unit }
                in reads -> store[reads.indexOf(m.name)] ?: emptyList<Any>()
                else -> error("Không giả lập ${m.name}")
            }
        } as UserDao
    }

    @Test fun `Sao luu roi khoi phuc giu nguyen du lieu`() = runBlocking {
        val backup = Backup(fakeDao())
        val source = vectors.getJSONObject("backup")
        assertEquals(source.getJSONArray("cards").length(), backup.import(source.toString()))
        val out = JSONObject(backup.export())
        for (k in listOf("cards", "logs", "custom", "lessons", "flags")) {
            assertEquals(k, plain(source.getJSONArray(k)), plain(out.getJSONArray(k)))
        }
    }

    @Test fun `File la thi bao loi, khong ghi de`() {
        val dao = fakeDao()
        assertThrows(Exception::class.java) { runBlocking { Backup(dao).import("""{"app":"khac"}""") } }
        assertThrows(Exception::class.java) { runBlocking { Backup(dao).import("""{"app":"hoctiengtrung"}""") } }
        assertTrue(runBlocking { dao.allCards() }.isEmpty())
    }
}
