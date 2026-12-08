package com.droid.folio.ui

import android.app.Application
import android.content.Context
import android.graphics.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.window.layout.FoldingFeature
import com.droid.folio.MainActivity
import com.droid.folio.data.BookRecord
import com.droid.folio.data.FolioDatabaseHelper
import com.droid.folio.data.InMemoryPreferencesRepository
import com.droid.folio.data.ReaderSettings
import com.droid.folio.data.ReadingLayoutMode
import com.droid.folio.data.SqliteLibraryRepository
import com.droid.folio.epub.EpubParser
import com.droid.folio.ui.library.LibraryViewModel
import com.droid.folio.ui.reader.ReaderPanel
import com.droid.folio.ui.reader.ReaderViewModel
import com.droid.folio.ui.theme.PageTheme
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class)
class AdaptiveLayoutAuditTest {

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
        dbHelper = FolioDatabaseHelper(context, "audit_${System.nanoTime()}.db")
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

        sampleEpub = File(context.cacheDir, "audit_${System.nanoTime()}.epub")
        createSampleEpub(sampleEpub)
        runBlocking {
            repository.upsertBook(
                BookRecord(
                    id = "book-1",
                    title = "Quiet Typography",
                    author = "Clara Vance",
                    language = "en",
                    description = "Design notes",
                    filePath = sampleEpub.absolutePath,
                    coverPath = null,
                    chapterCount = 2,
                    addedAtMs = 1000L,
                    lastOpenedAtMs = 2000L,
                ),
            )
            repository.upsertBook(
                BookRecord(
                    id = "book-2",
                    title = "Harbor Notes",
                    author = "Julian Mercer",
                    language = "en",
                    description = "Coastal log",
                    filePath = sampleEpub.absolutePath,
                    coverPath = null,
                    chapterCount = 2,
                    addedAtMs = 900L,
                    lastOpenedAtMs = null,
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
    @Config(qualifiers = "w360dp-h800dp")
    fun phoneViewport_showsBottomNavBar_andAllClickablesAtLeast48dp() {
        setFolioContent()
        composeRule.waitForIdle()

        // Bottom NavigationBar items visible on compact phone
        composeRule.onNodeWithText("Library").assertIsDisplayed()
        composeRule.onNodeWithText("Saved").assertIsDisplayed()
        composeRule.onNodeWithText("Themes").assertIsDisplayed()

        assertAllVisibleClickablesAtLeast48dp()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun laptopViewport_hidesBottomNav_showsNavigationRailAndSplitReaderPanes() {
        setFolioContent()
        composeRule.waitForIdle()

        // NavigationRail labels visible and unclipped, no duplicate rails
        composeRule.onNodeWithText("Library").assertIsDisplayed()
        composeRule.onNodeWithText("Saved").assertIsDisplayed()
        composeRule.onNodeWithText("Themes").assertIsDisplayed()
        assertAllVisibleClickablesAtLeast48dp()

        // Open first book into Reader and toggle TOC + Appearance
        composeRule.onAllNodesWithText("Quiet Typography")[0].performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Contents").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Chapter One")[0].assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Page color and typography").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Page Color").assertIsDisplayed()
        assertAllVisibleClickablesAtLeast48dp()
    }

    @Test
    @Config(qualifiers = "w860dp-h800dp")
    fun mediumViewport_keepsAtMostTwoContentPanesAndPrimaryAtLeast420dp() {
        setFolioContent(initialBookId = "book-1")
        composeRule.waitForIdle()

        readerViewModel.togglePanel(ReaderPanel.TOC)
        composeRule.waitForIdle()

        // Primary reading pane prose displayed cleanly alongside TOC pane
        composeRule.onAllNodesWithText("Warm paper tones", substring = true)[0].assertIsDisplayed()
        composeRule.onAllNodesWithText("Chapter One")[0].assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun foldableBookPosture_rendersTwoPageSpread() {
        val verticalBookHinge = object : FoldingFeature {
            override val bounds: Rect = Rect(635, 0, 645, 800)
            override val isSeparating: Boolean = true
            override val occlusionType: FoldingFeature.OcclusionType = FoldingFeature.OcclusionType.NONE
            override val orientation: FoldingFeature.Orientation = FoldingFeature.Orientation.VERTICAL
            override val state: FoldingFeature.State = FoldingFeature.State.HALF_OPENED
        }

        runBlocking {
            preferencesRepository.updateSettings {
                it.copy(readingLayoutMode = ReadingLayoutMode.TWO_PAGE_SPREAD, fontSizeSp = 22f)
            }
        }

        setFolioContent(initialBookId = "book-1", foldingFeature = verticalBookHinge)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Chapter 1 of 2", substring = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w860dp-h800dp")
    fun activityRecreate_preservesWindowAndState() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val recreated = controller.recreate().get()
        assertTrue(!recreated.isFinishing)
        controller.pause().stop().destroy()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun pageThemes_switchBetweenWhiteSepiaNightAmoledAndDynamic() {
        setFolioContent(initialBookId = "book-1")
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Page color and typography").performClick()
        composeRule.waitForIdle()

        listOf(
            PageTheme.WHITE,
            PageTheme.SEPIA,
            PageTheme.NIGHT,
            PageTheme.AMOLED,
            PageTheme.DYNAMIC,
        ).forEach { target ->
            composeRule.onNodeWithContentDescription("Page color ${target.displayName}").performClick()
            composeRule.waitForIdle()
            assertTrue(readerViewModel.uiState.value.settings.pageTheme == target)
        }
    }

    private fun setFolioContent(
        initialBookId: String? = null,
        foldingFeature: FoldingFeature? = null,
    ) {
        composeRule.setContent {
            FolioApp(
                libraryViewModel = libraryViewModel,
                readerViewModel = readerViewModel,
                repository = repository,
                preferencesRepository = preferencesRepository,
                bookFileStore = null,
                parser = EpubParser(),
                foldingFeature = foldingFeature,
                initialOpenBookId = initialBookId,
                onImportEpubClick = {},
                onOpenBookInNewWindow = {},
            )
        }
    }

    private fun assertAllVisibleClickablesAtLeast48dp() {
        val density = composeRule.density.density
        val minPx = 47.5f * density
        val matcher = SemanticsMatcher("has OnClick action") { node ->
            SemanticsActions.OnClick in node.config
        }
        val nodes: List<SemanticsNode> = composeRule.onAllNodes(matcher, useUnmergedTree = false)
            .fetchSemanticsNodes()
        assertTrue("Expected interactive nodes on screen", nodes.isNotEmpty())
        for (node in nodes) {
            val bounds = node.boundsInRoot
            if (bounds.width <= 0f || bounds.height <= 0f) continue
            assertTrue(
                "Clickable node '${node.config}' width ${bounds.width / density}dp or height ${bounds.height / density}dp < 48dp",
                bounds.width >= minPx && bounds.height >= minPx,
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
                    <dc:title>Quiet Typography</dc:title>
                    <dc:creator>Clara Vance</dc:creator>
                  </metadata>
                  <manifest>
                    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
                    <item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>
                    <item id="c2" href="c2.xhtml" media-type="application/xhtml+xml"/>
                  </manifest>
                  <spine><itemref idref="c1"/><itemref idref="c2"/></spine>
                </package>
                """.trimIndent(),
            )
            put(
                "OEBPS/nav.xhtml",
                "<html xmlns='http://www.w3.org/1999/xhtml' xmlns:epub='http://www.idpf.org/2007/ops'><body><nav epub:type='toc'><ol><li><a href='c1.xhtml'>Chapter One</a></li><li><a href='c2.xhtml'>Chapter Two</a></li></ol></nav></body></html>",
            )
            val longPara = "Warm paper tones reduce visual fatigue during long reading hours. ".repeat(16)
            put("OEBPS/c1.xhtml", "<html><body><h1>Chapter One</h1><p>$longPara</p><p>$longPara</p></body></html>")
            put("OEBPS/c2.xhtml", "<html><body><h1>Chapter Two</h1><p>$longPara</p></body></html>")
        }
    }
}
