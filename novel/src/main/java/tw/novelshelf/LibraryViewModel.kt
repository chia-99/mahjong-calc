package tw.novelshelf

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tw.novelshelf.core.Book
import tw.novelshelf.core.Chapter
import tw.novelshelf.core.Encoding
import tw.novelshelf.core.Store
import tw.novelshelf.core.TextImport
import tw.novelshelf.core.newId
import java.util.concurrent.Executors

sealed interface Screen {
    data object Shelf : Screen
    data class Detail(val bookId: String) : Screen
    data class Reader(val bookId: String, val chapter: Int) : Screen
    data class Editor(val bookId: String, val chapterId: String?) : Screen
}

class PendingFile(val name: String, val bytes: ByteArray)

enum class ImportMode { EachNew, MergeNew, Append }

data class ImportOptions(
    val mode: ImportMode,
    val encoding: Encoding = Encoding.Auto,
    val autoSplit: Boolean = true,
    val title: String = "",
    val author: String = "",
    val targetId: String? = null,
)

enum class ReaderTheme(val label: String, val bg: Long, val fg: Long) {
    Paper("白紙", 0xFFFFFFFF, 0xFF222222),
    Sepia("米黃", 0xFFF5ECD7, 0xFF3E2F1C),
    Green("護眼", 0xFFCDE6CF, 0xFF1F3522),
    Night("夜間", 0xFF141414, 0xFFA9A9A9),
}

class LibraryViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app.filesDir)
    private val io = Executors.newSingleThreadExecutor()
    private val prefs = app.getSharedPreferences("reader", Context.MODE_PRIVATE)

    var books by mutableStateOf(store.load())
        private set

    fun book(id: String): Book? = books.firstOrNull { it.id == id }

    // ---------- 頁面切換 ----------
    val stack = mutableStateListOf<Screen>(Screen.Shelf)
    val screen get() = stack.last()
    fun go(s: Screen) { stack += s }
    fun replace(s: Screen) { stack[stack.lastIndex] = s }
    fun back(): Boolean = if (stack.size > 1) { stack.removeAt(stack.lastIndex); true } else false

    var message by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)
        private set

    /** 剛讀完、要顯示恭喜畫面的書 */
    var celebrate by mutableStateOf<String?>(null)

    // ---------- 閱讀設定 ----------
    var fontSize by mutableStateOf(prefs.getInt("fontSize", 19))
        private set
    var lineSpacing by mutableStateOf(prefs.getFloat("lineSpacing", 1.8f))
        private set
    var theme by mutableStateOf(ReaderTheme.entries.getOrElse(prefs.getInt("theme", 1)) { ReaderTheme.Sepia })
        private set

    fun changeFont(delta: Int) {
        fontSize = (fontSize + delta).coerceIn(12, 34); prefs.edit().putInt("fontSize", fontSize).apply()
    }
    fun changeSpacing(delta: Float) {
        lineSpacing = (lineSpacing + delta).coerceIn(1.2f, 2.6f); prefs.edit().putFloat("lineSpacing", lineSpacing).apply()
    }
    fun changeTheme(t: ReaderTheme) { theme = t; prefs.edit().putInt("theme", t.ordinal).apply() }

    // ---------- 存檔 ----------
    private fun commit(list: List<Book>) {
        books = list
        io.execute { store.save(list) }
    }

    private fun update(id: String, f: (Book) -> Book) = commit(books.map { if (it.id == id) f(it) else it })

    fun chapterText(bookId: String, chapterId: String) = store.readChapter(bookId, chapterId)

    // ---------- 書籍 ----------
    private fun colorOf(id: String) = (id.hashCode() and 0x7fffffff) % 8

    fun createBook(title: String, author: String): String {
        val id = newId()
        val b = Book(id, title.trim().ifEmpty { "未命名" }, author.trim(), color = colorOf(id))
        commit(listOf(b) + books)
        return b.id
    }

    fun editBook(id: String, title: String, author: String) =
        update(id) { it.copy(title = title.trim().ifEmpty { it.title }, author = author.trim()) }

    fun deleteBook(id: String) {
        commit(books.filterNot { it.id == id })
        io.execute { store.deleteBook(id) }
        stack.removeAll { it is Screen.Detail && it.bookId == id || it is Screen.Reader && it.bookId == id }
    }

    // ---------- 章節 ----------
    fun saveChapter(bookId: String, chapterId: String?, title: String, text: String) {
        val body = TextImport.normalize(text)
        val id = chapterId ?: newId()
        store.writeChapter(bookId, id, body)
        update(bookId) { b ->
            val t = title.trim().ifEmpty { "第 ${b.chapters.size + 1} 章" }
            if (chapterId == null) b.copy(chapters = b.chapters + Chapter(id, t, body.length), finishedAt = null)
            else b.copy(chapters = b.chapters.map { if (it.id == id) it.copy(title = t, chars = body.length) else it })
        }
    }

    fun deleteChapter(bookId: String, chapterId: String) {
        update(bookId) { b ->
            val idx = b.chapters.indexOfFirst { it.id == chapterId }
            val cur = when { idx < b.curChapter -> b.curChapter - 1; else -> b.curChapter }
            b.copy(chapters = b.chapters.filterNot { it.id == chapterId },
                curChapter = cur.coerceIn(0, maxOf(0, b.chapters.size - 2)),
                curPara = if (idx == b.curChapter) 0 else b.curPara)
        }
        io.execute { store.deleteChapter(bookId, chapterId) }
    }

    fun moveChapter(bookId: String, index: Int, delta: Int) = update(bookId) { b ->
        val to = index + delta
        if (to !in b.chapters.indices) b else {
            val l = b.chapters.toMutableList(); l.add(to, l.removeAt(index))
            val cur = when (b.curChapter) { index -> to; to -> index; else -> b.curChapter }
            b.copy(chapters = l, curChapter = cur)
        }
    }

    fun setChapterRead(bookId: String, index: Int, read: Boolean) = update(bookId) { b ->
        if (b.chapters.getOrNull(index)?.read == read) b
        else b.copy(
            chapters = b.chapters.mapIndexed { i, c -> if (i == index) c.copy(read = read) else c },
            finishedAt = if (read) b.finishedAt else null,
        )
    }

    // ---------- 閱讀進度 ----------
    fun savePosition(bookId: String, chapter: Int, para: Int) {
        val b = book(bookId) ?: return
        if (b.curChapter == chapter && b.curPara == para && b.lastReadAt > 0) return
        update(bookId) { it.copy(curChapter = chapter, curPara = para, lastReadAt = System.currentTimeMillis()) }
    }

    /** 完成閱讀：全部章節標為已讀並記下完成時間 */
    fun finishBook(bookId: String) {
        update(bookId) { b ->
            b.copy(chapters = b.chapters.map { it.copy(read = true) },
                finishedAt = System.currentTimeMillis(),
                lastReadAt = System.currentTimeMillis())
        }
        celebrate = bookId
    }

    fun unfinishBook(bookId: String) = update(bookId) { it.copy(finishedAt = null) }

    /** 重新閱讀：清除已讀紀錄，從第一章開始 */
    fun restartBook(bookId: String) = update(bookId) { b ->
        b.copy(chapters = b.chapters.map { it.copy(read = false) }, finishedAt = null, curChapter = 0, curPara = 0)
    }

    // ---------- 匯入 ----------
    var pending by mutableStateOf<List<PendingFile>?>(null)
    var pendingTarget by mutableStateOf<String?>(null)

    fun loadUris(uris: List<Uri>, target: String? = null) {
        if (uris.isEmpty()) return
        val cr = getApplication<Application>().contentResolver
        busy = true
        viewModelScope.launch {
            val files = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        val name = cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                            if (it.moveToFirst()) it.getString(0) else null
                        } ?: uri.lastPathSegment ?: "未命名.txt"
                        PendingFile(name, cr.openInputStream(uri)!!.use { it.readBytes() })
                    }.getOrNull()
                }
            }
            busy = false
            if (files.isEmpty()) message = "讀取檔案失敗"
            else { pendingTarget = target; pending = files.sortedWith(compareBy(TextImport.naturalOrder) { it.name }) }
        }
    }

    fun loadSharedText(text: String) {
        pendingTarget = null
        pending = listOf(PendingFile("分享的文字.txt", text.toByteArray()))
    }

    fun runImport(files: List<PendingFile>, opt: ImportOptions) {
        pending = null
        busy = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) { buildImport(files, opt) }
            busy = false
            val (newBooks, appended) = result
            var list = newBooks + books
            if (opt.mode == ImportMode.Append && opt.targetId != null) {
                list = list.map { b -> if (b.id == opt.targetId) b.copy(chapters = b.chapters + appended, finishedAt = null) else b }
            }
            commit(list)
            val n = newBooks.sumOf { it.chapters.size } + appended.size
            message = when {
                opt.mode == ImportMode.Append -> "已加入 $n 章"
                newBooks.size == 1 -> "已匯入《${newBooks[0].title}》，共 $n 章"
                else -> "已匯入 ${newBooks.size} 本書，共 $n 章"
            }
            if (newBooks.size == 1 && screen == Screen.Shelf) go(Screen.Detail(newBooks[0].id))
        }
    }

    /** 回傳（新建的書, 要加到現有書的章節） */
    private fun buildImport(files: List<PendingFile>, opt: ImportOptions): Pair<List<Book>, List<Chapter>> {
        fun chaptersOf(bookId: String, f: PendingFile, nameAsTitle: Boolean): List<Chapter> {
            val text = TextImport.decode(f.bytes, opt.encoding)
            val pieces = TextImport.split(text, opt.autoSplit)
            val fileTitle = TextImport.parseFileName(f.name).first
            return pieces.mapIndexed { i, p ->
                val title = p.title ?: when {
                    pieces.size == 1 && nameAsTitle -> fileTitle
                    pieces.size == 1 -> "全文"
                    nameAsTitle -> "$fileTitle（${i + 1}）"
                    else -> "第 ${i + 1} 部分"
                }
                val id = newId()
                store.writeChapter(bookId, id, p.text)
                Chapter(id, title, p.text.length)
            }
        }
        return when (opt.mode) {
            ImportMode.EachNew -> files.map { f ->
                val (t, a) = TextImport.parseFileName(f.name)
                val id = newId()
                val single = files.size == 1
                Book(id, if (single && opt.title.isNotBlank()) opt.title.trim() else t,
                    if (single && opt.author.isNotBlank()) opt.author.trim() else a,
                    chaptersOf(id, f, false), color = colorOf(id))
            } to emptyList()
            ImportMode.MergeNew -> {
                val id = newId()
                val (t, a) = TextImport.parseFileName(files.first().name)
                listOf(Book(id, opt.title.trim().ifEmpty { t }, opt.author.trim().ifEmpty { a },
                    files.flatMap { chaptersOf(id, it, files.size > 1) }, color = colorOf(id))) to emptyList()
            }
            ImportMode.Append -> emptyList<Book>() to files.flatMap { chaptersOf(opt.targetId!!, it, files.size > 1) }
        }
    }

    /** 匯入前預覽：偵測到幾章 */
    fun preview(f: PendingFile, enc: Encoding, autoSplit: Boolean): Pair<Int, String> {
        val text = TextImport.decode(f.bytes, enc)
        val pieces = TextImport.split(text, autoSplit)
        return pieces.size to TextImport.normalize(text.take(400)).take(60).replace('\n', ' ')
    }
}
