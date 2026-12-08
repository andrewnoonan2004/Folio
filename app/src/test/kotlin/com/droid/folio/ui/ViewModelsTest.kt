package com.droid.folio.ui

import com.droid.folio.data.BookRecord
import com.droid.folio.data.BookmarkRecord
import com.droid.folio.data.InMemoryPreferencesRepository
import com.droid.folio.data.LibraryRepository
import com.droid.folio.data.LibrarySortOrder
import com.droid.folio.data.ReadingProgress
import com.droid.folio.ui.library.LibraryViewModel
import com.droid.folio.ui.reader.ReaderPanel
import com.droid.folio.ui.reader.ReaderViewModel
import com.droid.folio.ui.theme.PageTheme
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun libraryViewModel_filtersSortsAndMultiSelects() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val repo = FakeLibraryRepository(
            listOf(
                BookRecord("b1", "Zebra Tales", "Alice", "en", "", "/tmp/1.epub", null, 2, 100L, 100L),
                BookRecord("b2", "Alpha Manual", "Bob", "en", "", "/tmp/2.epub", null, 3, 200L, 300L),
                BookRecord("b3", "Middle Notes", "Clara", "en", "", "/tmp/3.epub", null, 4, 150L, 200L),
            ),
        )
        val prefs = InMemoryPreferencesRepository()
        val vm = LibraryViewModel(repo, prefs, TestScope(dispatcher))

        vm.setSortOrder(LibrarySortOrder.TITLE)
        assertEquals(listOf("b2", "b3", "b1"), vm.uiState.value.filteredBooks.map { it.id })

        vm.toggleBookSelection("b2")
        vm.selectRangeTo("b1")
        assertEquals(setOf("b2", "b3", "b1"), vm.uiState.value.selectedBookIds)

        vm.setSearchQuery("Alpha")
        assertEquals(listOf("b2"), vm.uiState.value.filteredBooks.map { it.id })
    }

    @Test
    fun readerViewModel_opensEpubSearchesBookmarksAndChangesPageTheme() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val epubFile = createValidEpub(tempFolder.newFile("reader.epub"))
        val repo = FakeLibraryRepository(
            listOf(
                BookRecord("b1", "Test Reader Book", "Author", "en", "", epubFile.absolutePath, null, 2, 100L, null),
            ),
        )
        val prefs = InMemoryPreferencesRepository()
        val vm = ReaderViewModel(
            repository = repo,
            preferencesRepository = prefs,
            ioDispatcher = dispatcher,
            scope = TestScope(dispatcher),
        )

        vm.openBook("b1")
        assertEquals(2, vm.uiState.value.book?.chapters?.size)

        vm.updateSearchQuery("lighthouse")
        assertEquals(1, vm.uiState.value.searchResults.size)
        assertEquals(1, vm.uiState.value.searchResults.first().chapterIndex)

        vm.goToChapter(1)
        vm.toggleBookmarkAtCurrentPosition()
        assertEquals(1, vm.uiState.value.bookmarks.size)

        vm.setPageTheme(PageTheme.SEPIA)
        assertEquals(PageTheme.SEPIA, vm.uiState.value.settings.pageTheme)

        vm.togglePanel(ReaderPanel.APPEARANCE)
        assertEquals(ReaderPanel.APPEARANCE, vm.uiState.value.activePanel)

        assertTrue(repo.progressByBook.first()["b1"] != null)
    }

    private fun createValidEpub(target: File): File {
        ZipOutputStream(target.outputStream()).use { zos ->
            fun put(name: String, text: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(text.toByteArray())
                zos.closeEntry()
            }
            put("mimetype", "application/epub+zip")
            put(
                "META-INF/container.xml",
                "<container version='1.0' xmlns='urn:oasis:names:tc:opendocument:xmlns:container'><rootfiles><rootfile full-path='OEBPS/content.opf' media-type='application/oebps-package+xml'/></rootfiles></container>",
            )
            put(
                "OEBPS/content.opf",
                """
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id">
                  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                    <dc:title>Test Reader Book</dc:title>
                    <dc:creator>Author</dc:creator>
                  </metadata>
                  <manifest>
                    <item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>
                    <item id="c2" href="c2.xhtml" media-type="application/xhtml+xml"/>
                  </manifest>
                  <spine><itemref idref="c1"/><itemref idref="c2"/></spine>
                </package>
                """.trimIndent(),
            )
            put("OEBPS/c1.xhtml", "<html><body><h1>One</h1><p>Calm harbor mist.</p></body></html>")
            put("OEBPS/c2.xhtml", "<html><body><h1>Two</h1><p>A distant lighthouse beam.</p></body></html>")
        }
        return target
    }

    private class FakeLibraryRepository(initialBooks: List<BookRecord>) : LibraryRepository {
        private val booksFlow = MutableStateFlow(initialBooks)
        private val progressFlow = MutableStateFlow<Map<String, ReadingProgress>>(emptyMap())
        private val bookmarksFlow = MutableStateFlow<List<BookmarkRecord>>(emptyList())

        override val books: Flow<List<BookRecord>> = booksFlow
        override val progressByBook: Flow<Map<String, ReadingProgress>> = progressFlow
        override val bookmarks: Flow<List<BookmarkRecord>> = bookmarksFlow

        override suspend fun getBook(bookId: String): BookRecord? = booksFlow.value.firstOrNull { it.id == bookId }
        override suspend fun upsertBook(book: BookRecord) {
            booksFlow.value = booksFlow.value.filterNot { it.id == book.id } + book
        }
        override suspend fun touchLastOpened(bookId: String, timestampMs: Long) {
            booksFlow.value = booksFlow.value.map { if (it.id == bookId) it.copy(lastOpenedAtMs = timestampMs) else it }
        }
        override suspend fun deleteBook(bookId: String) {
            booksFlow.value = booksFlow.value.filterNot { it.id == bookId }
        }
        override suspend fun saveProgress(progress: ReadingProgress) {
            progressFlow.value = progressFlow.value + (progress.bookId to progress)
        }
        override suspend fun addBookmark(
            bookId: String,
            chapterIndex: Int,
            blockIndex: Int,
            chapterTitle: String,
            excerpt: String,
            note: String,
        ): BookmarkRecord {
            val b = BookmarkRecord(UUID.randomUUID().toString(), bookId, chapterIndex, blockIndex, chapterTitle, excerpt, note, 1L)
            bookmarksFlow.value = bookmarksFlow.value + b
            return b
        }
        override suspend fun deleteBookmark(bookmarkId: String) {
            bookmarksFlow.value = bookmarksFlow.value.filterNot { it.id == bookmarkId }
        }
        override suspend fun exportLibraryJson(): String = "{}"
        override suspend fun importLibraryJson(json: String): Int = 0
    }
}
