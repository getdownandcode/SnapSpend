package com.getdownandcode.snapspend.ui.scanreceipt

import com.getdownandcode.snapspend.domain.repository.ReceiptImageStore
import com.getdownandcode.snapspend.domain.repository.ReceiptTextRecognizer
import com.getdownandcode.snapspend.domain.usecase.ParseReceiptTextUseCase
import com.getdownandcode.snapspend.domain.usecase.RecognizeReceiptUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReceiptScanViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRecognizer: FakeReceiptTextRecognizer
    private lateinit var fakeImageStore: FakeReceiptImageStore
    private lateinit var viewModel: ReceiptScanViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRecognizer = FakeReceiptTextRecognizer()
        fakeImageStore = FakeReceiptImageStore()
        viewModel = ReceiptScanViewModel(
            recognizeReceiptUseCase = RecognizeReceiptUseCase(
                receiptTextRecognizer = fakeRecognizer,
                receiptImageStore = fakeImageStore,
            ),
            parseReceiptTextUseCase = ParseReceiptTextUseCase(),
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `blank ocr result sets no text found error and keeps text blank`() = runTest(testDispatcher) {
        fakeRecognizer.resultText = "   \n  "

        viewModel.onPhotoCaptured("/tmp/receipt-1.jpg")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(ReceiptScanError.NO_TEXT_FOUND, state.error)
        assertEquals("", state.recognizedText)
        assertNull(state.parsedMerchant)
        assertNull(state.parsedTotalAmountMinor)
        assertEquals("INR", state.parsedCurrencyCode)
        assertFalse(state.isRecognizing)
        assertFalse(state.isCapturing)
        assertEquals("/tmp/receipt-1.jpg", state.capturedImagePath)
    }

    @Test
    fun `non blank ocr result sets recognized text clears error and finishes recognizing`() =
        runTest(testDispatcher) {
            val gate = CompletableDeferred<Unit>()
            fakeRecognizer.gate = gate
            fakeRecognizer.resultText = "Blue Tokai\nTotal 250.00"

            viewModel.onCaptureStarted("/tmp/receipt-2.jpg")
            assertTrue(viewModel.uiState.value.isCapturing)

            viewModel.onPhotoCaptured("/tmp/receipt-2.jpg")
            testScheduler.runCurrent()

            assertFalse(viewModel.uiState.value.isCapturing)
            assertTrue(viewModel.uiState.value.isRecognizing)

            gate.complete(Unit)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Blue Tokai\nTotal 250.00", state.recognizedText)
            assertEquals("Blue Tokai", state.parsedMerchant)
            assertEquals(25000L, state.parsedTotalAmountMinor)
            assertEquals("INR", state.parsedCurrencyCode)
            assertNull(state.error)
            assertFalse(state.isRecognizing)
            assertEquals("/tmp/receipt-2.jpg", state.capturedImagePath)
        }

    @Test
    fun `recognizer exception sets recognition failed error and stops recognizing`() =
        runTest(testDispatcher) {
            fakeRecognizer.shouldThrow = true

            viewModel.onPhotoCaptured("/tmp/receipt-3.jpg")
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(ReceiptScanError.RECOGNITION_FAILED, state.error)
            assertFalse(state.isRecognizing)
            assertEquals("", state.recognizedText)
        }

    @Test
    fun `onCaptureFailed clears capturing state and sets capture failed error`() =
        runTest(testDispatcher) {
            viewModel.onCaptureStarted("/tmp/receipt-4.jpg")
            viewModel.onCaptureFailed()

            val state = viewModel.uiState.value
            assertFalse(state.isCapturing)
            assertEquals(ReceiptScanError.CAPTURE_FAILED, state.error)
        }

    @Test
    fun `onScanAgain deletes captured file clears text and error and retains permission`() =
        runTest(testDispatcher) {
            fakeRecognizer.resultText = "Fresh Mart\n450.00"
            viewModel.onPermissionChanged(granted = true, shouldShowRationale = false)
            viewModel.onCaptureStarted("/tmp/receipt-5.jpg")
            viewModel.onPhotoCaptured("/tmp/receipt-5.jpg")
            advanceUntilIdle()

            viewModel.onScanAgain()
            advanceUntilIdle()

            assertEquals(listOf("/tmp/receipt-5.jpg"), fakeImageStore.deletedPaths)
            val state = viewModel.uiState.value
            assertTrue(state.hasCameraPermission)
            assertFalse(state.shouldShowPermissionRationale)
            assertNull(state.capturedImagePath)
            assertEquals("", state.recognizedText)
            assertNull(state.parsedMerchant)
            assertNull(state.parsedTotalAmountMinor)
            assertEquals("INR", state.parsedCurrencyCode)
            assertNull(state.error)
            assertFalse(state.isCapturing)
            assertFalse(state.isRecognizing)
        }

    @Test
    fun `onDiscard deletes captured file clears text and error and retains permission`() =
        runTest(testDispatcher) {
            fakeRecognizer.shouldThrow = true
            viewModel.onPermissionChanged(granted = true, shouldShowRationale = false)
            viewModel.onCaptureStarted("/tmp/receipt-6.jpg")
            viewModel.onPhotoCaptured("/tmp/receipt-6.jpg")
            advanceUntilIdle()

            viewModel.onDiscard()
            advanceUntilIdle()

            assertEquals(listOf("/tmp/receipt-6.jpg"), fakeImageStore.deletedPaths)
            val state = viewModel.uiState.value
            assertTrue(state.hasCameraPermission)
            assertNull(state.capturedImagePath)
            assertEquals("", state.recognizedText)
            assertNull(state.parsedMerchant)
            assertNull(state.parsedTotalAmountMinor)
            assertEquals("INR", state.parsedCurrencyCode)
            assertNull(state.error)
        }

    @Test
    fun `onRecognizedTextChange updates text and clears no text found only when non blank`() =
        runTest(testDispatcher) {
            fakeRecognizer.resultText = ""
            viewModel.onPhotoCaptured("/tmp/receipt-7.jpg")
            advanceUntilIdle()

            viewModel.onRecognizedTextChange("   ")
            assertEquals("   ", viewModel.uiState.value.recognizedText)
            assertNull(viewModel.uiState.value.parsedMerchant)
            assertNull(viewModel.uiState.value.parsedTotalAmountMinor)
            assertEquals("INR", viewModel.uiState.value.parsedCurrencyCode)
            assertEquals(ReceiptScanError.NO_TEXT_FOUND, viewModel.uiState.value.error)

            viewModel.onRecognizedTextChange("Coffee House\nTOTAL 120")
            assertEquals("Coffee House\nTOTAL 120", viewModel.uiState.value.recognizedText)
            assertEquals("Coffee House", viewModel.uiState.value.parsedMerchant)
            assertEquals(12000L, viewModel.uiState.value.parsedTotalAmountMinor)
            assertEquals("INR", viewModel.uiState.value.parsedCurrencyCode)
            assertNull(viewModel.uiState.value.error)
        }

    @Test
    fun `granting permission clears camera unavailable error`() = runTest(testDispatcher) {
        viewModel.onCameraBindingFailed()
        assertEquals(ReceiptScanError.CAMERA_UNAVAILABLE, viewModel.uiState.value.error)

        viewModel.onPermissionChanged(granted = true, shouldShowRationale = false)
        assertTrue(viewModel.uiState.value.hasCameraPermission)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `newCapturePath failure sets capture failed error and returns null`() = runTest(testDispatcher) {
        fakeImageStore.shouldThrowOnNewPath = true

        val path = viewModel.newCapturePath()

        assertNull(path)
        assertEquals(ReceiptScanError.CAPTURE_FAILED, viewModel.uiState.value.error)
    }

    private class FakeReceiptTextRecognizer : ReceiptTextRecognizer {
        var resultText: String = ""
        var shouldThrow: Boolean = false
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun recognizeText(imagePath: String): String {
            gate?.await()
            if (shouldThrow) {
                throw IllegalStateException("Simulated OCR failure")
            }
            return resultText
        }
    }

    private class FakeReceiptImageStore : ReceiptImageStore {
        var nextPath: String = "/tmp/capture.jpg"
        var shouldThrowOnNewPath: Boolean = false
        val deletedPaths = mutableListOf<String>()

        override suspend fun newCapturePath(): String {
            if (shouldThrowOnNewPath) {
                throw IllegalStateException("Simulated store failure")
            }
            return nextPath
        }

        override suspend fun deleteCapture(imagePath: String) {
            deletedPaths.add(imagePath)
        }
    }
}
