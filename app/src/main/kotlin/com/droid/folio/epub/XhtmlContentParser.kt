package com.droid.folio.epub

import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource

/**
 * Converts chapter XHTML/HTML content into structured [ContentBlock]s on both JVM and Android.
 */
object XhtmlContentParser {

    private val namedEntities = mapOf(
        "nbsp" to "\u00A0",
        "amp" to "&",
        "lt" to "<",
        "gt" to ">",
        "quot" to "\"",
        "apos" to "'",
        "mdash" to "\u2014",
        "ndash" to "\u2013",
        "lsquo" to "\u2018",
        "rsquo" to "\u2019",
        "ldquo" to "\u201C",
        "rdquo" to "\u201D",
        "hellip" to "\u2026",
        "bull" to "\u2022",
        "copy" to "\u00A9",
        "reg" to "\u00AE",
        "trade" to "\u2122",
        "laquo" to "\u00AB",
        "raquo" to "\u00BB",
    )

    private val entityRegex = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);")

    /**
     * Parses [xhtml] relative to [chapterBaseDir] inside the EPUB archive into clean blocks.
     */
    fun parse(xhtml: String, chapterBaseDir: String): List<ContentBlock> {
        val normalized = preprocessEntities(xhtml)
        return runCatching { parseWithDom(normalized, chapterBaseDir) }
            .getOrElse { fallbackStripTags(normalized) }
    }

    private fun parseWithDom(xml: String, chapterBaseDir: String): List<ContentBlock> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isValidating = false
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        }
        val builder = factory.newDocumentBuilder()
        val doc = builder.parse(InputSource(StringReader(xml)))
        val root = doc.documentElement ?: return emptyList()
        val body = findFirstDescendantByTag(root, "body") ?: root

        val blocks = mutableListOf<ContentBlock>()
        collectBlocks(body, chapterBaseDir, blocks)
        return blocks
    }

    private fun collectBlocks(
        parent: Element,
        chapterBaseDir: String,
        out: MutableList<ContentBlock>,
    ) {
        val inlineBuffer = mutableListOf<TextRun>()

        fun flushInline() {
            val cleaned = mergeAndTrimRuns(inlineBuffer)
            inlineBuffer.clear()
            if (cleaned.isNotEmpty()) {
                out.add(ContentBlock.Paragraph(cleaned))
            }
        }

        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            when (node.nodeType) {
                Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> {
                    val text = normalizeInlineWhitespace(node.nodeValue.orEmpty())
                    if (text.isNotBlank() || inlineBuffer.isNotEmpty()) {
                        inlineBuffer.add(TextRun(text))
                    }
                }
                Node.ELEMENT_NODE -> {
                    val el = node as Element
                    val tag = el.tagName.substringAfter(':').lowercase()
                    when (tag) {
                        "head", "script", "style", "title" -> Unit
                        "h1", "h2", "h3", "h4", "h5", "h6" -> {
                            flushInline()
                            val level = tag.drop(1).toIntOrNull() ?: 2
                            val text = collapseWhitespace(el.textContent.orEmpty())
                            if (text.isNotEmpty()) {
                                out.add(ContentBlock.Heading(level, text))
                            }
                        }
                        "p" -> {
                            flushInline()
                            val nestedImages = findDirectOrDescendantImages(el, chapterBaseDir)
                            val runs = mutableListOf<TextRun>()
                            collectInlineRuns(el, chapterBaseDir, runs, isBold = false, isItalic = false, isCode = false, linkHref = null)
                            val cleaned = mergeAndTrimRuns(runs)
                            if (cleaned.isNotEmpty()) {
                                out.add(ContentBlock.Paragraph(cleaned))
                            }
                            out.addAll(nestedImages)
                        }
                        "blockquote" -> {
                            flushInline()
                            val runs = mutableListOf<TextRun>()
                            collectBlockquoteRuns(el, chapterBaseDir, runs)
                            val cleaned = mergeAndTrimRuns(runs)
                            if (cleaned.isNotEmpty()) {
                                out.add(ContentBlock.Blockquote(cleaned))
                            }
                        }
                        "ul", "ol" -> {
                            flushInline()
                            val items = mutableListOf<List<TextRun>>()
                            val liNodes = el.childNodes
                            for (j in 0 until liNodes.length) {
                                val child = liNodes.item(j)
                                if (child is Element && child.tagName.substringAfter(':').equals("li", ignoreCase = true)) {
                                    val runs = mutableListOf<TextRun>()
                                    collectInlineRuns(child, chapterBaseDir, runs, isBold = false, isItalic = false, isCode = false, linkHref = null)
                                    val cleaned = mergeAndTrimRuns(runs)
                                    if (cleaned.isNotEmpty()) {
                                        items.add(cleaned)
                                    }
                                }
                            }
                            if (items.isNotEmpty()) {
                                out.add(ContentBlock.ListBlock(ordered = (tag == "ol"), items = items))
                            }
                        }
                        "pre" -> {
                            flushInline()
                            val codeText = el.textContent.orEmpty().trim('\n', '\r')
                            if (codeText.isNotEmpty()) {
                                out.add(ContentBlock.Paragraph(listOf(TextRun(codeText, isCode = true))))
                            }
                        }
                        "hr" -> {
                            flushInline()
                            out.add(ContentBlock.Divider)
                        }
                        "img", "image" -> {
                            flushInline()
                            extractImageBlock(el, chapterBaseDir)?.let { out.add(it) }
                        }
                        "div", "section", "article", "main", "header", "footer", "aside", "figure" -> {
                            flushInline()
                            collectBlocks(el, chapterBaseDir, out)
                        }
                        else -> {
                            collectInlineRuns(el, chapterBaseDir, inlineBuffer, isBold = false, isItalic = false, isCode = false, linkHref = null)
                        }
                    }
                }
            }
        }
        flushInline()
    }

    private fun collectBlockquoteRuns(
        element: Element,
        chapterBaseDir: String,
        out: MutableList<TextRun>,
    ) {
        val children = element.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            when (node.nodeType) {
                Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> {
                    val text = normalizeInlineWhitespace(node.nodeValue.orEmpty())
                    if (text.isNotEmpty()) out.add(TextRun(text))
                }
                Node.ELEMENT_NODE -> {
                    val el = node as Element
                    val tag = el.tagName.substringAfter(':').lowercase()
                    if (tag == "p" || tag == "div") {
                        if (out.isNotEmpty()) out.add(TextRun("\n"))
                        collectInlineRuns(el, chapterBaseDir, out, isBold = false, isItalic = false, isCode = false, linkHref = null)
                    } else {
                        collectInlineRuns(el, chapterBaseDir, out, isBold = false, isItalic = false, isCode = false, linkHref = null)
                    }
                }
            }
        }
    }

    private fun collectInlineRuns(
        element: Element,
        chapterBaseDir: String,
        out: MutableList<TextRun>,
        isBold: Boolean,
        isItalic: Boolean,
        isCode: Boolean,
        linkHref: String?,
    ) {
        val children = element.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            when (node.nodeType) {
                Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> {
                    val raw = node.nodeValue.orEmpty()
                    val text = if (isCode) raw else normalizeInlineWhitespace(raw)
                    if (text.isNotEmpty()) {
                        out.add(TextRun(text, isBold = isBold, isItalic = isItalic, isCode = isCode, linkHref = linkHref))
                    }
                }
                Node.ELEMENT_NODE -> {
                    val el = node as Element
                    val tag = el.tagName.substringAfter(':').lowercase()
                    when (tag) {
                        "br" -> out.add(TextRun("\n", isBold = isBold, isItalic = isItalic, isCode = isCode, linkHref = linkHref))
                        "strong", "b" -> collectInlineRuns(el, chapterBaseDir, out, isBold = true, isItalic = isItalic, isCode = isCode, linkHref = linkHref)
                        "em", "i", "cite" -> collectInlineRuns(el, chapterBaseDir, out, isBold = isBold, isItalic = true, isCode = isCode, linkHref = linkHref)
                        "code", "tt", "kbd" -> collectInlineRuns(el, chapterBaseDir, out, isBold = isBold, isItalic = isItalic, isCode = true, linkHref = linkHref)
                        "a" -> {
                            val href = el.getAttribute("href").takeIf { it.isNotBlank() }
                                ?.let { resolveHrefWithFragment(chapterBaseDir, it) }
                            collectInlineRuns(el, chapterBaseDir, out, isBold = isBold, isItalic = isItalic, isCode = isCode, linkHref = href ?: linkHref)
                        }
                        "img", "image" -> Unit // handled at block level
                        else -> collectInlineRuns(el, chapterBaseDir, out, isBold = isBold, isItalic = isItalic, isCode = isCode, linkHref = linkHref)
                    }
                }
            }
        }
    }

    private fun findDirectOrDescendantImages(
        element: Element,
        chapterBaseDir: String,
    ): List<ContentBlock.ImageBlock> {
        val imgs = mutableListOf<ContentBlock.ImageBlock>()
        val list = element.getElementsByTagName("*")
        for (i in 0 until list.length) {
            val el = list.item(i) as? Element ?: continue
            val tag = el.tagName.substringAfter(':').lowercase()
            if (tag == "img" || tag == "image") {
                extractImageBlock(el, chapterBaseDir)?.let { imgs.add(it) }
            }
        }
        return imgs
    }

    private fun extractImageBlock(el: Element, chapterBaseDir: String): ContentBlock.ImageBlock? {
        val src = el.getAttribute("src").ifBlank {
            el.getAttribute("href").ifBlank { el.getAttribute("xlink:href") }
        }
        if (src.isBlank()) return null
        val resolved = EpubPathResolver.resolve(chapterBaseDir, src) ?: return null
        return ContentBlock.ImageBlock(resolved, el.getAttribute("alt"))
    }

    private fun findFirstDescendantByTag(root: Element, targetTag: String): Element? {
        if (root.tagName.substringAfter(':').equals(targetTag, ignoreCase = true)) return root
        val nodes = root.getElementsByTagName("*")
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            if (el.tagName.substringAfter(':').equals(targetTag, ignoreCase = true)) return el
        }
        return null
    }

    private fun resolveHrefWithFragment(baseDir: String, rawHref: String): String? {
        if (rawHref.startsWith("http://") || rawHref.startsWith("https://") || rawHref.startsWith("mailto:")) {
            return rawHref
        }
        val parts = rawHref.split('#', limit = 2)
        val pathPart = parts[0]
        val frag = parts.getOrNull(1)
        if (pathPart.isEmpty()) return frag?.let { "#$it" }
        val resolved = EpubPathResolver.resolve(baseDir, pathPart) ?: return null
        return if (frag != null) "$resolved#$frag" else resolved
    }

    private fun mergeAndTrimRuns(runs: List<TextRun>): List<TextRun> {
        if (runs.isEmpty()) return emptyList()
        val merged = mutableListOf<TextRun>()
        for (run in runs) {
            if (run.text.isEmpty()) continue
            val prev = merged.lastOrNull()
            if (prev != null &&
                prev.isBold == run.isBold &&
                prev.isItalic == run.isItalic &&
                prev.isCode == run.isCode &&
                prev.linkHref == run.linkHref
            ) {
                merged[merged.lastIndex] = prev.copy(text = prev.text + run.text)
            } else {
                merged.add(run)
            }
        }
        while (merged.isNotEmpty() && merged.first().text.isBlank()) {
            merged.removeAt(0)
        }
        while (merged.isNotEmpty() && merged.last().text.isBlank()) {
            merged.removeAt(merged.lastIndex)
        }
        if (merged.isNotEmpty()) {
            merged[0] = merged.first().copy(text = merged.first().text.trimStart())
            merged[merged.lastIndex] = merged.last().copy(text = merged.last().text.trimEnd())
        }
        return merged.filter { it.text.isNotEmpty() }
    }

    private fun normalizeInlineWhitespace(raw: String): String {
        val sb = StringBuilder(raw.length)
        var lastWasSpace = false
        for (ch in raw) {
            if (ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r') {
                if (!lastWasSpace) {
                    sb.append(' ')
                    lastWasSpace = true
                }
            } else {
                sb.append(ch)
                lastWasSpace = false
            }
        }
        return sb.toString()
    }

    private fun collapseWhitespace(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ")

    internal fun preprocessEntities(input: String): String {
        val noDoctype = input.replace(Regex("<!DOCTYPE[^>]*>", RegexOption.IGNORE_CASE), "")
        return entityRegex.replace(noDoctype) { match ->
            val token = match.groupValues[1]
            when {
                token in setOf("amp", "lt", "gt", "quot", "apos") -> match.value
                token.startsWith("#x", ignoreCase = true) -> {
                    val code = token.drop(2).toIntOrNull(16)
                    if (code != null && code > 0) escapeXmlChar(code) else ""
                }
                token.startsWith("#") -> {
                    val code = token.drop(1).toIntOrNull()
                    if (code != null && code > 0) escapeXmlChar(code) else ""
                }
                else -> namedEntities[token] ?: ""
            }
        }
    }

    private fun escapeXmlChar(codePoint: Int): String = when (codePoint) {
        '&'.code -> "&amp;"
        '<'.code -> "&lt;"
        '>'.code -> "&gt;"
        '"'.code -> "&quot;"
        '\''.code -> "&apos;"
        else -> String(Character.toChars(codePoint))
    }

    private fun fallbackStripTags(input: String): List<ContentBlock> {
        val stripped = input
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<[^>]+>"), "\n")
        return stripped.lines()
            .map { collapseWhitespace(it) }
            .filter { it.isNotEmpty() }
            .map { ContentBlock.Paragraph(listOf(TextRun(it))) }
    }
}
