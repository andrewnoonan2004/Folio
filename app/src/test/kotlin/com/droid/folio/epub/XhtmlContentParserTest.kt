package com.droid.folio.epub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XhtmlContentParserTest {

    @Test
    fun parseBlocks_extractsHeadingsParagraphsQuotesListsAndInlineRuns() {
        val xhtml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <html xmlns="http://www.w3.org/1999/xhtml">
            <head><title>Chapter One</title></head>
            <body>
              <h1>Chapter &ldquo;One&rdquo; &mdash; Beginnings</h1>
              <p>Hello <strong>bold</strong> and <em>italic</em> with <code>code()</code> and <a href="notes.xhtml#n1">link</a>.</p>
              <blockquote><p>Quoted wisdom &rsquo;til dawn.</p></blockquote>
              <ul>
                <li>First item</li>
                <li>Second &amp; final item</li>
              </ul>
              <hr/>
              <img src="../images/map.png" alt="Harbor Map"/>
            </body>
            </html>
        """.trimIndent()

        val blocks = XhtmlContentParser.parse(xhtml, chapterBaseDir = "OEBPS/chapters")

        assertEquals(6, blocks.size)
        val h1 = blocks[0] as ContentBlock.Heading
        assertEquals(1, h1.level)
        assertEquals("Chapter \u201COne\u201D \u2014 Beginnings", h1.text)

        val p = blocks[1] as ContentBlock.Paragraph
        val fullText = p.runs.joinToString("") { it.text }
        assertTrue(fullText.contains("Hello bold and italic with code() and link."))
        assertTrue(p.runs.any { it.isBold && it.text == "bold" })
        assertTrue(p.runs.any { it.isItalic && it.text == "italic" })
        assertTrue(p.runs.any { it.isCode && it.text == "code()" })
        assertTrue(p.runs.any { it.linkHref == "OEBPS/chapters/notes.xhtml#n1" && it.text == "link" })

        val quote = blocks[2] as ContentBlock.Blockquote
        assertEquals("Quoted wisdom \u2019til dawn.", quote.runs.joinToString("") { it.text })

        val list = blocks[3] as ContentBlock.ListBlock
        assertEquals(false, list.ordered)
        assertEquals(2, list.items.size)
        assertEquals("Second & final item", list.items[1].joinToString("") { it.text })

        assertTrue(blocks[4] is ContentBlock.Divider)

        val img = blocks[5] as ContentBlock.ImageBlock
        assertEquals("OEBPS/images/map.png", img.entryPath)
        assertEquals("Harbor Map", img.altText)
    }

    @Test
    fun parseBlocks_rejectsPathTraversalOnImages() {
        val xhtml = """<html><body><img src="../../../etc/passwd" alt="bad"/></body></html>"""
        val blocks = XhtmlContentParser.parse(xhtml, chapterBaseDir = "OEBPS/chapters")
        assertTrue(blocks.isEmpty())
    }
}
