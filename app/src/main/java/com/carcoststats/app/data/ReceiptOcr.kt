package com.carcoststats.app.data

import android.content.Context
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
 * On-device text recognition (bundled ML Kit Latin model): the image never leaves the phone and no
 * network is needed. Returns text only; turning it into values is [ReceiptParser]'s job, and the user
 * always reviews the result before anything is saved.
 */
object ReceiptOcr {
    sealed class Result {
        data class Success(val text: String) : Result()
        data class Failure(val message: String) : Result()
    }

    suspend fun recognize(context: Context, receiptPath: String): Result = withContext(Dispatchers.Default) {
        if (!ReceiptStore.mimeType(receiptPath).startsWith("image/")) {
            return@withContext Result.Failure("Text reading works on photos. For a PDF, please type the values in.")
        }
        val uri = ReceiptStore.contentUri(context, receiptPath)
            ?: return@withContext Result.Failure("The receipt image could not be found.")
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val image = InputImage.fromFilePath(context, uri)
            val text = awaitTask(recognizer.process(image)).text
            if (text.isBlank()) {
                Result.Failure("No text was found. Try a flatter, brighter photo, or type the values in.")
            } else {
                Result.Success(text)
            }
        } catch (e: OutOfMemoryError) {
            Result.Failure("That photo is too large to read. Try a smaller image, or type the values in.")
        } catch (e: Exception) {
            Result.Failure("Could not read the receipt (${e.message ?: "unknown error"}). You can still type the values in.")
        } finally {
            recognizer.close()
        }
    }

    private suspend fun <T> awaitTask(task: Task<T>): T = suspendCancellableCoroutine { cont ->
        task.addOnSuccessListener { cont.resume(it) }
        task.addOnFailureListener { cont.resumeWithException(it) }
    }
}
