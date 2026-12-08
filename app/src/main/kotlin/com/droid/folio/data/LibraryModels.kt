package com.droid.folio.data

/**
 * Persisted library record for an imported EPUB book.
 */
data class BookRecord(
    val id: String,
    val title: String,
    val author: String,
    val language: String,
    val description: String,
    val filePath: String,
    val coverPath: String?,
    val chapterCount: Int,
    val addedAtMs: Long,
    val lastOpenedAtMs: Long?,
)

/**
 * Persisted reading position for a book.
 */
data class ReadingProgress(
    val bookId: String,
    val chapterIndex: Int,
    val blockIndex: Int,
    val pageIndex: Int,
    val progressFraction: Float,
    val updatedAtMs: Long,
)

/**
 * Persisted bookmark within a book.
 */
data class BookmarkRecord(
    val id: String,
    val bookId: String,
    val chapterIndex: Int,
    val blockIndex: Int,
    val chapterTitle: String,
    val excerpt: String,
    val note: String,
    val createdAtMs: Long,
)

/**
 * In-book search result pointing to a matching chapter and block.
 */
data class SearchMatch(
    val chapterIndex: Int,
    val chapterTitle: String,
    val blockIndex: Int,
    val snippet: String,
)

enum class LibrarySortOrder(val label: String) {
    RECENT("Recent"),
    TITLE("Title"),
    AUTHOR("Author"),
}
