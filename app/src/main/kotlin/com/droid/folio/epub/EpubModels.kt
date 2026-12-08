package com.droid.folio.epub

/**
 * Metadata extracted from an EPUB package (.opf) file.
 */
data class EpubMetadata(
    val identifier: String,
    val title: String,
    val author: String,
    val language: String,
    val description: String,
    val coverImagePath: String?,
)

/**
 * Hierarchical Table of Contents entry from EPUB 3 nav or EPUB 2 NCX.
 */
data class TocEntry(
    val title: String,
    val href: String,
    val fragmentId: String? = null,
    val level: Int = 0,
    val children: List<TocEntry> = emptyList(),
)

/**
 * Formatted inline run of text inside a paragraph, quote, or list item.
 */
data class TextRun(
    val text: String,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isCode: Boolean = false,
    val linkHref: String? = null,
)

/**
 * Structured block-level content parsed from chapter XHTML.
 */
sealed interface ContentBlock {
    data class Heading(val level: Int, val text: String) : ContentBlock
    data class Paragraph(val runs: List<TextRun>) : ContentBlock
    data class Blockquote(val runs: List<TextRun>) : ContentBlock
    data class ListBlock(val ordered: Boolean, val items: List<List<TextRun>>) : ContentBlock
    data class ImageBlock(val entryPath: String, val altText: String) : ContentBlock
    data object Divider : ContentBlock

    /** Plain-text representation for search, excerpts, and copy/accessibility. */
    fun plainText(): String = when (this) {
        is Heading -> text
        is Paragraph -> runs.joinToString("") { it.text }
        is Blockquote -> runs.joinToString("") { it.text }
        is ListBlock -> items.joinToString("\n") { item -> item.joinToString("") { it.text } }
        is ImageBlock -> altText
        Divider -> ""
    }
}

/**
 * A single spine chapter within an EPUB book.
 */
data class EpubChapter(
    val index: Int,
    val id: String,
    val href: String,
    val title: String,
    val blocks: List<ContentBlock>,
)

/**
 * Complete parsed EPUB book.
 */
data class EpubBook(
    val metadata: EpubMetadata,
    val toc: List<TocEntry>,
    val chapters: List<EpubChapter>,
)

/**
 * A single paginated slice of a chapter.
 */
data class ReaderPage(
    val chapterIndex: Int,
    val pageInChapter: Int,
    val totalPagesInChapter: Int,
    val blocks: List<ContentBlock>,
)

/**
 * Paired pages for Two-Page Spread mode on laptops and foldable book posture.
 */
data class PageSpread(
    val left: ReaderPage,
    val right: ReaderPage?,
)
