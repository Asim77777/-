package com.avshishi.app.ai

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import androidx.core.content.getSystemService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

sealed interface DownloadState {
    data object NotStarted : DownloadState
    data class Running(val downloaded: Long, val total: Long, val paused: Boolean) : DownloadState
    data object Verifying : DownloadState
    data object Ready : DownloadState
    data class Failed(val reason: String) : DownloadState
}

/**
 * Downloads a model with Android's DownloadManager (resumes after drops, shows its own
 * notification) into the app's private external folder, then checks its SHA-256.
 */
class ModelDownloader(private val context: Context) {
    private val dm: DownloadManager = context.getSystemService()!!

    fun modelFile(spec: ModelSpec): File = File(context.getExternalFilesDir("models"), spec.fileName)

    fun start(spec: ModelSpec, allowMobileData: Boolean): Long {
        val target = modelFile(spec)
        target.parentFile?.mkdirs()
        if (target.exists()) target.delete()
        val request = DownloadManager.Request(Uri.parse(spec.url))
            .setTitle("אבשישי – ${spec.displayName}")
            .setDescription("מוריד את מודל ה-AI המקומי")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(allowMobileData)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(context, "models", spec.fileName)
        return dm.enqueue(request)
    }

    fun cancel(downloadId: Long) {
        if (downloadId >= 0) dm.remove(downloadId)
    }

    /** Reads the DownloadManager row. Returns null when the id is unknown. */
    fun query(downloadId: Long): DownloadState? {
        if (downloadId < 0) return null
        dm.query(DownloadManager.Query().setFilterById(downloadId)).use { c ->
            if (!c.moveToFirst()) return null
            val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val reason = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
            return when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> DownloadState.Verifying
                DownloadManager.STATUS_FAILED -> DownloadState.Failed("שגיאת הורדה ($reason)")
                DownloadManager.STATUS_PAUSED -> DownloadState.Running(done, total, paused = true)
                else -> DownloadState.Running(done, total, paused = false)
            }
        }
    }

    /** True when the file exists and its SHA-256 matches the catalog. Deletes a corrupt file. */
    suspend fun verify(spec: ModelSpec, onProgress: (Float) -> Unit = {}): Boolean = withContext(Dispatchers.IO) {
        val f = modelFile(spec)
        if (!f.exists() || f.length() != spec.sizeBytes) return@withContext false
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(1 shl 20)
        var read = 0L
        f.inputStream().use { input ->
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
                read += n
                if (read % (64L shl 20) < n) onProgress(read.toFloat() / spec.sizeBytes)
            }
        }
        val hex = digest.digest().joinToString("") { "%02x".format(it) }
        val ok = hex == spec.sha256
        if (!ok) f.delete()
        ok
    }

    fun delete(spec: ModelSpec) {
        modelFile(spec).delete()
    }
}
