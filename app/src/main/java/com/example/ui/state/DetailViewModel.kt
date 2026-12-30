package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.InstallerEngine
import com.example.core.ResolvedDependency
import com.example.data.local.FolderShortcutEntity
import com.example.data.local.LocalRepository
import com.example.data.model.ModLoader
import com.example.data.model.ModrinthVersion
import com.example.data.model.ProjectDetail
import com.example.data.model.ProjectType
import com.example.data.remote.ModrinthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val project: ProjectDetail? = null,
    val allVersions: List<ModrinthVersion> = emptyList(),
    val showAllVersions: Boolean = false,
    val selectedVersion: ModrinthVersion? = null,
    val dependencies: List<ResolvedDependency> = emptyList(),
    val isResolvingDeps: Boolean = false,
    val filterLoader: ModLoader = ModLoader.FABRIC,
    val filterGameVersion: String = "1.21.4",
    val isAlreadyInstalled: Boolean = false,
) {
    val visibleVersions: List<ModrinthVersion>
        get() {
            if (showAllVersions) return allVersions
            val pType = ProjectType.fromApi(project?.projectType)
            val filtered = allVersions.filter { ver ->
                val loaderOk = (pType != ProjectType.MOD && pType != ProjectType.MODPACK) ||
                    filterLoader == ModLoader.ANY ||
                    ver.loaders.any { it.equals(filterLoader.apiValue, ignoreCase = true) }
                val gameOk = filterGameVersion.isBlank() ||
                    ver.gameVersions.any { it == filterGameVersion }
                loaderOk && gameOk
            }
            return filtered.ifEmpty { allVersions }
        }
}

class DetailViewModel(
    private val projectId: String,
    private val modrinthRepo: ModrinthRepository,
    private val localRepo: LocalRepository,
    private val installerEngine: InstallerEngine,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    val activeShortcut: StateFlow<FolderShortcutEntity?> = localRepo.activeShortcut
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        loadProject()
    }

    fun loadProject() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val shortcut = localRepo.activeShortcut.first()
            val loader = shortcut?.let { ModLoader.fromApi(it.preferredLoader) } ?: ModLoader.FABRIC
            val gameVer = shortcut?.preferredMcVersion ?: "1.21.4"
            val installed = shortcut?.let { localRepo.findInstalledByProject(it.id, projectId) != null } ?: false

            val detailRes = modrinthRepo.getProject(projectId)
            val versionsRes = modrinthRepo.getProjectVersions(projectId)

            val detail = detailRes.getOrNull()
            if (detail == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = detailRes.exceptionOrNull()?.message ?: "Failed to load project details.",
                    )
                }
                return@launch
            }
            val versions = versionsRes.getOrNull().orEmpty()
            val pType = ProjectType.fromApi(detail.projectType)
            val compatible = versions.filter { ver ->
                val loaderOk = (pType != ProjectType.MOD && pType != ProjectType.MODPACK) ||
                    ver.loaders.any { it.equals(loader.apiValue, ignoreCase = true) }
                val gameOk = ver.gameVersions.any { it == gameVer }
                loaderOk && gameOk
            }
            val initialPick = compatible.firstOrNull { it.versionType == "release" }
                ?: compatible.firstOrNull()
                ?: versions.firstOrNull { it.versionType == "release" }
                ?: versions.firstOrNull()

            _uiState.update {
                it.copy(
                    isLoading = false,
                    project = detail,
                    allVersions = versions,
                    selectedVersion = initialPick,
                    filterLoader = loader,
                    filterGameVersion = gameVer,
                    isAlreadyInstalled = installed,
                    showAllVersions = compatible.isEmpty(),
                )
            }
            initialPick?.let { resolveDeps(it, loader) }
        }
    }

    fun toggleShowAllVersions() {
        _uiState.update { it.copy(showAllVersions = !it.showAllVersions) }
    }

    fun selectVersion(version: ModrinthVersion) {
        _uiState.update { it.copy(selectedVersion = version) }
        resolveDeps(version, _uiState.value.filterLoader)
    }

    private fun resolveDeps(version: ModrinthVersion, loader: ModLoader) {
        val pType = ProjectType.fromApi(_uiState.value.project?.projectType)
        if (pType != ProjectType.MOD || version.dependencies.none { it.dependencyType == "required" }) {
            _uiState.update { it.copy(dependencies = emptyList(), isResolvingDeps = false) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isResolvingDeps = true) }
            val deps = installerEngine.previewRequiredDependencies(
                shortcutId = activeShortcut.value?.id,
                rootVersion = version,
                loaderHint = if (loader == ModLoader.ANY) ModLoader.FABRIC else loader,
            )
            _uiState.update { it.copy(dependencies = deps, isResolvingDeps = false) }
        }
    }

    fun installSelected(onNeedFolder: () -> Unit, onQueued: (String) -> Unit) {
        val shortcut = activeShortcut.value
        if (shortcut == null) {
            onNeedFolder()
            return
        }
        val state = _uiState.value
        val project = state.project ?: return
        val version = state.selectedVersion ?: return
        val type = ProjectType.fromApi(project.projectType)

        installerEngine.enqueueInstall(
            shortcut = shortcut,
            projectId = project.id,
            title = project.title,
            iconUrl = project.iconUrl,
            projectType = type,
            version = version,
            loaderHint = if (state.filterLoader == ModLoader.ANY) ModLoader.FABRIC else state.filterLoader,
        )
        onQueued(
            if (type == ProjectType.MODPACK) "Extracting ${project.title} → ${shortcut.label}"
            else "Queued ${project.title} → ${shortcut.label}",
        )
    }

    class Factory(
        private val projectId: String,
        private val modrinthRepo: ModrinthRepository,
        private val localRepo: LocalRepository,
        private val installerEngine: InstallerEngine,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DetailViewModel(projectId, modrinthRepo, localRepo, installerEngine) as T
    }
}
