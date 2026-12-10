package com.museai.container

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.webkit.ProfileStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

private const val DOWNLOAD_FILE_PROVIDER_AUTHORITY = "com.thewilderness.musecolabo.fileprovider"
private const val PROGRESS_EMIT_INTERVAL_MS = 90L
private const val AUTO_PRUNE_COMPLETED_MS = 4500L
private const val DUPLICATE_URL_WINDOW_MS = 1200L
private const val MAX_REDIRECT_HOPS = 8

enum class DownloadStatus {
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELED
}

data class DownloadTaskState(
    val id: String,
    val fileName: String,
    val mimeType: String,
    val source: String,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val status: DownloadStatus = DownloadStatus.RUNNING,
    val detail: String = "",
    val savedUri: Uri? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val progressFraction: Float?
        get() = when {
            status == DownloadStatus.COMPLETED -> 1f
            totalBytes > 0L -> (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            else -> null
        }

    val progressPercent: Int?
        get() = progressFraction?.let { (it * 100f).roundToInt().coerceIn(0, 100) }
}

/**
 * Mesin pengunduhan terpusat MuseColabo.
 * Menangani unduhan HTTP/HTTPS melewati proxy & cookie profil terisolasi,
 * streaming chunked untuk blob:/data:, penyimpanan tangguh MediaStore/Downloads,
 * serta menerbitkan progres real-time untuk UI dan notifikasi.
 */
object MuseDownloadController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _tasks = MutableStateFlow<List<DownloadTaskState>>(emptyList())
    val tasks: StateFlow<List<DownloadTaskState>> = _tasks.asStateFlow()

    private val tasksLock = Any()
    private val taskMap = LinkedHashMap<String, DownloadTaskState>()
    private val canceledTasks = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val streamSessions = ConcurrentHashMap<String, StreamSession>()
    private val lastProgressEmitMs = ConcurrentHashMap<String, Long>()
    private val recentUrlTriggers = ConcurrentHashMap<String, Long>()

    private class StreamSession(
        val appContext: Context,
        var fileName: String,
        var mimeType: String,
        val source: String,
        var totalBytes: Long
    ) {
        var sink: DownloadSink? = null
        var out: OutputStream? = null
        var writtenBytes: Long = 0L
    }

    /** Membuka dan mengelola target berkas di folder Download publik secara aman. */
    private class DownloadSink(
        private val context: Context,
        initialName: String,
        initialMime: String
    ) {
        var finalFileName: String = initialName
            private set
        var finalMimeType: String = initialMime.substringBefore(';').trim().ifBlank { "application/octet-stream" }
            private set

        private var mediaStoreUri: Uri? = null
        private var targetFile: File? = null
        private var outputStream: OutputStream? = null
        private var committed = false

        fun open(): OutputStream {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                return openMediaStoreWithRetry()
            }
            return openLegacyDownloadsFile()
        }

        private fun openMediaStoreWithRetry(): OutputStream {
            return try {
                insertAndOpenMediaStore(finalFileName, finalMimeType)
            } catch (firstErr: Exception) {
                val fallbackName = appendTimestampSuffix(finalFileName)
                val fallbackMime = "application/octet-stream"
                try {
                    insertAndOpenMediaStore(fallbackName, fallbackMime).also {
                        finalFileName = fallbackName
                        finalMimeType = fallbackMime
                    }
                } catch (_: Exception) {
                    throw firstErr
                }
            }
        }

        private fun insertAndOpenMediaStore(name: String, mime: String): OutputStream {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("MediaStore gagal membuat berkas")
            val rawOut = resolver.openOutputStream(uri) ?: run {
                runCatching { resolver.delete(uri, null, null) }
                throw IllegalStateException("Tidak bisa membuka stream MediaStore")
            }
            val buffered = BufferedOutputStream(rawOut, 32 * 1024)
            mediaStoreUri = uri
            outputStream = buffered
            return buffered
        }

        @Suppress("DEPRECATION")
        private fun openLegacyDownloadsFile(): OutputStream {
            val hasPublicPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            val publicDir = if (hasPublicPerm && Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED) {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            } else {
                null
            }
            val candidateDirs = listOfNotNull(
                publicDir,
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                File(context.filesDir, "downloads")
            )
            var lastError: Exception? = null
            for (dir in candidateDirs) {
                try {
                    if (!dir.exists() && !dir.mkdirs()) continue
                    val target = uniqueFile(dir, finalFileName)
                    val buffered = BufferedOutputStream(FileOutputStream(target), 32 * 1024)
                    finalFileName = target.name
                    targetFile = target
                    outputStream = buffered
                    return buffered
                } catch (e: Exception) {
                    lastError = e
                }
            }
            throw lastError ?: IllegalStateException("Tidak ada direktori unduhan yang bisa ditulis")
        }

        fun commit(): Uri? {
            outputStream?.flush()
            outputStream?.close()
            outputStream = null

            val msUri = mediaStoreUri
            if (msUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(msUri, values, null, null)
                runCatching {
                    resolver.query(msUri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            c.getString(0)?.takeIf { it.isNotBlank() }?.let { finalFileName = it }
                        }
                    }
                }
                committed = true
                return msUri
            }

            val file = targetFile
            if (file != null) {
                committed = true
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(file.absolutePath),
                    arrayOf(finalMimeType),
                    null
                )
                return runCatching {
                    FileProvider.getUriForFile(context, DOWNLOAD_FILE_PROVIDER_AUTHORITY, file)
                }.getOrElse { Uri.fromFile(file) }
            }
            return null
        }

        fun abort() {
            runCatching { outputStream?.close() }
            outputStream = null
            if (committed) return
            mediaStoreUri?.let { uri ->
                runCatching { context.contentResolver.delete(uri, null, null) }
            }
            mediaStoreUri = null
            targetFile?.let { file ->
                runCatching { if (file.exists()) file.delete() }
            }
            targetFile = null
        }

        private fun uniqueFile(dir: File, desired: String): File {
            var candidate = File(dir, desired)
            if (!candidate.exists()) return candidate
            val stem = desired.substringBeforeLast('.', desired)
            val ext = desired.substringAfterLast('.', "")
            var index = 1
            while (candidate.exists()) {
                val numbered = if (ext.isEmpty() || ext == desired) {
                    "$stem ($index)"
                } else {
                    "$stem ($index).$ext"
                }
                candidate = File(dir, numbered)
                index++
            }
            return candidate
        }

        private fun appendTimestampSuffix(name: String): String {
            val stamp = SimpleDateFormat("HHmmss", Locale.US).format(Date())
            val stem = name.substringBeforeLast('.', name)
            val ext = name.substringAfterLast('.', "")
            return if (ext.isEmpty() || ext == name) "${stem}_$stamp" else "${stem}_$stamp.$ext"
        }
    }

    fun isCanceled(taskId: String): Boolean = canceledTasks.contains(taskId)

    fun cancel(context: Context, taskId: String) {
        canceledTasks.add(taskId)
        activeJobs.remove(taskId)?.cancel()
        val session = streamSessions.remove(taskId)
        if (session != null) {
            synchronized(session) {
                session.sink?.abort()
            }
        }
        val appContext = context.applicationContext
        MuseNotificationHelper.cancelDownloadNotification(appContext, taskId)
        removeTask(taskId)
        showToast(appContext, "Unduhan dibatalkan")
    }

    fun dismiss(taskId: String) {
        removeTask(taskId)
    }

    fun openDownloadedFile(context: Context, uri: Uri, mimeType: String) {
        val cleanMime = mimeType.substringBefore(';').trim().ifBlank { "*/*" }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, cleanMime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            showToast(context, "Tidak ada aplikasi untuk membuka berkas ini.")
        }
    }

    fun startStreamSession(
        context: Context,
        fileName: String,
        mimeType: String,
        totalBytes: Long,
        source: String,
        existingTaskId: String? = null
    ): String {
        val appContext = context.applicationContext
        val taskId = existingTaskId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        canceledTasks.remove(taskId)

        val resolvedMime = normalizeMime(mimeType, fileName)
        val resolvedName = resolveDownloadFileName(
            url = null,
            contentDisposition = null,
            mimeType = resolvedMime,
            suggestedName = fileName
        )

        val session = StreamSession(
            appContext = appContext,
            fileName = resolvedName,
            mimeType = resolvedMime,
            source = source,
            totalBytes = totalBytes
        )
        streamSessions.put(taskId, session)?.let { old ->
            synchronized(old) { old.sink?.abort() }
        }

        val state = DownloadTaskState(
            id = taskId,
            fileName = resolvedName,
            mimeType = resolvedMime,
            source = source,
            downloadedBytes = 0L,
            totalBytes = totalBytes,
            status = DownloadStatus.RUNNING,
            detail = formatProgressDetail(0L, totalBytes)
        )
        upsertTask(state)
        MuseNotificationHelper.showDownloadProgress(
            appContext,
            taskId,
            resolvedName,
            state.progressPercent,
            state.detail
        )
        return taskId
    }

    fun appendStreamChunk(context: Context, taskId: String, base64Chunk: String): Boolean {
        if (isCanceled(taskId)) return false
        val session = streamSessions[taskId] ?: return false
        return try {
            synchronized(session) {
                if (isCanceled(taskId)) {
                    session.sink?.abort()
                    return false
                }
                val bytes = if (base64Chunk.isEmpty()) {
                    ByteArray(0)
                } else {
                    Base64.decode(base64Chunk, Base64.DEFAULT)
                }
                if (session.out == null) {
                    val sink = DownloadSink(session.appContext, session.fileName, session.mimeType)
                    session.out = sink.open()
                    session.sink = sink
                    session.fileName = sink.finalFileName
                    session.mimeType = sink.finalMimeType
                }
                if (bytes.isNotEmpty()) {
                    session.out!!.write(bytes)
                    session.writtenBytes += bytes.size
                }
                updateProgressThrottled(
                    context = session.appContext,
                    taskId = taskId,
                    downloadedBytes = session.writtenBytes,
                    totalBytes = session.totalBytes,
                    fileNameOverride = session.fileName
                )
            }
            true
        } catch (e: Exception) {
            failStreamSession(context, taskId, e.message ?: "Gagal menulis potongan berkas")
            false
        }
    }

    fun finishStreamSession(context: Context, taskId: String) {
        val appContext = context.applicationContext
        val session = streamSessions.remove(taskId) ?: return
        scope.launch {
            if (isCanceled(taskId)) {
                synchronized(session) { session.sink?.abort() }
                removeTask(taskId)
                return@launch
            }
            try {
                val savedUri: Uri?
                val finalName: String
                val finalMime: String
                val totalWritten: Long
                synchronized(session) {
                    if (session.sink == null) {
                        val sink = DownloadSink(session.appContext, session.fileName, session.mimeType)
                        session.out = sink.open()
                        session.sink = sink
                    }
                    savedUri = session.sink!!.commit()
                    finalName = session.sink!!.finalFileName
                    finalMime = session.sink!!.finalMimeType
                    totalWritten = session.writtenBytes
                }
                completeTask(
                    context = appContext,
                    taskId = taskId,
                    fileName = finalName,
                    mimeType = finalMime,
                    source = session.source,
                    totalBytes = totalWritten,
                    savedUri = savedUri
                )
            } catch (e: Exception) {
                synchronized(session) { session.sink?.abort() }
                failTask(
                    context = appContext,
                    taskId = taskId,
                    fileName = session.fileName,
                    mimeType = session.mimeType,
                    source = session.source,
                    errorMessage = e.message ?: "Gagal menyelesaikan berkas"
                )
            }
        }
    }

    fun failStreamSession(
        context: Context,
        taskId: String,
        message: String,
        source: String = "WebView (blob)",
        fallbackName: String = "muse_download"
    ) {
        val appContext = context.applicationContext
        val session = if (taskId.isNotBlank()) streamSessions.remove(taskId) else null
        if (session != null) {
            synchronized(session) { session.sink?.abort() }
        }
        val cleanId = taskId.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        if (isCanceled(cleanId)) {
            removeTask(cleanId)
            return
        }
        val existing = getTask(cleanId)
        failTask(
            context = appContext,
            taskId = cleanId,
            fileName = existing?.fileName ?: session?.fileName ?: fallbackName,
            mimeType = existing?.mimeType ?: session?.mimeType ?: "",
            source = existing?.source ?: session?.source ?: source,
            errorMessage = message.ifBlank { "Unduhan gagal" }
        )
    }

    fun enqueueHttpDownload(
        context: Context,
        url: String,
        profileId: String?,
        isMultiProfileSupported: Boolean,
        suggestedName: String? = null,
        contentDisposition: String? = null,
        mimeType: String? = null,
        userAgent: String? = null,
        referer: String? = null,
        source: String = "WebView",
        onSameOriginFallback: ((taskId: String) -> Boolean)? = null
    ): String? {
        val appContext = context.applicationContext
        val dedupeKey = "${profileId.orEmpty()}|$url"
        val now = System.currentTimeMillis()
        recentUrlTriggers.entries.removeIf { now - it.value > 5000L }
        val lastAt = recentUrlTriggers[dedupeKey]
        if (lastAt != null && now - lastAt < DUPLICATE_URL_WINDOW_MS) {
            return null
        }
        recentUrlTriggers[dedupeKey] = now

        val taskId = UUID.randomUUID().toString()
        canceledTasks.remove(taskId)

        val initialName = resolveDownloadFileName(
            url = url,
            contentDisposition = contentDisposition,
            mimeType = mimeType,
            suggestedName = suggestedName
        )
        val initialMime = normalizeMime(mimeType, initialName)
        val initialState = DownloadTaskState(
            id = taskId,
            fileName = initialName,
            mimeType = initialMime,
            source = source,
            downloadedBytes = 0L,
            totalBytes = -1L,
            status = DownloadStatus.RUNNING,
            detail = "Menghubungkan..."
        )
        upsertTask(initialState)
        MuseNotificationHelper.showDownloadProgress(
            appContext,
            taskId,
            initialName,
            null,
            initialState.detail
        )

        val job = scope.launch {
            var conn: HttpURLConnection? = null
            var sink: DownloadSink? = null
            var handedOffToFallback = false
            var currentFileName = initialName
            var currentMime = initialMime
            try {
                val (openedConn, finalUrl) = openHttpConnectionWithRedirects(
                    context = appContext,
                    initialUrl = url,
                    profileId = profileId,
                    isMultiProfileSupported = isMultiProfileSupported,
                    userAgent = userAgent,
                    referer = referer,
                    taskId = taskId
                )
                conn = openedConn

                val code = openedConn.responseCode
                if (code !in 200..299) {
                    openedConn.disconnect()
                    conn = null
                    if (onSameOriginFallback != null && onSameOriginFallback(taskId)) {
                        handedOffToFallback = true
                        return@launch
                    }
                    throw IOException("Server merespons HTTP $code")
                }

                val respDisposition = openedConn.getHeaderField("Content-Disposition") ?: contentDisposition
                val respMimeRaw = openedConn.contentType ?: mimeType
                val respLength = openedConn.contentLengthLong
                val preferredSuggested = suggestedName?.takeIf { it.isNotBlank() }
                    ?: initialName.takeIf { it != "muse_download" && !it.endsWith(".bin", ignoreCase = true) }

                currentFileName = resolveDownloadFileName(
                    url = finalUrl,
                    contentDisposition = respDisposition,
                    mimeType = respMimeRaw,
                    suggestedName = preferredSuggested
                )
                currentMime = normalizeMime(respMimeRaw, currentFileName)

                updateTask(taskId) {
                    it.copy(
                        fileName = currentFileName,
                        mimeType = currentMime,
                        totalBytes = respLength,
                        detail = formatProgressDetail(0L, respLength),
                        updatedAtMs = System.currentTimeMillis()
                    )
                }

                sink = DownloadSink(appContext, currentFileName, currentMime)
                val out = sink.open()
                currentFileName = sink.finalFileName
                currentMime = sink.finalMimeType

                val buffer = ByteArray(32 * 1024)
                var downloaded = 0L
                openedConn.inputStream.use { input ->
                    while (true) {
                        if (isCanceled(taskId)) throw CancellationException()
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read == 0) continue
                        out.write(buffer, 0, read)
                        downloaded += read
                        updateProgressThrottled(
                            context = appContext,
                            taskId = taskId,
                            downloadedBytes = downloaded,
                            totalBytes = respLength,
                            fileNameOverride = currentFileName
                        )
                    }
                }

                val savedUri = sink.commit()
                currentFileName = sink.finalFileName
                completeTask(
                    context = appContext,
                    taskId = taskId,
                    fileName = currentFileName,
                    mimeType = currentMime,
                    source = source,
                    totalBytes = downloaded,
                    savedUri = savedUri
                )
            } catch (_: CancellationException) {
                sink?.abort()
                if (!handedOffToFallback) {
                    MuseNotificationHelper.cancelDownloadNotification(appContext, taskId)
                    removeTask(taskId)
                }
            } catch (e: Exception) {
                sink?.abort()
                if (!handedOffToFallback &&
                    !isCanceled(taskId) &&
                    onSameOriginFallback != null &&
                    onSameOriginFallback(taskId)
                ) {
                    handedOffToFallback = true
                    return@launch
                }
                if (!handedOffToFallback && !isCanceled(taskId)) {
                    failTask(
                        context = appContext,
                        taskId = taskId,
                        fileName = currentFileName,
                        mimeType = currentMime,
                        source = source,
                        errorMessage = e.message ?: "Koneksi unduhan terputus"
                    )
                }
            } finally {
                runCatching { conn?.disconnect() }
                activeJobs.remove(taskId)
            }
        }
        activeJobs[taskId] = job
        return taskId
    }

    fun enqueueDataUrlDownload(
        context: Context,
        dataUrl: String,
        suggestedName: String?,
        fallbackMime: String?,
        source: String = "WebView (data)"
    ): String {
        val appContext = context.applicationContext
        val taskId = UUID.randomUUID().toString()
        canceledTasks.remove(taskId)

        val initialName = resolveDownloadFileName(
            url = null,
            contentDisposition = null,
            mimeType = fallbackMime,
            suggestedName = suggestedName
        )
        upsertTask(
            DownloadTaskState(
                id = taskId,
                fileName = initialName,
                mimeType = normalizeMime(fallbackMime, initialName),
                source = source,
                detail = "Menyiapkan berkas..."
            )
        )

        val job = scope.launch {
            var sink: DownloadSink? = null
            var finalName = initialName
            var finalMime = normalizeMime(fallbackMime, initialName)
            try {
                val commaIndex = dataUrl.indexOf(',')
                if (commaIndex <= 5 || !dataUrl.startsWith("data:", ignoreCase = true)) {
                    throw IllegalArgumentException("Format data URL tidak valid")
                }
                val header = dataUrl.substring(5, commaIndex)
                val payload = dataUrl.substring(commaIndex + 1)
                val detectedMime = header.substringBefore(';').trim().takeIf { it.contains('/') }
                    ?: fallbackMime?.substringBefore(';')?.trim()?.takeIf { it.contains('/') }
                    ?: "application/octet-stream"
                val isBase64 = header.contains(";base64", ignoreCase = true)
                val bytes = if (isBase64) {
                    Base64.decode(payload, Base64.DEFAULT)
                } else {
                    Uri.decode(payload).toByteArray(Charsets.UTF_8)
                }

                finalMime = normalizeMime(detectedMime, finalName)
                finalName = resolveDownloadFileName(
                    url = null,
                    contentDisposition = null,
                    mimeType = finalMime,
                    suggestedName = suggestedName
                )
                val total = bytes.size.toLong()
                updateTask(taskId) {
                    it.copy(
                        fileName = finalName,
                        mimeType = finalMime,
                        totalBytes = total,
                        detail = formatProgressDetail(0L, total),
                        updatedAtMs = System.currentTimeMillis()
                    )
                }

                sink = DownloadSink(appContext, finalName, finalMime)
                val out = sink.open()
                finalName = sink.finalFileName
                finalMime = sink.finalMimeType

                val chunkSize = 64 * 1024
                var offset = 0
                while (offset < bytes.size) {
                    if (isCanceled(taskId)) throw CancellationException()
                    val count = minOf(chunkSize, bytes.size - offset)
                    out.write(bytes, offset, count)
                    offset += count
                    updateProgressThrottled(appContext, taskId, offset.toLong(), total, finalName)
                }

                val savedUri = sink.commit()
                finalName = sink.finalFileName
                completeTask(appContext, taskId, finalName, finalMime, source, total, savedUri)
            } catch (_: CancellationException) {
                sink?.abort()
                MuseNotificationHelper.cancelDownloadNotification(appContext, taskId)
                removeTask(taskId)
            } catch (e: Exception) {
                sink?.abort()
                failTask(
                    context = appContext,
                    taskId = taskId,
                    fileName = finalName,
                    mimeType = finalMime,
                    source = source,
                    errorMessage = e.message ?: "Gagal memproses berkas data"
                )
            } finally {
                activeJobs.remove(taskId)
            }
        }
        activeJobs[taskId] = job
        return taskId
    }

    fun enqueueLocalUriCopy(
        context: Context,
        sourceUri: Uri,
        fileName: String?,
        source: String = "Grup"
    ): String {
        val appContext = context.applicationContext
        val taskId = UUID.randomUUID().toString()
        canceledTasks.remove(taskId)

        val resolvedMime = runCatching {
            val ext = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
            EXT_TO_MIME[ext]
                ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                ?: appContext.contentResolver.getType(sourceUri)
        }.getOrNull() ?: "application/octet-stream"

        val resolvedName = resolveDownloadFileName(
            url = null,
            contentDisposition = null,
            mimeType = resolvedMime,
            suggestedName = fileName ?: sourceUri.lastPathSegment?.substringAfterLast('/')
        )

        upsertTask(
            DownloadTaskState(
                id = taskId,
                fileName = resolvedName,
                mimeType = resolvedMime,
                source = source,
                detail = "Menyiapkan berkas..."
            )
        )

        val job = scope.launch {
            var sink: DownloadSink? = null
            var finalName = resolvedName
            var finalMime = resolvedMime
            try {
                val totalBytes = queryUriSize(appContext, sourceUri)
                updateTask(taskId) {
                    it.copy(
                        totalBytes = totalBytes,
                        detail = formatProgressDetail(0L, totalBytes),
                        updatedAtMs = System.currentTimeMillis()
                    )
                }

                val input = if (sourceUri.scheme == "file") {
                    FileInputStream(File(sourceUri.path ?: throw IllegalStateException("Path berkas kosong")))
                } else {
                    appContext.contentResolver.openInputStream(sourceUri)
                        ?: throw IllegalStateException("Tidak bisa membaca berkas")
                }

                sink = DownloadSink(appContext, finalName, finalMime)
                val out = sink.open()
                finalName = sink.finalFileName
                finalMime = sink.finalMimeType

                var copied = 0L
                val buffer = ByteArray(64 * 1024)
                input.use { src ->
                    while (true) {
                        if (isCanceled(taskId)) throw CancellationException()
                        val read = src.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        copied += read
                        updateProgressThrottled(appContext, taskId, copied, totalBytes, finalName)
                    }
                }

                val savedUri = sink.commit()
                finalName = sink.finalFileName
                completeTask(appContext, taskId, finalName, finalMime, source, copied, savedUri)
            } catch (_: CancellationException) {
                sink?.abort()
                MuseNotificationHelper.cancelDownloadNotification(appContext, taskId)
                removeTask(taskId)
            } catch (e: Exception) {
                sink?.abort()
                failTask(
                    context = appContext,
                    taskId = taskId,
                    fileName = finalName,
                    mimeType = finalMime,
                    source = source,
                    errorMessage = e.message ?: "Gagal menyimpan berkas"
                )
            } finally {
                activeJobs.remove(taskId)
            }
        }
        activeJobs[taskId] = job
        return taskId
    }

    fun saveBytesAsDownload(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        source: String
    ): String {
        val appContext = context.applicationContext
        val taskId = UUID.randomUUID().toString()
        canceledTasks.remove(taskId)

        val finalMime = normalizeMime(mimeType, fileName)
        val initialName = resolveDownloadFileName(
            url = null,
            contentDisposition = null,
            mimeType = finalMime,
            suggestedName = fileName
        )
        val total = bytes.size.toLong()
        upsertTask(
            DownloadTaskState(
                id = taskId,
                fileName = initialName,
                mimeType = finalMime,
                source = source,
                totalBytes = total,
                detail = formatProgressDetail(0L, total)
            )
        )

        val job = scope.launch {
            var sink: DownloadSink? = null
            var savedName = initialName
            try {
                sink = DownloadSink(appContext, initialName, finalMime)
                val out = sink.open()
                savedName = sink.finalFileName
                out.write(bytes)
                val savedUri = sink.commit()
                savedName = sink.finalFileName
                completeTask(appContext, taskId, savedName, sink.finalMimeType, source, total, savedUri)
            } catch (e: Exception) {
                sink?.abort()
                failTask(
                    context = appContext,
                    taskId = taskId,
                    fileName = savedName,
                    mimeType = finalMime,
                    source = source,
                    errorMessage = e.message ?: "Gagal menyimpan berkas"
                )
            } finally {
                activeJobs.remove(taskId)
            }
        }
        activeJobs[taskId] = job
        return taskId
    }

    /** Unduhan internal untuk lampiran balasan estafet grup (melewati proxy & cookie profil). */
    suspend fun downloadUrlToFile(
        context: Context,
        urlString: String,
        profileId: String?,
        isMultiProfileSupported: Boolean,
        destFile: File
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            var conn: HttpURLConnection? = null
            try {
                val (opened, _) = openHttpConnectionWithRedirects(
                    context = context.applicationContext,
                    initialUrl = urlString,
                    profileId = profileId,
                    isMultiProfileSupported = isMultiProfileSupported,
                    userAgent = null,
                    referer = null,
                    taskId = null
                )
                conn = opened
                if (opened.responseCode !in 200..299) return@runCatching false
                opened.inputStream.use { input ->
                    FileOutputStream(destFile).use { output ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                        }
                    }
                }
                destFile.exists() && destFile.length() > 0L
            } finally {
                runCatching { conn?.disconnect() }
            }
        }.getOrDefault(false)
    }

    private fun openHttpConnectionWithRedirects(
        context: Context,
        initialUrl: String,
        profileId: String?,
        isMultiProfileSupported: Boolean,
        userAgent: String?,
        referer: String?,
        taskId: String?
    ): Pair<HttpURLConnection, String> {
        var currentUrl = URL(initialUrl)
        var currentReferer = referer
        for (hop in 0..MAX_REDIRECT_HOPS) {
            if (taskId != null && isCanceled(taskId)) throw CancellationException()
            val urlStr = currentUrl.toString()
            val cookie = getCookiesForUrl(profileId, isMultiProfileSupported, urlStr)
            val conn = ProxyRepository.openHttpConnection(context, currentUrl).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                requestMethod = "GET"
                setRequestProperty("Accept", "*/*")
                if (!cookie.isNullOrBlank()) {
                    setRequestProperty("Cookie", cookie)
                }
                if (!userAgent.isNullOrBlank()) {
                    setRequestProperty("User-Agent", userAgent)
                }
                if (!currentReferer.isNullOrBlank()) {
                    setRequestProperty("Referer", currentReferer)
                }
            }
            conn.connect()
            val code = conn.responseCode
            if (code in REDIRECT_CODES) {
                val location = conn.getHeaderField("Location")?.trim()
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect tanpa lokasi (HTTP $code)")
                }
                val nextUrl = URL(currentUrl, location)
                val nextScheme = nextUrl.protocol.lowercase()
                if (nextScheme != "https" && nextScheme != "http") {
                    throw IOException("Skema redirect tidak didukung: $nextScheme")
                }
                if (!nextUrl.host.equals(currentUrl.host, ignoreCase = true)) {
                    currentReferer = null
                }
                currentUrl = nextUrl
                continue
            }
            return conn to urlStr
        }
        throw IOException("Terlalu banyak pengalihan (redirect)")
    }

    private fun getCookiesForUrl(
        profileId: String?,
        isMultiProfileSupported: Boolean,
        url: String
    ): String? {
        return runCatching {
            if (isMultiProfileSupported && !profileId.isNullOrBlank()) {
                ProfileStore.getInstance().getProfile(profileId)?.cookieManager?.getCookie(url)
            } else {
                CookieManager.getInstance().getCookie(url)
            }
        }.getOrNull()
    }

    private fun queryUriSize(context: Context, uri: Uri): Long {
        if (uri.scheme == "file") {
            return runCatching { File(uri.path ?: return -1L).length() }.getOrDefault(-1L)
        }
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L
            } ?: -1L
        }.getOrDefault(-1L)
    }

    private fun completeTask(
        context: Context,
        taskId: String,
        fileName: String,
        mimeType: String,
        source: String,
        totalBytes: Long,
        savedUri: Uri?
    ) {
        lastProgressEmitMs.remove(taskId)
        val sizeText = if (totalBytes > 0L) " (${formatBytes(totalBytes)})" else ""
        val detail = "Tersimpan di Download$sizeText"
        updateTask(taskId) {
            it.copy(
                fileName = fileName,
                mimeType = mimeType,
                downloadedBytes = totalBytes,
                totalBytes = if (totalBytes > 0L) totalBytes else it.totalBytes,
                status = DownloadStatus.COMPLETED,
                detail = detail,
                savedUri = savedUri,
                updatedAtMs = System.currentTimeMillis()
            )
        }
        DownloadHistoryRepository.record(
            context = context,
            fileName = fileName,
            source = source,
            status = "Berhasil",
            detail = detail,
            mimeType = mimeType
        )
        MuseNotificationHelper.showDownloadFinished(
            context = context,
            taskId = taskId,
            fileName = fileName,
            savedUri = savedUri,
            mimeType = mimeType,
            errorMessage = null
        )
        showToast(context, "Tersimpan di Download: $fileName")
        scope.launch {
            delay(AUTO_PRUNE_COMPLETED_MS)
            val current = getTask(taskId)
            if (current?.status == DownloadStatus.COMPLETED) {
                removeTask(taskId)
            }
        }
    }

    private fun failTask(
        context: Context,
        taskId: String,
        fileName: String,
        mimeType: String,
        source: String,
        errorMessage: String
    ) {
        lastProgressEmitMs.remove(taskId)
        val cleanErr = errorMessage.trim().ifBlank { "Gagal mengunduh berkas" }
        upsertTask(
            DownloadTaskState(
                id = taskId,
                fileName = fileName,
                mimeType = mimeType,
                source = source,
                status = DownloadStatus.FAILED,
                detail = cleanErr
            )
        )
        DownloadHistoryRepository.record(
            context = context,
            fileName = fileName,
            source = source,
            status = "Gagal",
            detail = cleanErr,
            mimeType = mimeType
        )
        MuseNotificationHelper.showDownloadFinished(
            context = context,
            taskId = taskId,
            fileName = fileName,
            savedUri = null,
            mimeType = mimeType,
            errorMessage = cleanErr
        )
        showToast(context, "Gagal mengunduh $fileName: $cleanErr", longDuration = true)
    }

    private fun updateProgressThrottled(
        context: Context,
        taskId: String,
        downloadedBytes: Long,
        totalBytes: Long,
        fileNameOverride: String? = null
    ) {
        val now = System.currentTimeMillis()
        val prevEmit = lastProgressEmitMs[taskId] ?: 0L
        val finishedAll = totalBytes > 0L && downloadedBytes >= totalBytes
        if (!finishedAll && now - prevEmit < PROGRESS_EMIT_INTERVAL_MS) {
            return
        }
        lastProgressEmitMs[taskId] = now
        val detail = formatProgressDetail(downloadedBytes, totalBytes)
        var updatedState: DownloadTaskState? = null
        updateTask(taskId) {
            it.copy(
                fileName = fileNameOverride ?: it.fileName,
                downloadedBytes = downloadedBytes,
                totalBytes = totalBytes,
                detail = detail,
                updatedAtMs = now
            ).also { state -> updatedState = state }
        }
        updatedState?.let { state ->
            MuseNotificationHelper.showDownloadProgress(
                context = context,
                taskId = taskId,
                fileName = state.fileName,
                progressPercent = state.progressPercent,
                detailText = state.detail
            )
        }
    }

    private fun upsertTask(state: DownloadTaskState) {
        synchronized(tasksLock) {
            taskMap[state.id] = state
            _tasks.value = taskMap.values.toList()
        }
    }

    private fun updateTask(taskId: String, transform: (DownloadTaskState) -> DownloadTaskState) {
        synchronized(tasksLock) {
            val current = taskMap[taskId] ?: return
            taskMap[taskId] = transform(current)
            _tasks.value = taskMap.values.toList()
        }
    }

    private fun getTask(taskId: String): DownloadTaskState? {
        synchronized(tasksLock) {
            return taskMap[taskId]
        }
    }

    private fun removeTask(taskId: String) {
        lastProgressEmitMs.remove(taskId)
        synchronized(tasksLock) {
            if (taskMap.remove(taskId) != null) {
                _tasks.value = taskMap.values.toList()
            }
        }
    }

    private fun showToast(context: Context, message: String, longDuration: Boolean = false) {
        mainHandler.post {
            Toast.makeText(
                context,
                message,
                if (longDuration) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun resolveDownloadFileName(
        url: String?,
        contentDisposition: String?,
        mimeType: String?,
        suggestedName: String? = null
    ): String {
        val fromHeader = parseContentDispositionFileName(contentDisposition)
        val fromSuggested = suggestedName?.trim()?.takeIf {
            it.isNotBlank() && !it.equals("download", ignoreCase = true)
        }
        val fromUrlPath = url?.takeIf { it.startsWith("http", ignoreCase = true) }?.let { raw ->
            runCatching {
                Uri.parse(raw).lastPathSegment
                    ?.let(Uri::decode)
                    ?.trim()
                    ?.takeIf { seg -> seg.isNotBlank() && !seg.equals("download", ignoreCase = true) }
            }.getOrNull()
        }
        val rawName = fromHeader
            ?: fromSuggested
            ?: fromUrlPath
            ?: url?.let {
                runCatching { URLUtil.guessFileName(it, contentDisposition, mimeType) }.getOrNull()
            }
            ?: "muse_download"

        val cleaned = sanitizeFileName(rawName)
        val cleanMime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        val extFromMime = resolveExtensionForMime(cleanMime) ?: return cleaned
        val currentExt = cleaned.substringAfterLast('.', "").lowercase()
        return when {
            currentExt.isEmpty() || currentExt == cleaned.lowercase() -> "$cleaned.$extFromMime"
            currentExt == "bin" && cleanMime != "application/octet-stream" -> {
                cleaned.substringBeforeLast('.') + ".$extFromMime"
            }
            else -> cleaned
        }
    }

    fun parseContentDispositionFileName(contentDisposition: String?): String? {
        if (contentDisposition.isNullOrBlank()) return null
        val extMatch = RFC5987_FILENAME_REGEX.find(contentDisposition)
        if (extMatch != null) {
            val raw = extMatch.groupValues[1].trim().trim('"')
            val afterCharset = raw.substringAfter("''", raw)
            val decoded = runCatching { Uri.decode(afterCharset) }.getOrDefault(afterCharset).trim()
            if (decoded.isNotBlank()) return decoded
        }
        val stdMatch = STD_FILENAME_REGEX.find(contentDisposition)
        if (stdMatch != null) {
            val raw = (stdMatch.groupValues[1].ifBlank { stdMatch.groupValues[2] }).trim().trim('"')
            val decoded = runCatching { Uri.decode(raw) }.getOrDefault(raw).trim()
            if (decoded.isNotBlank()) return decoded
        }
        return null
    }

    private fun sanitizeFileName(rawName: String): String {
        val replaced = rawName
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]"), "_")
            .trim()
            .trimStart('.')
            .ifBlank { "muse_download" }
        val dotIdx = replaced.lastIndexOf('.')
        if (dotIdx in 1 until replaced.length - 1) {
            val stem = replaced.substring(0, dotIdx).take(140)
            val ext = replaced.substring(dotIdx + 1).take(16)
            return "$stem.$ext"
        }
        return replaced.take(140).ifBlank { "muse_download" }
    }

    private fun normalizeMime(mimeType: String?, fileName: String): String {
        val clean = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        if (clean.isNotBlank() && clean != "application/octet-stream" && clean != "binary/octet-stream") {
            return clean
        }
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return EXT_TO_MIME[ext]
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: clean.ifBlank { "application/octet-stream" }
    }

    private fun resolveExtensionForMime(cleanMime: String): String? {
        if (cleanMime.isBlank() || cleanMime == "application/octet-stream" || cleanMime == "binary/octet-stream") {
            return null
        }
        return MIME_TO_EXT[cleanMime] ?: MimeTypeMap.getSingleton().getExtensionFromMimeType(cleanMime)
    }

    fun formatProgressDetail(downloadedBytes: Long, totalBytes: Long): String {
        return when {
            totalBytes > 0L -> {
                val pct = ((downloadedBytes.toDouble() / totalBytes.toDouble()) * 100.0)
                    .roundToInt()
                    .coerceIn(0, 100)
                "$pct% · ${formatBytes(downloadedBytes)} / ${formatBytes(totalBytes)}"
            }
            downloadedBytes > 0L -> "${formatBytes(downloadedBytes)} diunduh"
            else -> "Menyiapkan..."
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "0 B"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    private val RFC5987_FILENAME_REGEX = Regex(
        """filename\*\s*=\s*"?([^";\r\n]+)"?""",
        RegexOption.IGNORE_CASE
    )
    private val STD_FILENAME_REGEX = Regex(
        """filename\s*=\s*(?:"([^"]*)"|([^;\r\n]+))""",
        RegexOption.IGNORE_CASE
    )

    private val MIME_TO_EXT = mapOf(
        "application/pdf" to "pdf",
        "application/zip" to "zip",
        "application/x-zip-compressed" to "zip",
        "application/gzip" to "gz",
        "application/json" to "json",
        "text/plain" to "txt",
        "text/markdown" to "md",
        "text/x-markdown" to "md",
        "text/csv" to "csv",
        "text/html" to "html",
        "text/x-python" to "py",
        "application/x-python-code" to "py",
        "application/javascript" to "js",
        "text/javascript" to "js",
        "application/typescript" to "ts",
        "text/typescript" to "ts",
        "application/vnd.android.package-archive" to "apk",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" to "docx",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" to "xlsx",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation" to "pptx",
        "image/png" to "png",
        "image/jpeg" to "jpg",
        "image/webp" to "webp",
        "image/gif" to "gif",
        "image/svg+xml" to "svg",
        "video/mp4" to "mp4",
        "video/webm" to "webm",
        "audio/mpeg" to "mp3",
        "audio/wav" to "wav",
        "audio/x-wav" to "wav",
        "audio/mp4" to "m4a",
        "audio/ogg" to "ogg"
    )

    private val EXT_TO_MIME = mapOf(
        "pdf" to "application/pdf",
        "zip" to "application/zip",
        "gz" to "application/gzip",
        "json" to "application/json",
        "txt" to "text/plain",
        "md" to "text/markdown",
        "csv" to "text/csv",
        "html" to "text/html",
        "htm" to "text/html",
        "py" to "text/x-python",
        "js" to "application/javascript",
        "ts" to "text/typescript",
        "tsx" to "text/plain",
        "apk" to "application/vnd.android.package-archive",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "png" to "image/png",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "svg" to "image/svg+xml",
        "mp4" to "video/mp4",
        "webm" to "video/webm",
        "mp3" to "audio/mpeg",
        "wav" to "audio/wav",
        "m4a" to "audio/mp4",
        "ogg" to "audio/ogg"
    )
}
