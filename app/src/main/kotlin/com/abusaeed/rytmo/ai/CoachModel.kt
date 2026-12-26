package com.abusaeed.rytmo.ai

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Build
import com.abusaeed.rytmo.data.Settings
import java.io.File
import java.security.MessageDigest

/**
 * The file the AI coach thinks with: Google's Gemma 4 E2B, Apache 2.0, made ready for phones.
 * It is fetched once, only when the person asks, and checked before it is used.
 */
object CoachModel {
    // Pinned to one version, so what arrives is always the file the check below knows.
    private const val URL = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/" +
        "2e12bfd869b2962984f97a1f2a26807316d534cc/gemma-4-E2B-it.litertlm"
    private const val SHA256 = "181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c"
    const val BYTES = 2_588_147_712L
    private const val SPARE = 500_000_000L
    private const val NAME = "gemma-4-E2B-it.litertlm"
    private const val FOLDER = "ai"

    sealed interface Download {
        data class Running(val bytes: Long, val waitingForWifi: Boolean, val paused: Boolean) : Download
        data object Arrived : Download
        data object Failed : Download
        data object None : Download
    }

    fun phoneCanRun(): Boolean = "arm64-v8a" in Build.SUPPORTED_ABIS

    private fun folder(context: Context): File? = context.getExternalFilesDir(FOLDER)
    fun file(context: Context): File? = folder(context)?.let { File(it, NAME) }
    private fun part(context: Context): File? = folder(context)?.let { File(it, "$NAME.part") }

    fun ready(context: Context): Boolean = file(context)?.length() == BYTES

    fun hasRoom(context: Context): Boolean = (folder(context)?.usableSpace ?: 0) > BYTES + SPARE

    private fun manager(context: Context) = context.getSystemService(DownloadManager::class.java)

    /** Android's own downloader does the fetching, so it goes on while the app is closed. */
    fun start(context: Context, mobileData: Boolean, title: String): Boolean = runCatching {
        cancel(context)
        val request = DownloadManager.Request(Uri.parse(URL))
            .setTitle(title)
            .setDestinationInExternalFilesDir(context, FOLDER, "$NAME.part")
            .setAllowedOverMetered(mobileData)
            .setAllowedOverRoaming(false)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
        Settings(context).coachDownload = manager(context).enqueue(request)
    }.isSuccess

    fun status(context: Context): Download {
        val id = Settings(context).coachDownload
        if (id == 0L) return Download.None
        manager(context).query(DownloadManager.Query().setFilterById(id))?.use { row ->
            if (!row.moveToFirst()) return Download.None
            val status = row.getInt(row.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val reason = row.getInt(row.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
            val bytes = row.getLong(row.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            return when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> Download.Arrived
                DownloadManager.STATUS_FAILED -> Download.Failed
                else -> Download.Running(
                    bytes.coerceAtLeast(0),
                    status == DownloadManager.STATUS_PAUSED && reason == DownloadManager.PAUSED_QUEUED_FOR_WIFI,
                    status == DownloadManager.STATUS_PAUSED,
                )
            }
        }
        return Download.None
    }

    /** Reads the whole file once, and keeps it only if it is exactly the one expected. Takes a while. */
    fun accept(context: Context): Boolean {
        val part = part(context) ?: return false
        val whole = file(context) ?: return false
        val good = part.length() == BYTES && sha256(part) == SHA256 && part.renameTo(whole)
        // Forgetting the download also removes what is left under its name.
        forget(context)
        if (!good) part.delete()
        return good
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1 shl 20)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun forget(context: Context) {
        val settings = Settings(context)
        val id = settings.coachDownload
        if (id != 0L) runCatching { manager(context).remove(id) }
        settings.coachDownload = 0
    }

    fun cancel(context: Context) {
        forget(context)
        part(context)?.delete()
    }

    fun delete(context: Context) {
        cancel(context)
        file(context)?.delete()
    }
}
