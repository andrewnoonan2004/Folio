package com.droid.folio.data

import android.content.ContentValues
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Abstraction for library, progress, bookmark, and JSON backup persistence.
 */
interface LibraryRepository {
    val books: Flow<List<BookRecord>>
    val progressByBook: Flow<Map<String, ReadingProgress>>
    val bookmarks: Flow<List<BookmarkRecord>>

    suspend fun getBook(bookId: String): BookRecord?
    suspend fun upsertBook(book: BookRecord)
    suspend fun touchLastOpened(bookId: String, timestampMs: Long)
    suspend fun deleteBook(bookId: String)
    suspend fun saveProgress(progress: ReadingProgress)
    suspend fun addBookmark(
        bookId: String,
        chapterIndex: Int,
        blockIndex: Int,
        chapterTitle: String,
        excerpt: String,
        note: String = "",
    ): BookmarkRecord
    suspend fun deleteBookmark(bookmarkId: String)
    suspend fun exportLibraryJson(): String
    suspend fun importLibraryJson(json: String): Int
}

/**
 * SQLite-backed implementation of [LibraryRepository].
 */
class SqliteLibraryRepository(
    private val dbHelper: FolioDatabaseHelper,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : LibraryRepository {

    private val booksState = MutableStateFlow<List<BookRecord>>(emptyList())
    private val progressState = MutableStateFlow<Map<String, ReadingProgress>>(emptyMap())
    private val bookmarksState = MutableStateFlow<List<BookmarkRecord>>(emptyList())

    override val books: Flow<List<BookRecord>> = booksState.asStateFlow()
    override val progressByBook: Flow<Map<String, ReadingProgress>> = progressState.asStateFlow()
    override val bookmarks: Flow<List<BookmarkRecord>> = bookmarksState.asStateFlow()

    init {
        refreshSync()
    }

    override suspend fun getBook(bookId: String): BookRecord? = withContext(ioDispatcher) {
        booksState.value.firstOrNull { it.id == bookId } ?: queryBook(bookId)
    }

    override suspend fun upsertBook(book: BookRecord) {
        withContext(ioDispatcher) {
            val db = dbHelper.writableDatabase
            val values = ContentValues().apply {
                put("id", book.id)
                put("title", book.title)
                put("author", book.author)
                put("language", book.language)
                put("description", book.description)
                put("file_path", book.filePath)
                put("cover_path", book.coverPath)
                put("chapter_count", book.chapterCount)
                put("added_at_ms", book.addedAtMs)
                if (book.lastOpenedAtMs != null) {
                    put("last_opened_at_ms", book.lastOpenedAtMs)
                } else {
                    putNull("last_opened_at_ms")
                }
            }
            db.insertWithOnConflict("books", null, values, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
            refreshSync()
        }
    }

    override suspend fun touchLastOpened(bookId: String, timestampMs: Long) {
        withContext(ioDispatcher) {
            val db = dbHelper.writableDatabase
            val values = ContentValues().apply {
                put("last_opened_at_ms", timestampMs)
            }
            db.update("books", values, "id = ?", arrayOf(bookId))
            refreshSync()
        }
    }

    override suspend fun deleteBook(bookId: String) {
        withContext(ioDispatcher) {
            val existing = queryBook(bookId)
            val db = dbHelper.writableDatabase
            db.delete("books", "id = ?", arrayOf(bookId))
            existing?.let { record ->
                runCatching { File(record.filePath).delete() }
                record.coverPath?.let { cover -> runCatching { File(cover).delete() } }
            }
            refreshSync()
        }
    }

    override suspend fun saveProgress(progress: ReadingProgress) {
        withContext(ioDispatcher) {
            val db = dbHelper.writableDatabase
            val values = ContentValues().apply {
                put("book_id", progress.bookId)
                put("chapter_index", progress.chapterIndex)
                put("block_index", progress.blockIndex)
                put("page_index", progress.pageIndex)
                put("progress_fraction", progress.progressFraction)
                put("updated_at_ms", progress.updatedAtMs)
            }
            db.insertWithOnConflict(
                "reading_progress",
                null,
                values,
                android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
            )
            refreshSync()
        }
    }

    override suspend fun addBookmark(
        bookId: String,
        chapterIndex: Int,
        blockIndex: Int,
        chapterTitle: String,
        excerpt: String,
        note: String,
    ): BookmarkRecord = withContext(ioDispatcher) {
        val record = BookmarkRecord(
            id = UUID.randomUUID().toString(),
            bookId = bookId,
            chapterIndex = chapterIndex,
            blockIndex = blockIndex,
            chapterTitle = chapterTitle,
            excerpt = excerpt.take(240),
            note = note,
            createdAtMs = System.currentTimeMillis(),
        )
        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put("id", record.id)
            put("book_id", record.bookId)
            put("chapter_index", record.chapterIndex)
            put("block_index", record.blockIndex)
            put("chapter_title", record.chapterTitle)
            put("excerpt", record.excerpt)
            put("note", record.note)
            put("created_at_ms", record.createdAtMs)
        }
        db.insertWithOnConflict("bookmarks", null, values, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        refreshSync()
        record
    }

    override suspend fun deleteBookmark(bookmarkId: String) {
        withContext(ioDispatcher) {
            dbHelper.writableDatabase.delete("bookmarks", "id = ?", arrayOf(bookmarkId))
            refreshSync()
        }
    }

    override suspend fun exportLibraryJson(): String = withContext(ioDispatcher) {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAtMs", System.currentTimeMillis())

        val progressArr = JSONArray()
        progressState.value.values.forEach { p ->
            progressArr.put(
                JSONObject().apply {
                    put("bookId", p.bookId)
                    put("chapterIndex", p.chapterIndex)
                    put("blockIndex", p.blockIndex)
                    put("pageIndex", p.pageIndex)
                    put("progressFraction", p.progressFraction.toDouble())
                    put("updatedAtMs", p.updatedAtMs)
                },
            )
        }
        root.put("progress", progressArr)

        val bookmarkArr = JSONArray()
        bookmarksState.value.forEach { b ->
            bookmarkArr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("bookId", b.bookId)
                    put("chapterIndex", b.chapterIndex)
                    put("blockIndex", b.blockIndex)
                    put("chapterTitle", b.chapterTitle)
                    put("excerpt", b.excerpt)
                    put("note", b.note)
                    put("createdAtMs", b.createdAtMs)
                },
            )
        }
        root.put("bookmarks", bookmarkArr)
        root.toString(2)
    }

    override suspend fun importLibraryJson(json: String): Int = withContext(ioDispatcher) {
        val root = JSONObject(json)
        val existingBookIds = booksState.value.map { it.id }.toSet()
        var importedCount = 0

        val progressArr = root.optJSONArray("progress") ?: JSONArray()
        for (i in 0 until progressArr.length()) {
            val obj = progressArr.getJSONObject(i)
            val bookId = obj.getString("bookId")
            if (bookId in existingBookIds) {
                saveProgress(
                    ReadingProgress(
                        bookId = bookId,
                        chapterIndex = obj.optInt("chapterIndex", 0),
                        blockIndex = obj.optInt("blockIndex", 0),
                        pageIndex = obj.optInt("pageIndex", 0),
                        progressFraction = obj.optDouble("progressFraction", 0.0).toFloat(),
                        updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis()),
                    ),
                )
                importedCount++
            }
        }

        val bookmarkArr = root.optJSONArray("bookmarks") ?: JSONArray()
        for (i in 0 until bookmarkArr.length()) {
            val obj = bookmarkArr.getJSONObject(i)
            val bookId = obj.getString("bookId")
            if (bookId in existingBookIds) {
                val db = dbHelper.writableDatabase
                val values = ContentValues().apply {
                    put("id", obj.optString("id", UUID.randomUUID().toString()))
                    put("book_id", bookId)
                    put("chapter_index", obj.optInt("chapterIndex", 0))
                    put("block_index", obj.optInt("blockIndex", 0))
                    put("chapter_title", obj.optString("chapterTitle", ""))
                    put("excerpt", obj.optString("excerpt", ""))
                    put("note", obj.optString("note", ""))
                    put("created_at_ms", obj.optLong("createdAtMs", System.currentTimeMillis()))
                }
                db.insertWithOnConflict("bookmarks", null, values, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                importedCount++
            }
        }
        refreshSync()
        importedCount
    }

    fun bookmarksForBook(bookId: String): Flow<List<BookmarkRecord>> =
        bookmarks.map { list -> list.filter { it.bookId == bookId } }

    private fun refreshSync() {
        val db = dbHelper.readableDatabase
        val books = mutableListOf<BookRecord>()
        db.rawQuery(
            "SELECT id, title, author, language, description, file_path, cover_path, chapter_count, added_at_ms, last_opened_at_ms FROM books ORDER BY COALESCE(last_opened_at_ms, added_at_ms) DESC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                books.add(
                    BookRecord(
                        id = c.getString(0),
                        title = c.getString(1),
                        author = c.getString(2),
                        language = c.getString(3),
                        description = c.getString(4),
                        filePath = c.getString(5),
                        coverPath = if (c.isNull(6)) null else c.getString(6),
                        chapterCount = c.getInt(7),
                        addedAtMs = c.getLong(8),
                        lastOpenedAtMs = if (c.isNull(9)) null else c.getLong(9),
                    ),
                )
            }
        }
        booksState.value = books

        val progress = linkedMapOf<String, ReadingProgress>()
        db.rawQuery(
            "SELECT book_id, chapter_index, block_index, page_index, progress_fraction, updated_at_ms FROM reading_progress",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val p = ReadingProgress(
                    bookId = c.getString(0),
                    chapterIndex = c.getInt(1),
                    blockIndex = c.getInt(2),
                    pageIndex = c.getInt(3),
                    progressFraction = c.getFloat(4),
                    updatedAtMs = c.getLong(5),
                )
                progress[p.bookId] = p
            }
        }
        progressState.value = progress

        val bookmarkList = mutableListOf<BookmarkRecord>()
        db.rawQuery(
            "SELECT id, book_id, chapter_index, block_index, chapter_title, excerpt, note, created_at_ms FROM bookmarks ORDER BY created_at_ms DESC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                bookmarkList.add(
                    BookmarkRecord(
                        id = c.getString(0),
                        bookId = c.getString(1),
                        chapterIndex = c.getInt(2),
                        blockIndex = c.getInt(3),
                        chapterTitle = c.getString(4),
                        excerpt = c.getString(5),
                        note = c.getString(6),
                        createdAtMs = c.getLong(7),
                    ),
                )
            }
        }
        bookmarksState.value = bookmarkList
    }

    private fun queryBook(bookId: String): BookRecord? {
        val db = dbHelper.readableDatabase
        db.rawQuery(
            "SELECT id, title, author, language, description, file_path, cover_path, chapter_count, added_at_ms, last_opened_at_ms FROM books WHERE id = ?",
            arrayOf(bookId),
        ).use { c ->
            if (!c.moveToFirst()) return null
            return BookRecord(
                id = c.getString(0),
                title = c.getString(1),
                author = c.getString(2),
                language = c.getString(3),
                description = c.getString(4),
                filePath = c.getString(5),
                coverPath = if (c.isNull(6)) null else c.getString(6),
                chapterCount = c.getInt(7),
                addedAtMs = c.getLong(8),
                lastOpenedAtMs = if (c.isNull(9)) null else c.getLong(9),
            )
        }
    }
}
