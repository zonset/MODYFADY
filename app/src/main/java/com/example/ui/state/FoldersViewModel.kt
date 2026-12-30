package com.example.ui.state

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.SafFolderManager
import com.example.data.local.FolderShortcutEntity
import com.example.data.local.LocalRepository
import com.example.data.model.FolderRole
import com.example.data.model.ModLoader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FoldersViewModel(
    private val localRepo: LocalRepository,
    private val safManager: SafFolderManager,
) : ViewModel() {

    val shortcuts: StateFlow<List<FolderShortcutEntity>> = localRepo.shortcuts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeShortcut: StateFlow<FolderShortcutEntity?> = localRepo.activeShortcut
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun readablePath(treeUri: String): String = safManager.getReadablePath(treeUri)

    fun hasPermission(treeUri: String): Boolean = safManager.hasPersistedPermission(treeUri)

    fun addFolderFromUri(treeUri: Uri, preferredLabel: String? = null) {
        viewModelScope.launch {
            val uriStr = treeUri.toString()
            val existing = localRepo.getShortcutByUri(uriStr)
            if (existing != null) {
                localRepo.setActiveShortcut(existing.id)
                _message.value = "Switched to '${existing.label}'"
                return@launch
            }
            val detectedRole = safManager.detectFolderRole(treeUri)
            val rawName = safManager.getDisplayName(treeUri)
            val smartLabel = preferredLabel?.takeIf { it.isNotBlank() } ?: when {
                uriStr.contains("mjlaunch", ignoreCase = true) -> "MojoLauncher"
                uriStr.contains("artdeell.mojo", ignoreCase = true) -> "MojoLauncher (Legacy)"
                rawName == ".minecraft" -> "Minecraft Instance"
                else -> rawName
            }
            val entity = FolderShortcutEntity(
                label = smartLabel,
                treeUri = uriStr,
                role = detectedRole,
                preferredMcVersion = "1.21.4",
                preferredLoader = ModLoader.FABRIC.apiValue,
                isActive = true,
            )
            localRepo.saveShortcut(entity)
            _message.value = "Linked '$smartLabel' (${FolderRole.fromName(detectedRole).label})"
        }
    }

    fun selectShortcut(shortcut: FolderShortcutEntity) {
        viewModelScope.launch {
            localRepo.setActiveShortcut(shortcut.id)
            _message.value = "Active folder: ${shortcut.label}"
        }
    }

    fun updateShortcutConfig(
        shortcut: FolderShortcutEntity,
        label: String,
        role: FolderRole,
        mcVersion: String,
        loader: ModLoader,
    ) {
        viewModelScope.launch {
            localRepo.updateShortcut(
                shortcut.copy(
                    label = label.trim().ifBlank { shortcut.label },
                    role = role.name,
                    preferredMcVersion = mcVersion.trim(),
                    preferredLoader = loader.apiValue,
                ),
            )
            _message.value = "Saved settings for '${label.trim().ifBlank { shortcut.label }}'"
        }
    }

    fun deleteShortcut(shortcut: FolderShortcutEntity) {
        viewModelScope.launch {
            localRepo.deleteShortcut(shortcut.id)
            _message.value = "Removed shortcut '${shortcut.label}'"
        }
    }

    class Factory(
        private val localRepo: LocalRepository,
        private val safManager: SafFolderManager,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            FoldersViewModel(localRepo, safManager) as T
    }
}
