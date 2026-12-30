package com.example.data.local

import kotlinx.coroutines.flow.Flow

class LocalRepository(
    private val shortcutDao: FolderShortcutDao,
    private val installedDao: InstalledEntryDao,
    private val recordDao: DownloadRecordDao,
) {
    val shortcuts: Flow<List<FolderShortcutEntity>> = shortcutDao.observeAll()
    val activeShortcut: Flow<FolderShortcutEntity?> = shortcutDao.observeActive()
    val recentDownloads: Flow<List<DownloadRecordEntity>> = recordDao.observeRecent()

    fun observeInstalled(shortcutId: Long): Flow<List<InstalledEntryEntity>> =
        installedDao.observeByShortcut(shortcutId)

    suspend fun getShortcutById(id: Long): FolderShortcutEntity? = shortcutDao.getById(id)

    suspend fun getShortcutByUri(uri: String): FolderShortcutEntity? = shortcutDao.getByUri(uri)

    suspend fun saveShortcut(entity: FolderShortcutEntity): Long {
        val id = shortcutDao.insert(entity)
        if (entity.isActive) {
            shortcutDao.setActive(id)
        }
        return id
    }

    suspend fun updateShortcut(entity: FolderShortcutEntity) {
        shortcutDao.update(entity)
    }

    suspend fun setActiveShortcut(id: Long) {
        shortcutDao.setActive(id)
    }

    suspend fun deleteShortcut(id: Long) {
        val target = shortcutDao.getById(id)
        installedDao.deleteByShortcut(id)
        shortcutDao.deleteById(id)
        if (target?.isActive == true) {
            val remaining = shortcutDao.getAllOnce()
            remaining.firstOrNull()?.let { shortcutDao.setActive(it.id) }
        }
    }

    suspend fun updateLastScanned(shortcutId: Long, timestamp: Long) {
        shortcutDao.updateLastScanned(shortcutId, timestamp)
    }

    suspend fun getInstalledOnce(shortcutId: Long): List<InstalledEntryEntity> =
        installedDao.getByShortcutOnce(shortcutId)

    suspend fun findInstalledByProject(shortcutId: Long, projectId: String): InstalledEntryEntity? =
        installedDao.findByProject(shortcutId, projectId)

    suspend fun upsertInstalled(entry: InstalledEntryEntity): Long = installedDao.upsert(entry)

    suspend fun upsertInstalledAll(entries: List<InstalledEntryEntity>) = installedDao.upsertAll(entries)

    suspend fun updateInstalled(entry: InstalledEntryEntity) = installedDao.update(entry)

    suspend fun deleteInstalled(id: Long) = installedDao.deleteById(id)

    suspend fun deleteInstalledByFile(shortcutId: Long, subfolder: String, fileName: String) =
        installedDao.deleteByFile(shortcutId, subfolder, fileName)

    suspend fun logDownload(record: DownloadRecordEntity): Long = recordDao.insert(record)

    suspend fun clearDownloadHistory() = recordDao.clearAll()
}
