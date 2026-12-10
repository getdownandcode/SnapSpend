package com.getdownandcode.snapspend.data.receipt

import android.content.Context
import androidx.core.net.toUri
import com.getdownandcode.snapspend.domain.repository.ReceiptImageStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppReceiptImageStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : ReceiptImageStore {

    override suspend fun newCapturePath(): String = withContext(Dispatchers.IO) {
        val receiptsDir = File(context.cacheDir, RECEIPTS_DIR_NAME)
        if (!receiptsDir.exists() && !receiptsDir.mkdirs() && !receiptsDir.isDirectory) {
            throw IOException("Unable to create receipt cache directory")
        }
        File(receiptsDir, "receipt_${UUID.randomUUID()}.jpg").absolutePath
    }

    override suspend fun copyUriToCapture(uriString: String): String = withContext(Dispatchers.IO) {
        if (uriString.isBlank()) {
            throw IOException("Image URI must not be blank")
        }
        val uri = try {
            uriString.toUri()
        } catch (e: Exception) {
            throw IOException("Invalid image URI", e)
        }
        if (uri.scheme.isNullOrBlank()) {
            throw IOException("Image URI is missing scheme")
        }
        val inputStream = try {
            context.contentResolver.openInputStream(uri)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw (e as? IOException) ?: IOException("Unable to open image URI", e)
        } ?: throw IOException("Unable to open input stream for image URI")

        val targetPath = newCapturePath()
        val targetFile = File(targetPath)
        try {
            inputStream.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            targetPath
        } catch (e: CancellationException) {
            targetFile.delete()
            throw e
        } catch (e: Exception) {
            targetFile.delete()
            throw (e as? IOException) ?: IOException("Failed to copy image URI", e)
        }
    }

    override suspend fun deleteCapture(imagePath: String) {
        withContext(Dispatchers.IO) {
            if (imagePath.isBlank()) return@withContext
            try {
                val file = File(imagePath)
                if (file.exists()) {
                    file.delete()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Ignore cleanup errors for temporary capture files.
            }
        }
    }

    private companion object {
        const val RECEIPTS_DIR_NAME = "receipts"
    }
}
