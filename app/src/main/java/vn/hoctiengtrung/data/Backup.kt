package vn.hoctiengtrung.data

import org.json.JSONArray
import org.json.JSONObject
import vn.hoctiengtrung.data.user.CardEntity
import vn.hoctiengtrung.data.user.CustomWordEntity
import vn.hoctiengtrung.data.user.FlagEntity
import vn.hoctiengtrung.data.user.LessonProgressEntity
import vn.hoctiengtrung.data.user.ReviewLogEntity
import vn.hoctiengtrung.data.user.UserDao

/** Sao lưu / khôi phục toàn bộ tiến độ học ra một file JSON. */
class Backup(private val dao: UserDao) {

    suspend fun export(): String {
        val root = JSONObject()
        root.put("app", "hoctiengtrung")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("cards", JSONArray().apply {
            dao.allCards().forEach { c ->
                put(JSONObject().apply {
                    put("key", c.key); put("due", c.due); put("stability", c.stability)
                    put("difficulty", c.difficulty); put("reps", c.reps); put("lapses", c.lapses)
                    put("state", c.state); put("step", c.step); put("lastReview", c.lastReview)
                    put("addedAt", c.addedAt); put("suspended", c.suspended)
                })
            }
        })
        root.put("logs", JSONArray().apply {
            dao.allLogs().forEach { l ->
                put(JSONObject().apply {
                    put("cardKey", l.cardKey); put("rating", l.rating); put("reviewedAt", l.reviewedAt)
                    put("day", l.day); put("stateBefore", l.stateBefore); put("scheduledDays", l.scheduledDays)
                })
            }
        })
        root.put("custom", JSONArray().apply {
            dao.allCustom().forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id); put("simplified", w.simplified); put("pinyin", w.pinyin)
                    put("meaning", w.meaning); put("note", w.note); put("createdAt", w.createdAt)
                })
            }
        })
        root.put("lessons", JSONArray().apply {
            dao.allLessonProgress().forEach { p ->
                put(JSONObject().apply {
                    put("level", p.level); put("lesson", p.lesson)
                    put("completedAt", p.completedAt); put("bestScore", p.bestScore)
                })
            }
        })
        root.put("flags", JSONArray().apply {
            dao.allFlags().forEach { f -> put(JSONObject().apply { put("key", f.key); put("value", f.value) }) }
        })
        return root.toString()
    }

    /** Ghi đè toàn bộ tiến độ hiện tại bằng dữ liệu trong [json]. Trả về số thẻ đã khôi phục. */
    suspend fun import(json: String): Int {
        val root = JSONObject(json)
        require(root.optString("app") == "hoctiengtrung") { "File không phải bản sao lưu của app này" }
        val cards = root.getJSONArray("cards").objects().map {
            CardEntity(
                key = it.getString("key"), due = it.getLong("due"), stability = it.getDouble("stability"),
                difficulty = it.getDouble("difficulty"), reps = it.getInt("reps"), lapses = it.getInt("lapses"),
                state = it.getInt("state"), step = it.optInt("step"), lastReview = it.getLong("lastReview"),
                addedAt = it.optLong("addedAt"), suspended = it.optBoolean("suspended"),
            )
        }
        val logs = root.getJSONArray("logs").objects().map {
            ReviewLogEntity(
                cardKey = it.getString("cardKey"), rating = it.getInt("rating"), reviewedAt = it.getLong("reviewedAt"),
                day = it.getString("day"), stateBefore = it.getInt("stateBefore"), scheduledDays = it.getDouble("scheduledDays"),
            )
        }
        val custom = root.getJSONArray("custom").objects().map {
            CustomWordEntity(
                id = it.getLong("id"), simplified = it.getString("simplified"), pinyin = it.getString("pinyin"),
                meaning = it.getString("meaning"), note = it.optString("note"), createdAt = it.getLong("createdAt"),
            )
        }
        val lessons = root.getJSONArray("lessons").objects().map {
            LessonProgressEntity(it.getInt("level"), it.getInt("lesson"), it.getLong("completedAt"), it.getInt("bestScore"))
        }
        val flags = root.optJSONArray("flags")?.objects()?.map { FlagEntity(it.getString("key"), it.getLong("value")) } ?: emptyList()
        dao.replaceAll(cards, logs, custom, lessons, flags)
        return cards.size
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
}
