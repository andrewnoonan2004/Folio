package com.droid.folio.epub

import java.io.File
import java.io.StringReader
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.InputSource

/**
 * Safely resolves relative paths inside an EPUB archive while rejecting traversal outside root.
 */
object EpubPathResolver {
    fun parentDir(entryPath: String): String {
        val idx = entryPath.lastIndexOf('/')
        return if (idx >= 0) entryPath.substring(0, idx) else ""
    }

    fun resolve(baseDir: String, relativeHref: String): String? {
        val cleanHref = relativeHref.substringBefore('#').substringBefore('?').trim()
        if (cleanHref.isEmpty()) return null
        val decoded = runCatching {
            URLDecoder.decode(cleanHref, StandardCharsets.UTF_8.name())
        }.getOrDefault(cleanHref)

        val segments = ArrayDeque<String>()
        if (baseDir.isNotEmpty() && !decoded.startsWith("/")) {
            baseDir.split('/').filter { it.isNotEmpty() }.forEach { segments.addLast(it) }
        }
        for (part in decoded.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> {
                    if (segments.isEmpty()) return null // Prevent path traversal outside EPUB root
                    segments.removeLast()
                }
                else -> segments.addLast(part)
            }
        }
        return if (segments.isEmpty()) null else segments.joinToString("/")
    }
}

/**
 * Parses EPUB 2 (NCX) and EPUB 3 (Nav) archives into [EpubBook] domain models.
 */
class EpubParser {

    data class ManifestItem(
        val id: String,
        val href: String,
        val mediaType: String,
        val properties: String,
    )

    private data class OpfData(
        val metadata: EpubMetadata,
        val manifestById: Map<String, ManifestItem>,
        val spineIds: List<String>,
        val navPath: String?,
        val ncxPath: String?,
    )

    fun parseBook(epubFile: File): EpubBook {
        require(epubFile.exists() && epubFile.isFile) { "EPUB file does not exist: ${epubFile.path}" }
        val zip = try {
            ZipFile(epubFile)
        } catch (e: ZipException) {
            throw IllegalArgumentException("Invalid EPUB archive: ${epubFile.name}", e)
        }

        return zip.use { archive ->
            val opfPath = findOpfPath(archive)
                ?: throw IllegalArgumentException("Invalid EPUB: missing META-INF/container.xml rootfile")
            val opfXml = readEntryText(archive, opfPath)
                ?: throw IllegalArgumentException("Invalid EPUB: missing OPF at $opfPath")
            val opfDir = EpubPathResolver.parentDir(opfPath)
            val opfData = parseOpf(opfXml, opfDir, epubFile.nameWithoutExtension)

            val toc = parseToc(archive, opfData)
            val tocTitleByHref = flattenTocTitles(toc)

            val chapters = opfData.spineIds.mapIndexedNotNull { index, idRef ->
                val item = opfData.manifestById[idRef] ?: return@mapIndexedNotNull null
                val xhtml = readEntryText(archive, item.href) ?: return@mapIndexedNotNull null
                val blocks = XhtmlContentParser.parse(xhtml, EpubPathResolver.parentDir(item.href))
                val headingTitle = blocks.filterIsInstance<ContentBlock.Heading>().firstOrNull()?.text
                val title = tocTitleByHref[item.href]
                    ?: headingTitle
                    ?: "Chapter ${index + 1}"
                EpubChapter(
                    index = index,
                    id = item.id,
                    href = item.href,
                    title = title,
                    blocks = blocks,
                )
            }

            require(chapters.isNotEmpty()) { "Invalid EPUB: spine contains no readable chapters" }

            val finalToc = toc.ifEmpty {
                chapters.map { ch -> TocEntry(title = ch.title, href = ch.href) }
            }

            EpubBook(
                metadata = opfData.metadata,
                toc = finalToc,
                chapters = chapters,
            )
        }
    }

    fun readMetadataAndChapterCount(epubFile: File): Pair<EpubMetadata, Int> {
        val book = parseBook(epubFile)
        return book.metadata to book.chapters.size
    }

    fun extractEntryBytes(epubFile: File, entryPath: String): ByteArray? {
        if (!epubFile.exists()) return null
        return runCatching {
            ZipFile(epubFile).use { zip ->
                val entry = findZipEntry(zip, entryPath) ?: return@use null
                zip.getInputStream(entry).use { it.readBytes() }
            }
        }.getOrNull()
    }

    private fun findOpfPath(zip: ZipFile): String? {
        val containerXml = readEntryText(zip, "META-INF/container.xml") ?: return null
        val doc = parseXml(containerXml) ?: return null
        val nodes = doc.getElementsByTagName("*")
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            if (el.tagName.substringAfter(':').equals("rootfile", ignoreCase = true)) {
                val fullPath = el.getAttribute("full-path")
                if (fullPath.isNotBlank()) return fullPath.trimStart('/')
            }
        }
        return null
    }

    private fun parseOpf(opfXml: String, opfDir: String, fallbackTitle: String): OpfData {
        val doc = parseXml(opfXml)
            ?: throw IllegalArgumentException("Invalid EPUB: unable to parse OPF XML")

        var identifier = ""
        var title = ""
        var author = ""
        var language = "en"
        var description = ""
        var coverMetaId: String? = null
        var spineTocId: String? = null

        val manifestById = linkedMapOf<String, ManifestItem>()
        val spineIds = mutableListOf<String>()

        val nodes = doc.getElementsByTagName("*")
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            when (el.tagName.substringAfter(':').lowercase()) {
                "identifier" -> if (identifier.isEmpty()) identifier = el.textContent.trim()
                "title" -> if (title.isEmpty()) title = el.textContent.trim()
                "creator" -> if (author.isEmpty()) author = el.textContent.trim()
                "language" -> if (el.textContent.isNotBlank()) language = el.textContent.trim()
                "description" -> if (description.isEmpty()) description = el.textContent.trim()
                "meta" -> {
                    val metaName = el.getAttribute("name")
                    val content = el.getAttribute("content")
                    if (metaName == "cover" && content.isNotBlank()) {
                        coverMetaId = content
                    }
                }
                "item" -> {
                    val id = el.getAttribute("id")
                    val rawHref = el.getAttribute("href")
                    val mediaType = el.getAttribute("media-type")
                    val properties = el.getAttribute("properties")
                    val resolved = EpubPathResolver.resolve(opfDir, rawHref)
                    if (id.isNotBlank() && resolved != null) {
                        manifestById[id] = ManifestItem(id, resolved, mediaType, properties)
                    }
                }
                "spine" -> {
                    val tocAttr = el.getAttribute("toc")
                    if (tocAttr.isNotBlank()) spineTocId = tocAttr
                }
                "itemref" -> {
                    val idref = el.getAttribute("idref")
                    val linear = el.getAttribute("linear")
                    if (idref.isNotBlank() && linear != "no") {
                        spineIds.add(idref)
                    }
                }
            }
        }

        val navItem = manifestById.values.firstOrNull {
            it.properties.split(Regex("\\s+")).contains("nav")
        }
        val ncxItem = spineTocId?.let { manifestById[it] }
            ?: manifestById.values.firstOrNull { it.mediaType == "application/x-dtbncx+xml" }
        val coverItem = manifestById.values.firstOrNull {
            it.properties.split(Regex("\\s+")).contains("cover-image")
        } ?: coverMetaId?.let { manifestById[it] }
            ?: manifestById.values.firstOrNull {
                it.mediaType.startsWith("image/") && it.id.contains("cover", ignoreCase = true)
            }

        val resolvedTitle = title.ifBlank { fallbackTitle }
        val resolvedId = identifier.ifBlank { "${resolvedTitle}_$author".hashCode().toString() }

        return OpfData(
            metadata = EpubMetadata(
                identifier = resolvedId,
                title = resolvedTitle,
                author = author.ifBlank { "Unknown Author" },
                language = language.ifBlank { "en" },
                description = description,
                coverImagePath = coverItem?.href,
            ),
            manifestById = manifestById,
            spineIds = spineIds,
            navPath = navItem?.href,
            ncxPath = ncxItem?.href,
        )
    }

    private fun parseToc(zip: ZipFile, opfData: OpfData): List<TocEntry> {
        val navEntries = opfData.navPath?.let { path ->
            readEntryText(zip, path)?.let { parseNavXhtml(it, EpubPathResolver.parentDir(path)) }
        }.orEmpty()
        if (navEntries.isNotEmpty()) return navEntries

        return opfData.ncxPath?.let { path ->
            readEntryText(zip, path)?.let { parseNcx(it, EpubPathResolver.parentDir(path)) }
        }.orEmpty()
    }

    private fun parseNavXhtml(navXml: String, baseDir: String): List<TocEntry> {
        val doc = parseXml(XhtmlContentParser.preprocessEntities(navXml)) ?: return emptyList()
        val navElements = doc.getElementsByTagName("*")
        var tocNav: Element? = null
        for (i in 0 until navElements.length) {
            val el = navElements.item(i) as? Element ?: continue
            if (el.tagName.substringAfter(':').equals("nav", ignoreCase = true)) {
                val epubType = el.getAttribute("epub:type").ifBlank {
                    el.getAttribute("type").ifBlank { el.getAttribute("id") }
                }
                if (epubType.isBlank() || epubType.contains("toc", ignoreCase = true)) {
                    tocNav = el
                    break
                }
            }
        }
        val rootNav = tocNav ?: return emptyList()
        val entries = mutableListOf<TocEntry>()
        collectNavListEntries(rootNav, baseDir, level = 0, out = entries)
        return entries
    }

    private fun collectNavListEntries(
        container: Element,
        baseDir: String,
        level: Int,
        out: MutableList<TocEntry>,
    ) {
        val children = container.childNodes
        for (i in 0 until children.length) {
            val el = children.item(i) as? Element ?: continue
            when (el.tagName.substringAfter(':').lowercase()) {
                "ol", "ul" -> collectNavListEntries(el, baseDir, level, out)
                "li" -> {
                    var anchor: Element? = null
                    val nestedLists = mutableListOf<Element>()
                    val liChildren = el.childNodes
                    for (j in 0 until liChildren.length) {
                        val sub = liChildren.item(j) as? Element ?: continue
                        val subTag = sub.tagName.substringAfter(':').lowercase()
                        if (subTag == "a" && anchor == null) {
                            anchor = sub
                        } else if (subTag == "ol" || subTag == "ul") {
                            nestedLists.add(sub)
                        }
                    }
                    anchor?.let { a ->
                        val title = a.textContent.trim().replace(Regex("\\s+"), " ")
                        val raw = a.getAttribute("href")
                        if (title.isNotEmpty() && raw.isNotBlank()) {
                            val pathOnly = raw.substringBefore('#')
                            val frag = raw.substringAfter('#', "").ifEmpty { null }
                            val resolved = EpubPathResolver.resolve(baseDir, pathOnly)
                            if (resolved != null) {
                                out.add(TocEntry(title = title, href = resolved, fragmentId = frag, level = level))
                            }
                        }
                    }
                    nestedLists.forEach { nested ->
                        collectNavListEntries(nested, baseDir, level + 1, out)
                    }
                }
                else -> collectNavListEntries(el, baseDir, level, out)
            }
        }
    }

    private fun parseNcx(ncxXml: String, baseDir: String): List<TocEntry> {
        val doc = parseXml(XhtmlContentParser.preprocessEntities(ncxXml)) ?: return emptyList()
        val nodes = doc.getElementsByTagName("*")
        var navMap: Element? = null
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            if (el.tagName.substringAfter(':').equals("navMap", ignoreCase = true)) {
                navMap = el
                break
            }
        }
        val rootMap = navMap ?: return emptyList()
        val entries = mutableListOf<TocEntry>()
        collectNcxNavPoints(rootMap, baseDir, level = 0, out = entries)
        return entries
    }

    private fun collectNcxNavPoints(
        parent: Element,
        baseDir: String,
        level: Int,
        out: MutableList<TocEntry>,
    ) {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val el = children.item(i) as? Element ?: continue
            if (!el.tagName.substringAfter(':').equals("navPoint", ignoreCase = true)) continue
            var label = ""
            var src = ""
            val subNodes = el.childNodes
            for (j in 0 until subNodes.length) {
                val sub = subNodes.item(j) as? Element ?: continue
                when (sub.tagName.substringAfter(':').lowercase()) {
                    "navlabel" -> label = sub.textContent.trim().replace(Regex("\\s+"), " ")
                    "content" -> src = sub.getAttribute("src")
                }
            }
            if (label.isNotEmpty() && src.isNotBlank()) {
                val pathOnly = src.substringBefore('#')
                val frag = src.substringAfter('#', "").ifEmpty { null }
                val resolved = EpubPathResolver.resolve(baseDir, pathOnly)
                if (resolved != null) {
                    out.add(TocEntry(title = label, href = resolved, fragmentId = frag, level = level))
                }
            }
            collectNcxNavPoints(el, baseDir, level + 1, out)
        }
    }

    private fun flattenTocTitles(toc: List<TocEntry>): Map<String, String> {
        val map = linkedMapOf<String, String>()
        fun visit(items: List<TocEntry>) {
            for (item in items) {
                map.putIfAbsent(item.href, item.title)
                visit(item.children)
            }
        }
        visit(toc)
        return map
    }

    private fun readEntryText(zip: ZipFile, entryPath: String): String? {
        val entry = findZipEntry(zip, entryPath) ?: return null
        return zip.getInputStream(entry).bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
    }

    private fun findZipEntry(zip: ZipFile, path: String): ZipEntry? {
        val direct = zip.getEntry(path)
        if (direct != null) return direct
        val normalized = path.trimStart('/')
        return zip.entries().asSequence().firstOrNull {
            it.name.equals(normalized, ignoreCase = true)
        }
    }

    private fun parseXml(xml: String): Document? = runCatching {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isValidating = false
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        }
        val cleaned = xml.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        factory.newDocumentBuilder().parse(InputSource(StringReader(cleaned)))
    }.getOrNull()
}
