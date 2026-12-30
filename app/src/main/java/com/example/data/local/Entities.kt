package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "folder_shortcuts")
data class FolderShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val treeUri: String,
    val role: String, // FolderRole.name
    val preferredMcVersion: String = "1.21.4",
    val preferredLoader: String = "fabric", // ModLoader.apiValue
    val isActive: Boolean = false,
    val lastScannedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "installed_entries",
    indices = [
        Index(value = ["shortcutId"]),
        Index(value = ["shortcutId", "subfolder", "fileName"], unique = true),
    ],
)
data class InstalledEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val shortcutId: Long,
    val subfolder: String, // mods, resourcepacks, shaderpacks
    val fileName: String,
    val documentUri: String,
    val sizeBytes: Long = 0L,
    val sha1: String? = null,
    val enabled: Boolean = true,
    val projectId: String? = null,
    val versionId: String? = null,
    val versionNumber: String? = null,
    val title: String? = null,
    val iconUrl: String? = null,
    val projectType: String = "mod",
    val installedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "download_records")
data class DownloadRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val shortcutId: Long,
    val shortcutLabel: String,
    val title: String,
    val projectType: String,
    val versionNumber: String,
    val status: String, // COMPLETED, FAILED, CANCELLED
    val summary: String,
    val bytesDownloaded: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
)
