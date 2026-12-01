package com.lumenscan.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lumenscan.app.data.db.DocumentEntity
import com.lumenscan.app.data.db.FolderWithCount
import com.lumenscan.app.data.prefs.AppSettings
import com.lumenscan.app.data.prefs.LibraryLayout
import com.lumenscan.app.data.prefs.SettingsRepository
import com.lumenscan.app.data.repo.DocumentRepository
import com.lumenscan.app.di.AppContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SortOrder { NAME, CREATED, MODIFIED, SIZE, TYPE }
enum class LibraryFilter { ALL, FAVORITES, SCANS, PDFS }

data class LibraryState(
    val documents: List<DocumentEntity> = emptyList(),
    val folders: List<FolderWithCount> = emptyList(),
    val query: String = "",
    val sort: SortOrder = SortOrder.MODIFIED,
    val ascending: Boolean = false,
    val filter: LibraryFilter = LibraryFilter.ALL,
    val layout: LibraryLayout = LibraryLayout.GRID,
    val selected: Set<String> = emptySet(),
    val loading: Boolean = true,
    val error: String? = null,
    val settings: AppSettings = AppSettings()
) {
    val visible: List<DocumentEntity>
        get() {
            val filtered = documents.filter { document ->
                when (filter) {
                    LibraryFilter.ALL -> true
                    LibraryFilter.FAVORITES -> document.isFavorite
                    LibraryFilter.SCANS -> document.type == "SCAN"
                    LibraryFilter.PDFS -> document.type == "PDF"
                }
            }
            val sorted = when (sort) {
                SortOrder.NAME -> filtered.sortedBy { it.name.lowercase() }
                SortOrder.CREATED -> filtered.sortedBy { it.createdAt }
                SortOrder.MODIFIED -> filtered.sortedBy { it.updatedAt }
                SortOrder.SIZE -> filtered.sortedBy { it.sizeBytes }
                SortOrder.TYPE -> filtered.sortedBy { it.type }
            }
            return if (ascending) sorted else sorted.reversed()
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentsViewModel(
    private val repository: DocumentRepository,
    private val settings: SettingsRepository
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val sort = MutableStateFlow(SortOrder.MODIFIED)
    private val ascending = MutableStateFlow(false)
    private val filter = MutableStateFlow(LibraryFilter.ALL)
    private val selected = MutableStateFlow<Set<String>>(emptySet())
    private val error = MutableStateFlow<String?>(null)

    private val documentsFlow = query.flatMapLatest { term ->
        if (term.isBlank()) repository.observeDocuments() else repository.search(term.trim())
    }

    // combine has typed overloads only up to five flows, so the six sources are folded in stages.
    val state: StateFlow<LibraryState> = combine(
        documentsFlow,
        repository.observeFolders(),
        query,
        sort
    ) { docs, folders, q, s ->
        LibraryState(documents = docs, folders = folders, query = q, sort = s, selected = selected.value)
    }.combine(ascending) { state, asc -> state.copy(ascending = asc) }
        .combine(filter) { state, f -> state.copy(filter = f) }
        .combine(selected) { state, selection -> state.copy(selected = selection) }
        .combine(settings.settings) { state, appSettings -> state.copy(settings = appSettings, layout = appSettings.layout, loading = false) }
        .combine(error) { state, message -> state.copy(error = message) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState())

    fun setQuery(value: String) { query.value = value }
    fun setSort(value: SortOrder) { sort.value = value }
    fun toggleAscending() { ascending.value = !ascending.value }
    fun setFilter(value: LibraryFilter) { filter.value = value }

    fun toggleSelection(id: String) {
        selected.value = if (selected.value.contains(id)) selected.value - id else selected.value + id
    }

    fun clearSelection() { selected.value = emptySet() }

    fun selectAll() { selected.value = state.value.visible.map { it.id }.toSet() }

    fun rename(id: String, name: String) = viewModelScope.launch {
        repository.renameDocument(id, name).onFailure { error.value = it.message }
    }

    fun toggleFavorite(id: String, favorite: Boolean) = viewModelScope.launch {
        repository.setFavorite(id, favorite).onFailure { error.value = it.message }
    }

    fun delete(ids: List<String>) = viewModelScope.launch {
        repository.delete(ids).onFailure { error.value = it.message }
        selected.value = emptySet()
    }

    fun duplicate(id: String) = viewModelScope.launch {
        repository.duplicate(id).onFailure { error.value = it.message }
    }

    fun moveTo(ids: List<String>, folderId: String?) = viewModelScope.launch {
        repository.moveTo(ids, folderId).onFailure { error.value = it.message }
        selected.value = emptySet()
    }

    fun createFolder(name: String) = viewModelScope.launch {
        repository.createFolder(name).onFailure { error.value = it.message }
    }

    fun deleteFolder(id: String) = viewModelScope.launch {
        repository.deleteFolder(id).onFailure { error.value = it.message }
    }

    fun setLayout(layout: LibraryLayout) = viewModelScope.launch { settings.setLayout(layout) }

    fun clearError() { error.value = null }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { DocumentsViewModel(container.documents, container.settings) }
        }
    }
}
