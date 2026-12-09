package com.carcoststats.app.data.documents

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.ByteArrayInputStream
import java.io.File
import java.io.SequenceInputStream
import java.util.UUID
import com.carcoststats.app.data.receipts.ReceiptStore

/**
 * Locker files live in the app's private storage ("documents/<uuid>.<ext>"): not in shared storage,
 * not readable by other apps. A file is only shared when the user taps View, through a
 * temporary read grant on a non-exported FileProvider.
 */
object DocumentStore {
    const val PREFIX = "documents/"
    private const val DIR = "documents"
    private const val MAX_BYTES = 50L * 1024 * 1024

    class Imported(val path: String, val displayName: String)

    private fun dir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    fun isManaged(path: String): Boolean = path.startsWith(PREFIX)

    fun safeName(path: String): String? = safeManagedName(path, PREFIX)

    fun file(context: Context, path: String): File? {
        if (!isManaged(path)) return null
        return File(dir(context), safeName(path) ?: return null)
    }

    /** Copies a picked PDF/image into private storage. Returns null if it cannot be read or is too large. */
    fun importUri(context: Context, uri: Uri): Imported? = runCatching {
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val displayName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }.orEmpty()
        val input = context.contentResolver.openInputStream(uri) ?: error("Cannot open file")
        input.use { src ->
            val header = ByteArray(16)
            val headLen = src.read(header).coerceAtLeast(0)
            if (headLen == 0) error("Empty file")
            val ext = ReceiptStore.detectExtension(header, headLen, mime) ?: error("Unsupported file type")
            val name = "${UUID.randomUUID()}.$ext"
            val target = File(dir(context), name)
            try {
                var total = 0L
                SequenceInputStream(ByteArrayInputStream(header, 0, headLen), src).use { combined ->
                    target.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = combined.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > MAX_BYTES) error("File too large")
                            out.write(buf, 0, n)
                        }
                    }
                }
            } catch (e: Exception) {
                target.delete()
                throw e
            }
            Imported(PREFIX + name, displayName.ifBlank { name })
        }
    }.getOrNull()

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

    /** Removes locker files no document refers to any more (e.g. after a replace-restore). */
    fun purgeUnreferenced(context: Context, referenced: Set<String>, minAgeMs: Long = 0L) {
        val keep = referenced.mapNotNull { safeName(it) }.toSet()
        val cutoff = System.currentTimeMillis() - minAgeMs
        dir(context).listFiles()?.forEach {
            if (it.name !in keep && it.lastModified() <= cutoff) runCatching { it.delete() }
        }
    }
}
