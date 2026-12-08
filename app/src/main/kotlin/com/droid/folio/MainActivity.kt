package com.droid.folio

import android.app.assist.AssistContent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import android.view.KeyEvent
import android.view.Menu
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.droid.folio.data.BookFileStore
import com.droid.folio.data.DataStorePreferencesRepository
import com.droid.folio.data.FolioDatabaseHelper
import com.droid.folio.data.SqliteLibraryRepository
import com.droid.folio.epub.EpubParser
import com.droid.folio.ui.FolioApp
import com.droid.folio.ui.library.LibraryViewModel
import com.droid.folio.ui.reader.ReaderViewModel
import kotlinx.coroutines.launch

/**
 * Single-instance-per-task Activity supporting multi-window adjacent reading, SAF EPUB import,
 * foldable posture tracking, desktop fullscreen, and system keyboard shortcut discovery.
 */
class MainActivity : ComponentActivity() {

    private lateinit var dbHelper: FolioDatabaseHelper
    private lateinit var repository: SqliteLibraryRepository
    private lateinit var preferencesRepository: DataStorePreferencesRepository
    private lateinit var bookFileStore: BookFileStore
    private lateinit var libraryViewModel: LibraryViewModel
    private lateinit var readerViewModel: ReaderViewModel
    private val parser = EpubParser()

    private var foldingFeatureState by mutableStateOf<FoldingFeature?>(null)
    private var launchBookId by mutableStateOf<String?>(null)

    private val openEpubLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            importUriAndOpen(uri, openImmediately = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }

        dbHelper = FolioDatabaseHelper(applicationContext)
        repository = SqliteLibraryRepository(dbHelper)
        preferencesRepository = DataStorePreferencesRepository(applicationContext)
        bookFileStore = BookFileStore(applicationContext, parser)
        libraryViewModel = LibraryViewModel(repository, preferencesRepository, lifecycleScope)
        readerViewModel = ReaderViewModel(repository, preferencesRepository, parser, scope = lifecycleScope)

        lifecycleScope.launch {
            bookFileStore.seedStarterBooksIfEmpty(repository)
        }

        lifecycleScope.launch {
            WindowInfoTracker.getOrCreate(this@MainActivity)
                .windowLayoutInfo(this@MainActivity)
                .collect { info ->
                    foldingFeatureState = info.displayFeatures
                        .filterIsInstance<FoldingFeature>()
                        .firstOrNull()
                }
        }

        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        addOnNewIntentListener { newIntent ->
            handleIncomingIntent(newIntent)
        }

        setContent {
            val initialBook = launchBookId
            LaunchedEffect(initialBook) {
                if (initialBook != null) {
                    readerViewModel.openBook(initialBook)
                }
            }

            FolioApp(
                libraryViewModel = libraryViewModel,
                readerViewModel = readerViewModel,
                repository = repository,
                preferencesRepository = preferencesRepository,
                bookFileStore = bookFileStore,
                parser = parser,
                foldingFeature = foldingFeatureState,
                initialOpenBookId = launchBookId,
                onImportEpubClick = {
                    openEpubLauncher.launch(arrayOf("application/epub+zip", "application/octet-stream", "*/*"))
                },
                onOpenBookInNewWindow = { bookId ->
                    val adjIntent = Intent(this@MainActivity, MainActivity::class.java).apply {
                        putExtra(EXTRA_BOOK_ID, bookId)
                        addFlags(
                            Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_MULTIPLE_TASK,
                        )
                    }
                    startActivity(adjIntent)
                },
                onRequestFullscreen = { fullscreen ->
                    applyFullscreen(fullscreen)
                },
            )
        }
    }

    override fun onDestroy() {
        if (::dbHelper.isInitialized) {
            dbHelper.close()
        }
        super.onDestroy()
    }

    override fun onProvideKeyboardShortcuts(
        data: MutableList<KeyboardShortcutGroup>?,
        menu: Menu?,
        deviceId: Int,
    ) {
        if (data == null) return
        val group = KeyboardShortcutGroup(
            "Folio Reader",
            listOf(
                KeyboardShortcutInfo("Import EPUB", KeyEvent.KEYCODE_O, KeyEvent.META_CTRL_ON),
                KeyboardShortcutInfo("Search Book", KeyEvent.KEYCODE_F, KeyEvent.META_CTRL_ON),
                KeyboardShortcutInfo("Table of Contents", KeyEvent.KEYCODE_T, KeyEvent.META_CTRL_ON),
                KeyboardShortcutInfo("Toggle Bookmark", KeyEvent.KEYCODE_B, KeyEvent.META_CTRL_ON),
                KeyboardShortcutInfo("Appearance & Page Colors", KeyEvent.KEYCODE_COMMA, KeyEvent.META_CTRL_ON),
                KeyboardShortcutInfo("Print Chapter", KeyEvent.KEYCODE_P, KeyEvent.META_CTRL_ON),
                KeyboardShortcutInfo("Fullscreen", KeyEvent.KEYCODE_F11, 0),
                KeyboardShortcutInfo("Shortcuts Help", KeyEvent.KEYCODE_F1, 0),
            ),
        )
        data.add(group)
    }

    override fun onProvideAssistContent(outContent: AssistContent) {
        super.onProvideAssistContent(outContent)
        val record = readerViewModel.uiState.value.bookRecord
        if (record != null) {
            outContent.structuredData = org.json.JSONObject().apply {
                put("@type", "Book")
                put("name", record.title)
                put("author", record.author)
            }.toString()
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val explicitBookId = intent.getStringExtra(EXTRA_BOOK_ID)
        if (!explicitBookId.isNullOrBlank()) {
            launchBookId = explicitBookId
            return
        }
        when (intent.action) {
            Intent.ACTION_VIEW -> intent.data?.let { uri ->
                importUriAndOpen(uri, openImmediately = true)
            }
            Intent.ACTION_SEND -> {
                val streamUri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                if (streamUri != null) {
                    importUriAndOpen(streamUri, openImmediately = true)
                }
            }
        }
    }

    private fun importUriAndOpen(uri: Uri, openImmediately: Boolean) {
        lifecycleScope.launch {
            val result = bookFileStore.importFromUri(uri, repository)
            result.onSuccess { record ->
                libraryViewModel.notifyStatus("Imported \"${record.title}\"")
                if (openImmediately) {
                    launchBookId = record.id
                    readerViewModel.openBook(record.id)
                }
            }.onFailure { err ->
                libraryViewModel.notifyError(err.message ?: "Failed to open EPUB")
            }
        }
    }

    private fun applyFullscreen(fullscreen: Boolean) {
        if (Build.VERSION.SDK_INT >= 35) {
            val mode = if (fullscreen) {
                FULLSCREEN_MODE_REQUEST_ENTER
            } else {
                FULLSCREEN_MODE_REQUEST_EXIT
            }
            runCatching { requestFullscreenMode(mode, null) }
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (fullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    companion object {
        const val EXTRA_BOOK_ID = "com.droid.folio.EXTRA_BOOK_ID"
    }
}
