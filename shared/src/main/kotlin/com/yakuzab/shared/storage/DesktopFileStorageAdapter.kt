package com.yakuzab.shared.storage

import com.yakuzab.shared.model.BookmarkRecord
import com.yakuzab.shared.model.BrowserSettings
import com.yakuzab.shared.model.HistoryRecord
import com.yakuzab.shared.model.SitePermissionRecord
import com.yakuzab.shared.platform.BrowserStorageAdapter
import java.io.File
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

/**
 * Pure JVM thread-safe storage adapter used by desktop editions and tests.
 * Stores simple tab-escaped key/value records in a dedicated user-data directory
 * (never inside private session temp dirs) with canonical path validation.
 */
class DesktopFileStorageAdapter(
    private val dataDir: File,
) : BrowserStorageAdapter {

    private val lock = ReentrantReadWriteLock()
    private val bookmarks = LinkedHashMap<String, BookmarkRecord>()
    private val history = mutableListOf<HistoryRecord>()
    private val permissions = LinkedHashMap<String, SitePermissionRecord>()
    private var settings = BrowserSettings()

    init {
        dataDir.mkdirs()
        loadAllFromDisk()
    }

    override fun loadSettings(): BrowserSettings = lock.read { settings }

    override fun saveSettings(settings: BrowserSettings) {
        lock.write {
            this.settings = settings
        }
    }

    override fun listBookmarks(): List<BookmarkRecord> = lock.read {
        bookmarks.values.sortedByDescending { it.updatedAtMillis }
    }

    override fun upsertBookmark(record: BookmarkRecord) {
        lock.write {
            bookmarks[record.id] = record
            persistBookmarksLocked()
        }
    }

    override fun deleteBookmark(id: String) {
        lock.write {
            if (bookmarks.remove(id) != null) persistBookmarksLocked()
        }
    }

    override fun listHistory(): List<HistoryRecord> = lock.read {
        history.sortedByDescending { it.visitedAtMillis }
    }

    override fun appendHistory(record: HistoryRecord) {
        lock.write {
            history.add(0, record)
            if (history.size > MAX_HISTORY_RECORDS) {
                history.subList(MAX_HISTORY_RECORDS, history.size).clear()
            }
            persistHistoryLocked()
        }
    }

    override fun deleteHistory(id: String) {
        lock.write {
            history.removeAll { it.id == id }
            persistHistoryLocked()
        }
    }

    override fun clearHistory() {
        lock.write {
            history.clear()
            persistHistoryLocked()
        }
    }

    override fun listPermissions(): List<SitePermissionRecord> = lock.read {
        permissions.values.toList()
    }

    override fun upsertPermission(record: SitePermissionRecord) {
        lock.write {
            permissions["${record.origin}|${record.permissionType}"] = record
        }
    }

    override fun deletePermission(origin: String, permissionType: String) {
        lock.write {
            permissions.remove("$origin|$permissionType")
        }
    }

    override fun clearPermissions() {
        lock.write {
            permissions.clear()
        }
    }

    private fun safeFile(name: String): File {
        val base = dataDir.canonicalPath
        val target = File(dataDir, name)
        require(target.canonicalPath.startsWith(base + File.separator)) {
            "Unsafe storage path: $name"
        }
        return target
    }

    private fun encodeField(raw: String): String =
        raw.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "")

    private fun decodeField(raw: String): String = buildString {
        var i = 0
        while (i < raw.length) {
            if (raw[i] == '\\' && i + 1 < raw.length) {
                when (raw[i + 1]) {
                    't' -> append('\t')
                    'n' -> append('\n')
                    '\\' -> append('\\')
                    else -> append(raw[i + 1])
                }
                i += 2
            } else {
                append(raw[i])
                i++
            }
        }
    }

    private fun loadAllFromDisk() {
        val bmFile = safeFile("bookmarks.tsv")
        if (bmFile.exists()) {
            bmFile.forEachLine(Charsets.UTF_8) { line ->
                val parts = line.split('\t')
                if (parts.size >= 6) {
                    val rec = BookmarkRecord(
                        id = decodeField(parts[0]),
                        title = decodeField(parts[1]),
                        url = decodeField(parts[2]),
                        folder = decodeField(parts[3]),
                        createdAtMillis = parts[4].toLongOrNull() ?: 0L,
                        updatedAtMillis = parts[5].toLongOrNull() ?: 0L,
                    )
                    bookmarks[rec.id] = rec
                }
            }
        }
        val histFile = safeFile("history.tsv")
        if (histFile.exists()) {
            histFile.forEachLine(Charsets.UTF_8) { line ->
                val parts = line.split('\t')
                if (parts.size >= 4) {
                    history.add(
                        HistoryRecord(
                            id = decodeField(parts[0]),
                            title = decodeField(parts[1]),
                            url = decodeField(parts[2]),
                            visitedAtMillis = parts[3].toLongOrNull() ?: 0L,
                        )
                    )
                }
            }
        }
    }

    private fun persistBookmarksLocked() {
        val file = safeFile("bookmarks.tsv")
        val content = bookmarks.values.joinToString("\n") {
            listOf(
                encodeField(it.id),
                encodeField(it.title),
                encodeField(it.url),
                encodeField(it.folder),
                it.createdAtMillis.toString(),
                it.updatedAtMillis.toString(),
            ).joinToString("\t")
        }
        file.writeText(content, Charsets.UTF_8)
    }

    private fun persistHistoryLocked() {
        val file = safeFile("history.tsv")
        val content = history.joinToString("\n") {
            listOf(
                encodeField(it.id),
                encodeField(it.title),
                encodeField(it.url),
                it.visitedAtMillis.toString(),
            ).joinToString("\t")
        }
        file.writeText(content, Charsets.UTF_8)
    }

    companion object {
        private const val MAX_HISTORY_RECORDS = 500

        /** Sanitizes a suggested download filename to prevent path traversal. */
        fun sanitizeDownloadFileName(raw: String?): String {
            val cleaned = raw.orEmpty()
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
                .trim()
                .trimStart('.')
            return cleaned.ifBlank { "download_${System.currentTimeMillis()}" }.take(180)
        }
    }
}
