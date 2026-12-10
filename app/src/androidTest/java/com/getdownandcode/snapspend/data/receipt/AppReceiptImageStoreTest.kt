package com.getdownandcode.snapspend.data.receipt

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppReceiptImageStoreTest {

    @Test
    fun copyUriToCapture_copiesBytesAndDeleteCaptureRemovesFile() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = AppReceiptImageStore(context)
        val sourceFile = File(context.cacheDir, "source_receipt_test.jpg")
        val payload = byteArrayOf(1, 2, 3, 4, 5, 6)
        sourceFile.writeBytes(payload)

        var copiedPath: String? = null
        try {
            copiedPath = store.copyUriToCapture(Uri.fromFile(sourceFile).toString())
            val copiedFile = File(copiedPath)
            assertTrue(copiedFile.exists())
            assertNotEquals(sourceFile.absolutePath, copiedFile.absolutePath)
            assertArrayEquals(payload, copiedFile.readBytes())

            store.deleteCapture(copiedPath)
            assertTrue(!copiedFile.exists())
        } finally {
            sourceFile.delete()
            copiedPath?.let { File(it).delete() }
        }
    }

    @Test(expected = IOException::class)
    fun copyUriToCapture_throwsIOExceptionForMissingUriStream() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = AppReceiptImageStore(context)
        val missingFile = File(context.cacheDir, "does_not_exist_receipt.jpg")
        store.copyUriToCapture(Uri.fromFile(missingFile).toString())
    }
}
