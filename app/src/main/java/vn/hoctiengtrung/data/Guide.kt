package vn.hoctiengtrung.data

import org.json.JSONArray

// Hướng dẫn sử dụng: nội dung dùng chung một file với web (assets/guide.json). Bản web: data/guide.ts

sealed interface GuideBlock {
    class Text(val text: String) : GuideBlock
    class Steps(val items: List<String>) : GuideBlock
    /** (tên, giải thích) */
    class Terms(val items: List<List<String>>) : GuideBlock
    /** (chữ, pinyin, tên thanh, giải thích) */
    class Tones(val items: List<List<String>>) : GuideBlock
    /** (tên, phụ đề, route) */
    class Links(val items: List<List<String>>) : GuideBlock
}

class GuideSection(val id: String, val title: String, val sub: String, val blocks: List<GuideBlock>)

/** Đường dẫn trong file viết theo web ("/grammar-practice"); route của Android không có gạch chéo đầu và gạch nối. */
fun guideRoute(webPath: String) = webPath.removePrefix("/").replace("-", "")

fun parseGuide(json: String): List<GuideSection> {
    fun rows(a: JSONArray) = List(a.length()) { i -> a.getJSONArray(i).let { r -> List(r.length()) { r.getString(it) } } }
    val all = JSONArray(json)
    return List(all.length()) { i ->
        val s = all.getJSONObject(i)
        val blocks = s.getJSONArray("blocks")
        GuideSection(
            s.getString("id"), s.getString("title"), s.getString("sub"),
            List(blocks.length()) { blocks.getJSONObject(it) }.filter { it.optString("only") != "web" }.map { b ->
                when {
                    b.has("steps") -> GuideBlock.Steps(b.getJSONArray("steps").let { a -> List(a.length()) { a.getString(it) } })
                    b.has("list") -> GuideBlock.Terms(rows(b.getJSONArray("list")))
                    b.has("tones") -> GuideBlock.Tones(rows(b.getJSONArray("tones")))
                    b.has("go") -> GuideBlock.Links(rows(b.getJSONArray("go")).map { (title, sub, to) -> listOf(title, sub, guideRoute(to)) })
                    else -> GuideBlock.Text(b.getString("p"))
                }
            },
        )
    }
}
