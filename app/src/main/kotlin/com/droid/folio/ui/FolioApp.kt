package com.droid.folio.ui

import android.app.Activity
import android.content.ClipDescription
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.window.layout.FoldingFeature
import com.droid.folio.data.BookFileStore
import com.droid.folio.data.BookRecord
import com.droid.folio.data.BookmarkRecord
import com.droid.folio.data.LibraryRepository
import com.droid.folio.data.PreferencesRepository
import com.droid.folio.data.ReaderSettings
import com.droid.folio.epub.ChapterPaginator
import com.droid.folio.epub.EpubParser
import com.droid.folio.ui.components.ChapterPrintHelper
import com.droid.folio.ui.components.DraggableVerticalScrollbar
import com.droid.folio.ui.components.FolioTooltipIconButton
import com.droid.folio.ui.library.LibraryScreen
import com.droid.folio.ui.library.LibraryViewModel
import com.droid.folio.ui.reader.AppearancePanelContent
import com.droid.folio.ui.reader.ReaderPanel
import com.droid.folio.ui.reader.ReaderScreen
import com.droid.folio.ui.reader.ReaderViewModel
import com.droid.folio.ui.theme.FolioTheme
import kotlinx.coroutines.launch

enum class FolioSection(val label: String) {
    LIBRARY("Library"),
    SAVED("Saved"),
    THEMES("Themes"),
}

/**
 * Root adaptive application shell connecting Library, Bookmarks, Page Color Themes, and Reader.
 */
@Composable
fun FolioApp(
    libraryViewModel: LibraryViewModel,
    readerViewModel: ReaderViewModel,
    repository: LibraryRepository,
    preferencesRepository: PreferencesRepository,
    bookFileStore: BookFileStore?,
    parser: EpubParser,
    foldingFeature: FoldingFeature?,
    initialOpenBookId: String? = null,
    onImportEpubClick: () -> Unit,
    onOpenBookInNewWindow: (String) -> Unit,
    onRequestFullscreen: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    val libraryState by libraryViewModel.uiState.collectAsState()
    val readerState by readerViewModel.uiState.collectAsState()
    val allBookmarks by repository.bookmarks.collectAsState(initial = emptyList())
    val settings by preferencesRepository.settings.collectAsState(initial = ReaderSettings())

    var activeSection by rememberSaveable { mutableStateOf(FolioSection.LIBRARY) }
    var activeBookId by rememberSaveable { mutableStateOf(initialOpenBookId) }
    var showShortcutsDialog by rememberSaveable { mutableStateOf(false) }
    var isTextInputFocused by remember { mutableStateOf(false) }
    var isDraggingFileOver by remember { mutableStateOf(false) }

    val rootFocusRequester = remember { FocusRequester() }

    LaunchedEffect(activeBookId) {
        val targetId = activeBookId
        if (targetId != null) {
            readerViewModel.openBook(targetId)
        }
    }

    LaunchedEffect(Unit) {
        if (activeBookId == null) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    val isReading = activeBookId != null

    val dndTarget = remember(bookFileStore, repository, libraryViewModel, activeBookId) {
        object : DragAndDropTarget {
            override fun onStarted(event: DragAndDropEvent) {
                isDraggingFileOver = true
            }

            override fun onEnded(event: DragAndDropEvent) {
                isDraggingFileOver = false
            }

            override fun onExited(event: DragAndDropEvent) {
                isDraggingFileOver = false
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                isDraggingFileOver = false
                val androidEvent = event.toAndroidDragEvent()
                val clipData = androidEvent.clipData ?: return false
                val uris = (0 until clipData.itemCount)
                    .mapNotNull { clipData.getItemAt(it).uri }
                if (uris.isEmpty() || bookFileStore == null) return false

                // Strict 4-point DnD contract: request permission synchronously on Main thread BEFORE returning
                val permissions = activity?.requestDragAndDropPermissions(androidEvent)
                scope.launch {
                    try {
                        var imported = 0
                        for (uri in uris) {
                            val result = bookFileStore.importFromUri(uri, repository)
                            if (result.isSuccess) imported++
                        }
                        if (imported > 0) {
                            libraryViewModel.notifyStatus("Imported $imported book(s)")
                        } else {
                            libraryViewModel.notifyError("Could not import dropped file as an EPUB")
                        }
                    } finally {
                        permissions?.release()
                    }
                }
                return true
            }
        }
    }

    FolioTheme(
        pageTheme = settings.pageTheme,
        isReading = isReading,
        dynamicColor = settings.useDynamicWallpaperAccent,
    ) {
        val colorScheme = MaterialTheme.colorScheme

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.surfaceContainerLow)
                .focusRequester(rootFocusRequester)
                .focusTarget()
                .dragAndDropTarget(
                    shouldStartDragAndDrop = { event ->
                        val types = event.mimeTypes()
                        types.any {
                            it.equals("application/epub+zip", ignoreCase = true) ||
                                it.startsWith("text/") ||
                                it == "*/*" ||
                                it == ClipDescription.MIMETYPE_TEXT_URILIST
                        }
                    },
                    target = dndTarget,
                )
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                    if (keyEvent.key == Key.F1) {
                        showShortcutsDialog = !showShortcutsDialog
                        return@onPreviewKeyEvent true
                    }
                    if (keyEvent.key == Key.Escape) {
                        when {
                            showShortcutsDialog -> {
                                showShortcutsDialog = false
                                return@onPreviewKeyEvent true
                            }
                            isReading && readerState.activePanel != ReaderPanel.NONE -> {
                                readerViewModel.closePanel()
                                return@onPreviewKeyEvent true
                            }
                            isReading && readerState.isFullscreen -> {
                                readerViewModel.setFullscreen(false)
                                onRequestFullscreen(false)
                                return@onPreviewKeyEvent true
                            }
                            !isReading && libraryState.selectedBookIds.isNotEmpty() -> {
                                libraryViewModel.clearSelection()
                                return@onPreviewKeyEvent true
                            }
                        }
                    }

                    // Yield all normal typing, ?, Space, Enter, Arrows, Tab, Ctrl+Z to focused TextFields
                    if (isTextInputFocused) {
                        return@onPreviewKeyEvent false
                    }

                    val ctrlOrMeta = keyEvent.isCtrlPressed || keyEvent.isMetaPressed
                    when {
                        ctrlOrMeta && keyEvent.key == Key.O -> {
                            onImportEpubClick()
                            true
                        }
                        isReading && ctrlOrMeta && keyEvent.key == Key.F -> {
                            readerViewModel.togglePanel(ReaderPanel.SEARCH)
                            true
                        }
                        isReading && ctrlOrMeta && keyEvent.key == Key.B -> {
                            readerViewModel.toggleBookmarkAtCurrentPosition()
                            true
                        }
                        isReading && ctrlOrMeta && keyEvent.key == Key.T -> {
                            readerViewModel.togglePanel(ReaderPanel.TOC)
                            true
                        }
                        isReading && ctrlOrMeta && keyEvent.key == Key.Comma -> {
                            readerViewModel.togglePanel(ReaderPanel.APPEARANCE)
                            true
                        }
                        isReading && ctrlOrMeta && (keyEvent.key == Key.Equals || keyEvent.key == Key.NumPadAdd) -> {
                            readerViewModel.adjustFontSize(1f)
                            true
                        }
                        isReading && ctrlOrMeta && (keyEvent.key == Key.Minus || keyEvent.key == Key.NumPadSubtract) -> {
                            readerViewModel.adjustFontSize(-1f)
                            true
                        }
                        isReading && ctrlOrMeta && keyEvent.key == Key.Zero -> {
                            readerViewModel.setFontSize(18f)
                            true
                        }
                        isReading && ctrlOrMeta && keyEvent.key == Key.P -> {
                            val ch = readerState.currentChapter
                            val rec = readerState.bookRecord
                            if (activity != null && ch != null && rec != null) {
                                ChapterPrintHelper.printChapter(activity, rec.title, ch)
                            }
                            true
                        }
                        isReading && keyEvent.key == Key.F11 -> {
                            val next = !readerState.isFullscreen
                            readerViewModel.toggleFullscreen()
                            onRequestFullscreen(next)
                            true
                        }
                        isReading && (keyEvent.key == Key.PageDown || (keyEvent.isAltPressed && keyEvent.key == Key.DirectionRight)) -> {
                            val ch = readerState.currentChapter
                            if (ch != null) {
                                val pages = ChapterPaginator.paginateChapter(
                                    ch, 500f, 700f, settings.fontSizeSp, settings.lineHeightMultiplier,
                                )
                                readerViewModel.stepPage(1, pages, isSpreadMode = false)
                            }
                            true
                        }
                        isReading && (keyEvent.key == Key.PageUp || (keyEvent.isAltPressed && keyEvent.key == Key.DirectionLeft)) -> {
                            val ch = readerState.currentChapter
                            if (ch != null) {
                                val pages = ChapterPaginator.paginateChapter(
                                    ch, 500f, 700f, settings.fontSizeSp, settings.lineHeightMultiplier,
                                )
                                readerViewModel.stepPage(-1, pages, isSpreadMode = false)
                            }
                            true
                        }
                        else -> false
                    }
                },
        ) {
            val isCompactWidth = maxWidth < 600.dp
            val showRail = !isCompactWidth && !(isReading && readerState.isFullscreen)

            Scaffold(
                containerColor = colorScheme.surfaceContainerLow,
                bottomBar = {
                    if (isCompactWidth && !isReading) {
                        NavigationBar(
                            containerColor = colorScheme.surfaceContainer,
                        ) {
                            FolioSection.entries.forEach { section ->
                                NavigationBarItem(
                                    selected = activeSection == section,
                                    onClick = { activeSection = section },
                                    icon = { Icon(sectionIcon(section), contentDescription = section.label) },
                                    label = {
                                        Text(
                                            text = section.label,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    },
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .windowInsetsPadding(WindowInsets.navigationBars),
                ) {
                    if (showRail) {
                        NavigationRail(
                            containerColor = colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .widthIn(min = 88.dp)
                                .fillMaxHeight()
                                .padding(vertical = 8.dp),
                        ) {
                            FolioSection.entries.forEach { section ->
                                val selected = !isReading && activeSection == section
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (isReading) {
                                            readerViewModel.closeBook()
                                            activeBookId = null
                                        }
                                        activeSection = section
                                    },
                                    icon = { Icon(sectionIcon(section), contentDescription = section.label) },
                                    label = {
                                        Text(
                                            text = section.label,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            FolioTooltipIconButton(
                                tooltip = "Keyboard shortcuts (F1)",
                                icon = Icons.Outlined.Keyboard,
                                contentDescription = "Keyboard shortcuts",
                                onClick = { showShortcutsDialog = true },
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(
                                end = if (isCompactWidth || isReading) 0.dp else 12.dp,
                                top = if (isCompactWidth || isReading) 0.dp else 12.dp,
                                bottom = if (isCompactWidth || isReading) 0.dp else 12.dp,
                            ),
                    ) {
                        if (isReading) {
                            ReaderScreen(
                                state = readerState,
                                foldingFeature = foldingFeature,
                                parser = parser,
                                onBack = {
                                    readerViewModel.closeBook()
                                    activeBookId = null
                                    onRequestFullscreen(false)
                                },
                                onToggleChrome = { readerViewModel.toggleChrome() },
                                onToggleFullscreen = {
                                    val next = !readerState.isFullscreen
                                    readerViewModel.toggleFullscreen()
                                    onRequestFullscreen(next)
                                },
                                onOpenInNewWindow = onOpenBookInNewWindow,
                                onTogglePanel = { readerViewModel.togglePanel(it) },
                                onClosePanel = { readerViewModel.closePanel() },
                                onSelectChapter = { ch, blk -> readerViewModel.goToChapter(ch, block = blk) },
                                onSelectTocHref = { href -> readerViewModel.goToTocHref(href) },
                                onNextChapter = { readerViewModel.nextChapter() },
                                onPreviousChapter = { readerViewModel.previousChapter() },
                                onVisibleBlockChanged = { readerViewModel.updateVisibleBlock(it) },
                                onStepPage = { delta, pages, spread ->
                                    readerViewModel.stepPage(delta, pages, spread)
                                },
                                onToggleBookmark = { readerViewModel.toggleBookmarkAtCurrentPosition() },
                                onDeleteBookmark = { readerViewModel.deleteBookmark(it) },
                                onSearchQueryChange = { readerViewModel.updateSearchQuery(it) },
                                onSetPageTheme = { readerViewModel.setPageTheme(it) },
                                onToggleDynamicAccent = { readerViewModel.setDynamicWallpaperAccent(it) },
                                onSetFontFamily = { readerViewModel.setFontFamily(it) },
                                onSetLayoutMode = { readerViewModel.setReadingLayoutMode(it) },
                                onSetFontSize = { readerViewModel.setFontSize(it) },
                                onAdjustFontSize = { readerViewModel.adjustFontSize(it) },
                                onSetLineHeight = { readerViewModel.setLineHeight(it) },
                                onSetMargin = { readerViewModel.setHorizontalMargin(it) },
                                onSetJustified = { readerViewModel.setTextJustified(it) },
                                onSetTocPaneWidth = { readerViewModel.setTocPaneWidth(it) },
                                onTextInputFocusChanged = { isTextInputFocused = it },
                            )
                        } else {
                            when (activeSection) {
                                FolioSection.LIBRARY -> LibraryScreen(
                                    state = libraryState,
                                    isCompactWidth = isCompactWidth,
                                    onOpenBook = { bookId -> activeBookId = bookId },
                                    onOpenInNewWindow = onOpenBookInNewWindow,
                                    onImportClick = onImportEpubClick,
                                    onSearchQueryChange = { libraryViewModel.setSearchQuery(it) },
                                    onSortOrderChange = { libraryViewModel.setSortOrder(it) },
                                    onViewModeChange = { libraryViewModel.setViewMode(it) },
                                    onToggleSelection = { libraryViewModel.toggleBookSelection(it) },
                                    onSelectRangeTo = { libraryViewModel.selectRangeTo(it) },
                                    onClearSelection = { libraryViewModel.clearSelection() },
                                    onDeleteBook = { libraryViewModel.deleteBook(it) },
                                    onDeleteSelected = { libraryViewModel.deleteSelectedBooks() },
                                    onTextInputFocusChanged = { isTextInputFocused = it },
                                    onDismissBanner = { libraryViewModel.clearBanner() },
                                )

                                FolioSection.SAVED -> SavedBookmarksScreen(
                                    bookmarks = allBookmarks,
                                    books = libraryState.allBooks,
                                    isCompactWidth = isCompactWidth,
                                    onOpenBookmark = { bm ->
                                        activeBookId = bm.bookId
                                        readerViewModel.openBook(bm.bookId, initialChapterOverride = bm.chapterIndex)
                                    },
                                    onDeleteBookmark = { readerViewModel.deleteBookmark(it) },
                                )

                                FolioSection.THEMES -> ThemeStudioScreen(
                                    settings = settings,
                                    isCompactWidth = isCompactWidth,
                                    onSelectPageTheme = { readerViewModel.setPageTheme(it) },
                                    onToggleDynamicAccent = { readerViewModel.setDynamicWallpaperAccent(it) },
                                    onSelectFontFamily = { readerViewModel.setFontFamily(it) },
                                    onSelectLayoutMode = { readerViewModel.setReadingLayoutMode(it) },
                                    onFontSizeChange = { readerViewModel.setFontSize(it) },
                                    onLineHeightChange = { readerViewModel.setLineHeight(it) },
                                    onMarginChange = { readerViewModel.setHorizontalMargin(it) },
                                    onJustifiedChange = { readerViewModel.setTextJustified(it) },
                                )
                            }
                        }

                        if (isDraggingFileOver) {
                            Surface(
                                color = colorScheme.primaryContainer.copy(alpha = 0.88f),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(2.dp, colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Drop EPUB to add to Folio",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showShortcutsDialog) {
                KeyboardShortcutsDialog(onDismiss = { showShortcutsDialog = false })
            }
        }
    }
}

private fun sectionIcon(section: FolioSection) = when (section) {
    FolioSection.LIBRARY -> Icons.Outlined.LibraryBooks
    FolioSection.SAVED -> Icons.Outlined.Bookmarks
    FolioSection.THEMES -> Icons.Outlined.Palette
}

@Composable
private fun SavedBookmarksScreen(
    bookmarks: List<BookmarkRecord>,
    books: List<BookRecord>,
    isCompactWidth: Boolean,
    onOpenBookmark: (BookmarkRecord) -> Unit,
    onDeleteBookmark: (String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val bookTitles = remember(books) { books.associate { it.id to it.title } }
    val listState = rememberLazyListState()

    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = if (isCompactWidth) RoundedCornerShape(0.dp) else RoundedCornerShape(20.dp),
        color = colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isCompactWidth) 16.dp else 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Saved Bookmarks",
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (bookmarks.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Bookmark,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = "No saved bookmarks yet",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Tap the bookmark icon while reading to keep passages here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Row(modifier = Modifier.weight(1f)) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        items(bookmarks, key = { it.id }) { bm ->
                            Surface(
                                onClick = { onOpenBookmark(bm) },
                                shape = RoundedCornerShape(16.dp),
                                color = colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 64.dp)
                                    .pointerHoverIcon(PointerIcon.Hand),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bookTitles[bm.bookId] ?: "Book",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = bm.chapterTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = bm.excerpt,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    FolioTooltipIconButton(
                                        tooltip = "Delete bookmark",
                                        icon = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete bookmark",
                                        onClick = { onDeleteBookmark(bm.id) },
                                    )
                                }
                            }
                        }
                    }
                    DraggableVerticalScrollbar(listState = listState)
                }
            }
        }
    }
}

@Composable
private fun ThemeStudioScreen(
    settings: ReaderSettings,
    isCompactWidth: Boolean,
    onSelectPageTheme: (com.droid.folio.ui.theme.PageTheme) -> Unit,
    onToggleDynamicAccent: (Boolean) -> Unit,
    onSelectFontFamily: (com.droid.folio.data.ReaderFontFamily) -> Unit,
    onSelectLayoutMode: (com.droid.folio.data.ReadingLayoutMode) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onMarginChange: (Float) -> Unit,
    onJustifiedChange: (Boolean) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val previewPalette = com.droid.folio.ui.theme.resolvePagePalette(
        pageTheme = settings.pageTheme,
        colorScheme = colorScheme,
        systemDarkTheme = systemDark,
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = if (isCompactWidth) RoundedCornerShape(0.dp) else RoundedCornerShape(20.dp),
        color = colorScheme.surfaceContainerLowest,
    ) {
        if (isCompactWidth) {
            Column(modifier = Modifier.fillMaxSize()) {
                ThemePreviewCard(
                    palette = previewPalette,
                    settings = settings,
                    modifier = Modifier.padding(16.dp),
                )
                AppearancePanelContent(
                    settings = settings,
                    onSelectPageTheme = onSelectPageTheme,
                    onToggleDynamicAccent = onToggleDynamicAccent,
                    onSelectFontFamily = onSelectFontFamily,
                    onSelectLayoutMode = onSelectLayoutMode,
                    onFontSizeChange = onFontSizeChange,
                    onLineHeightChange = onLineHeightChange,
                    onMarginChange = onMarginChange,
                    onJustifiedChange = onJustifiedChange,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    ThemePreviewCard(
                        palette = previewPalette,
                        settings = settings,
                        modifier = Modifier.widthIn(max = 520.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .width(380.dp)
                        .fillMaxHeight(),
                ) {
                    AppearancePanelContent(
                        settings = settings,
                        onSelectPageTheme = onSelectPageTheme,
                        onToggleDynamicAccent = onToggleDynamicAccent,
                        onSelectFontFamily = onSelectFontFamily,
                        onSelectLayoutMode = onSelectLayoutMode,
                        onFontSizeChange = onFontSizeChange,
                        onLineHeightChange = onLineHeightChange,
                        onMarginChange = onMarginChange,
                        onJustifiedChange = onJustifiedChange,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(
    palette: com.droid.folio.ui.theme.PagePalette,
    settings: ReaderSettings,
    modifier: Modifier = Modifier,
) {
    val fontFamily = when (settings.fontFamily) {
        com.droid.folio.data.ReaderFontFamily.SERIF -> FontFamily.Serif
        com.droid.folio.data.ReaderFontFamily.SANS_SERIF -> FontFamily.SansSerif
        com.droid.folio.data.ReaderFontFamily.MONOSPACE -> FontFamily.Monospace
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.background,
        border = BorderStroke(1.dp, palette.divider),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = palette.theme.displayName.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "The Architecture of a Quiet Page",
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (settings.fontSizeSp * 1.25f).coerceAtMost(28f).let { androidx.compose.ui.unit.TextUnit(it, androidx.compose.ui.unit.TextUnitType.Sp) },
                color = palette.onBackground,
            )
            Text(
                text = "Paper was never pure white. Softened surfaces let the eye relax over hours while Material 3 wallpaper accents quietly frame your controls.",
                fontFamily = fontFamily,
                fontSize = androidx.compose.ui.unit.TextUnit(settings.fontSizeSp.coerceAtMost(22f), androidx.compose.ui.unit.TextUnitType.Sp),
                lineHeight = androidx.compose.ui.unit.TextUnit((settings.fontSizeSp.coerceAtMost(22f) * settings.lineHeightMultiplier), androidx.compose.ui.unit.TextUnitType.Sp),
                color = palette.onBackground,
            )
        }
    }
}

@Composable
private fun KeyboardShortcutsDialog(
    onDismiss: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val shortcuts = listOf(
        "Ctrl + O" to "Import EPUB file",
        "Ctrl + F" to "Search inside current book",
        "Ctrl + T" to "Toggle Table of Contents",
        "Ctrl + B" to "Toggle bookmark at current chapter",
        "Ctrl + ," to "Open page colors & typography",
        "Ctrl + + / -" to "Adjust reading text size",
        "Ctrl + P" to "Print current chapter to PDF",
        "PageUp / PageDown" to "Turn page or switch chapter",
        "F11" to "Toggle distraction-free fullscreen",
        "F1 / Esc" to "Show or close shortcuts and panels",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .focusTarget()
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                },
        ) {
            LaunchedEffect(Unit) {
                runCatching { focusRequester.requestFocus() }
            }
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Keyboard Shortcuts",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    FolioTooltipIconButton(
                        tooltip = "Close",
                        icon = Icons.Outlined.Close,
                        contentDescription = "Close shortcuts",
                        onClick = onDismiss,
                    )
                }
                shortcuts.forEach { (keys, desc) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ) {
                            Text(
                                text = keys,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onDismiss,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.End)
                        .defaultMinSize(minHeight = 48.dp)
                        .pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Text("Done", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
