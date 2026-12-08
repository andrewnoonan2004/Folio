package com.droid.folio.data

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class)
class SqliteLibraryRepositoryTest {

    private lateinit var context: Context
    private lateinit var dbHelper: FolioDatabaseHelper
    private lateinit var repository: SqliteLibraryRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbHelper = FolioDatabaseHelper(context, "test_folio_${System.nanoTime()}.db")
        repository = SqliteLibraryRepository(dbHelper)
    }

    @After
    fun tearDown() {
        dbHelper.close()
    }

    @Test
    fun booksProgressAndBookmarks_persistAndRoundTripBackupJson() = runTest {
        val book = BookRecord(
            id = "book-1",
            title = "On Paper and Type",
            author = "Clara Vance",
            language = "en",
            description = "Notes on typography",
            filePath = "/tmp/book1.epub",
            coverPath = null,
            chapterCount = 3,
            addedAtMs = 1000L,
            lastOpenedAtMs = null,
        )
        repository.upsertBook(book)
        assertEquals(1, repository.books.first().size)

        repository.saveProgress(
            ReadingProgress(
                bookId = "book-1",
                chapterIndex = 2,
                blockIndex = 4,
                pageIndex = 1,
                progressFraction = 0.72f,
                updatedAtMs = 2000L,
            ),
        )
        val bookmark = repository.addBookmark(
            bookId = "book-1",
            chapterIndex = 2,
            blockIndex = 4,
            chapterTitle = "Chapter 3",
            excerpt = "Good typography is a pane of glass.",
        )

        assertEquals(0.72f, repository.progressByBook.first()["book-1"]!!.progressFraction, 0.01f)
        assertEquals(1, repository.bookmarks.first().size)

        val backupJson = repository.exportLibraryJson()
        repository.deleteBookmark(bookmark.id)
        assertEquals(0, repository.bookmarks.first().size)

        val imported = repository.importLibraryJson(backupJson)
        assertEquals(2, imported)
        assertEquals(1, repository.bookmarks.first().size)

        repository.deleteBook("book-1")
        assertNull(repository.getBook("book-1"))
        assertNotNull(repository.bookmarks.first())
        assertEquals(0, repository.bookmarks.first().size)
    }
}
