package com.droid.folio.epub

import kotlin.math.ceil
import kotlin.math.max

/**
 * Pure Kotlin paginator that chunks chapter blocks into pages and two-page spreads.
 */
object ChapterPaginator {

    fun paginateChapter(
        chapter: EpubChapter,
        viewportWidthDp: Float,
        viewportHeightDp: Float,
        fontSizeSp: Float,
        lineHeightMultiplier: Float,
    ): List<ReaderPage> {
        if (chapter.blocks.isEmpty()) {
            return listOf(ReaderPage(chapter.index, 0, 1, emptyList()))
        }

        val effectiveWidth = viewportWidthDp.coerceIn(240f, 680f)
        val effectiveHeight = viewportHeightDp.coerceIn(280f, 1200f)
        val charsPerLine = max(28, ((effectiveWidth - 48f) / (fontSizeSp * 0.54f)).toInt())
        val lineHeightDp = fontSizeSp * lineHeightMultiplier
        val linesPerPage = max(10, ((effectiveHeight - 80f) / lineHeightDp).toInt())

        val pages = mutableListOf<List<ContentBlock>>()
        var currentBlocks = mutableListOf<ContentBlock>()
        var usedLines = 0

        for (block in chapter.blocks) {
            val blockLines = estimateBlockLines(block, charsPerLine)
            if (currentBlocks.isNotEmpty() && usedLines + blockLines > linesPerPage) {
                pages.add(currentBlocks)
                currentBlocks = mutableListOf()
                usedLines = 0
            }
            currentBlocks.add(block)
            usedLines += blockLines
        }
        if (currentBlocks.isNotEmpty()) {
            pages.add(currentBlocks)
        }

        val total = pages.size
        return pages.mapIndexed { pageIdx, pageBlocks ->
            ReaderPage(
                chapterIndex = chapter.index,
                pageInChapter = pageIdx,
                totalPagesInChapter = total,
                blocks = pageBlocks,
            )
        }
    }

    fun pairIntoSpreads(pages: List<ReaderPage>): List<PageSpread> {
        if (pages.isEmpty()) return emptyList()
        val spreads = mutableListOf<PageSpread>()
        var i = 0
        while (i < pages.size) {
            val left = pages[i]
            val right = pages.getOrNull(i + 1)
            spreads.add(PageSpread(left = left, right = right))
            i += 2
        }
        return spreads
    }

    fun computeBookProgress(
        chapterIndex: Int,
        totalChapters: Int,
        pageIndex: Int,
        totalPagesInChapter: Int,
    ): Float {
        if (totalChapters <= 0) return 0f
        if (totalChapters == 1 && totalPagesInChapter <= 1) return 1f
        val safeChapters = totalChapters.coerceAtLeast(1)
        val safePages = totalPagesInChapter.coerceAtLeast(1)
        val chapterFraction = 1f / safeChapters
        val inChapterFraction = if (safePages <= 1) {
            1f
        } else {
            pageIndex.coerceIn(0, safePages - 1).toFloat() / (safePages - 1).toFloat()
        }
        val raw = if (chapterIndex >= safeChapters - 1 && pageIndex >= safePages - 1) {
            1f
        } else {
            (chapterIndex.coerceIn(0, safeChapters - 1) * chapterFraction) +
                (chapterFraction * inChapterFraction * 0.99f)
        }
        return raw.coerceIn(0f, 1f)
    }

    private fun estimateBlockLines(block: ContentBlock, charsPerLine: Int): Int = when (block) {
        is ContentBlock.Heading -> {
            val factor = if (block.level <= 1) 1.5f else 1.25f
            max(2, ceil((block.text.length * factor) / charsPerLine).toInt() + 1)
        }
        is ContentBlock.Paragraph -> {
            val len = block.runs.sumOf { it.text.length }
            max(1, ceil(len.toFloat() / charsPerLine).toInt()) + 1
        }
        is ContentBlock.Blockquote -> {
            val len = block.runs.sumOf { it.text.length }
            max(1, ceil(len.toFloat() / (charsPerLine - 4).coerceAtLeast(20)).toInt()) + 1
        }
        is ContentBlock.ListBlock -> {
            val itemLines = block.items.sumOf { item ->
                val len = item.sumOf { it.text.length }
                max(1, ceil(len.toFloat() / (charsPerLine - 4).coerceAtLeast(20)).toInt())
            }
            itemLines + 1
        }
        is ContentBlock.ImageBlock -> 8
        ContentBlock.Divider -> 2
    }
}
