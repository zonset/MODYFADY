package com.example.ui.state

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.InstallerEngine
import com.example.core.SafFolderManager
import com.example.data.local.FolderShortcutEntity
import com.example.data.local.InstalledEntryEntity
import com.example.data.local.LocalRepository
import com.example.data.model.FolderRole
import com.example.data.model.ModLoader
import com.example.data.model.ModrinthVersion
import com.example.data.model.ProjectType
import com.example.data.remote.ModrinthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class InstalledFilter(val label: String, val subfolder: String?) {
    ALL("All", null),
    MODS("Mods", "mods"),
    RESOURCEPACKS("Resources", "resourcepacks"),
    SHADERS("Shaders", "shaderpacks"),
}

data class InstalledItemUi(
    val entry: InstalledEntryEntity,
    val availableUpdate: ModrinthVersion? = null,
)

data class InstalledUiState(
    val filter: InstalledFilter = InstalledFilter.ALL,
    val isScanning: Boolean = false,
    val isCheckingUpdates: Boolean = false,
    val lastMessage: String? = null,
    val updateMap: Map<Long, ModrinthVersion> = emptyMap(), // entry.id -> latest version
)

@OptIn(ExperimentalCoroutinesApi::class)
class InstalledViewModel(
    private val localRepo: LocalRepository,
    private val modrinthRepo: ModrinthRepository,
    private val safManager: SafFolderManager,
    private val installerEngine: InstallerEngine,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InstalledUiState())
    val uiState: StateFlow<InstalledUiState> = _uiState.asStateFlow()

    val activeShortcut: StateFlow<FolderShortcutEntity?> = localRepo.activeShortcut
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val rawEntries: StateFlow<List<InstalledEntryEntity>> = localRepo.activeShortcut
        .flatMapLatest { shortcut ->
            if (shortcut == null) flowOf(emptyList())
            else localRepo.observeInstalled(shortcut.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredItems: StateFlow<List<InstalledItemUi>> = combine(rawEntries, _uiState) { entries, ui ->
        val sub = ui.filter.subfolder
        entries
            .filter { sub == null || it.subfolder.equals(sub, ignoreCase = true) }
            .map { InstalledItemUi(entry = it, availableUpdate = ui.updateMap[it.id]) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalUpdatesCount: StateFlow<Int> = combine(rawEntries, _uiState) { entries, ui ->
        val activeIds = entries.map { it.id }.toSet()
        ui.updateMap.keys.count { it in activeIds }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private var lastScannedShortcutId: Long? = null

    init {
        viewModelScope.launch {
            localRepo.activeShortcut.collect { shortcut ->
                if (shortcut != null && shortcut.id != lastScannedShortcutId) {
                    lastScannedShortcutId = shortcut.id
                    _uiState.update { it.copy(updateMap = emptyMap()) }
                    scanActiveFolder()
                }
            }
        }
    }

    fun setFilter(filter: InstalledFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(lastMessage = null) }
    }

    fun scanActiveFolder() {
        val shortcut = activeShortcut.value ?: return
        if (!safManager.hasPersistedPermission(shortcut.treeUri)) {
            _uiState.update {
                it.copy(lastMessage = "Storage access expired. Re-link '${shortcut.label}' in Folders.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            withContext(Dispatchers.IO) {
                val treeUri = Uri.parse(shortcut.treeUri)
                val rootDoc = safManager.getRootDocumentUri(treeUri)
                val role = FolderRole.fromName(shortcut.role)
                val existingByKey = localRepo.getInstalledOnce(shortcut.id)
                    .associateBy { "${it.subfolder}/${it.fileName}".lowercase() }
                val seenKeys = mutableSetOf<String>()

                val foldersToScan: List<Pair<String, Uri>> = when (role) {
                    FolderRole.INSTANCE_ROOT -> {
                        val children = runCatching { safManager.listChildren(treeUri, rootDoc) }.getOrDefault(emptyList())
                        listOf("mods", "resourcepacks", "shaderpacks").mapNotNull { target ->
                            val match = children.firstOrNull { it.isDirectory && it.name.equals(target, ignoreCase = true) }
                            match?.let { target to it.documentUri }
                        }
                    }
                    FolderRole.MODS_ONLY -> listOf("mods" to rootDoc)
                    FolderRole.RESOURCEPACKS_ONLY -> listOf("resourcepacks" to rootDoc)
                    FolderRole.SHADERPACKS_ONLY -> listOf("shaderpacks" to rootDoc)
                }

                val toUpsert = mutableListOf<InstalledEntryEntity>()
                for ((subfolder, dirUri) in foldersToScan) {
                    val files = runCatching { safManager.listChildren(treeUri, dirUri) }.getOrDefault(emptyList())
                    for (file in files) {
                        if (file.isDirectory) continue
                        val lower = file.name.lowercase()
                        val isSupported = lower.endsWith(".jar") || lower.endsWith(".jar.disabled") ||
                            lower.endsWith(".zip") || lower.endsWith(".zip.disabled")
                        if (!isSupported) continue

                        val key = "$subfolder/${file.name}".lowercase()
                        seenKeys.add(key)
                        val existing = existingByKey[key]
                        val enabled = !lower.endsWith(".disabled")
                        if (existing != null) {
                            toUpsert.add(
                                existing.copy(
                                    documentUri = file.documentUri.toString(),
                                    sizeBytes = file.sizeBytes,
                                    enabled = enabled,
                                ),
                            )
                        } else {
                            val cleanTitle = file.name
                                .removeSuffix(".disabled")
                                .removeSuffix(".jar")
                                .removeSuffix(".zip")
                            toUpsert.add(
                                InstalledEntryEntity(
                                    shortcutId = shortcut.id,
                                    subfolder = subfolder,
                                    fileName = file.name,
                                    documentUri = file.documentUri.toString(),
                                    sizeBytes = file.sizeBytes,
                                    enabled = enabled,
                                    title = cleanTitle,
                                    projectType = when (subfolder) {
                                        "resourcepacks" -> ProjectType.RESOURCEPACK.apiValue
                                        "shaderpacks" -> ProjectType.SHADER.apiValue
                                        else -> ProjectType.MOD.apiValue
                                    },
                                ),
                            )
                        }
                    }
                }
                if (toUpsert.isNotEmpty()) {
                    localRepo.upsertInstalledAll(toUpsert)
                }
                // Remove DB entries whose files no longer exist on disk
                existingByKey.forEach { (key, entity) ->
                    if (key !in seenKeys) {
                        localRepo.deleteInstalled(entity.id)
                    }
                }
                localRepo.updateLastScanned(shortcut.id, System.currentTimeMillis())
            }
            _uiState.update { it.copy(isScanning = false) }
        }
    }

    fun toggleEnabled(entry: InstalledEntryEntity) {
        viewModelScope.launch {
            val docUri = Uri.parse(entry.documentUri)
            val newName = if (entry.enabled) {
                if (entry.fileName.endsWith(".disabled", ignoreCase = true)) entry.fileName
                else "${entry.fileName}.disabled"
            } else {
                entry.fileName.removeSuffix(".disabled")
            }
            runCatching {
                val renamedUri = safManager.renameDocument(docUri, newName)
                localRepo.deleteInstalled(entry.id)
                localRepo.upsertInstalled(
                    entry.copy(
                        id = 0,
                        fileName = newName,
                        documentUri = renamedUri.toString(),
                        enabled = !entry.enabled,
                    ),
                )
            }.onFailure { err ->
                _uiState.update { it.copy(lastMessage = "Could not toggle ${entry.fileName}: ${err.message}") }
            }
        }
    }

    fun deleteEntry(entry: InstalledEntryEntity) {
        viewModelScope.launch {
            val ok = safManager.deleteDocument(Uri.parse(entry.documentUri))
            localRepo.deleteInstalled(entry.id)
            _uiState.update { state ->
                state.copy(
                    updateMap = state.updateMap - entry.id,
                    lastMessage = if (ok) "Deleted ${entry.fileName}" else "Removed ${entry.fileName} from list",
                )
            }
        }
    }

    fun checkForUpdates() {
        val shortcut = activeShortcut.value ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdates = true, lastMessage = null) }
            val entries = localRepo.getInstalledOnce(shortcut.id)
            if (entries.isEmpty()) {
                _uiState.update { it.copy(isCheckingUpdates = false, lastMessage = "No installed files to check.") }
                return@launch
            }

            // Compute missing SHA-1 hashes in background
            val hashedEntries = withContext(Dispatchers.IO) {
                entries.map { entry ->
                    val hash = entry.sha1 ?: runCatching {
                        safManager.computeSha1(Uri.parse(entry.documentUri)).also { h ->
                            localRepo.updateInstalled(entry.copy(sha1 = h))
                        }
                    }.getOrNull()
                    entry.copy(sha1 = hash)
                }
            }

            val allHashes = hashedEntries.mapNotNull { it.sha1 }.distinct()
            if (allHashes.isEmpty()) {
                _uiState.update { it.copy(isCheckingUpdates = false, lastMessage = "Could not read files to hash.") }
                return@launch
            }

            // 1. Identify any untracked files via Modrinth bulk hash lookup
            val identified = modrinthRepo.identifyFilesByHash(allHashes).getOrNull().orEmpty()
            val projectIdsToFetch = identified.values.map { it.projectId }.distinct()
            val projectMeta = if (projectIdsToFetch.isNotEmpty()) {
                modrinthRepo.getProjectsBatch(projectIdsToFetch).getOrNull().orEmpty().associateBy { it.id }
            } else {
                emptyMap()
            }

            val enriched = hashedEntries.map { entry ->
                val ver = entry.sha1?.let { identified[it] }
                if (ver != null) {
                    val meta = projectMeta[ver.projectId]
                    val updated = entry.copy(
                        projectId = ver.projectId,
                        versionId = ver.id,
                        versionNumber = ver.versionNumber,
                        title = meta?.title ?: entry.title,
                        iconUrl = meta?.iconUrl ?: entry.iconUrl,
                        projectType = meta?.projectType ?: entry.projectType,
                    )
                    localRepo.updateInstalled(updated)
                    updated
                } else {
                    entry
                }
            }

            // 2. Check latest compatible updates for mods & packs
            val modHashes = enriched.filter { it.subfolder == "mods" }.mapNotNull { it.sha1 }
            val otherHashes = enriched.filter { it.subfolder != "mods" }.mapNotNull { it.sha1 }
            val loader = shortcut.preferredLoader.ifBlank { "fabric" }
            val mcVer = shortcut.preferredMcVersion.ifBlank { "1.21.4" }

            val updatesByHash = mutableMapOf<String, ModrinthVersion>()
            if (modHashes.isNotEmpty()) {
                modrinthRepo.checkUpdatesByHash(modHashes, listOf(loader), listOf(mcVer))
                    .getOrNull()?.let { updatesByHash.putAll(it) }
            }
            if (otherHashes.isNotEmpty()) {
                modrinthRepo.checkUpdatesByHash(otherHashes, listOf("minecraft"), listOf(mcVer))
                    .getOrNull()?.let { updatesByHash.putAll(it) }
            }

            val newUpdateMap = mutableMapOf<Long, ModrinthVersion>()
            for (entry in enriched) {
                val hash = entry.sha1 ?: continue
                val latest = updatesByHash[hash] ?: continue
                if (latest.id != entry.versionId) {
                    newUpdateMap[entry.id] = latest
                }
            }

            _uiState.update {
                it.copy(
                    isCheckingUpdates = false,
                    updateMap = newUpdateMap,
                    lastMessage = if (newUpdateMap.isEmpty()) "Everything is up to date for MC $mcVer"
                    else "${newUpdateMap.size} update${if (newUpdateMap.size == 1) "" else "s"} available!",
                )
            }
        }
    }

    fun updateSingle(item: InstalledItemUi) {
        val shortcut = activeShortcut.value ?: return
        val newVersion = item.availableUpdate ?: return
        val entry = item.entry
        installerEngine.enqueueInstall(
            shortcut = shortcut,
            projectId = entry.projectId ?: newVersion.projectId,
            title = entry.title ?: entry.fileName,
            iconUrl = entry.iconUrl,
            projectType = ProjectType.fromApi(entry.projectType),
            version = newVersion,
            loaderHint = ModLoader.fromApi(shortcut.preferredLoader),
            replaceEntry = entry,
        )
        _uiState.update { state ->
            state.copy(
                updateMap = state.updateMap - entry.id,
                lastMessage = "Queued update for ${entry.title ?: entry.fileName}",
            )
        }
    }

    fun updateAll() {
        val items = filteredItems.value.filter { it.availableUpdate != null }
        items.forEach { updateSingle(it) }
        if (items.isNotEmpty()) {
            _uiState.update { it.copy(lastMessage = "Queued ${items.size} updates") }
        }
    }

    class Factory(
        private val localRepo: LocalRepository,
        private val modrinthRepo: ModrinthRepository,
        private val safManager: SafFolderManager,
        private val installerEngine: InstallerEngine,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            InstalledViewModel(localRepo, modrinthRepo, safManager, installerEngine) as T
    }
}
