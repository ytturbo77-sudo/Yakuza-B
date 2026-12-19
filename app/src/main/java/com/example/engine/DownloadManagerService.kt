package com.example.engine

import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntity
import com.example.model.DownloadItem
import com.example.model.DownloadStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class DownloadManagerService(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val privacyService: PrivacySecurityService,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeCalls = ConcurrentHashMap<String, Call>()

    private val client: OkHttpClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    val downloadsFlow: Flow<List<DownloadItem>> = downloadDao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    private fun downloadsDirectory(): File {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "Download")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getDownloadLocationLabel(): String = downloadsDirectory().absolutePath

    fun startDownload(
        url: String,
        userAgent: String? = null,
        contentDisposition: String? = null,
        mimeType: String? = null,
    ): String {
        val id = UUID.randomUUID().toString()
        val guessedName = URLUtil.guessFileName(url, contentDisposition, mimeType)
            .replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
            .ifBlank { "download_${System.currentTimeMillis()}" }
        val resolvedMime = mimeType?.ifBlank { null }
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                MimeTypeMap.getFileExtensionFromUrl(guessedName)
            )
            ?: "application/octet-stream"

        val targetFile = uniqueFile(downloadsDirectory(), guessedName)

        scope.launch {
            if (!privacyService.isSafeWebScheme(url)) {
                downloadDao.upsert(
                    DownloadEntity(
                        id = id,
                        fileName = targetFile.name,
                        url = url,
                        mimeType = resolvedMime,
                        filePath = "",
                        downloadedBytes = 0L,
                        totalBytes = -1L,
                        status = DownloadStatus.FAILED.name,
                        errorMessage = "Unsupported URL scheme",
                        createdAtMillis = System.currentTimeMillis(),
                    )
                )
                return@launch
            }

            val initial = DownloadEntity(
                id = id,
                fileName = targetFile.name,
                url = url,
                mimeType = resolvedMime,
                filePath = targetFile.absolutePath,
                downloadedBytes = 0L,
                totalBytes = -1L,
                status = DownloadStatus.IN_PROGRESS.name,
                errorMessage = null,
                createdAtMillis = System.currentTimeMillis(),
            )
            downloadDao.upsert(initial)
            privacyService.logDiagnostic("Download started: ${targetFile.name}")

            try {
                val reqBuilder = Request.Builder().url(url)
                if (!userAgent.isNullOrBlank()) reqBuilder.header("User-Agent", userAgent)
                val call = client.newCall(reqBuilder.build())
                activeCalls[id] = call

                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("HTTP ${response.code} ${response.message}")
                    }
                    val body = response.body ?: throw IllegalStateException("Empty response body")
                    val total = body.contentLength()
                    var downloaded = 0L
                    var lastEmit = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(targetFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                if (call.isCanceled()) {
                                    throw CancellationException("Download cancelled")
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmit >= 200L) {
                                    lastEmit = now
                                    downloadDao.upsert(
                                        initial.copy(
                                            downloadedBytes = downloaded,
                                            totalBytes = total,
                                            status = DownloadStatus.IN_PROGRESS.name,
                                        )
                                    )
                                }
                            }
                            output.flush()
                        }
                    }

                    downloadDao.upsert(
                        initial.copy(
                            downloadedBytes = downloaded,
                            totalBytes = if (total > 0) total else downloaded,
                            status = DownloadStatus.COMPLETED.name,
                            errorMessage = null,
                        )
                    )
                    privacyService.logDiagnostic("Download completed: ${targetFile.name}")
                }
            } catch (e: CancellationException) {
                targetFile.delete()
                downloadDao.upsert(
                    initial.copy(
                        status = DownloadStatus.CANCELLED.name,
                        errorMessage = "Cancelled by user",
                    )
                )
            } catch (e: Exception) {
                if (activeCalls[id]?.isCanceled() == true) {
                    targetFile.delete()
                    downloadDao.upsert(
                        initial.copy(
                            status = DownloadStatus.CANCELLED.name,
                            errorMessage = "Cancelled by user",
                        )
                    )
                } else {
                    targetFile.delete()
                    downloadDao.upsert(
                        initial.copy(
                            status = DownloadStatus.FAILED.name,
                            errorMessage = e.localizedMessage ?: "Download failed",
                        )
                    )
                    privacyService.logDiagnostic("Download failed: ${e.message}")
                }
            } finally {
                activeCalls.remove(id)
            }
        }

        return id
    }

    fun cancelDownload(id: String) {
        activeCalls[id]?.cancel()
    }

    fun retryDownload(item: DownloadItem) {
        startDownload(url = item.url, mimeType = item.mimeType)
    }

    fun deleteDownload(item: DownloadItem) {
        cancelDownload(item.id)
        scope.launch {
            if (item.filePath.isNotBlank()) {
                try {
                    val file = File(item.filePath)
                    val base = downloadsDirectory().canonicalPath
                    if (file.canonicalPath.startsWith(base + File.separator)) {
                        file.delete()
                    }
                } catch (_: Exception) {
                }
            }
            downloadDao.deleteById(item.id)
        }
    }

    fun openDownloadedFile(item: DownloadItem): Boolean {
        return try {
            val file = File(item.filePath)
            if (!file.exists()) return false
            val base = downloadsDirectory().canonicalPath
            if (!file.canonicalPath.startsWith(base + File.separator)) return false
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareDownloadedFile(item: DownloadItem): Boolean {
        return try {
            val file = File(item.filePath)
            if (!file.exists()) return false
            val base = downloadsDirectory().canonicalPath
            if (!file.canonicalPath.startsWith(base + File.separator)) return false
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, item.fileName).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "$stem ($index)$ext")
            index++
        }
        return candidate
    }

    private fun DownloadEntity.toDomain() = DownloadItem(
        id = id,
        fileName = fileName,
        url = url,
        mimeType = mimeType,
        filePath = filePath,
        downloadedBytes = downloadedBytes,
        totalBytes = totalBytes,
        status = DownloadStatus.safeValueOf(status),
        errorMessage = errorMessage,
        createdAtMillis = createdAtMillis,
    )
}
