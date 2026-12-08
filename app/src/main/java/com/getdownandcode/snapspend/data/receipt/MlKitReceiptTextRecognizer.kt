package com.getdownandcode.snapspend.data.receipt

import android.content.Context
import android.net.Uri
import com.getdownandcode.snapspend.domain.repository.ReceiptTextRecognizer
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

class MlKitReceiptTextRecognizer @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : ReceiptTextRecognizer {

    override suspend fun recognizeText(imagePath: String): String = withContext(Dispatchers.IO) {
        val image = InputImage.fromFilePath(context, Uri.fromFile(File(imagePath)))
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val visionText = client.process(image).awaitResult()
            visionText.text
        } finally {
            client.close()
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T =
        suspendCancellableCoroutine { continuation ->
            val directExecutor = Executor { runnable -> runnable.run() }
            addOnSuccessListener(directExecutor) { result ->
                if (continuation.isActive) {
                    continuation.resume(result)
                }
            }
            addOnFailureListener(directExecutor) { exception ->
                if (continuation.isActive) {
                    continuation.resumeWithException(exception)
                }
            }
            addOnCanceledListener(directExecutor) {
                continuation.cancel()
            }
        }
}
