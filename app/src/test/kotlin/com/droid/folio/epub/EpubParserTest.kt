package com.droid.folio.epub

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EpubParserTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun parseBook_readsEpub3NavMetadataCoverAndChapters() {
        val epubFile = createSampleEpub3(tempFolder.newFile("sample3.epub"))
        val parser = EpubParser()

        val book = parser.parseBook(epubFile)

        assertEquals("Sample EPUB Three", book.metadata.title)
        assertEquals("Ada Lovelace", book.metadata.author)
        assertEquals("en", book.metadata.language)
        assertEquals("OEBPS/images/cover.png", book.metadata.coverImagePath)
        assertEquals(2, book.chapters.size)
        assertEquals("Chapter 1", book.chapters[0].title)
        assertEquals("Chapter 2", book.chapters[1].title)
        assertEquals(2, book.toc.size)
        assertEquals("OEBPS/text/ch1.xhtml", book.toc[0].href)

        val coverBytes = parser.extractEntryBytes(epubFile, book.metadata.coverImagePath!!)
        assertNotNull(coverBytes)
        assertTrue(coverBytes!!.isNotEmpty())
    }

    @Test
    fun parseBook_fallsBackToEpub2NcxToc() {
        val epubFile = createSampleEpub2Ncx(tempFolder.newFile("sample2.epub"))
        val parser = EpubParser()

        val book = parser.parseBook(epubFile)

        assertEquals("Legacy NCX Book", book.metadata.title)
        assertEquals("Charles Babbage", book.metadata.author)
        assertEquals(2, book.toc.size)
        assertEquals("Prologue", book.toc[0].title)
        assertEquals("OEBPS/prologue.xhtml", book.toc[0].href)
        assertEquals("Epilogue", book.toc[1].title)
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseBook_rejectsNonEpubFile() {
        val invalid = tempFolder.newFile("not_an_epub.epub")
        invalid.writeText("plain text not a zip")
        EpubParser().parseBook(invalid)
    }

    private fun createSampleEpub3(target: File): File {
        ZipOutputStream(target.outputStream()).use { zos ->
            fun put(name: String, content: ByteArray) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content)
                zos.closeEntry()
            }
            put("mimetype", "application/epub+zip".toByteArray())
            put(
                "META-INF/container.xml",
                """
                <?xml version="1.0"?>
                <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                  <rootfiles>
                    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                  </rootfiles>
                </container>
                """.trimIndent().toByteArray(),
            )
            put(
                "OEBPS/content.opf",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id">
                  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                    <dc:identifier id="id">urn:uuid:123</dc:identifier>
                    <dc:title>Sample EPUB Three</dc:title>
                    <dc:creator>Ada Lovelace</dc:creator>
                    <dc:language>en</dc:language>
                    <dc:description>Test description</dc:description>
                  </metadata>
                  <manifest>
                    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
                    <item id="cover" href="images/cover.png" media-type="image/png" properties="cover-image"/>
                    <item id="c1" href="text/ch1.xhtml" media-type="application/xhtml+xml"/>
                    <item id="c2" href="text/ch2.xhtml" media-type="application/xhtml+xml"/>
                  </manifest>
                  <spine>
                    <itemref idref="c1"/>
                    <itemref idref="c2"/>
                  </spine>
                </package>
                """.trimIndent().toByteArray(),
            )
            put(
                "OEBPS/nav.xhtml",
                """
                <html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
                <body>
                  <nav epub:type="toc">
                    <ol>
                      <li><a href="text/ch1.xhtml">Chapter 1</a></li>
                      <li><a href="text/ch2.xhtml">Chapter 2</a></li>
                    </ol>
                  </nav>
                </body>
                </html>
                """.trimIndent().toByteArray(),
            )
            put("OEBPS/images/cover.png", byteArrayOf(1, 2, 3, 4))
            put("OEBPS/text/ch1.xhtml", "<html><body><h1>Chapter 1</h1><p>First body.</p></body></html>".toByteArray())
            put("OEBPS/text/ch2.xhtml", "<html><body><h1>Chapter 2</h1><p>Second body.</p></body></html>".toByteArray())
        }
        return target
    }

    private fun createSampleEpub2Ncx(target: File): File {
        ZipOutputStream(target.outputStream()).use { zos ->
            fun put(name: String, content: ByteArray) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content)
                zos.closeEntry()
            }
            put(
                "META-INF/container.xml",
                """
                <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                  <rootfiles><rootfile full-path="OEBPS/package.opf" media-type="application/oebps-package+xml"/></rootfiles>
                </container>
                """.trimIndent().toByteArray(),
            )
            put(
                "OEBPS/package.opf",
                """
                <package xmlns="http://www.idpf.org/2007/opf" version="2.0" unique-identifier="id">
                  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                    <dc:title>Legacy NCX Book</dc:title>
                    <dc:creator>Charles Babbage</dc:creator>
                  </metadata>
                  <manifest>
                    <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>
                    <item id="p1" href="prologue.xhtml" media-type="application/xhtml+xml"/>
                    <item id="p2" href="epilogue.xhtml" media-type="application/xhtml+xml"/>
                  </manifest>
                  <spine toc="ncx">
                    <itemref idref="p1"/>
                    <itemref idref="p2"/>
                  </spine>
                </package>
                """.trimIndent().toByteArray(),
            )
            put(
                "OEBPS/toc.ncx",
                """
                <ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">
                  <navMap>
                    <navPoint id="n1" playOrder="1">
                      <navLabel><text>Prologue</text></navLabel>
                      <content src="prologue.xhtml#start"/>
                    </navPoint>
                    <navPoint id="n2" playOrder="2">
                      <navLabel><text>Epilogue</text></navLabel>
                      <content src="epilogue.xhtml"/>
                    </navPoint>
                  </navMap>
                </ncx>
                """.trimIndent().toByteArray(),
            )
            put("OEBPS/prologue.xhtml", "<html><body><p>Opening lines.</p></body></html>".toByteArray())
            put("OEBPS/epilogue.xhtml", "<html><body><p>Closing lines.</p></body></html>".toByteArray())
        }
        return target
    }
}
