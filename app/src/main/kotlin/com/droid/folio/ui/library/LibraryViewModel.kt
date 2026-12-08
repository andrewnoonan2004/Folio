package com.droid.folio.ui.library

import com.droid.folio.data.BookRecord
import com.droid.folio.data.LibraryRepository
import com.droid.folio.data.LibrarySortOrder
import com.droid.folio.data.LibraryViewMode
import com.droid.folio.data.PreferencesRepository
import com.droid.folio.data.ReaderSettings
import com.droid.folio.data.ReadingProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val allBooks: List<BookRecord> = emptyList(),
    val filteredBooks: List<BookRecord> = emptyList(),
    val continueBook: BookRecord? = null,
    val progressByBook: Map<String, ReadingProgress> = emptyMap(),
    val searchQuery: String = "",
    val sortOrder: LibrarySortOrder = LibrarySortOrder.RECENT,
    val viewMode: LibraryViewMode = LibraryViewMode.GRID,
    val selectedBookIds: Set<String> = emptySet(),
    val lastSelectedAnchorId: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

/**
 * Pure JVM ViewModel managing the Folio library, search, sort, and desktop multi-selection.
 */
class LibraryViewModel(
    private val repository: LibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val searchQuery = MutableStateFlow("")
    private val sortOrder = MutableStateFlow(LibrarySortOrder.RECENT)
    private val selectedBookIds = MutableStateFlow<Set<String>>(emptySet())
    private val lastSelectedAnchorId = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)

    private data class SelectionAndStatus(
        val selectedIds: Set<String>,
        val anchorId: String?,
        val status: String?,
        val error: String?,
    )

    private val selectionFlow = combine(
        selectedBookIds,
        lastSelectedAnchorId,
        statusMessage,
        errorMessage,
    ) { selected, anchor, status, error ->
        SelectionAndStatus(selected, anchor, status, error)
    }

    val uiState: StateFlow<LibraryUiState> = combine<Any?, LibraryUiState>(
        repository.books,
        repository.progressByBook,
        preferencesRepository.settings,
        searchQuery,
        sortOrder,
        selectionFlow,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val books = values[0] as List<BookRecord>
        @Suppress("UNCHECKED_CAST")
        val progress = values[1] as Map<String, ReadingProgress>
        val settings = values[2] as ReaderSettings
        val query = values[3] as String
        val sort = values[4] as LibrarySortOrder
        val sel = values[5] as SelectionAndStatus

        val trimmed = query.trim()
        val matching = if (trimmed.isEmpty()) {
            books
        } else {
            books.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.author.contains(trimmed, ignoreCase = true)
            }
        }

        val sorted = when (sort) {
            LibrarySortOrder.RECENT -> matching.sortedByDescending { it.lastOpenedAtMs ?: it.addedAtMs }
            LibrarySortOrder.TITLE -> matching.sortedBy { it.title.lowercase() }
            LibrarySortOrder.AUTHOR -> matching.sortedBy { it.author.lowercase() }
        }

        val continueBook = books
            .filter { it.lastOpenedAtMs != null || progress.containsKey(it.id) }
            .maxByOrNull { progress[it.id]?.updatedAtMs ?: it.lastOpenedAtMs ?: 0L }
            ?: books.firstOrNull()

        LibraryUiState(
            allBooks = books,
            filteredBooks = sorted,
            continueBook = continueBook,
            progressByBook = progress,
            searchQuery = query,
            sortOrder = sort,
            viewMode = settings.libraryViewMode,
            selectedBookIds = sel.selectedIds.intersect(books.map { it.id }.toSet()),
            lastSelectedAnchorId = sel.anchorId,
            statusMessage = sel.status,
            errorMessage = sel.error,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = LibraryUiState(),
    )

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setSortOrder(order: LibrarySortOrder) {
        sortOrder.value = order
    }

    fun setViewMode(mode: LibraryViewMode) {
        scope.launch {
            preferencesRepository.updateSettings { it.copy(libraryViewMode = mode) }
        }
    }

    fun toggleBookSelection(bookId: String) {
        val current = selectedBookIds.value.toMutableSet()
        if (!current.add(bookId)) {
            current.remove(bookId)
        }
        selectedBookIds.value = current
        lastSelectedAnchorId.value = bookId
    }

    fun selectRangeTo(bookId: String) {
        val orderedIds = uiState.value.filteredBooks.map { it.id }
        val targetIdx = orderedIds.indexOf(bookId)
        if (targetIdx < 0) return
        val anchorId = lastSelectedAnchorId.value
        val anchorIdx = anchorId?.let { orderedIds.indexOf(it) } ?: -1
        if (anchorIdx < 0) {
            selectedBookIds.value = setOf(bookId)
            lastSelectedAnchorId.value = bookId
            return
        }
        val range = if (anchorIdx <= targetIdx) anchorIdx..targetIdx else targetIdx..anchorIdx
        selectedBookIds.value = selectedBookIds.value + range.map { orderedIds[it] }
    }

    fun clearSelection() {
        selectedBookIds.value = emptySet()
        lastSelectedAnchorId.value = null
    }

    fun deleteBook(bookId: String) {
        scope.launch {
            repository.deleteBook(bookId)
            selectedBookIds.value = selectedBookIds.value - bookId
            statusMessage.value = "Removed book from library"
        }
    }

    fun deleteSelectedBooks() {
        val ids = uiState.value.selectedBookIds.toList()
        if (ids.isEmpty()) return
        scope.launch {
            ids.forEach { repository.deleteBook(it) }
            clearSelection()
            statusMessage.value = "Removed ${ids.size} book(s)"
        }
    }

    fun notifyStatus(message: String) {
        errorMessage.value = null
        statusMessage.value = message
    }

    fun notifyError(message: String) {
        statusMessage.value = null
        errorMessage.value = message
    }

    fun clearBanner() {
        statusMessage.value = null
        errorMessage.value = null
    }
}
