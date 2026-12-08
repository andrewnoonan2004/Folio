package com.droid.folio.ui.reader

import android.app.Activity
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.window.layout.FoldingFeature
import com.droid.folio.data.ReaderFontFamily
import com.droid.folio.data.ReaderSettings
import com.droid.folio.data.ReadingLayoutMode
import com.droid.folio.epub.ChapterPaginator
import com.droid.folio.epub.ContentBlock
import com.droid.folio.epub.EpubParser
import com.droid.folio.epub.ReaderPage
import com.droid.folio.epub.TextRun
import com.droid.folio.ui.components.ChapterPrintHelper
import com.droid.folio.ui.components.DraggableVerticalScrollbar
import com.droid.folio.ui.components.FolioTooltipIconButton
import com.droid.folio.ui.components.ResizableSplitDivider
import com.droid.folio.ui.theme.LocalPagePalette
import com.droid.folio.ui.theme.PagePalette
import com.droid.folio.ui.theme.PageTheme
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Adaptive distraction-free EPUB reader supporting continuous scroll, paginated pages,
 * desktop two-page spreads, foldable postures, resizable TOC/Search pane, and live page themes.
 */
@Composable
fun ReaderScreen(
    state: ReaderUiState,
    foldingFeature: FoldingFeature?,
    parser: EpubParser,
    onBack: () -> Unit,
    onToggleChrome: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenInNewWindow: (String) -> Unit,
    onTogglePanel: (ReaderPanel) -> Unit,
    onClosePanel: () -> Unit,
    onSelectChapter: (Int, Int) -> Unit,
    onSelectTocHref: (String) -> Unit,
    onNextChapter: () -> Unit,
    onPreviousChapter: () -> Unit,
    onVisibleBlockChanged: (Int) -> Unit,
    onStepPage: (Int, List<ReaderPage>, Boolean) -> Unit,
    onToggleBookmark: () -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSetPageTheme: (PageTheme) -> Unit,
    onToggleDynamicAccent: (Boolean) -> Unit,
    onSetFontFamily: (ReaderFontFamily) -> Unit,
    onSetLayoutMode: (ReadingLayoutMode) -> Unit,
    onSetFontSize: (Float) -> Unit,
    onAdjustFontSize: (Float) -> Unit,
    onSetLineHeight: (Float) -> Unit,
    onSetMargin: (Float) -> Unit,
    onSetJustified: (Boolean) -> Unit,
    onSetTocPaneWidth: (Float) -> Unit,
    onTextInputFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPagePalette.current
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val activity = context as? Activity
    val listState = rememberLazyListState()
    var overflowExpanded by remember { mutableStateOf(false) }

    val settings = state.settings
    val book = state.book
    val chapter = state.currentChapter

    LaunchedEffect(state.chapterIndex, state.blockIndex) {
        if (settings.readingLayoutMode == ReadingLayoutMode.CONTINUOUS_SCROLL &&
            chapter != null &&
            state.blockIndex in chapter.blocks.indices
        ) {
            listState.scrollToItem(state.blockIndex)
        }
    }

    LaunchedEffect(listState, state.chapterIndex, settings.readingLayoutMode) {
        if (settings.readingLayoutMode == ReadingLayoutMode.CONTINUOUS_SCROLL) {
            snapshotFlow { listState.firstVisibleItemIndex }
                .distinctUntilChanged()
                .collect { idx -> onVisibleBlockChanged(idx) }
        }
    }

    val isBookmarked by remember(state.bookmarks, state.chapterIndex, state.blockIndex) {
        derivedStateOf {
            state.bookmarks.any { it.chapterIndex == state.chapterIndex }
        }
    }

    val latestAdjustZoom by rememberUpdatedState(onAdjustFontSize)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .clipToBounds()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Scroll &&
                            (event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isMetaPressed)
                        ) {
                            val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            if (dy != 0f) {
                                latestAdjustZoom(if (dy < 0f) 1f else -1f)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var sawStylus = false
                    var accumZoom = 1f
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.any {
                                it.type == PointerType.Stylus || it.type == PointerType.Eraser
                            }
                        ) {
                            sawStylus = true
                        }
                        val activeTouch = event.changes.count {
                            it.pressed && !it.isConsumed && it.type == PointerType.Touch
                        }
                        if (!sawStylus && activeTouch >= 2) {
                            val zoom = event.calculateZoom()
                            if (zoom != 1f) {
                                accumZoom *= zoom
                                if (abs(accumZoom - 1f) >= 0.08f) {
                                    latestAdjustZoom(if (accumZoom > 1f) 1f else -1f)
                                    accumZoom = 1f
                                }
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        val totalWidthDp = maxWidth
        val totalHeightDp = maxHeight
        val isDesktopPaneWidth = totalWidthDp >= 840.dp
        val isVerticalHingeBook = foldingFeature?.let {
            it.state == FoldingFeature.State.HALF_OPENED &&
                it.orientation == FoldingFeature.Orientation.VERTICAL
        } ?: false
        val isHorizontalTabletop = foldingFeature?.let {
            it.state == FoldingFeature.State.HALF_OPENED &&
                it.orientation == FoldingFeature.Orientation.HORIZONTAL
        } ?: false

        val useTwoPageSpread = when {
            isVerticalHingeBook -> true
            settings.readingLayoutMode == ReadingLayoutMode.TWO_PAGE_SPREAD && totalWidthDp >= 900.dp -> true
            else -> false
        }
        val usePaginated = useTwoPageSpread || settings.readingLayoutMode == ReadingLayoutMode.PAGINATED

        val pages by remember(
            chapter,
            totalWidthDp,
            totalHeightDp,
            settings.fontSizeSp,
            settings.lineHeightMultiplier,
            useTwoPageSpread,
        ) {
            derivedStateOf {
                if (chapter == null || !usePaginated) {
                    emptyList()
                } else {
                    val colWidth = if (useTwoPageSpread) (totalWidthDp.value / 2f) - 48f else totalWidthDp.value - 48f
                    ChapterPaginator.paginateChapter(
                        chapter = chapter,
                        viewportWidthDp = colWidth,
                        viewportHeightDp = totalHeightDp.value - 120f,
                        fontSizeSp = settings.fontSizeSp,
                        lineHeightMultiplier = settings.lineHeightMultiplier,
                    )
                }
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Optional Tabletop split: top reading surface, bottom controls
            val contentWeight = if (isHorizontalTabletop) 0.55f else 1f
            Row(
                modifier = Modifier
                    .weight(contentWeight)
                    .fillMaxWidth(),
            ) {
                // Desktop resizable left side pane for TOC / Bookmarks / Search
                val showLeftSidePane = isDesktopPaneWidth &&
                    (state.activePanel == ReaderPanel.TOC ||
                        state.activePanel == ReaderPanel.BOOKMARKS ||
                        state.activePanel == ReaderPanel.SEARCH)

                if (showLeftSidePane && book != null) {
                    val maxAllowed = (totalWidthDp.value - 420f).coerceAtLeast(260f)
                    val clampedWidth = settings.tocPaneWidthDp.coerceIn(260f, maxAllowed)

                    Surface(
                        color = colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .width(clampedWidth.dp)
                            .fillMaxHeight(),
                    ) {
                        ReaderSidePanelContent(
                            panel = state.activePanel,
                            state = state,
                            onSwitchPanel = onTogglePanel,
                            onSelectTocHref = onSelectTocHref,
                            onSelectChapter = onSelectChapter,
                            onDeleteBookmark = onDeleteBookmark,
                            onSearchQueryChange = onSearchQueryChange,
                            onClose = onClosePanel,
                            onTextInputFocusChanged = onTextInputFocusChanged,
                        )
                    }

                    ResizableSplitDivider(
                        currentWidthDp = clampedWidth,
                        minWidthDp = 260f,
                        maxWidthDp = maxAllowed,
                        onWidthChange = onSetTocPaneWidth,
                    )
                }

                // Primary Reading Area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(palette.background),
                ) {
                    when {
                        state.isLoading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularWavyProgressIndicator(color = colorScheme.primary)
                            }
                        }
                        state.errorMessage != null -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = state.errorMessage,
                                    color = colorScheme.error,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                        chapter != null && book != null -> {
                            val epubFile = remember(state.bookRecord?.filePath) {
                                state.bookRecord?.filePath?.let { File(it) }
                            }
                            if (usePaginated) {
                                PaginatedReaderContent(
                                    pages = pages,
                                    currentPageIndex = state.pageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0)),
                                    isSpread = useTwoPageSpread,
                                    epubFile = epubFile,
                                    parser = parser,
                                    settings = settings,
                                    palette = palette,
                                    onToggleChrome = onToggleChrome,
                                    onStepPage = { delta -> onStepPage(delta, pages, useTwoPageSpread) },
                                )
                            } else {
                                ContinuousReaderContent(
                                    blocks = chapter.blocks,
                                    listState = listState,
                                    epubFile = epubFile,
                                    parser = parser,
                                    settings = settings,
                                    palette = palette,
                                    topPaddingDp = if (state.showChrome) 72.dp else 28.dp,
                                    bottomPaddingDp = if (state.showChrome) 88.dp else 36.dp,
                                    onToggleChrome = onToggleChrome,
                                )
                            }
                        }
                    }

                    // Top Floating Translucent Chrome
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.showChrome && !isHorizontalTabletop,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it },
                        modifier = Modifier.align(Alignment.TopCenter),
                    ) {
                        ReaderTopBar(
                            chapterTitle = chapter?.title ?: state.bookRecord?.title.orEmpty(),
                            isBookmarked = isBookmarked,
                            isFullscreen = state.isFullscreen,
                            overflowExpanded = overflowExpanded,
                            onOverflowToggle = { overflowExpanded = it },
                            onBack = onBack,
                            onToc = { onTogglePanel(ReaderPanel.TOC) },
                            onSearch = { onTogglePanel(ReaderPanel.SEARCH) },
                            onBookmark = onToggleBookmark,
                            onAppearance = { onTogglePanel(ReaderPanel.APPEARANCE) },
                            onPrint = {
                                overflowExpanded = false
                                if (activity != null && chapter != null && state.bookRecord != null) {
                                    ChapterPrintHelper.printChapter(
                                        activity = activity,
                                        bookTitle = state.bookRecord.title,
                                        chapter = chapter,
                                    )
                                }
                            },
                            onOpenInNewWindow = {
                                overflowExpanded = false
                                state.bookRecord?.id?.let(onOpenInNewWindow)
                            },
                            onToggleFullscreen = {
                                overflowExpanded = false
                                onToggleFullscreen()
                            },
                        )
                    }

                    // Bottom Floating Progress & Chapter Scrubber (unless in tabletop posture)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.showChrome && !isHorizontalTabletop,
                        enter = fadeIn() + slideInVertically { it },
                        exit = fadeOut() + slideOutVertically { it },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        ReaderBottomBar(
                            state = state,
                            pagesCount = pages.size,
                            usePaginated = usePaginated,
                            onPreviousChapter = {
                                if (usePaginated) onStepPage(-1, pages, useTwoPageSpread) else onPreviousChapter()
                            },
                            onNextChapter = {
                                if (usePaginated) onStepPage(1, pages, useTwoPageSpread) else onNextChapter()
                            },
                            onSelectChapter = { idx -> onSelectChapter(idx, 0) },
                        )
                    }
                }

                // Desktop live-preview Appearance card
                if (isDesktopPaneWidth && state.activePanel == ReaderPanel.APPEARANCE) {
                    VerticalDivider(color = colorScheme.outlineVariant)
                    Surface(
                        color = colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .width(340.dp)
                            .fillMaxHeight(),
                    ) {
                        AppearancePanelContent(
                            settings = settings,
                            onSelectPageTheme = onSetPageTheme,
                            onToggleDynamicAccent = onToggleDynamicAccent,
                            onSelectFontFamily = onSetFontFamily,
                            onSelectLayoutMode = onSetLayoutMode,
                            onFontSizeChange = onSetFontSize,
                            onLineHeightChange = onSetLineHeight,
                            onMarginChange = onSetMargin,
                            onJustifiedChange = onSetJustified,
                            onClose = onClosePanel,
                        )
                    }
                }
            }

            // Tabletop lower half: controls & chapter progress
            if (isHorizontalTabletop) {
                HorizontalDivider(color = colorScheme.outlineVariant)
                Surface(
                    color = colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        ReaderTopBar(
                            chapterTitle = chapter?.title ?: state.bookRecord?.title.orEmpty(),
                            isBookmarked = isBookmarked,
                            isFullscreen = state.isFullscreen,
                            overflowExpanded = overflowExpanded,
                            onOverflowToggle = { overflowExpanded = it },
                            onBack = onBack,
                            onToc = { onTogglePanel(ReaderPanel.TOC) },
                            onSearch = { onTogglePanel(ReaderPanel.SEARCH) },
                            onBookmark = onToggleBookmark,
                            onAppearance = { onTogglePanel(ReaderPanel.APPEARANCE) },
                            onPrint = {
                                overflowExpanded = false
                                if (activity != null && chapter != null && state.bookRecord != null) {
                                    ChapterPrintHelper.printChapter(activity, state.bookRecord.title, chapter)
                                }
                            },
                            onOpenInNewWindow = {
                                overflowExpanded = false
                                state.bookRecord?.id?.let(onOpenInNewWindow)
                            },
                            onToggleFullscreen = {
                                overflowExpanded = false
                                onToggleFullscreen()
                            },
                        )
                        ReaderBottomBar(
                            state = state,
                            pagesCount = pages.size,
                            usePaginated = usePaginated,
                            onPreviousChapter = {
                                if (usePaginated) onStepPage(-1, pages, useTwoPageSpread) else onPreviousChapter()
                            },
                            onNextChapter = {
                                if (usePaginated) onStepPage(1, pages, useTwoPageSpread) else onNextChapter()
                            },
                            onSelectChapter = { idx -> onSelectChapter(idx, 0) },
                        )
                    }
                }
            }
        }

        // Compact & medium screen modal bottom sheets for Appearance, TOC, Bookmarks, and Search
        if (!isDesktopPaneWidth && state.activePanel != ReaderPanel.NONE) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = onClosePanel,
                sheetState = sheetState,
                sheetMaxWidth = 640.dp,
            ) {
                if (state.activePanel == ReaderPanel.APPEARANCE) {
                    AppearancePanelContent(
                        settings = settings,
                        onSelectPageTheme = onSetPageTheme,
                        onToggleDynamicAccent = onToggleDynamicAccent,
                        onSelectFontFamily = onSetFontFamily,
                        onSelectLayoutMode = onSetLayoutMode,
                        onFontSizeChange = onSetFontSize,
                        onLineHeightChange = onSetLineHeight,
                        onMarginChange = onSetMargin,
                        onJustifiedChange = onSetJustified,
                        onClose = onClosePanel,
                    )
                } else {
                    ReaderSidePanelContent(
                        panel = state.activePanel,
                        state = state,
                        onSwitchPanel = onTogglePanel,
                        onSelectTocHref = { href ->
                            onSelectTocHref(href)
                            onClosePanel()
                        },
                        onSelectChapter = { ch, blk ->
                            onSelectChapter(ch, blk)
                            onClosePanel()
                        },
                        onDeleteBookmark = onDeleteBookmark,
                        onSearchQueryChange = onSearchQueryChange,
                        onClose = onClosePanel,
                        onTextInputFocusChanged = onTextInputFocusChanged,
                        modifier = Modifier.height(480.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderTopBar(
    chapterTitle: String,
    isBookmarked: Boolean,
    isFullscreen: Boolean,
    overflowExpanded: Boolean,
    onOverflowToggle: (Boolean) -> Unit,
    onBack: () -> Unit,
    onToc: () -> Unit,
    onSearch: () -> Unit,
    onBookmark: () -> Unit,
    onAppearance: () -> Unit,
    onPrint: () -> Unit,
    onOpenInNewWindow: () -> Unit,
    onToggleFullscreen: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val palette = LocalPagePalette.current
    val menuFocusRequester = remember { FocusRequester() }

    Surface(
        color = palette.surfaceElevated.copy(alpha = 0.94f),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FolioTooltipIconButton(
                tooltip = "Back to library",
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back to library",
                onClick = onBack,
                tint = palette.onBackground,
            )
            Text(
                text = chapterTitle,
                style = MaterialTheme.typography.titleMedium,
                color = palette.onBackground,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            FolioTooltipIconButton(
                tooltip = "Contents",
                icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                contentDescription = "Contents",
                onClick = onToc,
                tint = palette.onBackground,
            )
            FolioTooltipIconButton(
                tooltip = "Search book",
                icon = Icons.Outlined.Search,
                contentDescription = "Search book",
                onClick = onSearch,
                tint = palette.onBackground,
            )
            FolioTooltipIconButton(
                tooltip = if (isBookmarked) "Remove bookmark" else "Add bookmark",
                icon = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = if (isBookmarked) "Remove bookmark" else "Add bookmark",
                onClick = onBookmark,
                tint = if (isBookmarked) colorScheme.primary else palette.onBackground,
            )
            FolioTooltipIconButton(
                tooltip = "Page color & typography",
                icon = Icons.Outlined.Palette,
                contentDescription = "Page color and typography",
                onClick = onAppearance,
                tint = colorScheme.primary,
            )

            Box {
                FolioTooltipIconButton(
                    tooltip = "More actions",
                    icon = Icons.Outlined.MoreVert,
                    contentDescription = "More actions",
                    onClick = { onOverflowToggle(true) },
                    tint = palette.onBackground,
                )
                DropdownMenu(
                    expanded = overflowExpanded,
                    onDismissRequest = { onOverflowToggle(false) },
                    modifier = Modifier
                        .focusRequester(menuFocusRequester)
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                                onOverflowToggle(false)
                                true
                            } else {
                                false
                            }
                        },
                ) {
                    LaunchedEffect(overflowExpanded) {
                        if (overflowExpanded) runCatching { menuFocusRequester.requestFocus() }
                    }
                    DropdownMenuItem(
                        text = { Text("Print Chapter") },
                        leadingIcon = { Icon(Icons.Outlined.Print, contentDescription = null) },
                        onClick = onPrint,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                    DropdownMenuItem(
                        text = { Text("Open in New Window") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
                        onClick = onOpenInNewWindow,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                    DropdownMenuItem(
                        text = { Text(if (isFullscreen) "Exit Fullscreen" else "Fullscreen") },
                        leadingIcon = {
                            Icon(
                                if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                contentDescription = null,
                            )
                        },
                        onClick = onToggleFullscreen,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderBottomBar(
    state: ReaderUiState,
    pagesCount: Int,
    usePaginated: Boolean,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onSelectChapter: (Int) -> Unit,
) {
    val palette = LocalPagePalette.current
    val colorScheme = MaterialTheme.colorScheme
    val totalChapters = state.book?.chapters?.size ?: 1
    val pct = (state.progressFraction * 100f).roundToInt().coerceIn(0, 100)

    Surface(
        color = palette.surfaceElevated.copy(alpha = 0.94f),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FolioTooltipIconButton(
                    tooltip = "Previous",
                    icon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = "Previous",
                    onClick = onPreviousChapter,
                    tint = palette.onBackground,
                )
                LinearWavyProgressIndicator(
                    progress = { state.progressFraction.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp),
                    color = colorScheme.primary,
                    trackColor = palette.divider,
                )
                FolioTooltipIconButton(
                    tooltip = "Next",
                    icon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = "Next",
                    onClick = onNextChapter,
                    tint = palette.onBackground,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val chapterLabel = "Chapter ${state.chapterIndex + 1} of $totalChapters"
                val pageLabel = if (usePaginated && pagesCount > 0) {
                    " \u2022 Page ${state.pageIndex + 1}/$pagesCount"
                } else {
                    ""
                }
                Text(
                    text = "$chapterLabel$pageLabel",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.onBackgroundMuted,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (totalChapters > 1) {
                    Slider(
                        value = state.chapterIndex.toFloat(),
                        onValueChange = { onSelectChapter(it.roundToInt()) },
                        valueRange = 0f..(totalChapters - 1).toFloat(),
                        steps = (totalChapters - 2).coerceAtLeast(0),
                        modifier = Modifier
                            .widthIn(max = 180.dp)
                            .padding(horizontal = 8.dp),
                    )
                }
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun ContinuousReaderContent(
    blocks: List<ContentBlock>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    epubFile: File?,
    parser: EpubParser,
    settings: ReaderSettings,
    palette: PagePalette,
    topPaddingDp: androidx.compose.ui.unit.Dp,
    bottomPaddingDp: androidx.compose.ui.unit.Dp,
    onToggleChrome: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = onToggleChrome,
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = settings.horizontalMarginDp.dp,
                    end = settings.horizontalMarginDp.dp,
                    top = topPaddingDp,
                    bottom = bottomPaddingDp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
            ) {
                itemsIndexed(blocks) { _, block ->
                    RenderContentBlock(
                        block = block,
                        epubFile = epubFile,
                        parser = parser,
                        settings = settings,
                        palette = palette,
                    )
                }
            }
        }
        DraggableVerticalScrollbar(
            listState = listState,
            thumbColor = palette.onBackgroundMuted.copy(alpha = 0.38f),
        )
    }
}

@Composable
private fun PaginatedReaderContent(
    pages: List<ReaderPage>,
    currentPageIndex: Int,
    isSpread: Boolean,
    epubFile: File?,
    parser: EpubParser,
    settings: ReaderSettings,
    palette: PagePalette,
    onToggleChrome: () -> Unit,
    onStepPage: (Int) -> Unit,
) {
    val spreads = remember(pages) { ChapterPaginator.pairIntoSpreads(pages) }
    val spreadIdx = (currentPageIndex / 2).coerceIn(0, (spreads.size - 1).coerceAtLeast(0))
    val activePage = pages.getOrNull(currentPageIndex)
    val activeSpread = spreads.getOrNull(spreadIdx)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = settings.horizontalMarginDp.dp, vertical = 68.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Left tap zone (previous page)
        Box(
            modifier = Modifier
                .width(56.dp)
                .fillMaxHeight()
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = { onStepPage(-1) },
                ),
        )

        if (isSpread && activeSpread != null) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleChrome,
                    ),
                horizontalArrangement = Arrangement.spacedBy(36.dp),
            ) {
                PageColumn(
                    page = activeSpread.left,
                    epubFile = epubFile,
                    parser = parser,
                    settings = settings,
                    palette = palette,
                    modifier = Modifier.weight(1f),
                )
                VerticalDivider(color = palette.divider, modifier = Modifier.fillMaxHeight())
                Box(modifier = Modifier.weight(1f)) {
                    activeSpread.right?.let { rightPage ->
                        PageColumn(
                            page = rightPage,
                            epubFile = epubFile,
                            parser = parser,
                            settings = settings,
                            palette = palette,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        } else if (activePage != null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleChrome,
                    ),
                contentAlignment = Alignment.TopCenter,
            ) {
                PageColumn(
                    page = activePage,
                    epubFile = epubFile,
                    parser = parser,
                    settings = settings,
                    palette = palette,
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize(),
                )
            }
        } else {
            Spacer(Modifier.weight(1f))
        }

        // Right tap zone (next page)
        Box(
            modifier = Modifier
                .width(56.dp)
                .fillMaxHeight()
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = { onStepPage(1) },
                ),
        )
    }
}

@Composable
private fun PageColumn(
    page: ReaderPage,
    epubFile: File?,
    parser: EpubParser,
    settings: ReaderSettings,
    palette: PagePalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        page.blocks.forEach { block ->
            RenderContentBlock(
                block = block,
                epubFile = epubFile,
                parser = parser,
                settings = settings,
                palette = palette,
            )
        }
    }
}

@Composable
private fun RenderContentBlock(
    block: ContentBlock,
    epubFile: File?,
    parser: EpubParser,
    settings: ReaderSettings,
    palette: PagePalette,
) {
    val fontFamily = when (settings.fontFamily) {
        ReaderFontFamily.SERIF -> FontFamily.Serif
        ReaderFontFamily.SANS_SERIF -> FontFamily.SansSerif
        ReaderFontFamily.MONOSPACE -> FontFamily.Monospace
    }
    val bodyLineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp
    val textAlign = if (settings.textJustified) TextAlign.Justify else TextAlign.Start
    val accent = MaterialTheme.colorScheme.primary

    when (block) {
        is ContentBlock.Heading -> {
            val scale = when (block.level) {
                1 -> 1.55f
                2 -> 1.3f
                else -> 1.15f
            }
            SelectableProseBlock(
                text = AnnotatedString(block.text),
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (settings.fontSizeSp * scale).sp,
                    lineHeight = (settings.fontSizeSp * scale * 1.25f).sp,
                    color = palette.onBackground,
                ),
                palette = palette,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
        }
        is ContentBlock.Paragraph -> {
            val annotated = remember(block.runs, palette, accent) {
                buildStyledAnnotatedString(block.runs, palette.onBackground, accent)
            }
            SelectableProseBlock(
                text = annotated,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontSize = settings.fontSizeSp.sp,
                    lineHeight = bodyLineHeight,
                    color = palette.onBackground,
                    textAlign = textAlign,
                ),
                palette = palette,
            )
        }
        is ContentBlock.Blockquote -> {
            val annotated = remember(block.runs, palette, accent) {
                buildStyledAnnotatedString(block.runs, palette.onBackgroundMuted, accent)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(36.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
                Spacer(Modifier.width(14.dp))
                SelectableProseBlock(
                    text = annotated,
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = settings.fontSizeSp.sp,
                        lineHeight = bodyLineHeight,
                        color = palette.onBackgroundMuted,
                    ),
                    palette = palette,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        is ContentBlock.ListBlock -> {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 12.dp),
            ) {
                block.items.forEachIndexed { idx, runs ->
                    val prefix = if (block.ordered) "${idx + 1}. " else "\u2022 "
                    val annotated = remember(runs, prefix, palette, accent) {
                        buildAnnotatedString {
                            append(prefix)
                            append(buildStyledAnnotatedString(runs, palette.onBackground, accent))
                        }
                    }
                    SelectableProseBlock(
                        text = annotated,
                        style = TextStyle(
                            fontFamily = fontFamily,
                            fontSize = settings.fontSizeSp.sp,
                            lineHeight = bodyLineHeight,
                            color = palette.onBackground,
                        ),
                        palette = palette,
                    )
                }
            }
        }
        is ContentBlock.ImageBlock -> {
            val bitmap = remember(epubFile?.absolutePath, block.entryPath) {
                epubFile?.let { file ->
                    parser.extractEntryBytes(file, block.entryPath)?.let { bytes ->
                        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
                    }
                }
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = block.altText.ifBlank { "Book illustration" },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp)),
                )
            }
        }
        ContentBlock.Divider -> {
            HorizontalDivider(
                color = palette.divider,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
    }
}

/**
 * Copyable prose block using a `readOnly = true` [BasicTextField] with `PointerEventPass.Initial`
 * triple-click paragraph selection and `Ctrl+C` ClipboardManager export.
 */
@Composable
private fun SelectableProseBlock(
    text: AnnotatedString,
    style: TextStyle,
    palette: PagePalette,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val viewConfig = LocalViewConfiguration.current
    var tfv by remember(text) { mutableStateOf(TextFieldValue(text)) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var tapCount by remember { mutableIntStateOf(0) }

    val selectionColors = TextSelectionColors(
        handleColor = MaterialTheme.colorScheme.primary,
        backgroundColor = palette.selectionTint,
    )

    CompositionLocalProvider(LocalTextSelectionColors provides selectionColors) {
        BasicTextField(
            value = tfv,
            onValueChange = { updated ->
                // Preserve read-only text while allowing selection changes
                tfv = updated.copy(annotatedString = text)
            },
            readOnly = true,
            textStyle = style,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .pointerHoverIcon(PointerIcon.Text)
                .pointerInput(text, viewConfig) {
                    awaitEachGesture {
                        var selectFullParagraphOnUp = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull() ?: break
                            if (event.type == PointerEventType.Press && event.buttons.isPrimaryPressed) {
                                val now = System.currentTimeMillis()
                                val timeout = viewConfig.doubleTapTimeoutMillis
                                tapCount = if (now - lastTapTimeMs <= timeout) tapCount + 1 else 1
                                lastTapTimeMs = now
                                if (tapCount >= 3) {
                                    tapCount = 0
                                    selectFullParagraphOnUp = true
                                    change.consume()
                                }
                            } else if (event.type == PointerEventType.Release && selectFullParagraphOnUp) {
                                selectFullParagraphOnUp = false
                                change.consume()
                                tfv = tfv.copy(selection = TextRange(0, text.length))
                            }
                            if (event.changes.none { it.pressed } && !selectFullParagraphOnUp) break
                        }
                    }
                }
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown &&
                        keyEvent.key == Key.C &&
                        (keyEvent.isCtrlPressed || keyEvent.isMetaPressed)
                    ) {
                        val sel = tfv.selection
                        if (!sel.collapsed) {
                            val min = sel.min.coerceIn(0, text.length)
                            val max = sel.max.coerceIn(0, text.length)
                            clipboard.setText(AnnotatedString(text.text.substring(min, max)))
                            true
                        } else {
                            false
                        }
                    } else {
                        false
                    }
                },
        )
    }
}

private fun buildStyledAnnotatedString(
    runs: List<TextRun>,
    baseColor: androidx.compose.ui.graphics.Color,
    linkColor: androidx.compose.ui.graphics.Color,
): AnnotatedString = buildAnnotatedString {
    for (run in runs) {
        val style = SpanStyle(
            color = if (run.linkHref != null) linkColor else baseColor,
            fontWeight = if (run.isBold) FontWeight.Bold else null,
            fontStyle = if (run.isItalic) FontStyle.Italic else null,
            fontFamily = if (run.isCode) FontFamily.Monospace else null,
            textDecoration = if (run.linkHref != null) TextDecoration.Underline else null,
        )
        withStyle(style) {
            append(run.text)
        }
    }
}

@Composable
private fun ReaderSidePanelContent(
    panel: ReaderPanel,
    state: ReaderUiState,
    onSwitchPanel: (ReaderPanel) -> Unit,
    onSelectTocHref: (String) -> Unit,
    onSelectChapter: (Int, Int) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onTextInputFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val tocListState = rememberLazyListState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                ReaderPanel.TOC to "Contents",
                ReaderPanel.BOOKMARKS to "Saved",
                ReaderPanel.SEARCH to "Search",
            ).forEach { (tab, label) ->
                val selected = panel == tab
                Surface(
                    onClick = { if (!selected) onSwitchPanel(tab) },
                    shape = CircleShape,
                    color = if (selected) colorScheme.secondaryContainer else colorScheme.surfaceContainer,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            FolioTooltipIconButton(
                tooltip = "Close panel",
                icon = Icons.Outlined.Close,
                contentDescription = "Close panel",
                onClick = onClose,
            )
        }

        when (panel) {
            ReaderPanel.TOC -> {
                val toc = state.book?.toc.orEmpty()
                val currentHref = state.currentChapter?.href
                Row(modifier = Modifier.weight(1f)) {
                    LazyColumn(
                        state = tocListState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(toc) { entry ->
                            val isActive = entry.href == currentHref
                            Surface(
                                onClick = { onSelectTocHref(entry.href) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isActive) {
                                    colorScheme.secondaryContainer
                                } else {
                                    colorScheme.surfaceContainerLow
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .pointerHoverIcon(PointerIcon.Hand),
                            ) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isActive) colorScheme.onSecondaryContainer else colorScheme.onSurface,
                                    modifier = Modifier.padding(
                                        start = (14 + entry.level * 12).dp,
                                        end = 14.dp,
                                        top = 12.dp,
                                        bottom = 12.dp,
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    DraggableVerticalScrollbar(listState = tocListState)
                }
            }

            ReaderPanel.BOOKMARKS -> {
                if (state.bookmarks.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No bookmarks in this book yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.bookmarks, key = { it.id }) { bm ->
                            Surface(
                                onClick = { onSelectChapter(bm.chapterIndex, bm.blockIndex) },
                                shape = RoundedCornerShape(12.dp),
                                color = colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .pointerHoverIcon(PointerIcon.Hand),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bm.chapterTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = bm.excerpt,
                                            style = MaterialTheme.typography.bodyMedium,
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
                }
            }

            ReaderPanel.SEARCH -> {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Find in book") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .onFocusChanged { onTextInputFocusChanged(it.isFocused) },
                )
                if (state.searchQuery.length >= 2 && state.searchResults.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No matches found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.searchResults) { match ->
                            Surface(
                                onClick = { onSelectChapter(match.chapterIndex, match.blockIndex) },
                                shape = RoundedCornerShape(12.dp),
                                color = colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .pointerHoverIcon(PointerIcon.Hand),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = match.chapterTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = match.snippet,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ReaderPanel.APPEARANCE, ReaderPanel.NONE -> Unit
        }
    }
}
