package tw.novelshelf.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Chapter(
    val id: String,
    val title: String,
    val chars: Int,
    val read: Boolean = false,
)

enum class Status(val label: String) { Unread("未讀"), Reading("閱讀中"), Finished("已完成") }

data class Book(
    val id: String,
    val title: String,
    val author: String = "",
    val chapters: List<Chapter> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    /** 最後閱讀時間，0 = 還沒打開過 */
    val lastReadAt: Long = 0,
    /** 目前讀到第幾章、該章第幾段 */
    val curChapter: Int = 0,
    val curPara: Int = 0,
    /** 完成閱讀的時間，null = 未完成 */
    val finishedAt: Long? = null,
    val color: Int = 0,
) {
    val readCount get() = chapters.count { it.read }
    val totalChars get() = chapters.sumOf { it.chars.toLong() }
    val progress: Float get() = when {
        finishedAt != null -> 1f
        chapters.isEmpty() -> 0f
        else -> readCount.toFloat() / chapters.size
    }
    val status: Status get() = when {
        finishedAt != null -> Status.Finished
        lastReadAt > 0 || readCount > 0 -> Status.Reading
        else -> Status.Unread
    }
    val allRead get() = chapters.isNotEmpty() && chapters.all { it.read }
}

fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(16)

/** 書目存在 library.json，每章內文各存一個 txt 檔：books/<書id>/<章id>.txt */
class Store(root: File) {
    private val index = File(root, "library.json")
    private val dir = File(root, "books")

    fun load(): List<Book> = runCatching { decode(index.readText()) }.getOrDefault(emptyList())

    @Synchronized
    fun save(books: List<Book>) {
        val tmp = File(index.path + ".tmp")
        tmp.writeText(encode(books))
        if (!tmp.renameTo(index)) { index.delete(); tmp.renameTo(index) }
    }

    private fun file(bookId: String, chapterId: String) = File(dir, "$bookId/$chapterId.txt")

    fun readChapter(bookId: String, chapterId: String): String =
        runCatching { file(bookId, chapterId).readText() }.getOrDefault("")

    fun writeChapter(bookId: String, chapterId: String, text: String) {
        file(bookId, chapterId).apply { parentFile?.mkdirs() }.writeText(text)
    }

    fun deleteChapter(bookId: String, chapterId: String) { file(bookId, chapterId).delete() }
    fun deleteBook(bookId: String) { File(dir, bookId).deleteRecursively() }

    companion object {
        fun encode(books: List<Book>): String {
            val arr = JSONArray()
            books.forEach { b ->
                arr.put(JSONObject().apply {
                    put("id", b.id); put("title", b.title); put("author", b.author)
                    put("createdAt", b.createdAt); put("lastReadAt", b.lastReadAt)
                    put("curChapter", b.curChapter); put("curPara", b.curPara)
                    b.finishedAt?.let { put("finishedAt", it) }
                    put("color", b.color)
                    put("chapters", JSONArray().apply {
                        b.chapters.forEach { c ->
                            put(JSONObject().put("id", c.id).put("title", c.title)
                                .put("chars", c.chars).put("read", c.read))
                        }
                    })
                })
            }
            return JSONObject().put("version", 1).put("books", arr).toString()
        }

        fun decode(s: String): List<Book> {
            val arr = JSONObject(s).getJSONArray("books")
            return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val ch = o.getJSONArray("chapters")
                Book(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    author = o.optString("author"),
                    createdAt = o.optLong("createdAt"),
                    lastReadAt = o.optLong("lastReadAt"),
                    curChapter = o.optInt("curChapter"),
                    curPara = o.optInt("curPara"),
                    finishedAt = if (o.has("finishedAt")) o.getLong("finishedAt") else null,
                    color = o.optInt("color"),
                    chapters = (0 until ch.length()).map { j ->
                        val c = ch.getJSONObject(j)
                        Chapter(c.getString("id"), c.getString("title"), c.optInt("chars"), c.optBoolean("read"))
                    },
                )
            }
        }
    }
}
