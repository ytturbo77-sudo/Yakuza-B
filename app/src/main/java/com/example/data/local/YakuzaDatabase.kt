package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val folder: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val visitedAtMillis: Long,
)

@Entity(tableName = "shortcuts")
data class ShortcutEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val sortOrder: Int,
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val url: String,
    val mimeType: String,
    val filePath: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val status: String,
    val errorMessage: String?,
    val createdAtMillis: Long,
)

@Entity(tableName = "site_permissions", primaryKeys = ["origin", "permissionType"])
data class SitePermissionEntity(
    val origin: String,
    val permissionType: String,
    val granted: Boolean,
    val updatedAtMillis: Long,
)

@Database(
    entities = [
        BookmarkEntity::class,
        HistoryEntity::class,
        ShortcutEntity::class,
        DownloadEntity::class,
        SitePermissionEntity::class,
    ],
    version = 1,
    exportSchema = false
)
abstract class YakuzaDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun shortcutDao(): ShortcutDao
    abstract fun downloadDao(): DownloadDao
    abstract fun sitePermissionDao(): SitePermissionDao

    companion object {
        @Volatile
        private var INSTANCE: YakuzaDatabase? = null

        /**
         * Schema versioning policy:
         * - Version 1 is the initial stable local schema.
         * - Before incrementing [version], add an explicit androidx.room.migration.Migration(from, to)
         *   via .addMigrations(...) and a Robolectric migration test so user bookmarks, history,
         *   shortcuts, downloads, and permissions are never silently dropped on upgrade.
         */
        fun getInstance(context: Context): YakuzaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    YakuzaDatabase::class.java,
                    "yakuza_b_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
