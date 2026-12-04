package com.carcoststats.app.data.receipts

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.io.SequenceInputStream
import java.util.UUID

/**
 * Receipts are copied into the app's private storage and referenced from logs as "receipts/<file>".
 * Anything else stored in a log's receiptUri (older versions allowed free text) is treated as a plain note.
 */
object ReceiptStore {
    const val PREFIX = "receipts/"
    private const val DIR = "receipts"
    private const val MAX_BYTES = 25L * 1024 * 1024

    sealed class ImportResult {
        data class Success(val path: String) : ImportResult()
        data class Failure(val message: String) : ImportResult()
    }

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

    /** Detects actual file extension from magic bytes first, falling back to MIME type if needed. */
    internal fun detectExtension(header: ByteArray, len: Int, mime: String): String? {
        if (len >= 5 &&
            header[0] == '%'.code.toByte() && header[1] == 'P'.code.toByte() &&
            header[2] == 'D'.code.toByte() && header[3] == 'F'.code.toByte() &&
            header[4] == '-'.code.toByte()
        ) return "pdf"

        if (len >= 8 &&
            header[0] == 0x89.toByte() && header[1] == 0x50.toByte() &&
            header[2] == 0x4E.toByte() && header[3] == 0x47.toByte() &&
            header[4] == 0x0D.toByte() && header[5] == 0x0A.toByte() &&
            header[6] == 0x1A.toByte() && header[7] == 0x0A.toByte()
        ) return "png"

        if (len >= 3 &&
            header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()
        ) return "jpg"

        if (len >= 12 &&
            header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() &&
            header[8] == 'W'.code.toByte() && header[9] == 'E'.code.toByte() &&
            header[10] == 'B'.code.toByte() && header[11] == 'P'.code.toByte()
        ) return "webp"

        return when {
            mime == "application/pdf" -> "pdf"
            mime == "image/png" -> "png"
            mime == "image/webp" -> "webp"
            mime == "image/jpeg" || mime == "image/jpg" -> "jpg"
            mime.startsWith("image/") -> "jpg"
            else -> null
        }
    }

    /** Copies a picked file/photo into private storage with format & size validation. */
    fun importUriWithResult(context: Context, uri: Uri): ImportResult {
        return try {
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val input = context.contentResolver.openInputStream(uri)
                ?: return ImportResult.Failure("Could not open the selected file.")
            input.use { src ->
                val header = ByteArray(16)
                val headLen = src.read(header).coerceAtLeast(0)
                if (headLen == 0) {
                    return ImportResult.Failure("The selected file is empty.")
                }
                val ext = detectExtension(header, headLen, mime)
                    ?: return ImportResult.Failure("Unsupported file format. Please choose a JPG, PNG, WebP, or PDF.")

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
                                if (total > MAX_BYTES) {
                                    target.delete()
                                    return ImportResult.Failure("Receipt file is too large (max 25 MB).")
                                }
                                out.write(buf, 0, n)
                            }
                        }
                    }
                    ImportResult.Success(PREFIX + name)
                } catch (e: Exception) {
                    target.delete()
                    throw e
                }
            }
        } catch (e: SecurityException) {
            ImportResult.Failure("Permission denied while reading that file.")
        } catch (e: Exception) {
            ImportResult.Failure("Could not attach receipt: ${e.localizedMessage ?: "unreadable file"}.")
        }
    }

    /** Copies a picked file/photo into private storage. Returns the stored path or null on failure. */
    fun importUri(context: Context, uri: Uri): String? =
        (importUriWithResult(context, uri) as? ImportResult.Success)?.path

    /** Opens a managed receipt in an external viewer using FileProvider read grants. */
    fun openReceipt(context: Context, path: String) {
        val uri = contentUri(context, path)
        if (uri == null) {
            Toast.makeText(context, "Receipt file not found", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType(path))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app can open this receipt", Toast.LENGTH_SHORT).show()
        }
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

    /** Removes receipt files no log refers to any more (e.g. after a replace-restore). */
    fun purgeUnreferenced(context: Context, referenced: Set<String>) {
        val keep = referenced.mapNotNull { safeName(it) }.toSet()
        dir(context).listFiles()?.forEach { if (it.name !in keep) runCatching { it.delete() } }
    }
}
