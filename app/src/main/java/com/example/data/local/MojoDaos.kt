package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderShortcutDao {
    @Query("SELECT * FROM folder_shortcuts ORDER BY isActive DESC, createdAt DESC")
    fun observeAll(): Flow<List<FolderShortcutEntity>>

    @Query("SELECT * FROM folder_shortcuts WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<FolderShortcutEntity?>

    @Query("SELECT * FROM folder_shortcuts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FolderShortcutEntity?

    @Query("SELECT * FROM folder_shortcuts WHERE treeUri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): FolderShortcutEntity?

    @Query("SELECT * FROM folder_shortcuts ORDER BY isActive DESC, createdAt DESC")
    suspend fun getAllOnce(): List<FolderShortcutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FolderShortcutEntity): Long

    @Update
    suspend fun update(entity: FolderShortcutEntity)

    @Query("UPDATE folder_shortcuts SET isActive = 0")
    suspend fun clearActiveFlags()

    @Query("UPDATE folder_shortcuts SET isActive = 1 WHERE id = :id")
    suspend fun markActive(id: Long)

    @Transaction
    suspend fun setActive(id: Long) {
        clearActiveFlags()
        markActive(id)
    }

    @Query("UPDATE folder_shortcuts SET lastScannedAt = :timestamp WHERE id = :id")
    suspend fun updateLastScanned(id: Long, timestamp: Long)

    @Query("DELETE FROM folder_shortcuts WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface InstalledEntryDao {
    @Query("SELECT * FROM installed_entries WHERE shortcutId = :shortcutId ORDER BY LOWER(COALESCE(title, fileName)) ASC")
    fun observeByShortcut(shortcutId: Long): Flow<List<InstalledEntryEntity>>

    @Query("SELECT * FROM installed_entries WHERE shortcutId = :shortcutId")
    suspend fun getByShortcutOnce(shortcutId: Long): List<InstalledEntryEntity>

    @Query("SELECT * FROM installed_entries WHERE shortcutId = :shortcutId AND projectId = :projectId LIMIT 1")
    suspend fun findByProject(shortcutId: Long, projectId: String): InstalledEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: InstalledEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<InstalledEntryEntity>)

    @Update
    suspend fun update(entry: InstalledEntryEntity)

    @Query("DELETE FROM installed_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM installed_entries WHERE shortcutId = :shortcutId")
    suspend fun deleteByShortcut(shortcutId: Long)

    @Query("DELETE FROM installed_entries WHERE shortcutId = :shortcutId AND subfolder = :subfolder AND fileName = :fileName")
    suspend fun deleteByFile(shortcutId: Long, subfolder: String, fileName: String)
}

@Dao
interface DownloadRecordDao {
    @Query("SELECT * FROM download_records ORDER BY timestamp DESC LIMIT 100")
    fun observeRecent(): Flow<List<DownloadRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: DownloadRecordEntity): Long

    @Query("DELETE FROM download_records")
    suspend fun clearAll()
}
