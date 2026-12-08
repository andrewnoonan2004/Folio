package com.droid.folio.ui.library

import android.content.ClipData
import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.droid.folio.data.BookRecord
import com.droid.folio.data.LibrarySortOrder
import com.droid.folio.data.LibraryViewMode
import com.droid.folio.data.ReadingProgress
import com.droid.folio.ui.components.DraggableGridScrollbar
import com.droid.folio.ui.components.DraggableVerticalScrollbar
import com.droid.folio.ui.components.FolioTooltipIconButton
import com.droid.folio.ui.components.PointerAnchoredContextMenu
import java.io.File
import kotlin.math.roundToInt

/**
 * Minimalist, adaptive library screen with Continue Reading hero, search, sort chips,
 * Grid/List view switch, multi-selection, right-click context menu, and drag-out EPUB sharing.
 */
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    isCompactWidth: Boolean,
    onOpenBook: (String) -> Unit,
    onOpenInNewWindow: (String) -> Unit,
    onImportClick: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortOrderChange: (LibrarySortOrder) -> Unit,
    onViewModeChange: (LibraryViewMode) -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectRangeTo: (String) -> Unit,
    onClearSelection: () -> Unit,
    onDeleteBook: (String) -> Unit,
    onDeleteSelected: () -> Unit,
    onTextInputFocusChanged: (Boolean) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    var contextMenuBook by remember { mutableStateOf<BookRecord?>(null) }
    var contextMenuOffset by remember { mutableStateOf(IntOffset.Zero) }

    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()

    Surface(
        modifier = modifier.fillMaxSize(),
        shape = if (isCompactWidth) RoundedCornerShape(0.dp) else RoundedCornerShape(20.dp),
        color = colorScheme.surfaceContainerLowest,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 600.dp
            val showHero = !isCompactWidth || state.searchQuery.isBlank()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (isWide) 24.dp else 16.dp, vertical = 16.dp),
            ) {
                // Header row: single primary CTA + concise title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Folio",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (state.selectedBookIds.isNotEmpty()) {
                        Text(
                            text = "${state.selectedBookIds.size} selected",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                        )
                        FolioTooltipIconButton(
                            tooltip = "Delete selected",
                            icon = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete selected",
                            onClick = onDeleteSelected,
                            tint = colorScheme.error,
                        )
                        FolioTooltipIconButton(
                            tooltip = "Clear selection",
                            icon = Icons.Outlined.Close,
                            contentDescription = "Clear selection",
                            onClick = onClearSelection,
                        )
                    }

                    FolioTooltipIconButton(
                        tooltip = if (state.viewMode == LibraryViewMode.GRID) "List view" else "Grid view",
                        icon = if (state.viewMode == LibraryViewMode.GRID) {
                            Icons.AutoMirrored.Outlined.ViewList
                        } else {
                            Icons.Outlined.GridView
                        },
                        contentDescription = if (state.viewMode == LibraryViewMode.GRID) "List view" else "Grid view",
                        onClick = {
                            val next = if (state.viewMode == LibraryViewMode.GRID) {
                                LibraryViewMode.LIST
                            } else {
                                LibraryViewMode.GRID
                            }
                            onViewModeChange(next)
                        },
                    )

                    Button(
                        onClick = onImportClick,
                        shape = CircleShape,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Import", maxLines = 1, softWrap = false)
                    }
                }

                // Status / error banner
                val bannerText = state.errorMessage ?: state.statusMessage
                if (bannerText != null) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = if (state.errorMessage != null) {
                            colorScheme.errorContainer
                        } else {
                            colorScheme.secondaryContainer
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = bannerText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (state.errorMessage != null) {
                                    colorScheme.onErrorContainer
                                } else {
                                    colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.weight(1f),
                            )
                            FolioTooltipIconButton(
                                tooltip = "Dismiss",
                                icon = Icons.Outlined.Close,
                                contentDescription = "Dismiss message",
                                onClick = onDismissBanner,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Search + sort row (capped <= 2 header rows above list)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Search title or author") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                FolioTooltipIconButton(
                                    tooltip = "Clear search",
                                    icon = Icons.Outlined.Close,
                                    contentDescription = "Clear search",
                                    onClick = { onSearchQueryChange("") },
                                )
                            }
                        },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier
                            .widthIn(max = 480.dp)
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .onFocusChanged { onTextInputFocusChanged(it.isFocused) },
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items(LibrarySortOrder.entries) { order ->
                            FilterChip(
                                selected = state.sortOrder == order,
                                onClick = { onSortOrderChange(order) },
                                label = {
                                    Text(
                                        text = order.label,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .pointerHoverIcon(PointerIcon.Hand),
                            )
                        }
                    }
                }

                // Continue Reading card (kept compact so library list stays >= 50% height on compact phones)
                if (showHero && state.continueBook != null) {
                    Spacer(Modifier.height(10.dp))
                    ContinueReadingCard(
                        book = state.continueBook,
                        progress = state.progressByBook[state.continueBook.id],
                        isCompact = isCompactWidth,
                        onOpen = { onOpenBook(state.continueBook.id) },
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Primary Library Content (takes remaining weight >= 50% on phone viewports)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    if (state.filteredBooks.isEmpty()) {
                        EmptyLibraryState(
                            hasQuery = state.searchQuery.isNotBlank(),
                            onImportClick = onImportClick,
                            onClearSearch = { onSearchQueryChange("") },
                        )
                    } else if (state.viewMode == LibraryViewMode.GRID) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            LazyVerticalGrid(
                                state = gridState,
                                columns = GridCells.Adaptive(minSize = if (isWide) 156.dp else 132.dp),
                                contentPadding = PaddingValues(bottom = 24.dp, end = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            ) {
                                items(state.filteredBooks, key = { it.id }) { book ->
                                    BookGridItem(
                                        book = book,
                                        progress = state.progressByBook[book.id],
                                        isSelected = book.id in state.selectedBookIds,
                                        selectedBooks = state.allBooks.filter { it.id in state.selectedBookIds },
                                        onPrimaryClick = { isCtrl, isShift ->
                                            when {
                                                isShift -> onSelectRangeTo(book.id)
                                                isCtrl -> onToggleSelection(book.id)
                                                else -> onOpenBook(book.id)
                                            }
                                        },
                                        onShowContextMenu = { offset ->
                                            contextMenuBook = book
                                            contextMenuOffset = offset
                                        },
                                    )
                                }
                            }
                            DraggableGridScrollbar(gridState = gridState)
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(bottom = 24.dp, end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            ) {
                                items(state.filteredBooks, key = { it.id }) { book ->
                                    BookListItem(
                                        book = book,
                                        progress = state.progressByBook[book.id],
                                        isSelected = book.id in state.selectedBookIds,
                                        selectedBooks = state.allBooks.filter { it.id in state.selectedBookIds },
                                        onPrimaryClick = { isCtrl, isShift ->
                                            when {
                                                isShift -> onSelectRangeTo(book.id)
                                                isCtrl -> onToggleSelection(book.id)
                                                else -> onOpenBook(book.id)
                                            }
                                        },
                                        onShowContextMenu = { offset ->
                                            contextMenuBook = book
                                            contextMenuOffset = offset
                                        },
                                    )
                                }
                            }
                            DraggableVerticalScrollbar(listState = listState)
                        }
                    }

                    contextMenuBook?.let { menuBook ->
                        PointerAnchoredContextMenu(
                            expanded = true,
                            anchorOffset = contextMenuOffset,
                            onDismissRequest = { contextMenuBook = null },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Open") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null) },
                                onClick = {
                                    contextMenuBook = null
                                    onOpenBook(menuBook.id)
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            )
                            DropdownMenuItem(
                                text = { Text("Open in New Window") },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                                },
                                onClick = {
                                    contextMenuBook = null
                                    onOpenInNewWindow(menuBook.id)
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            )
                            DropdownMenuItem(
                                text = { Text("Select") },
                                leadingIcon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null) },
                                onClick = {
                                    contextMenuBook = null
                                    onToggleSelection(menuBook.id)
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            )
                            DropdownMenuItem(
                                text = { Text("Remove from Library") },
                                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                                onClick = {
                                    contextMenuBook = null
                                    onDeleteBook(menuBook.id)
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(
    book: BookRecord,
    progress: ReadingProgress?,
    isCompact: Boolean,
    onOpen: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pct = ((progress?.progressFraction ?: 0f) * 100f).roundToInt().coerceIn(0, 100)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Surface(
        onClick = onOpen,
        interactionSource = interaction,
        shape = RoundedCornerShape(18.dp),
        color = if (hovered) colorScheme.secondaryContainer else colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .pointerHoverIcon(PointerIcon.Hand),
    ) {
        Row(
            modifier = Modifier.padding(if (isCompact) 12.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BookCoverThumbnail(
                coverPath = book.coverPath,
                title = book.title,
                modifier = Modifier
                    .width(if (isCompact) 46.dp else 58.dp)
                    .aspectRatio(0.68f),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "CONTINUE READING",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.primary,
                    maxLines = 1,
                )
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = book.author,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LinearWavyProgressIndicator(
                        progress = { (progress?.progressFraction ?: 0f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .weight(1f)
                            .height(8.dp),
                        color = colorScheme.primary,
                        trackColor = colorScheme.surfaceContainerHighest,
                    )
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookGridItem(
    book: BookRecord,
    progress: ReadingProgress?,
    isSelected: Boolean,
    selectedBooks: List<BookRecord>,
    onPrimaryClick: (isCtrl: Boolean, isShift: Boolean) -> Unit,
    onShowContextMenu: (IntOffset) -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var cardOrigin by remember { mutableStateOf(IntOffset.Zero) }
    var lastModifiers by remember { mutableStateOf(Pair(false, false)) }
    val currentSelection by rememberUpdatedState(selectedBooks)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = when {
            isSelected -> colorScheme.secondaryContainer
            hovered -> colorScheme.surfaceContainerHigh
            else -> colorScheme.surfaceContainerLow
        },
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                val p = coords.positionInRoot()
                cardOrigin = IntOffset(p.x.roundToInt(), p.y.roundToInt())
            }
            .hoverable(interaction)
            .then(
                if (isSelected) {
                    Modifier.border(2.dp, colorScheme.primary, RoundedCornerShape(16.dp))
                } else {
                    Modifier
                },
            ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerHoverIcon(PointerIcon.Hand)
                    .pointerInput(book.id) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type == PointerEventType.Press) {
                                    lastModifiers = Pair(
                                        event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isMetaPressed,
                                        event.keyboardModifiers.isShiftPressed,
                                    )
                                    if (event.buttons.isSecondaryPressed) {
                                        val pos = event.changes.firstOrNull()?.position
                                        val offset = if (pos != null) {
                                            IntOffset(
                                                cardOrigin.x + pos.x.roundToInt(),
                                                cardOrigin.y + pos.y.roundToInt(),
                                            )
                                        } else {
                                            cardOrigin
                                        }
                                        onShowContextMenu(offset)
                                    }
                                }
                            }
                        }
                    }
                    .combinedClickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { onPrimaryClick(lastModifiers.first, lastModifiers.second) },
                        onLongClick = { onShowContextMenu(cardOrigin) },
                    )
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                BookCoverThumbnail(
                    coverPath = book.coverPath,
                    title = book.title,
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(0.70f),
                )
            }

                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = book.author,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val pct = ((progress?.progressFraction ?: 0f) * 100f).roundToInt().coerceIn(0, 100)
                Text(
                    text = if (progress != null) "$pct%" else "${book.chapterCount} ch",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    softWrap = false,
                )

                // >= 48.dp drag grip sibling outside combinedClickable & never inside TooltipBox
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .dragAndDropSource(
                            transferData = {
                                buildBookDragData(context, book, currentSelection)
                            },
                        )
                        .semantics { contentDescription = "Drag ${book.title}" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DragIndicator,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    )
                }

                IconButton(
                    onClick = { onShowContextMenu(cardOrigin) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Book options for ${book.title}",
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookListItem(
    book: BookRecord,
    progress: ReadingProgress?,
    isSelected: Boolean,
    selectedBooks: List<BookRecord>,
    onPrimaryClick: (isCtrl: Boolean, isShift: Boolean) -> Unit,
    onShowContextMenu: (IntOffset) -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var rowOrigin by remember { mutableStateOf(IntOffset.Zero) }
    var lastModifiers by remember { mutableStateOf(Pair(false, false)) }
    val currentSelection by rememberUpdatedState(selectedBooks)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            isSelected -> colorScheme.secondaryContainer
            hovered -> colorScheme.surfaceContainerHigh
            else -> colorScheme.surfaceContainerLow
        },
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .onGloballyPositioned { coords ->
                val p = coords.positionInRoot()
                rowOrigin = IntOffset(p.x.roundToInt(), p.y.roundToInt())
            }
            .hoverable(interaction),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .pointerInput(book.id) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type == PointerEventType.Press) {
                                    lastModifiers = Pair(
                                        event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isMetaPressed,
                                        event.keyboardModifiers.isShiftPressed,
                                    )
                                    if (event.buttons.isSecondaryPressed) {
                                        onShowContextMenu(rowOrigin)
                                    }
                                }
                            }
                        }
                    }
                    .combinedClickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { onPrimaryClick(lastModifiers.first, lastModifiers.second) },
                        onLongClick = { onShowContextMenu(rowOrigin) },
                    ),
            ) {
                BookCoverThumbnail(
                    coverPath = book.coverPath,
                    title = book.title,
                    modifier = Modifier
                        .width(42.dp)
                        .aspectRatio(0.68f),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = book.author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val pct = ((progress?.progressFraction ?: 0f) * 100f).roundToInt().coerceIn(0, 100)
            Text(
                text = if (progress != null) "$pct%" else "${book.chapterCount} ch",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = colorScheme.primary,
                maxLines = 1,
                softWrap = false,
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .dragAndDropSource(
                        transferData = { buildBookDragData(context, book, currentSelection) },
                    )
                    .semantics { contentDescription = "Drag ${book.title}" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.DragIndicator,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                )
            }
            IconButton(
                onClick = { onShowContextMenu(rowOrigin) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .pointerHoverIcon(PointerIcon.Hand),
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = "Book options for ${book.title}",
                )
            }
        }
    }
}

@Composable
private fun BookCoverThumbnail(
    coverPath: String?,
    title: String,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(coverPath) {
        coverPath?.let { path ->
            val f = File(path)
            if (f.exists()) runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull() else null
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "$title cover",
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(10.dp)),
        )
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(6.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Book,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(
    hasQuery: Boolean,
    onImportClick: () -> Unit,
    onClearSearch: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .widthIn(max = 360.dp)
                .padding(24.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = if (hasQuery) "No matching books" else "Your shelf is quiet",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = if (hasQuery) {
                    "Try a different title or author."
                } else {
                    "Import an EPUB file or drop one directly onto Folio."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = if (hasQuery) onClearSearch else onImportClick,
                shape = CircleShape,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .pointerHoverIcon(PointerIcon.Hand),
            ) {
                Text(if (hasQuery) "Clear search" else "Import EPUB", maxLines = 1, softWrap = false)
            }
        }
    }
}

private fun buildBookDragData(
    context: android.content.Context,
    book: BookRecord,
    selectedBooks: List<BookRecord>,
): DragAndDropTransferData {
    val booksToSend = if (selectedBooks.any { it.id == book.id }) selectedBooks else listOf(book)
    val authority = "${context.packageName}.fileprovider"
    val firstUri = runCatching {
        FileProvider.getUriForFile(context, authority, File(booksToSend.first().filePath))
    }.getOrNull()

    val clipData = if (firstUri != null) {
        ClipData.newUri(context.contentResolver, booksToSend.first().title, firstUri).apply {
            booksToSend.drop(1).forEach { extra ->
                runCatching {
                    FileProvider.getUriForFile(context, authority, File(extra.filePath))
                }.getOrNull()?.let { uri ->
                    addItem(ClipData.Item(uri))
                }
            }
        }
    } else {
        ClipData.newPlainText(book.title, book.title)
    }

    return DragAndDropTransferData(
        clipData = clipData,
        flags = android.view.View.DRAG_FLAG_GLOBAL or android.view.View.DRAG_FLAG_GLOBAL_URI_READ,
    )
}
