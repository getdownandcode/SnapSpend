package com.getdownandcode.snapspend.ui.components

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Generates CSV content and writes it to `<cacheDir>/exports/<fileName>` on [Dispatchers.IO],
 * then opens the system share chooser via FileProvider.
 */
internal suspend fun shareCsvExport(
    context: Context,
    fileName: String,
    chooserTitle: String,
    buildCsv: () -> String,
) {
    shareProducedExportFile(context, chooserTitle) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        File(dir, fileName).apply { writeText(buildCsv()) }
    }
}

/**
 * Runs [produceFile] on [Dispatchers.IO] and opens a best-effort system share chooser
 * with a wildcard MIME type so document-capable targets appear alongside mail and drive apps.
 */
internal suspend fun shareProducedExportFile(
    context: Context,
    chooserTitle: String,
    produceFile: () -> File,
) {
    try {
        val file = withContext(Dispatchers.IO) { produceFile() }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // Best-effort share launch; avoid crashing if export or chooser fails.
    }
}
