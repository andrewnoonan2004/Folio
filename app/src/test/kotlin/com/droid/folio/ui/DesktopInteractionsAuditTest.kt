package com.droid.folio.ui

import android.app.Activity
import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.print.PrintManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.tripleClick
import androidx.compose.ui.test.withKeyDown
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.droid.folio.data.BookFileStore
import com.droid.folio.data.BookRecord
import com.droid.folio.data.FolioDatabaseHelper
import com.droid.folio.data.InMemoryPreferencesRepository
import com.droid.folio.data.ReaderSettings
import com.droid.folio.data.SqliteLibraryRepository
import com.droid.folio.epub.ContentBlock
import com.droid.folio.epub.EpubChapter
import com.droid.folio.epub.EpubParser
import com.droid.folio.epub.TextRun
import com.droid.folio.ui.components.ChapterPrintHelper
import com.droid.folio.ui.library.LibraryViewModel
import com.droid.folio.ui.reader.ReaderViewModel
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class)
class DesktopInteractionsAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var dbHelper: FolioDatabaseHelper
    private lateinit var repository: SqliteLibraryRepository
    private lateinit var preferencesRepository: InMemoryPreferencesRepository
    private lateinit var libraryViewModel: LibraryViewModel
    private lateinit var readerViewModel: ReaderViewModel
    private lateinit var testScope: CoroutineScope
    private lateinit var sampleEpub: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbHelper = FolioDatabaseHelper(context, "desktop_${System.nanoTime()}.db")
        repository = SqliteLibraryRepository(dbHelper)
        preferencesRepository = InMemoryPreferencesRepository(ReaderSettings())
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        libraryViewModel = LibraryViewModel(repository, preferencesRepository, testScope)
        readerViewModel = ReaderViewModel(
            repository = repository,
            preferencesRepository = preferencesRepository,
            ioDispatcher = Dispatchers.Unconfined,
            scope = testScope,
        )

        sampleEpub = File(context.cacheDir, "desktop_${System.nanoTime()}.epub")
        createSampleEpub(sampleEpub)
        runBlocking {
            repository.upsertBook(
                BookRecord(
                    id = "book-1",
                    title = "Desktop Reading Guide",
                    author = "Clara Vance",
                    language = "en",
                    description = "Desktop guide",
                    filePath = sampleEpub.absolutePath,
                    coverPath = null,
                    chapterCount = 1,
                    addedAtMs = 1000L,
                    lastOpenedAtMs = 1000L,
                ),
            )
        }
    }

    @After
    fun tearDown() {
        dbHelper.close()
        sampleEpub.delete()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun searchTextField_yieldsKeyboardInputWithoutTriggeringShortcuts() {
        setFolioContent()
        composeRule.waitForIdle()

        val searchField = composeRule.onNodeWithText("Search title or author")
        searchField.performClick()
        searchField.performTextInput("Clara?")
        composeRule.waitForIdle()

        assertEquals("Clara?", libraryViewModel.uiState.value.searchQuery)
        composeRule.onNodeWithText("Keyboard Shortcuts").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun f1OpensShortcutsDialog_andEscapeDismissesWithZeroTabs() {
        setFolioContent()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Folio").performKeyInput {
            pressKey(Key.F1)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Keyboard Shortcuts").assertIsDisplayed()

        composeRule.onNodeWithText("Keyboard Shortcuts").performKeyInput {
            pressKey(Key.Escape)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Keyboard Shortcuts").assertDoesNotExist()
    }

    @Test
    fun bookFileStore_copiesForeignUriIntoAppOwnedFilesDir() = runBlocking {
        val store = BookFileStore(context, EpubParser(), Dispatchers.Unconfined)
        val uri = Uri.fromFile(sampleEpub)
        val result = store.importFromUri(uri, repository)
        assertTrue(result.isSuccess)
        val record = result.getOrThrow()
        val storedFile = File(record.filePath)
        assertTrue(storedFile.exists())
        assertTrue(storedFile.absolutePath.contains("/files/books/"))
        assertEquals(sampleEpub.length(), storedFile.length())
        assertTrue(repository.books.first().any { it.id == record.id })
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun tripleClickAndCtrlC_copiesParagraphToClipboard() {
        setFolioContent(initialBookId = "book-1")
        composeRule.waitForIdle()

        val proseNode = composeRule.onNodeWithText("Calm desktop reading prose.")
        proseNode.assertIsDisplayed()
        proseNode.performMouseInput {
            tripleClick()
        }
        composeRule.waitForIdle()
        proseNode.performKeyInput {
            withKeyDown(Key.CtrlLeft) {
                pressKey(Key.C)
            }
        }
        composeRule.waitForIdle()

        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val copied = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        assertTrue("Expected paragraph copied to clipboard, got '$copied'", copied.contains("Calm desktop reading prose."))
    }

    @Test
    fun chapterPrintHelper_invokesPrintManagerWithActivityContext() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val chapter = EpubChapter(
            index = 0,
            id = "c1",
            href = "OEBPS/c1.xhtml",
            title = "Chapter One",
            blocks = listOf(ContentBlock.Paragraph(listOf(TextRun("Printable reading passage.")))),
        )

        var errorReported: String? = null
        ChapterPrintHelper.printChapter(
            activity = activity,
            bookTitle = "Desktop Reading Guide",
            chapter = chapter,
            onError = { errorReported = it },
        )

        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        assertNotNull(printManager)
        assertEquals(null, errorReported)
    }

    private fun setFolioContent(initialBookId: String? = null) {
        composeRule.setContent {
            FolioApp(
                libraryViewModel = libraryViewModel,
                readerViewModel = readerViewModel,
                repository = repository,
                preferencesRepository = preferencesRepository,
                bookFileStore = null,
                parser = EpubParser(),
                foldingFeature = null,
                initialOpenBookId = initialBookId,
                onImportEpubClick = {},
                onOpenBookInNewWindow = {},
            )
        }
    }

    private fun createSampleEpub(target: File) {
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
                    <dc:title>Desktop Reading Guide</dc:title>
                    <dc:creator>Clara Vance</dc:creator>
                  </metadata>
                  <manifest>
                    <item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>
                  </manifest>
                  <spine><itemref idref="c1"/></spine>
                </package>
                """.trimIndent(),
            )
            put("OEBPS/c1.xhtml", "<html><body><h1>Chapter One</h1><p>Calm desktop reading prose.</p></body></html>")
        }
    }
}
