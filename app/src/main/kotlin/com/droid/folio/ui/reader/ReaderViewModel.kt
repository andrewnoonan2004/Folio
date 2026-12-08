package com.droid.folio.ui.reader

import com.droid.folio.data.BookRecord
import com.droid.folio.data.BookmarkRecord
import com.droid.folio.data.LibraryRepository
import com.droid.folio.data.PreferencesRepository
import com.droid.folio.data.ReaderFontFamily
import com.droid.folio.data.ReaderSettings
import com.droid.folio.data.ReadingLayoutMode
import com.droid.folio.data.ReadingProgress
import com.droid.folio.data.SearchMatch
import com.droid.folio.epub.ChapterPaginator
import com.droid.folio.epub.EpubBook
import com.droid.folio.epub.EpubChapter
import com.droid.folio.epub.EpubParser
import com.droid.folio.epub.ReaderPage
import com.droid.folio.ui.theme.PageTheme
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ReaderPanel {
    NONE,
    TOC,
    BOOKMARKS,
    SEARCH,
    APPEARANCE,
}

data class ReaderUiState(
    val bookRecord: BookRecord? = null,
    val book: EpubBook? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val chapterIndex: Int = 0,
    val blockIndex: Int = 0,
    val pageIndex: Int = 0,
    val showChrome: Boolean = true,
    val isFullscreen: Boolean = false,
    val activePanel: ReaderPanel = ReaderPanel.NONE,
    val searchQuery: String = "",
    val searchResults: List<SearchMatch> = emptyList(),
    val bookmarks: List<BookmarkRecord> = emptyList(),
    val settings: ReaderSettings = ReaderSettings(),
    val progressFraction: Float = 0f,
) {
    val currentChapter: EpubChapter?
        get() = book?.chapters?.getOrNull(chapterIndex)
}

/**
 * Pure JVM ViewModel driving book loading, chapter/page navigation, search, bookmarks, and styling.
 */
class ReaderViewModel(
    private val repository: LibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val parser: EpubParser = EpubParser(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val bookRecord = MutableStateFlow<BookRecord?>(null)
    private val parsedBook = MutableStateFlow<EpubBook?>(null)
    private val isLoading = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val chapterIndex = MutableStateFlow(0)
    private val blockIndex = MutableStateFlow(0)
    private val pageIndex = MutableStateFlow(0)
    private val showChrome = MutableStateFlow(true)
    private val isFullscreen = MutableStateFlow(false)
    private val activePanel = MutableStateFlow(ReaderPanel.NONE)
    private val searchQuery = MutableStateFlow("")
    private val searchResults = MutableStateFlow<List<SearchMatch>>(emptyList())

    private data class NavigationSnapshot(
        val chapter: Int,
        val block: Int,
        val page: Int,
        val showChrome: Boolean,
        val fullscreen: Boolean,
        val panel: ReaderPanel,
    )

    private val navFlow = combine(
        combine(chapterIndex, blockIndex, pageIndex) { c, b, p -> Triple(c, b, p) },
        combine(showChrome, isFullscreen, activePanel) { chrome, full, panel -> Triple(chrome, full, panel) },
    ) { pos, flags ->
        NavigationSnapshot(
            chapter = pos.first,
            block = pos.second,
            page = pos.third,
            showChrome = flags.first,
            fullscreen = flags.second,
            panel = flags.third,
        )
    }

    private val searchFlow = combine(searchQuery, searchResults) { q, r -> q to r }

    val uiState: StateFlow<ReaderUiState> = combine<Any?, ReaderUiState>(
        bookRecord,
        parsedBook,
        isLoading,
        errorMessage,
        navFlow,
        searchFlow,
        repository.bookmarks,
        preferencesRepository.settings,
    ) { vals ->
        val record = vals[0] as BookRecord?
        val book = vals[1] as EpubBook?
        val loading = vals[2] as Boolean
        val error = vals[3] as String?
        val nav = vals[4] as NavigationSnapshot
        @Suppress("UNCHECKED_CAST")
        val searchPair = vals[5] as Pair<String, List<SearchMatch>>
        @Suppress("UNCHECKED_CAST")
        val allBookmarks = vals[6] as List<BookmarkRecord>
        val settings = vals[7] as ReaderSettings

        val bookBookmarks = if (record == null) {
            emptyList()
        } else {
            allBookmarks.filter { it.bookId == record.id }
        }

        val totalChapters = book?.chapters?.size ?: 0
        val currentChap = book?.chapters?.getOrNull(nav.chapter)
        val totalBlocks = currentChap?.blocks?.size?.coerceAtLeast(1) ?: 1
        val fraction = if (settings.readingLayoutMode == ReadingLayoutMode.CONTINUOUS_SCROLL) {
            ChapterPaginator.computeBookProgress(
                chapterIndex = nav.chapter,
                totalChapters = totalChapters,
                pageIndex = nav.block,
                totalPagesInChapter = totalBlocks,
            )
        } else {
            val pages = currentChap?.let {
                ChapterPaginator.paginateChapter(
                    chapter = it,
                    viewportWidthDp = 520f,
                    viewportHeightDp = 720f,
                    fontSizeSp = settings.fontSizeSp,
                    lineHeightMultiplier = settings.lineHeightMultiplier,
                )
            }.orEmpty()
            ChapterPaginator.computeBookProgress(
                chapterIndex = nav.chapter,
                totalChapters = totalChapters,
                pageIndex = nav.page,
                totalPagesInChapter = pages.size.coerceAtLeast(1),
            )
        }

        ReaderUiState(
            bookRecord = record,
            book = book,
            isLoading = loading,
            errorMessage = error,
            chapterIndex = nav.chapter,
            blockIndex = nav.block,
            pageIndex = nav.page,
            showChrome = nav.showChrome,
            isFullscreen = nav.fullscreen,
            activePanel = nav.panel,
            searchQuery = searchPair.first,
            searchResults = searchPair.second,
            bookmarks = bookBookmarks,
            settings = settings,
            progressFraction = fraction,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = ReaderUiState(),
    )

    fun openBook(bookId: String, initialChapterOverride: Int? = null) {
        if (bookRecord.value?.id == bookId && parsedBook.value != null && initialChapterOverride == null) {
            return
        }
        scope.launch {
            isLoading.value = true
            errorMessage.value = null
            val record = repository.getBook(bookId)
            if (record == null) {
                isLoading.value = false
                errorMessage.value = "Book not found in library."
                return@launch
            }
            bookRecord.value = record
            val loaded = withContext(ioDispatcher) {
                runCatching { parser.parseBook(File(record.filePath)) }
            }
            loaded.onSuccess { book ->
                parsedBook.value = book
                val savedProgress = repository.progressByBook.first()[bookId]
                val maxChap = (book.chapters.size - 1).coerceAtLeast(0)
                val targetChap = (initialChapterOverride ?: savedProgress?.chapterIndex ?: 0).coerceIn(0, maxChap)
                chapterIndex.value = targetChap
                blockIndex.value = if (initialChapterOverride == null) savedProgress?.blockIndex ?: 0 else 0
                pageIndex.value = if (initialChapterOverride == null) savedProgress?.pageIndex ?: 0 else 0
                repository.touchLastOpened(bookId, System.currentTimeMillis())
                isLoading.value = false
            }.onFailure { err ->
                errorMessage.value = err.message ?: "Unable to parse EPUB file."
                isLoading.value = false
            }
        }
    }

    fun closeBook() {
        persistCurrentProgress()
        bookRecord.value = null
        parsedBook.value = null
        activePanel.value = ReaderPanel.NONE
        isFullscreen.value = false
        searchQuery.value = ""
        searchResults.value = emptyList()
    }

    fun toggleChrome() {
        showChrome.value = !showChrome.value
    }

    fun setChromeVisible(visible: Boolean) {
        showChrome.value = visible
    }

    fun toggleFullscreen() {
        val next = !isFullscreen.value
        isFullscreen.value = next
        if (next) showChrome.value = false
    }

    fun setFullscreen(fullscreen: Boolean) {
        isFullscreen.value = fullscreen
    }

    fun togglePanel(panel: ReaderPanel) {
        activePanel.value = if (activePanel.value == panel) ReaderPanel.NONE else panel
    }

    fun closePanel() {
        activePanel.value = ReaderPanel.NONE
    }

    fun goToChapter(index: Int, block: Int = 0, page: Int = 0) {
        val book = parsedBook.value ?: return
        val clamped = index.coerceIn(0, (book.chapters.size - 1).coerceAtLeast(0))
        chapterIndex.value = clamped
        blockIndex.value = block.coerceAtLeast(0)
        pageIndex.value = page.coerceAtLeast(0)
        persistCurrentProgress()
    }

    fun goToTocHref(href: String) {
        val book = parsedBook.value ?: return
        val cleanHref = href.substringBefore('#')
        val idx = book.chapters.indexOfFirst { it.href == cleanHref }
        if (idx >= 0) {
            goToChapter(idx)
        }
    }

    fun nextChapter() {
        val book = parsedBook.value ?: return
        if (chapterIndex.value < book.chapters.lastIndex) {
            goToChapter(chapterIndex.value + 1)
        }
    }

    fun previousChapter() {
        if (chapterIndex.value > 0) {
            goToChapter(chapterIndex.value - 1)
        }
    }

    fun updateVisibleBlock(block: Int) {
        if (blockIndex.value != block) {
            blockIndex.value = block.coerceAtLeast(0)
            persistCurrentProgress()
        }
    }

    fun stepPage(delta: Int, pagesInCurrentChapter: List<ReaderPage>, isSpreadMode: Boolean) {
        val book = parsedBook.value ?: return
        val step = if (isSpreadMode) 2 else 1
        val nextPage = pageIndex.value + (delta * step)
        val total = pagesInCurrentChapter.size.coerceAtLeast(1)
        when {
            nextPage in 0 until total -> {
                pageIndex.value = nextPage
                blockIndex.value = 0
                persistCurrentProgress()
            }
            nextPage >= total && chapterIndex.value < book.chapters.lastIndex -> {
                goToChapter(chapterIndex.value + 1, block = 0, page = 0)
            }
            nextPage < 0 && chapterIndex.value > 0 -> {
                goToChapter(chapterIndex.value - 1, block = 0, page = 0)
            }
        }
    }

    fun setPageIndex(page: Int) {
        pageIndex.value = page.coerceAtLeast(0)
        persistCurrentProgress()
    }

    fun toggleBookmarkAtCurrentPosition() {
        val record = bookRecord.value ?: return
        val chapter = uiState.value.currentChapter ?: return
        val currentBlock = blockIndex.value.coerceIn(0, (chapter.blocks.size - 1).coerceAtLeast(0))
        val existing = uiState.value.bookmarks.firstOrNull {
            it.chapterIndex == chapter.index && it.blockIndex == currentBlock
        }
        scope.launch {
            if (existing != null) {
                repository.deleteBookmark(existing.id)
            } else {
                val excerpt = chapter.blocks.getOrNull(currentBlock)?.plainText()
                    ?.ifBlank { chapter.title }
                    ?: chapter.title
                repository.addBookmark(
                    bookId = record.id,
                    chapterIndex = chapter.index,
                    blockIndex = currentBlock,
                    chapterTitle = chapter.title,
                    excerpt = excerpt,
                )
            }
        }
    }

    fun deleteBookmark(bookmarkId: String) {
        scope.launch {
            repository.deleteBookmark(bookmarkId)
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
        val book = parsedBook.value
        val trimmed = query.trim()
        if (book == null || trimmed.length < 2) {
            searchResults.value = emptyList()
            return
        }
        val matches = mutableListOf<SearchMatch>()
        for (chapter in book.chapters) {
            for ((idx, block) in chapter.blocks.withIndex()) {
                val text = block.plainText()
                val hit = text.indexOf(trimmed, ignoreCase = true)
                if (hit >= 0) {
                    val start = (hit - 32).coerceAtLeast(0)
                    val end = (hit + trimmed.length + 64).coerceAtMost(text.length)
                    val prefix = if (start > 0) "\u2026" else ""
                    val suffix = if (end < text.length) "\u2026" else ""
                    matches.add(
                        SearchMatch(
                            chapterIndex = chapter.index,
                            chapterTitle = chapter.title,
                            blockIndex = idx,
                            snippet = prefix + text.substring(start, end) + suffix,
                        ),
                    )
                    if (matches.size >= 80) break
                }
            }
            if (matches.size >= 80) break
        }
        searchResults.value = matches
    }

    fun setPageTheme(theme: PageTheme) {
        scope.launch { preferencesRepository.updateSettings { it.copy(pageTheme = theme) } }
    }

    fun setDynamicWallpaperAccent(enabled: Boolean) {
        scope.launch { preferencesRepository.updateSettings { it.copy(useDynamicWallpaperAccent = enabled) } }
    }

    fun setFontFamily(family: ReaderFontFamily) {
        scope.launch { preferencesRepository.updateSettings { it.copy(fontFamily = family) } }
    }

    fun setFontSize(sizeSp: Float) {
        scope.launch {
            preferencesRepository.updateSettings { it.copy(fontSizeSp = sizeSp.coerceIn(14f, 30f)) }
        }
    }

    fun adjustFontSize(deltaSp: Float) {
        val current = uiState.value.settings.fontSizeSp
        setFontSize(current + deltaSp)
    }

    fun setLineHeight(multiplier: Float) {
        scope.launch {
            preferencesRepository.updateSettings {
                it.copy(lineHeightMultiplier = multiplier.coerceIn(1.2f, 2.0f))
            }
        }
    }

    fun setHorizontalMargin(marginDp: Float) {
        scope.launch {
            preferencesRepository.updateSettings {
                it.copy(horizontalMarginDp = marginDp.coerceIn(16f, 72f))
            }
        }
    }

    fun setTextJustified(justified: Boolean) {
        scope.launch { preferencesRepository.updateSettings { it.copy(textJustified = justified) } }
    }

    fun setReadingLayoutMode(mode: ReadingLayoutMode) {
        scope.launch { preferencesRepository.updateSettings { it.copy(readingLayoutMode = mode) } }
    }

    fun setTocPaneWidth(widthDp: Float) {
        scope.launch {
            preferencesRepository.updateSettings {
                it.copy(tocPaneWidthDp = widthDp.coerceIn(260f, 440f))
            }
        }
    }

    private fun persistCurrentProgress() {
        val record = bookRecord.value ?: return
        val book = parsedBook.value ?: return
        val snap = uiState.value
        scope.launch {
            repository.saveProgress(
                ReadingProgress(
                    bookId = record.id,
                    chapterIndex = chapterIndex.value.coerceIn(0, (book.chapters.size - 1).coerceAtLeast(0)),
                    blockIndex = blockIndex.value,
                    pageIndex = pageIndex.value,
                    progressFraction = snap.progressFraction,
                    updatedAtMs = System.currentTimeMillis(),
                ),
            )
        }
    }
}
