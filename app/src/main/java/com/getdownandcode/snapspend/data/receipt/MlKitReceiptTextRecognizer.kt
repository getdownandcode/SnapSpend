package com.getdownandcode.snapspend.data.receipt

import android.content.Context
import android.net.Uri
import com.getdownandcode.snapspend.domain.receipt.OcrLine
import com.getdownandcode.snapspend.domain.repository.ReceiptTextRecognizer
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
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

    override suspend fun recognizeText(imagePath: String): List<OcrLine> =
        withContext(Dispatchers.IO) {
            val image = InputImage.fromFilePath(context, Uri.fromFile(File(imagePath)))
            val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                val visionText = client.process(image).awaitResult()
                extractOcrLines(visionText)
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

internal fun extractOcrLines(visionText: Text): List<OcrLine> {
    val textLines = visionText.textBlocks.flatMap { it.lines }
    if (textLines.isEmpty()) {
        return if (visionText.text.isBlank()) {
            emptyList()
        } else {
            listOf(OcrLine(text = visionText.text, left = 0, top = 0, right = 0, bottom = 0))
        }
    }

    val result = ArrayList<OcrLine>(textLines.size)
    for (line in textLines) {
        val box = line.boundingBox ?: return listOf(
            OcrLine(text = visionText.text, left = 0, top = 0, right = 0, bottom = 0),
        )
        result.add(
            OcrLine(
                text = line.text,
                left = box.left,
                top = box.top,
                right = box.right,
                bottom = box.bottom,
            ),
        )
    }
    return result
}
