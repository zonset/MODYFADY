package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.InstallerEngine
import com.example.data.local.FolderShortcutEntity
import com.example.data.local.LocalRepository
import com.example.data.model.ModLoader
import com.example.data.model.ProjectType
import com.example.data.model.SearchHit
import com.example.data.model.SortIndex
import com.example.data.remote.ModrinthRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExploreUiState(
    val query: String = "",
    val projectType: ProjectType = ProjectType.MOD,
    val loader: ModLoader = ModLoader.FABRIC,
    val gameVersion: String = "1.21.4",
    val sortIndex: SortIndex = SortIndex.DOWNLOADS,
    val availableGameVersions: List<String> = ModrinthRepository.FALLBACK_GAME_VERSIONS,
    val hits: List<SearchHit> = emptyList(),
    val totalHits: Int = 0,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val quickInstallingId: String? = null,
) {
    val canLoadMore: Boolean get() = hits.size < totalHits && !isLoading && !isLoadingMore
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class ExploreViewModel(
    private val modrinthRepo: ModrinthRepository,
    private val localRepo: LocalRepository,
    private val installerEngine: InstallerEngine,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    private val queryFlow = MutableStateFlow("")
    private var searchJob: Job? = null
    private var lastSyncedShortcutId: Long? = null

    val activeShortcut: StateFlow<FolderShortcutEntity?> = localRepo.activeShortcut
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val installedProjectIds: StateFlow<Set<String>> = localRepo.activeShortcut
        .flatMapLatest { shortcut ->
            if (shortcut == null) flowOf(emptySet())
            else localRepo.observeInstalled(shortcut.id).map { list ->
                list.mapNotNull { it.projectId }.toSet()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    init {
        viewModelScope.launch {
            modrinthRepo.getReleaseGameVersions().onSuccess { versions ->
                _uiState.update { it.copy(availableGameVersions = versions) }
            }
        }

        // Sync loader and MC version once whenever the user switches to a different shortcut
        viewModelScope.launch {
            localRepo.activeShortcut.collect { shortcut ->
                if (shortcut != null && shortcut.id != lastSyncedShortcutId) {
                    lastSyncedShortcutId = shortcut.id
                    _uiState.update {
                        it.copy(
                            loader = ModLoader.fromApi(shortcut.preferredLoader),
                            gameVersion = shortcut.preferredMcVersion,
                        )
                    }
                    performSearch(reset = true)
                }
            }
        }

        viewModelScope.launch {
            queryFlow
                .debounce(350L)
                .distinctUntilChanged()
                .collect {
                    performSearch(reset = true)
                }
        }
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        queryFlow.value = newQuery
    }

    fun onSearchSubmit() {
        performSearch(reset = true)
    }

    fun onProjectTypeChange(type: ProjectType) {
        if (_uiState.value.projectType == type) return
        _uiState.update { it.copy(projectType = type) }
        performSearch(reset = true)
    }

    fun onLoaderChange(loader: ModLoader) {
        _uiState.update { it.copy(loader = loader) }
        performSearch(reset = true)
    }

    fun onGameVersionChange(version: String) {
        _uiState.update { it.copy(gameVersion = version) }
        performSearch(reset = true)
    }

    fun onSortChange(sort: SortIndex) {
        _uiState.update { it.copy(sortIndex = sort) }
        performSearch(reset = true)
    }

    fun loadMore() {
        if (!_uiState.value.canLoadMore) return
        performSearch(reset = false)
    }

    fun retry() = performSearch(reset = true)

    fun quickInstall(
        hit: SearchHit,
        onNeedFolder: () -> Unit,
        onMessage: (String) -> Unit,
    ) {
        val shortcut = activeShortcut.value
        if (shortcut == null) {
            onNeedFolder()
            return
        }
        val state = _uiState.value
        val type = ProjectType.fromApi(hit.projectType)
        val loaderFilter = if (type == ProjectType.MOD || type == ProjectType.MODPACK) state.loader else null
        val versionFilter = state.gameVersion.takeIf { it.isNotBlank() }

        viewModelScope.launch {
            _uiState.update { it.copy(quickInstallingId = hit.projectId) }
            val result = modrinthRepo.getProjectVersions(hit.projectId, loaderFilter, versionFilter)
            val fallback = if (result.getOrNull().isNullOrEmpty() && (loaderFilter != null || versionFilter != null)) {
                modrinthRepo.getProjectVersions(hit.projectId, loaderFilter, null)
            } else {
                result
            }
            val versions = fallback.getOrNull().orEmpty()
            val picked = versions.firstOrNull { it.versionType == "release" } ?: versions.firstOrNull()
            _uiState.update { it.copy(quickInstallingId = null) }

            if (picked == null) {
                onMessage("No compatible version found for ${hit.title}. Open details to pick manually.")
                return@launch
            }
            installerEngine.enqueueInstall(
                shortcut = shortcut,
                projectId = hit.projectId,
                title = hit.title,
                iconUrl = hit.iconUrl,
                projectType = type,
                version = picked,
                loaderHint = if (state.loader == ModLoader.ANY) ModLoader.FABRIC else state.loader,
            )
            onMessage("Queued ${hit.title} → ${shortcut.label}")
        }
    }

    private fun performSearch(reset: Boolean) {
        if (reset) searchJob?.cancel()
        val state = _uiState.value
        val offset = if (reset) 0 else state.hits.size

        searchJob = viewModelScope.launch {
            _uiState.update {
                if (reset) it.copy(isLoading = true, errorMessage = null)
                else it.copy(isLoadingMore = true, errorMessage = null)
            }
            val result = modrinthRepo.searchProjects(
                query = state.query,
                projectType = state.projectType,
                loader = state.loader,
                gameVersion = state.gameVersion.takeIf { it.isNotBlank() },
                sortIndex = state.sortIndex,
                offset = offset,
                limit = 20,
            )
            result.onSuccess { response ->
                _uiState.update { current ->
                    val merged = if (reset) response.hits else (current.hits + response.hits).distinctBy { it.projectId }
                    current.copy(
                        hits = merged,
                        totalHits = response.totalHits,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = err.message ?: "Could not reach Modrinth. Check your connection.",
                    )
                }
            }
        }
    }

    class Factory(
        private val modrinthRepo: ModrinthRepository,
        private val localRepo: LocalRepository,
        private val installerEngine: InstallerEngine,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ExploreViewModel(modrinthRepo, localRepo, installerEngine) as T
    }
}
