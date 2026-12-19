package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.model.AppLanguage
import com.example.model.BookmarkItem
import com.example.model.BrowserSettings
import com.example.model.HistoryItem
import com.example.model.SearchEngine
import com.example.model.ShortcutItem
import com.example.model.SyncedBookmark
import com.example.model.SyncedHistoryEntry
import com.example.model.SyncedPreferences
import com.example.model.SyncedShortcut
import com.example.model.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val VALID_URL_REGEX = Regex("^https?://.+", RegexOption.IGNORE_CASE)
private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google before accessing cloud sync.")
    }

    private fun sanitizeDocId(rawId: String): String {
        val cleaned = rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return if (cleaned.matches(SAFE_ID_REGEX)) cleaned else "doc_${rawId.hashCode().toUInt()}"
    }

    private fun safeHttpUrl(url: String): String? =
        url.trim().take(2048).takeIf { VALID_URL_REGEX.matches(it) }

    fun observeBookmarks(userId: String): Flow<List<SyncedBookmark>> = flow {
        require(userId.isNotBlank()) { "userId required" }
        val path = "users/$userId/bookmarks"
        emitAll(
            db.collection("users").document(userId).collection("bookmarks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SyncedBookmark::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeShortcuts(userId: String): Flow<List<SyncedShortcut>> = flow {
        require(userId.isNotBlank()) { "userId required" }
        val path = "users/$userId/shortcuts"
        emitAll(
            db.collection("users").document(userId).collection("shortcuts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SyncedShortcut::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeHistory(userId: String): Flow<List<SyncedHistoryEntry>> = flow {
        require(userId.isNotBlank()) { "userId required" }
        val path = "users/$userId/history"
        emitAll(
            db.collection("users").document(userId).collection("history")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SyncedHistoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertBookmark(item: BookmarkItem): Result<Unit> {
        val docId = sanitizeDocId(item.id)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookmarks/$docId"
        return try {
            val uid = requireUserId()
            val url = safeHttpUrl(item.url) ?: return Result.success(Unit)
            val title = item.title.trim().ifBlank { url }.take(200)
            val folder = item.folder.trim().ifBlank { "General" }.take(60)
            val ref = db.collection("users").document(uid).collection("bookmarks").document(docId)
            path = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "title" to title,
                        "url" to url,
                        "folder" to folder,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "title" to title,
                        "url" to url,
                        "folder" to folder,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBookmark(bookmarkId: String): Result<Unit> {
        val docId = sanitizeDocId(bookmarkId)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookmarks/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("bookmarks").document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertHistory(item: HistoryItem): Result<Unit> {
        val docId = sanitizeDocId(item.id)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/history/$docId"
        return try {
            val uid = requireUserId()
            val url = safeHttpUrl(item.url) ?: return Result.success(Unit)
            val title = item.title.trim().ifBlank { url }.take(200)
            val ref = db.collection("users").document(uid).collection("history").document(docId)
            path = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "title" to title,
                        "url" to url,
                        "visitedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "title" to title,
                        "url" to url,
                        "visitedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHistory(entryId: String): Result<Unit> {
        val docId = sanitizeDocId(entryId)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/history/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("history").document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertShortcut(item: ShortcutItem): Result<Unit> {
        val docId = sanitizeDocId(item.id)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/shortcuts/$docId"
        return try {
            val uid = requireUserId()
            val url = safeHttpUrl(item.url) ?: return Result.success(Unit)
            val title = item.title.trim().ifBlank { url }.take(60)
            val order = item.sortOrder.coerceIn(0, 1000)
            val ref = db.collection("users").document(uid).collection("shortcuts").document(docId)
            path = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "title" to title,
                        "url" to url,
                        "sortOrder" to order,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "title" to title,
                        "url" to url,
                        "sortOrder" to order,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteShortcut(shortcutId: String): Result<Unit> {
        val docId = sanitizeDocId(shortcutId)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/shortcuts/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("shortcuts").document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSettings(settings: BrowserSettings): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/preferences"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("settings").document("preferences")
            path = ref.path
            val homepage = settings.homepage.trim().ifBlank { "yakuza://home" }.take(2048)
            val fields = mapOf(
                "searchEngine" to settings.searchEngine.name,
                "homepage" to homepage,
                "language" to settings.language.name,
                "themeMode" to settings.themeMode.name,
                "fontScalePercent" to settings.fontScalePercent.coerceIn(75, 150),
                "blockThirdPartyCookies" to settings.blockThirdPartyCookies,
                "blockPopups" to settings.blockPopups,
                "blockAdsAndTrackers" to settings.blockAdsAndTrackers,
                "httpsFirst" to settings.httpsFirst,
                "excludePrivateFromHistory" to settings.excludePrivateFromHistory,
                "notificationsEnabled" to settings.notificationsEnabled,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(fields).await()
            } else {
                ref.set(fields + ("userId" to uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchSettings(): Result<BrowserSettings?> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/preferences"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("settings").document("preferences")
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) return Result.success(null)
            val dto = snap.toObject(
                SyncedPreferences::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.success(null)
            Result.success(
                BrowserSettings(
                    searchEngine = SearchEngine.safeValueOf(dto.searchEngine),
                    homepage = dto.homepage.ifBlank { "yakuza://home" },
                    language = AppLanguage.safeValueOf(dto.language),
                    themeMode = ThemeMode.safeValueOf(dto.themeMode),
                    fontScalePercent = dto.fontScalePercent.toInt().coerceIn(75, 150),
                    blockThirdPartyCookies = dto.blockThirdPartyCookies,
                    blockPopups = dto.blockPopups,
                    blockAdsAndTrackers = dto.blockAdsAndTrackers,
                    httpsFirst = dto.httpsFirst,
                    excludePrivateFromHistory = dto.excludePrivateFromHistory,
                    notificationsEnabled = dto.notificationsEnabled,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun syncAllUp(
        bookmarks: List<BookmarkItem>,
        history: List<HistoryItem>,
        shortcuts: List<ShortcutItem>,
        settings: BrowserSettings,
    ): Result<Int> {
        var count = 0
        try {
            requireUserId()
            saveSettings(settings).getOrThrow()
            count++
            bookmarks.take(100).forEach {
                upsertBookmark(it).getOrThrow()
                count++
            }
            shortcuts.take(40).forEach {
                upsertShortcut(it).getOrThrow()
                count++
            }
            history.take(50).forEach {
                upsertHistory(it).getOrThrow()
                count++
            }
            return Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }
}
