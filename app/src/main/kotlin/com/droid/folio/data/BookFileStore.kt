package com.droid.folio.data

import android.content.Context
import android.net.Uri
import com.droid.folio.epub.EpubParser
import java.io.File
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Manages copying EPUB archives into app-owned internal storage and extracting covers.
 */
class BookFileStore(
    private val context: Context,
    private val parser: EpubParser = EpubParser(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val booksDir: File
        get() = File(context.filesDir, "books").apply { mkdirs() }

    private val coversDir: File
        get() = File(context.filesDir, "covers").apply { mkdirs() }

    /**
     * Copies a foreign [contentUri] into app-owned `filesDir/books/`, validates it as an EPUB,
     * and inserts it into [repository]. Deletes any partial file if validation or copy fails.
     */
    suspend fun importFromUri(
        contentUri: Uri,
        repository: LibraryRepository,
    ): Result<BookRecord> = withContext(ioDispatcher) {
        val bookId = UUID.randomUUID().toString()
        val targetFile = File(booksDir, "$bookId.epub")
        try {
            val stream = context.contentResolver.openInputStream(contentUri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to open EPUB stream"))
            stream.use { input ->
                copyStreamToFile(input, targetFile)
            }
            if (!targetFile.exists() || targetFile.length() == 0L) {
                targetFile.delete()
                return@withContext Result.failure(IllegalArgumentException("Imported file is empty"))
            }
            val record = indexLocalEpubFile(bookId, targetFile)
            repository.upsertBook(record)
            Result.success(record)
        } catch (t: Throwable) {
            targetFile.delete()
            Result.failure(t)
        }
    }

    /**
     * Seeds bundled sample books on first launch when the library is empty.
     */
    suspend fun seedStarterBooksIfEmpty(repository: LibraryRepository) = withContext(ioDispatcher) {
        val prefs = context.getSharedPreferences("folio_seed", Context.MODE_PRIVATE)
        if (prefs.getBoolean("seeded_v1", false)) return@withContext
        val existing = repository.books.first()
        if (existing.isNotEmpty()) {
            prefs.edit().putBoolean("seeded_v1", true).apply()
            return@withContext
        }

        val assetNames = runCatching { context.assets.list("books")?.toList().orEmpty() }
            .getOrDefault(emptyList())
            .filter { it.endsWith(".epub", ignoreCase = true) }

        for (assetName in assetNames) {
            val bookId = UUID.nameUUIDFromBytes("seed:$assetName".toByteArray()).toString()
            val targetFile = File(booksDir, "$bookId.epub")
            if (!targetFile.exists()) {
                context.assets.open("books/$assetName").use { input ->
                    copyStreamToFile(input, targetFile)
                }
            }
            runCatching {
                val record = indexLocalEpubFile(bookId, targetFile)
                repository.upsertBook(record)
            }.onFailure {
                targetFile.delete()
            }
        }
        prefs.edit().putBoolean("seeded_v1", true).apply()
    }

    private fun indexLocalEpubFile(bookId: String, epubFile: File): BookRecord {
        val (metadata, chapterCount) = parser.readMetadataAndChapterCount(epubFile)
        val coverPath = metadata.coverImagePath?.let { entryPath ->
            val coverBytes = parser.extractEntryBytes(epubFile, entryPath)
            if (coverBytes != null && coverBytes.isNotEmpty()) {
                val ext = entryPath.substringAfterLast('.', "png")
                val coverFile = File(coversDir, "$bookId.$ext")
                coverFile.writeBytes(coverBytes)
                coverFile.absolutePath
            } else {
                null
            }
        }

        return BookRecord(
            id = bookId,
            title = metadata.title,
            author = metadata.author,
            language = metadata.language,
            description = metadata.description,
            filePath = epubFile.absolutePath,
            coverPath = coverPath,
            chapterCount = chapterCount,
            addedAtMs = System.currentTimeMillis(),
            lastOpenedAtMs = null,
        )
    }

    private fun copyStreamToFile(input: InputStream, targetFile: File) {
        targetFile.outputStream().use { out ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                out.write(buffer, 0, read)
            }
            out.flush()
        }
    }
}
