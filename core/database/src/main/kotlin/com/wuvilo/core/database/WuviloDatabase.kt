package com.wuvilo.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Primary persistent SQLite database for regular browsing mode.
 * Private browsing MUST NEVER write to this database; use [createEphemeralPrivateDatabase] instead.
 */
@Database(
    entities = [
        TabEntity::class,
        HistoryEntity::class,
        BookmarkEntity::class,
        DownloadEntity::class,
        SearchEngineEntity::class,
        ExtensionEntity::class,
        PermissionEntity::class,
        SettingEntryEntity::class,
        ReadingListEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class WuviloDatabase : RoomDatabase() {
    abstract fun tabDao(): TabDao
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun downloadDao(): DownloadDao
    abstract fun extensionDao(): ExtensionDao
    abstract fun permissionDao(): PermissionDao
    abstract fun readingListDao(): ReadingListDao

    companion object {
        private const val DB_NAME = "wuvilo_browser.db"

        fun create(context: Context): WuviloDatabase =
            Room.databaseBuilder(context.applicationContext, WuviloDatabase::class.java, DB_NAME)
                .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = false)
                .build()

        /** Ephemeral in-memory DB strictly isolated for private browsing sessions. */
        fun createEphemeralPrivateDatabase(context: Context): WuviloDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, WuviloDatabase::class.java)
                .build()
    }
}
