package com.droid.folio.epub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChapterPaginatorTest {

    @Test
    fun paginate_splitsLongChapterIntoMultiplePagesAndPairedSpreads() {
        val blocks = (1..20).map { i ->
            ContentBlock.Paragraph(
                listOf(
                    TextRun("Paragraph $i: " + "Quiet typography creates calm reading rhythm. ".repeat(6)),
                ),
            )
        }
        val chapter = EpubChapter(
            index = 0,
            id = "ch1",
            href = "OEBPS/ch1.xhtml",
            title = "Chapter 1",
            blocks = blocks,
        )

        val pages = ChapterPaginator.paginateChapter(
            chapter = chapter,
            viewportWidthDp = 420f,
            viewportHeightDp = 640f,
            fontSizeSp = 18f,
            lineHeightMultiplier = 1.55f,
        )

        assertTrue(pages.size > 1)
        assertEquals(blocks.size, pages.sumOf { it.blocks.size })
        assertEquals(0, pages.first().pageInChapter)
        assertEquals(pages.size, pages.first().totalPagesInChapter)

        val spreads = ChapterPaginator.pairIntoSpreads(pages)
        assertEquals((pages.size + 1) / 2, spreads.size)
        assertEquals(pages[0], spreads[0].left)
        assertEquals(pages[1], spreads[0].right)
    }

    @Test
    fun computeBookProgress_interpolatesAcrossChaptersAndPages() {
        val start = ChapterPaginator.computeBookProgress(chapterIndex = 0, totalChapters = 4, pageIndex = 0, totalPagesInChapter = 4)
        val mid = ChapterPaginator.computeBookProgress(chapterIndex = 1, totalChapters = 4, pageIndex = 2, totalPagesInChapter = 4)
        val end = ChapterPaginator.computeBookProgress(chapterIndex = 3, totalChapters = 4, pageIndex = 3, totalPagesInChapter = 4)

        assertEquals(0.0f, start, 0.01f)
        assertTrue(mid in 0.35f..0.45f)
        assertEquals(1.0f, end, 0.01f)
    }
}
