
package com.carcoststats.app.data.receipts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device receipt OCR.
 *
 * Large photos are downsampled before ML Kit recognition to reduce memory use.
 * The original receipt file is never modified.
 * Extracted text is returned for user review; nothing is automatically saved.
 */
object ReceiptOcr {

    sealed class Result {
        data class Success(val text: String) : Result()
        data class Failure(val message: String) : Result()
    }

    private const val MAX_IMAGE_DIMENSION = 2200

    suspend fun recognize(
        context: Context,
        receiptPath: String
    ): Result = withContext(Dispatchers.Default) {

        var bitmap: Bitmap? = null
        var recognizer: com.google.mlkit.vision.text.TextRecognizer? = null

        try {
            // PDFs are not supported by this image-based OCR implementation.
            if (ReceiptStore.mimeType(receiptPath) == "application/pdf" ||
                receiptPath.substringAfterLast('.', "").equals("pdf", true)
            ) {
                return@withContext Result.Failure(
                    "PDF receipt reading is not supported yet. Please attach a photo or enter the values manually."
                )
            }

            val file = ReceiptStore.file(context, receiptPath)
                ?.takeIf { it.exists() && it.length() > 0L }
                ?: return@withContext Result.Failure(
                    "The receipt image could not be found."
                )

            // Decode a smaller bitmap instead of loading the full camera image.
            bitmap = withContext(Dispatchers.IO) {
                decodeScaledBitmap(file.absolutePath)
            } ?: return@withContext Result.Failure(
                "This file is not a readable image. Please choose a JPG or PNG photo."
            )

            recognizer = TextRecognition.getClient(
                TextRecognizerOptions.DEFAULT_OPTIONS
            )

            val image = InputImage.fromBitmap(bitmap, 0)
            val text = awaitTask(recognizer.process(image)).text

            if (text.isBlank()) {
                Result.Failure(
                    "No text was found. Try a clearer, brighter receipt photo."
                )
            } else {
                Result.Success(text)
            }

        } catch (e: OutOfMemoryError) {
            Result.Failure(
                "Not enough memory to read this receipt. Try a smaller or clearer photo."
            )
        } catch (e: Exception) {
            Result.Failure(
                "Could not read the receipt: ${e.localizedMessage ?: "unknown error"}. You can still enter the values manually."
            )
        } finally {
            recognizer?.close()
            bitmap?.recycle()
        }
    }

    /**
     * Reads image dimensions first and downsamples large images.
     * Also applies the common EXIF rotation values used by phone cameras.
     */
    private fun decodeScaledBitmap(path: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }

        BitmapFactory.decodeFile(path, bounds)

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null
        }

        var sampleSize = 1

        while (
            maxOf(
                bounds.outWidth / sampleSize,
                bounds.outHeight / sampleSize
            ) > MAX_IMAGE_DIMENSION
        ) {
            sampleSize *= 2
        }

        val decoded = try {
            BitmapFactory.decodeFile(
                path,
                BitmapFactory.Options().apply {
                    inJustDecodeBounds = false
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            )
        } catch (_: OutOfMemoryError) {
            BitmapFactory.decodeFile(
                path,
                BitmapFactory.Options().apply {
                    inJustDecodeBounds = false
                    inSampleSize = sampleSize * 2
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
            )
        } ?: return null

        val scaled = if (maxOf(decoded.width, decoded.height) > MAX_IMAGE_DIMENSION) {
            val ratio = MAX_IMAGE_DIMENSION.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
            val w = (decoded.width * ratio).toInt().coerceAtLeast(1)
            val h = (decoded.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, w, h, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val rotation = try {
            when (
                ExifInterface(path).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            ) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (_: Exception) {
            0f
        }

        if (rotation == 0f) return scaled

        val matrix = Matrix().apply {
            postRotate(rotation)
        }

        return try {
            Bitmap.createBitmap(
                scaled,
                0,
                0,
                scaled.width,
                scaled.height,
                matrix,
                true
            ).also {
                if (it !== scaled) scaled.recycle()
            }
        } catch (e: Exception) {
            scaled.recycle()
            throw e
        }
    }

    private suspend fun <T> awaitTask(task: Task<T>): T =
        suspendCancellableCoroutine { continuation ->
            task.addOnSuccessListener { result ->
                if (continuation.isActive) {
                    continuation.resume(result)
                }
            }

            task.addOnFailureListener { error ->
                if (continuation.isActive) {
                    continuation.resumeWithException(error)
                }
            }

            task.addOnCanceledListener {
                if (continuation.isActive) {
                    continuation.cancel()
                }
            }
        }
}
