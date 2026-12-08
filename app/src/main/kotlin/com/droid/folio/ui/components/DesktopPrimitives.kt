package com.droid.folio.ui.components

import android.app.Activity
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.droid.folio.epub.EpubChapter
import java.io.FileOutputStream
import kotlinx.coroutines.launch

/**
 * Icon button wrapped in a Material 3 [PlainTooltip], >= 48.dp touch target, and Hand cursor.
 */
@Composable
fun FolioTooltipIconButton(
    tooltip: String,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val tooltipState = rememberTooltipState()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(tooltip) } },
        state = tooltipState,
        modifier = modifier,
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .pointerHoverIcon(PointerIcon.Hand),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
            )
        }
    }
}

/**
 * Visible, draggable vertical scrollbar for [LazyListState].
 */
@Composable
fun DraggableVerticalScrollbar(
    listState: LazyListState,
    modifier: Modifier = Modifier,
    thumbColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
    activeThumbColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
) {
    val layoutInfo = listState.layoutInfo
    val totalItems = layoutInfo.totalItemsCount
    val visibleItems = layoutInfo.visibleItemsInfo
    if (totalItems == 0 || visibleItems.isEmpty()) return
    if (!listState.canScrollForward && !listState.canScrollBackward) return

    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val currentTotal by rememberUpdatedState(totalItems)

    val visibleCount = visibleItems.size.coerceAtLeast(1)
    val fraction = (visibleCount.toFloat() / totalItems.toFloat()).coerceIn(0.08f, 1f)
    val firstIndex = listState.firstVisibleItemIndex
    val maxIndex = (totalItems - visibleCount).coerceAtLeast(1)
    val scrollProgress = (firstIndex.toFloat() / maxIndex.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(14.dp)
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .pointerInput(totalItems) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    val heightPx = size.height.toFloat().coerceAtLeast(1f)
                    val targetFraction = (change.position.y / heightPx).coerceIn(0f, 1f)
                    val targetItem = (targetFraction * (currentTotal - 1)).toInt().coerceIn(0, currentTotal - 1)
                    scope.launch { listState.scrollToItem(targetItem) }
                }
            }
            .padding(vertical = 4.dp, horizontal = 3.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxHeight().width(8.dp)) {
            if (size.minDimension <= 0f) return@Canvas
            val trackH = size.height
            val thumbH = (trackH * fraction).coerceIn(28.dp.toPx(), trackH)
            val thumbY = (trackH - thumbH) * scrollProgress
            drawRoundRect(
                color = if (isHovered) activeThumbColor else thumbColor,
                topLeft = Offset(0f, thumbY),
                size = Size(size.width, thumbH),
                cornerRadius = CornerRadius(size.width / 2f, size.width / 2f),
            )
        }
    }
}

/**
 * Visible, draggable vertical scrollbar for [LazyGridState].
 */
@Composable
fun DraggableGridScrollbar(
    gridState: LazyGridState,
    modifier: Modifier = Modifier,
    thumbColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
    activeThumbColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
) {
    val layoutInfo = gridState.layoutInfo
    val totalItems = layoutInfo.totalItemsCount
    val visibleItems = layoutInfo.visibleItemsInfo
    if (totalItems == 0 || visibleItems.isEmpty()) return
    if (!gridState.canScrollForward && !gridState.canScrollBackward) return

    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val currentTotal by rememberUpdatedState(totalItems)

    val visibleCount = visibleItems.size.coerceAtLeast(1)
    val fraction = (visibleCount.toFloat() / totalItems.toFloat()).coerceIn(0.10f, 1f)
    val maxIndex = (totalItems - visibleCount).coerceAtLeast(1)
    val scrollProgress = (gridState.firstVisibleItemIndex.toFloat() / maxIndex.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(14.dp)
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .pointerInput(totalItems) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    val heightPx = size.height.toFloat().coerceAtLeast(1f)
                    val targetFraction = (change.position.y / heightPx).coerceIn(0f, 1f)
                    val targetItem = (targetFraction * (currentTotal - 1)).toInt().coerceIn(0, currentTotal - 1)
                    scope.launch { gridState.scrollToItem(targetItem) }
                }
            }
            .padding(vertical = 4.dp, horizontal = 3.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxHeight().width(8.dp)) {
            if (size.minDimension <= 0f) return@Canvas
            val trackH = size.height
            val thumbH = (trackH * fraction).coerceIn(28.dp.toPx(), trackH)
            val thumbY = (trackH - thumbH) * scrollProgress
            drawRoundRect(
                color = if (isHovered) activeThumbColor else thumbColor,
                topLeft = Offset(0f, thumbY),
                size = Size(size.width, thumbH),
                cornerRadius = CornerRadius(size.width / 2f, size.width / 2f),
            )
        }
    }
}

/**
 * Pointer-anchored [DropdownMenu] that focuses itself immediately so `Esc` dismisses with zero Tabs.
 */
@Composable
fun PointerAnchoredContextMenu(
    expanded: Boolean,
    anchorOffset: IntOffset,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!expanded) return
    val density = LocalDensity.current
    val focusRequester = remember { FocusRequester() }
    val dpOffset = with(density) { DpOffset(anchorOffset.x.toDp(), anchorOffset.y.toDp()) }

    Box(modifier = Modifier.offset { IntOffset(0, 0) }) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            offset = dpOffset,
            modifier = Modifier
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                        onDismissRequest()
                        true
                    } else {
                        false
                    }
                },
            content = {
                LaunchedEffect(Unit) {
                    runCatching { focusRequester.requestFocus() }
                }
                content()
            },
        )
    }
}

/**
 * Draggable horizontal split divider with >= 48.dp pointer target and horizontal-resize cursor.
 */
@Composable
fun ResizableSplitDivider(
    currentWidthDp: Float,
    minWidthDp: Float,
    maxWidthDp: Float,
    onWidthChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val latestWidth by rememberUpdatedState(currentWidthDp)
    val latestOnChange by rememberUpdatedState(onWidthChange)
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val resizeIcon = remember(context) {
        PointerIcon(
            android.view.PointerIcon.getSystemIcon(
                context,
                android.view.PointerIcon.TYPE_HORIZONTAL_DOUBLE_ARROW,
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(12.dp)
            .hoverable(interactionSource)
            .pointerHoverIcon(resizeIcon)
            .pointerInput(minWidthDp, maxWidthDp) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val deltaDp = with(density) { dragAmount.toDp().value }
                        val next = (latestWidth + deltaDp).coerceIn(minWidthDp, maxWidthDp)
                        latestOnChange(next)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(if (isHovered) 3.dp else 1.dp)
                .height(48.dp)
                .background(
                    color = if (isHovered) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = CircleShape,
                ),
        )
    }
}

/**
 * Prints the active EPUB chapter to PDF using Android's [PrintManager], strictly requiring an [Activity].
 */
object ChapterPrintHelper {
    fun printChapter(
        activity: Activity,
        bookTitle: String,
        chapter: EpubChapter,
        onError: (String) -> Unit = {},
    ) {
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            onError("Print service unavailable on this device.")
            return
        }
        val jobName = "${bookTitle} - ${chapter.title}"
        val adapter = object : PrintDocumentAdapter() {
            private var pageWidth = 612
            private var pageHeight = 792

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val mediaSize = newAttributes.mediaSize ?: PrintAttributes.MediaSize.NA_LETTER
                pageWidth = (mediaSize.widthMils * 72 / 1000).coerceAtLeast(300)
                pageHeight = (mediaSize.heightMils * 72 / 1000).coerceAtLeast(400)
                val info = PrintDocumentInfo.Builder("$bookTitle.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback,
            ) {
                val doc = PdfDocument()
                try {
                    val margin = 54f
                    val maxWidth = pageWidth - margin * 2
                    val titlePaint = Paint().apply {
                        color = android.graphics.Color.BLACK
                        textSize = 16f
                        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    }
                    val bodyPaint = Paint().apply {
                        color = android.graphics.Color.DKGRAY
                        textSize = 11f
                        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                    }

                    var pageNum = 1
                    var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    var canvas = page.canvas
                    var y = margin + 16f

                    canvas.drawText(chapter.title, margin, y, titlePaint)
                    y += 28f

                    for (block in chapter.blocks) {
                        val text = block.plainText().trim()
                        if (text.isEmpty()) continue
                        val words = text.split(Regex("\\s+"))
                        val line = StringBuilder()
                        for (word in words) {
                            val candidate = if (line.isEmpty()) word else "$line $word"
                            if (bodyPaint.measureText(candidate) > maxWidth) {
                                if (y > pageHeight - margin) {
                                    doc.finishPage(page)
                                    pageNum++
                                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                                    canvas = page.canvas
                                    y = margin
                                }
                                canvas.drawText(line.toString(), margin, y, bodyPaint)
                                y += 16f
                                line.clear()
                                line.append(word)
                            } else {
                                line.clear()
                                line.append(candidate)
                            }
                        }
                        if (line.isNotEmpty()) {
                            if (y > pageHeight - margin) {
                                doc.finishPage(page)
                                pageNum++
                                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                                canvas = page.canvas
                                y = margin
                            }
                            canvas.drawText(line.toString(), margin, y, bodyPaint)
                            y += 22f
                        }
                    }
                    doc.finishPage(page)

                    FileOutputStream(destination.fileDescriptor).use { out ->
                        doc.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (t: Throwable) {
                    callback.onWriteFailed(t.message)
                } finally {
                    doc.close()
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }
}
