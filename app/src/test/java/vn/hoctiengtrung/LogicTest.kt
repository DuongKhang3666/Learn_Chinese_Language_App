package vn.hoctiengtrung

import vn.hoctiengtrung.ui.components.clozeFills
import vn.hoctiengtrung.ui.components.dropAt
import vn.hoctiengtrung.ui.components.flow
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hoctiengtrung.data.ToneChunk
import vn.hoctiengtrung.data.ToneMark
import vn.hoctiengtrung.data.Turn
import vn.hoctiengtrung.data.clipState
import vn.hoctiengtrung.data.markTone
import vn.hoctiengtrung.data.toneChunks
import vn.hoctiengtrung.data.turnsOf
import vn.hoctiengtrung.ui.practice.BestMatch
import vn.hoctiengtrung.ui.practice.bestMatch
import vn.hoctiengtrung.ui.practice.sentencePinyin
import vn.hoctiengtrung.data.addRange
import vn.hoctiengtrung.data.contour
import vn.hoctiengtrung.data.guessTones
import vn.hoctiengtrung.data.judge
import vn.hoctiengtrung.data.parseToneModel
import vn.hoctiengtrung.data.rangeOf
import vn.hoctiengtrung.data.spokenTones
import vn.hoctiengtrung.data.toneGroupName
import vn.hoctiengtrung.data.toneItem
import vn.hoctiengtrung.data.toneScore
import vn.hoctiengtrung.data.toneShape
import vn.hoctiengtrung.data.track
import vn.hoctiengtrung.data.GuideBlock
import vn.hoctiengtrung.data.MAX_WORD_SETS
import vn.hoctiengtrung.data.SetBy
import vn.hoctiengtrung.data.content.GrammarEntity
import vn.hoctiengtrung.data.content.LessonInfo
import vn.hoctiengtrung.data.grammarSentences
import vn.hoctiengtrung.data.nearWords
import vn.hoctiengtrung.data.topicFamily
import vn.hoctiengtrung.data.splitRound
import vn.hoctiengtrung.data.evenRanges
import vn.hoctiengtrung.data.parseGuide
import vn.hoctiengtrung.data.content.SentenceRef
import vn.hoctiengtrung.data.groupRefs
import vn.hoctiengtrung.data.orderRefs
import vn.hoctiengtrung.data.setByOptions
import vn.hoctiengtrung.data.setFlagKey
import vn.hoctiengtrung.data.splitSets
import vn.hoctiengtrung.data.Backup
import vn.hoctiengtrung.data.isPunct
import vn.hoctiengtrung.data.sameSound
import vn.hoctiengtrung.data.speakScore
import vn.hoctiengtrung.data.speakTimes
import vn.hoctiengtrung.ui.practice.matchScore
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
        assertEquals(5, v.toSet().size)
        assertFalse("nǐ hǎo" in v || "ní hǎo" in v)
        assertTrue(toneVariants("yī bàn", "一半").none { 'í' in it || 'ì' in it })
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

    @Test fun `Cham cau nghe chep va thi noi`() {
        val x = vectors.getJSONObject("speak")
        val py = x.getJSONObject("py").let { o -> o.keys().asSequence().associate { it[0] to o.getString(it) } }
        x.getJSONArray("match").objects().forEach { c ->
            val got = matchScore(sameSound(c.getString("zh")), sameSound(c.getString("got")), py, c.getBoolean("byPinyin"))
            assertEquals(c.getString("got"), c.getJSONArray("flags").let { a -> (0 until a.length()).map { a.getInt(it) } } to c.getInt("score"), got)
        }
        x.getJSONArray("punct").arrays().forEach { assertEquals(it.getString(0), it.getBoolean(1), isPunct(it.getString(0))) }
        x.getJSONArray("times").arrays().forEach { assertEquals(it.getInt(2) to it.getInt(3), speakTimes(it.getInt(0), it.getString(1))) }
        x.getJSONArray("scores").objects().forEach { c ->
            val grades = c.getJSONArray("grades").let { a -> (0 until a.length()).map { a.getInt(it) } }
            assertEquals(c.getInt("score"), speakScore(c.getInt("level"), c.getJSONArray("kinds").strings(), grades))
        }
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

    @Test fun `chia cau thanh bai theo cap giong ban web`() {
        val v = vectors.getJSONObject("sets")
        val refs = v.getJSONArray("refs").arrays().mapIndexed { i, r -> SentenceRef(i + 1, r.getInt(0), r.getInt(1), r.getString(2), r.getInt(3), r.getString(4)) }
        fun JSONArray.ints() = (0 until length()).map { getInt(it) }
        val ordered = orderRefs(refs)
        assertEquals(v.getJSONArray("ordered").ints(), ordered.map { it.id })
        assertEquals(
            v.getJSONArray("groups").objects().map { Triple(it.getString("by"), it.getString("key"), it.getJSONArray("ids").ints()) },
            listOf(SetBy.T, SetBy.C, SetBy.U).flatMap { groupRefs(ordered, it) }.map { Triple(it.by.name, it.key, it.ids) },
        )
        assertEquals(v.getJSONArray("few").strings(), groupRefs(ordered.take(14), SetBy.T).map { it.key })
        assertEquals(v.getJSONArray("options").strings(), setByOptions(refs).map { it.name })
        assertEquals(v.getJSONArray("many").strings(), setByOptions(refs.mapIndexed { i, r -> r.copy(unitNo = i) }).map { it.name })
        v.getJSONArray("sizes").arrays().forEach { s -> assertEquals(s.getJSONArray(1).ints(), splitSets((0 until s.getInt(0)).toList()).map { it.size }) }
        assertEquals(v.getString("key"), setFlagKey("lc", 3, SetBy.T, "12", 4))
        v.getJSONArray("words").arrays().forEach { s -> assertEquals(s.getJSONArray(1).ints(), splitSets((0 until s.getInt(0)).toList(), MAX_WORD_SETS).map { it.size }) }
        v.getJSONArray("near").arrays().forEach { n -> assertEquals(n.getJSONArray(1).strings(), nearWords(n.getString(0))) }
        val g = v.getJSONObject("grammar")
        val grammar = g.getJSONArray("in").arrays().map { GrammarEntity(it.getInt(0), it.getInt(1), it.getInt(2), 1, "", it.getString(3), "", it.getString(4)) }
        val lessons = g.getJSONArray("lessons").arrays().map { LessonInfo(it.getInt(0), it.getInt(1), it.getInt(2), "", "", 0) }
        assertEquals(
            g.getJSONArray("out").arrays().map { a -> (0 until a.length()).map { a.get(it).toString() } },
            grammarSentences(grammar, lessons).map { listOf("${it.ref.id}", "${it.ref.wordId}", "${it.ref.unitNo}", it.ref.zh, it.row.seg, it.row.word, it.row.translation, it.keys.joinToString(",")) },
        )
    }

    @Test fun `o ghep tu - xep hang va cho tha`() {
        val w = listOf(40f, 60f, 50f, 40f)
        assertEquals(listOf(0f to 0f, 48f to 0f, 0f to 50f, 58f to 50f), flow(w, 110f, 8f, 50f, false).at.map { it.x to it.y })
        assertEquals(listOf(1f to 0f, 49f to 0f, 6f to 50f, 64f to 50f), flow(w, 110f, 8f, 50f, true).at.map { it.x to it.y })
        assertEquals(0, flow(emptyList(), 110f, 8f, 50f, true).rows)
        // trước chữ đầu, giữa hai chữ, cuối hàng 1, đầu hàng 2, sau chữ cuối, dưới cùng, phía trên khung
        val at = listOf(5f to 10f, 45f to 10f, 109f to 10f, 5f to 60f, 109f to 60f, 5f to 300f, 5f to -20f)
        assertEquals(listOf(0, 1, 2, 2, 4, 4, 0), at.map { (x, y) -> dropAt(w, 110f, 8f, 50f, x, y) })
        assertEquals(0, dropAt(emptyList(), 110f, 8f, 50f, 5f, 5f))
    }

    @Test fun `cau co cho trong - tim tu o cho trong`() {
        assertEquals(listOf("更"), clozeFills("弟弟比他＿＿高。", "弟弟比他更高。"))
        assertEquals(listOf("虽然", "但是"), clozeFills("＿＿很累，＿＿很高兴。", "虽然很累，但是很高兴。"))
        assertEquals(listOf("吗"), clozeFills("你好(A)＿＿？", "你好(A)吗？"))
        assertEquals(null, clozeFills("他＿＿高。", "弟弟比他更高。"))
    }

    @Test fun `huong dan su dung - nut nao cung mo duoc man co that`() {
        val guide = parseGuide(java.io.File("src/main/assets/guide.json").readText())
        assertEquals(listOf("start", "review", "pinyin", "practice", "tips", "backup", "sound"), guide.map { it.id })
        val nav = java.io.File("src/main/java/vn/hoctiengtrung/ui/AppNav.kt").readText()
        val routes = Regex("const val \\w+ = \"([^\"]+)\"").findAll(nav).map { it.groupValues[1] }.toSet()
        val links = guide.flatMap { it.blocks }.filterIsInstance<GuideBlock.Links>().flatMap { it.items }.map { it[2] }
        assertTrue(links.size > 15)
        assertEquals(emptyList<String>(), links.filter { (if (it == "writing/") "writing/{text}" else if (it.startsWith("settings/")) "settings/{part}" else it) !in routes })
        // Đường dẫn vào thẳng một phần của Cài đặt: phần đó phải có thật.
        val settings = java.io.File("src/main/java/vn/hoctiengtrung/ui/settings/SettingsScreen.kt").readText()
        assertEquals(emptyList<String>(), links.filter { it.startsWith("settings/") && "Part(folds, \"${it.removePrefix("settings/")}\"" !in settings })
    }

    @Test
    fun `gom danh sach theo chu de, vong, doan deu nhau`() {
        val families = listOf("Con người, cảm xúc", "Đời sống hằng ngày", "Học tập, công việc", "Văn hoá, xã hội", "Giao tiếp, hành động", "Mô tả, nối ý")
        assertEquals(families.flatMap { listOf(it, it) }, listOf(1, 4, 5, 9, 10, 13, 14, 18, 19, 22, 23, 28).map(::topicFamily))
        assertEquals("Vòng 2" to "Đời sống hằng ngày", splitRound("Vòng 2 · Đời sống hằng ngày"))
        assertEquals(null, splitRound("Chào hỏi, làm quen"))
        assertEquals(listOf(0..8, 9..18, 19..27, 28..37), evenRanges(38, 10))
        assertEquals(listOf(0..6), evenRanges(7, 10))
    }

    /** Tiếng thử có cao độ biết trước. Bản web: test/tone-synth.mjs */
    private fun synth(syllables: List<Pair<List<Double>, Int>>, gap: Int): FloatArray {
        val x = FloatArray((syllables.sumOf { it.second } + gap * (syllables.size - 1) + 40) * 160)
        var at = 20 * 160
        for ((pts, frames) in syllables) {
            val n = frames * 160
            var phase = 0.0
            for (i in 0 until n) {
                val p = i / (n - 1.0) * 4
                val k = minOf(3, p.toInt())
                phase += 2 * Math.PI * 55 * Math.pow(2.0, (pts[k] + (pts[k + 1] - pts[k]) * (p - k)) / 12) / 16000
                val env = minOf(1.0, i / 800.0, (n - i) / 800.0)
                x[at + i] = ((1..5).sumOf { Math.sin(phase * it) / it } * env * 0.3).toFloat()
            }
            at += n + gap * 160
        }
        return x
    }

    @Test fun `cham thanh dieu giong ban web`() {
        val v = vectors.getJSONObject("pitch")
        val model = parseToneModel(java.io.File("src/main/assets/tones.json").readText())
        fun nums(a: JSONArray) = List(a.length()) { a.getDouble(it) }
        fun near(a: List<Double>, b: List<Double>, e: Double = 0.002) { assertEquals(a.size, b.size); a.zip(b).forEach { (x, y) -> assertEquals(x, y, e) } }
        var hist = emptyList<Double>()
        v.getJSONArray("words").objects().forEach { w ->
            val syl = w.getJSONArray("syl").arrays().map { nums(it.getJSONArray(0)) to it.getInt(1) }
            val tones = nums(w.getJSONArray("tones")).map { it.toInt() }
            val t = track(synth(syl, w.getInt("gap")))
            near(nums(w.getJSONArray("st")), t.st.toList())
            hist = addRange(hist, t)
            val range = rangeOf(hist)
            near(nums(w.getJSONArray("range")), range.toList())
            val c = contour(t, range)!!
            assertEquals(w.getInt("len"), c.x.size)
            val g = guessTones(c, syl.size, tones.getOrNull(1) == 5, model)!!
            assertEquals(w.getJSONArray("spans").arrays().map { it.getInt(0) to it.getInt(1) }, g.map { it.from to it.to })
            val marks = spokenTones(tones).filter { it < 5 }.mapIndexed { i, k -> judge(g[i], k) }
            assertEquals(w.getJSONArray("marks").objects().map { ToneMark(it.getInt("want"), it.getInt("heard"), it.getInt("state")) }, marks)
            assertEquals(w.getInt("points"), toneScore(marks))
        }
        assertEquals(null, contour(track(FloatArray(16000)), 24.0 to 5.0))
        v.getJSONArray("items").arrays().forEach { r -> assertEquals(r.optJSONArray(2)?.let { nums(it).map(Double::toInt) }, toneItem(r.getString(0), r.getString(1))) }
        v.getJSONArray("names").arrays().forEach { assertEquals(it.getString(1), toneGroupName(it.getString(0))) }
        near(v.getJSONArray("shape").arrays().flatMap(::nums), toneShape(model, listOf(3, 1)).flatten(), 1e-9)
        v.getJSONArray("clips").arrays().forEach { assertEquals(it.getString(2), clipState(nums(it.getJSONArray(0)), it.getDouble(1)).name.lowercase()) }
        v.getJSONArray("marked").arrays().forEach { assertEquals(it.getString(1), markTone(it.getString(0))) }
        v.getJSONArray("chunks").arrays().forEach { r ->
            val want = r.getJSONArray(2).objects().map { ToneChunk(it.getString("zh"), it.getString("pinyin"), nums(it.getJSONArray("tones")).map(Double::toInt), it.getInt("at")) }
            assertEquals(want, toneChunks(r.getString(0), r.getJSONArray(1).strings()))
        }
    }

    /** Lệch số phiên bản thì Room xoá sạch các bảng nội dung khi mở app. */
    @Test fun `content db dung phien ban`() {
        val v = java.io.RandomAccessFile("src/main/assets/content.db", "r").use { it.seek(60); it.readInt() }
        assertEquals(vn.hoctiengtrung.data.content.ContentDatabase.VERSION, v)
    }

    @Test fun `dong vai chia luot va chon phuong an giong ban web`() {
        val v = vectors.getJSONObject("talk")
        v.getJSONArray("turns").arrays().forEach { r ->
            val lines = r.getJSONArray(0).strings().mapIndexed { i, w -> Turn(w, "$i", "", "") }
            val want = r.getJSONArray(1).arrays().map { t -> t.getJSONArray(0).let { a -> List(a.length()) { a.getInt(it) } } to t.getInt(1) }
            assertEquals(want, turnsOf(lines).map { t -> t.a.map { it.zh.toInt() } to (t.b?.zh?.toInt() ?: -1) })
        }
        v.getJSONArray("read").arrays().forEach { r ->
            val rd = r.getJSONObject(2).let { o -> o.keys().asSequence().associate { it[0] to o.getJSONArray(it).strings() } }
            assertEquals(r.getJSONArray(3).strings(), sentencePinyin(r.getString(0), r.getString(1), rd))
        }
        v.getJSONArray("best").arrays().forEach { r ->
            val rd = r.getJSONObject(3).let { o -> o.keys().asSequence().associate { it[0] to o.getJSONArray(it).strings() } }
            val w = r.getJSONObject(4)
            val flags = w.getJSONArray("flags").let { f -> List(f.length()) { f.getInt(it) } }
            assertEquals(BestMatch(w.getString("text"), flags, w.getInt("score")), bestMatch(r.getString(0), r.getString(1), r.getJSONArray(2).strings(), rd))
        }
    }
}
