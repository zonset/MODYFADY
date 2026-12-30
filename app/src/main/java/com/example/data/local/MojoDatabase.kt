package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FolderShortcutEntity::class,
        InstalledEntryEntity::class,
        DownloadRecordEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class MojoDatabase : RoomDatabase() {
    abstract fun folderShortcutDao(): FolderShortcutDao
    abstract fun installedEntryDao(): InstalledEntryDao
    abstract fun downloadRecordDao(): DownloadRecordDao

    companion object {
        @Volatile
        private var INSTANCE: MojoDatabase? = null

        fun getInstance(context: Context): MojoDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MojoDatabase::class.java,
                    "mojodrop.db",
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
    }
}
