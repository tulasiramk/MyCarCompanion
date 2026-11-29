package com.carcoststats.app.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.InputStream
import java.util.UUID

/**
 * Receipts are copied into the app's private storage and referenced from logs as "receipts/<file>".
 * Anything else stored in a log's receiptUri (older versions allowed free text) is treated as a plain note.
 */
object ReceiptStore {
    const val PREFIX = "receipts/"
    private const val DIR = "receipts"

    fun isManaged(path: String): Boolean = path.startsWith(PREFIX)

    private fun dir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    /** File name for a managed path, or null when it could escape the receipts folder. */
    fun safeName(path: String): String? {
        val name = path.removePrefix(PREFIX)
        if (name.isEmpty() || name.contains('/') || name.contains('\\') || name.contains("..")) return null
        return name
    }

    fun file(context: Context, path: String): File? {
        if (!isManaged(path)) return null
        val name = safeName(path) ?: return null
        return File(dir(context), name)
    }

    /** Copies a picked file/photo into private storage. Returns the stored path or null on failure. */
    fun importUri(context: Context, uri: Uri): String? {
        return runCatching {
            val mime = context.contentResolver.getType(uri) ?: ""
            val ext = when {
                mime == "application/pdf" -> "pdf"
                mime == "image/png" -> "png"
                mime == "image/webp" -> "webp"
                mime.startsWith("image/") -> "jpg"
                else -> "bin"
            }
            val name = "${UUID.randomUUID()}.$ext"
            val target = File(dir(context), name)
            val input = context.contentResolver.openInputStream(uri) ?: error("Cannot open file")
            input.use { src -> target.outputStream().use { out -> src.copyTo(out) } }
            PREFIX + name
        }.getOrNull()
    }

    /** Reserves an empty file for the camera to write into; returns its stored path. */
    fun newCameraPath(context: Context): String {
        val name = "${UUID.randomUUID()}.jpg"
        File(dir(context), name).createNewFile()
        return PREFIX + name
    }

    /** Used by restore: writes one zip entry into private storage (never closes [input]). */
    fun saveFromStream(context: Context, entryName: String, input: InputStream) {
        val name = safeName(entryName) ?: return
        File(dir(context), name).outputStream().use { out -> input.copyTo(out) }
    }

    fun contentUri(context: Context, path: String): Uri? {
        val f = file(context, path)?.takeIf { it.exists() } ?: return null
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
    }

    fun mimeType(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "pdf" -> "application/pdf"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "jpg", "jpeg" -> "image/jpeg"
        else -> "*/*"
    }

    fun delete(context: Context, path: String) {
        runCatching { file(context, path)?.delete() }
    }
}
