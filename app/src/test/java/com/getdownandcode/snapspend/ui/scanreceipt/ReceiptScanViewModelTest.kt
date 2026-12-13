package com.getdownandcode.snapspend.ui.scanreceipt

import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.receipt.OcrLine
import com.getdownandcode.snapspend.domain.receipt.ReceiptValidationCode
import com.getdownandcode.snapspend.domain.repository.PendingReceiptHolder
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReceiptScanViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRecognizer: FakeReceiptTextRecognizer
    private lateinit var fakeImageStore: FakeReceiptImageStore
    private lateinit var fakeHolder: FakePendingReceiptHolder
    private lateinit var viewModel: ReceiptScanViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRecognizer = FakeReceiptTextRecognizer()
        fakeImageStore = FakeReceiptImageStore()
        fakeHolder = FakePendingReceiptHolder()
        viewModel = ReceiptScanViewModel(
            recognizeReceiptUseCase = RecognizeReceiptUseCase(
                receiptTextRecognizer = fakeRecognizer,
                receiptImageStore = fakeImageStore,
            ),
            parseReceiptTextUseCase = ParseReceiptTextUseCase(),
            pendingReceiptHolder = fakeHolder,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `blank ocr result sets no text found error and keeps parsed receipt null`() =
        runTest(testDispatcher) {
            fakeRecognizer.resultText = "   \n  "

            viewModel.onPhotoCaptured("/tmp/receipt-1.jpg")
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(ReceiptScanError.NO_TEXT_FOUND, state.error)
            assertEquals("", state.recognizedText)
            assertNull(state.parsedReceipt)
            assertFalse(state.isRecognizing)
            assertFalse(state.isCapturing)
            assertEquals("/tmp/receipt-1.jpg", state.capturedImagePath)
        }

    @Test
    fun `non blank ocr result sets recognized text and parsed receipt details`() =
        runTest(testDispatcher) {
            val gate = CompletableDeferred<Unit>()
            fakeRecognizer.gate = gate
            fakeRecognizer.resultText = "Blue Tokai\nLatte x2 200.00\nTotal 250.00"

            viewModel.onCaptureStarted("/tmp/receipt-2.jpg")
            assertTrue(viewModel.uiState.value.isCapturing)

            viewModel.onPhotoCaptured("/tmp/receipt-2.jpg")
            testScheduler.runCurrent()

            assertFalse(viewModel.uiState.value.isCapturing)
            assertTrue(viewModel.uiState.value.isRecognizing)

            gate.complete(Unit)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Blue Tokai\nLatte x2 200.00\nTotal 250.00", state.recognizedText)
            assertEquals("Blue Tokai", state.parsedReceipt?.merchant)
            assertEquals(25000L, state.parsedReceipt?.totalAmountMinor)
            assertEquals(1, state.parsedReceipt?.items?.size)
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
            assertNull(state.parsedReceipt)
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
    fun `onScanAgain deletes captured file clears parsed state and holder and retains permission`() =
        runTest(testDispatcher) {
            fakeRecognizer.resultText = "Fresh Mart\nApple 150.00\nTOTAL 450.00"
            viewModel.onPermissionChanged(granted = true, shouldShowRationale = false)
            viewModel.onCaptureStarted("/tmp/receipt-5.jpg")
            viewModel.onPhotoCaptured("/tmp/receipt-5.jpg")
            advanceUntilIdle()
            viewModel.prepareContinue()

            viewModel.onScanAgain()
            advanceUntilIdle()

            assertEquals(listOf("/tmp/receipt-5.jpg"), fakeImageStore.deletedPaths)
            assertNull(fakeHolder.current)
            val state = viewModel.uiState.value
            assertTrue(state.hasCameraPermission)
            assertFalse(state.shouldShowPermissionRationale)
            assertNull(state.capturedImagePath)
            assertEquals("", state.recognizedText)
            assertNull(state.parsedReceipt)
            assertNull(state.error)
            assertFalse(state.isCapturing)
            assertFalse(state.isRecognizing)
        }

    @Test
    fun `onDiscard deletes captured file clears parsed state and holder and retains permission`() =
        runTest(testDispatcher) {
            fakeRecognizer.resultText = "Fresh Mart\nTOTAL 100.00"
            viewModel.onPermissionChanged(granted = true, shouldShowRationale = false)
            viewModel.onCaptureStarted("/tmp/receipt-6.jpg")
            viewModel.onPhotoCaptured("/tmp/receipt-6.jpg")
            advanceUntilIdle()
            viewModel.prepareContinue()

            viewModel.onDiscard()
            advanceUntilIdle()

            assertEquals(listOf("/tmp/receipt-6.jpg"), fakeImageStore.deletedPaths)
            assertNull(fakeHolder.current)
            val state = viewModel.uiState.value
            assertTrue(state.hasCameraPermission)
            assertNull(state.capturedImagePath)
            assertEquals("", state.recognizedText)
            assertNull(state.parsedReceipt)
            assertNull(state.error)
        }

    @Test
    fun `draft edits update fields and recalculate totals`() =
        runTest(testDispatcher) {
            fakeRecognizer.resultText = "Coffee House\nEspresso 120.00\nTOTAL 120.00"
            viewModel.onPhotoCaptured("/tmp/receipt-7.jpg")
            advanceUntilIdle()

            assertEquals("Coffee House", viewModel.uiState.value.parsedReceipt?.merchant)
            assertEquals(12000L, viewModel.uiState.value.parsedReceipt?.totalAmountMinor)
            assertEquals(1, viewModel.uiState.value.parsedReceipt?.items?.size)
            assertNull(viewModel.uiState.value.error)

            viewModel.onMerchantChange("Coffee House Edited")
            assertEquals("Coffee House Edited", viewModel.uiState.value.parsedReceipt?.merchant)

            viewModel.onItemLineTotalChange(0, "150.00")
            assertEquals(
                15000L,
                viewModel.uiState.value.parsedReceipt?.items?.firstOrNull()?.lineTotalMinor,
            )
            assertEquals(15000L, viewModel.uiState.value.parsedReceipt?.subtotalAmountMinor)
            assertEquals(15000L, viewModel.uiState.value.parsedReceipt?.totalAmountMinor)

            viewModel.onGrandTotalChange("140.00")
            assertEquals(14000L, viewModel.uiState.value.parsedReceipt?.totalAmountMinor)

            viewModel.onItemLineTotalChange(0, "160.00")
            assertEquals(16000L, viewModel.uiState.value.parsedReceipt?.subtotalAmountMinor)
            assertEquals(14000L, viewModel.uiState.value.parsedReceipt?.totalAmountMinor)
        }

    @Test
    fun `manual subtotal sticks after item edit and resets on fresh ocr parse`() =
        runTest(testDispatcher) {
            fakeRecognizer.resultText = "Coffee House\nEspresso 120.00\nTOTAL 120.00"
            viewModel.onPhotoCaptured("/tmp/receipt-subtotal-1.jpg")
            advanceUntilIdle()

            viewModel.onSubtotalChange("250.00")
            assertEquals(25000L, viewModel.uiState.value.parsedReceipt?.subtotalAmountMinor)
            assertEquals(25000L, viewModel.uiState.value.parsedReceipt?.totalAmountMinor)
            assertTrue(
                viewModel.uiState.value.validationIssues.any {
                    it.code == ReceiptValidationCode.ITEMS_SUM_MISMATCH &&
                        it.expectedMinor == 25000L &&
                        it.actualMinor == 12000L
                },
            )

            viewModel.onItemLineTotalChange(0, "150.00")
            assertEquals(25000L, viewModel.uiState.value.parsedReceipt?.subtotalAmountMinor)
            assertEquals(25000L, viewModel.uiState.value.parsedReceipt?.totalAmountMinor)
            assertTrue(
                viewModel.uiState.value.validationIssues.any {
                    it.code == ReceiptValidationCode.ITEMS_SUM_MISMATCH &&
                        it.expectedMinor == 25000L &&
                        it.actualMinor == 15000L
                },
            )

            fakeRecognizer.resultText = "Tea Shop\nTea 80.00\nTOTAL 80.00"
            viewModel.onPhotoCaptured("/tmp/receipt-subtotal-2.jpg")
            advanceUntilIdle()

            viewModel.onItemLineTotalChange(0, "90.00")
            assertEquals(9000L, viewModel.uiState.value.parsedReceipt?.subtotalAmountMinor)
            assertEquals(9000L, viewModel.uiState.value.parsedReceipt?.totalAmountMinor)
        }

    @Test
    fun `prepareContinue stores edited draft with original raw OCR text in holder`() =
        runTest(testDispatcher) {
            fakeRecognizer.resultText = "Old Name\nTOTAL 100.00"
            viewModel.onPhotoCaptured("/tmp/receipt-8.jpg")
            advanceUntilIdle()

            viewModel.onMerchantChange("Edited Cafe")
            val prepared = viewModel.prepareContinue()

            assertNotNull(prepared)
            assertEquals("Edited Cafe", prepared?.merchant)
            assertEquals(10000L, prepared?.totalAmountMinor)
            assertEquals("Old Name\nTOTAL 100.00", prepared?.rawOcrText)
            assertEquals(prepared, fakeHolder.current)
        }

    @Test
    fun `add and remove item and tax line update draft and recalculate`() =
        runTest(testDispatcher) {
            fakeRecognizer.resultText = "Coffee House\nEspresso 120.00\nTOTAL 120.00"
            viewModel.onPhotoCaptured("/tmp/receipt-9.jpg")
            advanceUntilIdle()

            viewModel.onAddItem()
            var draft = viewModel.uiState.value.parsedReceipt
            assertEquals(2, draft?.items?.size)
            assertEquals("", draft?.items?.get(1)?.description)
            assertEquals(1000L, draft?.items?.get(1)?.quantityMilli)
            assertEquals(12000L, draft?.subtotalAmountMinor)

            viewModel.onItemDescriptionChange(1, "Croissant")
            viewModel.onItemLineTotalChange(1, "80.00")
            draft = viewModel.uiState.value.parsedReceipt
            assertEquals(20000L, draft?.subtotalAmountMinor)
            assertEquals(20000L, draft?.totalAmountMinor)

            viewModel.onRemoveItem(0)
            draft = viewModel.uiState.value.parsedReceipt
            assertEquals(1, draft?.items?.size)
            assertEquals("Croissant", draft?.items?.single()?.description)
            assertEquals(8000L, draft?.totalAmountMinor)

            viewModel.onAddTaxLine()
            draft = viewModel.uiState.value.parsedReceipt
            assertEquals(1, draft?.taxLines?.size)
            assertEquals(0L, draft?.taxAmountMinor)

            viewModel.onTaxNameChange(0, "CGST")
            viewModel.onTaxRateChange(0, "2.5")
            viewModel.onTaxAmountChange(0, "10.00")
            draft = viewModel.uiState.value.parsedReceipt
            assertEquals("CGST", draft?.taxLines?.single()?.name)
            assertEquals(250, draft?.taxLines?.single()?.rateBasisPoints)
            assertEquals(1000L, draft?.taxAmountMinor)
            assertEquals(9000L, draft?.totalAmountMinor)

            viewModel.onRemoveTaxLine(0)
            draft = viewModel.uiState.value.parsedReceipt
            assertEquals(0, draft?.taxLines?.size)
            assertNull(draft?.taxAmountMinor)
            assertEquals(8000L, draft?.totalAmountMinor)
        }

    @Test
    fun `validation issues are exposed after a mismatching edit and never block continue`() =
        runTest(testDispatcher) {
            fakeRecognizer.resultText = "Coffee House\nEspresso 120.00\nTOTAL 120.00"
            viewModel.onPhotoCaptured("/tmp/receipt-10.jpg")
            advanceUntilIdle()

            viewModel.onItemQuantityChange(0, "2")
            viewModel.onItemUnitPriceChange(0, "200.00")
            assertTrue(viewModel.uiState.value.validationIssues.isNotEmpty())

            val prepared = viewModel.prepareContinue()
            assertNotNull(prepared)
            assertEquals(20000L, prepared?.items?.firstOrNull()?.unitPriceMinor)
        }

    @Test
    fun `onFlashToggle flips flash state`() = runTest(testDispatcher) {
        assertFalse(viewModel.uiState.value.isFlashOn)

        viewModel.onFlashToggle()
        assertTrue(viewModel.uiState.value.isFlashOn)

        viewModel.onFlashToggle()
        assertFalse(viewModel.uiState.value.isFlashOn)
    }

    @Test
    fun `isTorchOn is true only when flash on with permission and active preview`() {
        assertFalse(ReceiptScanUiState().isTorchOn)

        val previewReady = ReceiptScanUiState(
            hasCameraPermission = true,
            isFlashOn = true,
            capturedImagePath = null,
            error = null,
        )
        assertTrue(previewReady.isTorchOn)
        assertFalse(previewReady.copy(isFlashOn = false).isTorchOn)
        assertFalse(previewReady.copy(capturedImagePath = "/tmp/receipt.jpg").isTorchOn)
        assertFalse(previewReady.copy(error = ReceiptScanError.CAPTURE_FAILED).isTorchOn)
        assertFalse(previewReady.copy(hasCameraPermission = false).isTorchOn)
    }

    @Test
    fun `isTorchOn updates across ViewModel capture error and scan again transitions`() =
        runTest(testDispatcher) {
            assertFalse(viewModel.uiState.value.isTorchOn)

            viewModel.onPermissionChanged(granted = true, shouldShowRationale = false)
            assertFalse(viewModel.uiState.value.isTorchOn)

            viewModel.onFlashToggle()
            assertTrue(viewModel.uiState.value.isFlashOn)
            assertTrue(viewModel.uiState.value.isTorchOn)

            viewModel.onCaptureStarted("/tmp/receipt-torch.jpg")
            assertTrue(viewModel.uiState.value.isFlashOn)
            assertFalse(viewModel.uiState.value.isTorchOn)

            viewModel.onScanAgain()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.isFlashOn)
            assertTrue(viewModel.uiState.value.isTorchOn)

            viewModel.onCaptureFailed()
            assertTrue(viewModel.uiState.value.isFlashOn)
            assertFalse(viewModel.uiState.value.isTorchOn)

            viewModel.onScanAgain()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.isTorchOn)

            viewModel.onPermissionChanged(granted = false, shouldShowRationale = false)
            assertFalse(viewModel.uiState.value.isTorchOn)
        }

    @Test
    fun `requested denied with no rationale marks permanently denied and grant clears it`() =
        runTest(testDispatcher) {
            viewModel.onPermissionChanged(granted = false, shouldShowRationale = false)
            assertFalse(viewModel.uiState.value.isPermanentlyDenied)

            viewModel.onPermissionRequested()
            viewModel.onPermissionChanged(granted = false, shouldShowRationale = false)
            assertTrue(viewModel.uiState.value.isPermanentlyDenied)

            viewModel.onPermissionChanged(granted = true, shouldShowRationale = false)
            assertFalse(viewModel.uiState.value.isPermanentlyDenied)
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

    @Test
    fun `geometry ocr lines reconstruct raw text and parse split columns`() =
        runTest(testDispatcher) {
            fakeRecognizer.resultLines = listOf(
                OcrLine("Donebiryani Mane", left = 40, top = 20, right = 340, bottom = 70),
                OcrLine("CGST@2.5 2.5%", left = 40, top = 120, right = 220, bottom = 140),
                OcrLine("5.13", left = 420, top = 121, right = 500, bottom = 141),
                OcrLine("Grand Totai", left = 40, top = 160, right = 200, bottom = 180),
                OcrLine("215.00", left = 410, top = 161, right = 500, bottom = 181),
            )

            viewModel.onPhotoCaptured("/tmp/receipt-geo.jpg")
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(
                "Donebiryani Mane\nCGST@2.5 2.5% 5.13\nGrand Totai 215.00",
                state.recognizedText,
            )
            assertEquals("Donebiryani Mane", state.parsedReceipt?.merchant)
            assertEquals(513L, state.parsedReceipt?.taxAmountMinor)
            assertEquals(21500L, state.parsedReceipt?.totalAmountMinor)
            assertNull(state.error)
        }

    @Test
    fun `onImagePicked copies uri recognizes lines and sets parsed receipt and path`() =
        runTest(testDispatcher) {
            val gate = CompletableDeferred<Unit>()
            fakeRecognizer.gate = gate
            fakeImageStore.copiedPath = "/tmp/uploaded-1.jpg"
            fakeRecognizer.resultText = "Blue Tokai\nLatte 180.00\nTOTAL 180.00"
            viewModel.onPermissionChanged(granted = true, shouldShowRationale = false)
            viewModel.onFlashToggle()
            assertTrue(viewModel.uiState.value.isTorchOn)

            viewModel.onImagePicked("content://media/external/images/42")
            testScheduler.runCurrent()

            assertTrue(viewModel.uiState.value.isRecognizing)
            assertEquals("/tmp/uploaded-1.jpg", viewModel.uiState.value.capturedImagePath)
            assertFalse(viewModel.uiState.value.isTorchOn)

            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(
                listOf("content://media/external/images/42"),
                fakeImageStore.copiedUris,
            )
            assertEquals(listOf("/tmp/uploaded-1.jpg"), fakeRecognizer.recognizedPaths)
            val state = viewModel.uiState.value
            assertFalse(state.isRecognizing)
            assertNull(state.error)
            assertEquals("/tmp/uploaded-1.jpg", state.capturedImagePath)
            assertEquals("Blue Tokai\nLatte 180.00\nTOTAL 180.00", state.recognizedText)
            assertEquals("Blue Tokai", state.parsedReceipt?.merchant)
            assertEquals(18000L, state.parsedReceipt?.totalAmountMinor)
        }

    @Test
    fun `onImagePicked with blank ocr lines sets no text found error and keeps path for cleanup`() =
        runTest(testDispatcher) {
            fakeImageStore.copiedPath = "/tmp/uploaded-blank.jpg"
            fakeRecognizer.resultText = "   \n  "

            viewModel.onImagePicked("content://media/external/images/43")
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(ReceiptScanError.NO_TEXT_FOUND, state.error)
            assertEquals("", state.recognizedText)
            assertNull(state.parsedReceipt)
            assertFalse(state.isRecognizing)
            assertEquals("/tmp/uploaded-blank.jpg", state.capturedImagePath)
        }

    @Test
    fun `onImagePicked sets recognition failed error when importUri or recognizer throws`() =
        runTest(testDispatcher) {
            fakeImageStore.shouldThrowOnCopyUri = true

            viewModel.onImagePicked("content://media/external/images/bad")
            advanceUntilIdle()

            assertEquals(ReceiptScanError.RECOGNITION_FAILED, viewModel.uiState.value.error)
            assertFalse(viewModel.uiState.value.isRecognizing)
            assertNull(viewModel.uiState.value.capturedImagePath)

            fakeImageStore.shouldThrowOnCopyUri = false
            fakeImageStore.copiedPath = "/tmp/uploaded-fail.jpg"
            fakeRecognizer.shouldThrow = true

            viewModel.onImagePicked("content://media/external/images/44")
            advanceUntilIdle()

            assertEquals(ReceiptScanError.RECOGNITION_FAILED, viewModel.uiState.value.error)
            assertFalse(viewModel.uiState.value.isRecognizing)
            assertEquals("/tmp/uploaded-fail.jpg", viewModel.uiState.value.capturedImagePath)
        }

    @Test
    fun `onDiscard and onScanAgain after upload delete copied temp file`() =
        runTest(testDispatcher) {
            fakeImageStore.copiedPath = "/tmp/uploaded-discard.jpg"
            fakeRecognizer.resultText = "Fresh Mart\nTOTAL 100.00"

            viewModel.onImagePicked("content://media/external/images/45")
            advanceUntilIdle()
            viewModel.prepareContinue()

            viewModel.onDiscard()
            advanceUntilIdle()

            assertEquals(listOf("/tmp/uploaded-discard.jpg"), fakeImageStore.deletedPaths)
            assertNull(fakeHolder.current)
            assertNull(viewModel.uiState.value.capturedImagePath)
            assertEquals("", viewModel.uiState.value.recognizedText)
            assertNull(viewModel.uiState.value.parsedReceipt)

            fakeImageStore.copiedPath = "/tmp/uploaded-again.jpg"
            viewModel.onImagePicked("content://media/external/images/46")
            advanceUntilIdle()

            viewModel.onScanAgain()
            advanceUntilIdle()

            assertEquals(
                listOf("/tmp/uploaded-discard.jpg", "/tmp/uploaded-again.jpg"),
                fakeImageStore.deletedPaths,
            )
            assertNull(viewModel.uiState.value.capturedImagePath)
        }

    private class FakePendingReceiptHolder : PendingReceiptHolder {
        var current: ReceiptDetails? = null

        override fun set(receipt: ReceiptDetails?) {
            current = receipt
        }

        override fun consume(): ReceiptDetails? {
            val value = current
            current = null
            return value
        }

        override fun clear() {
            current = null
        }
    }

    private class FakeReceiptTextRecognizer : ReceiptTextRecognizer {
        var resultText: String = ""
        var resultLines: List<OcrLine>? = null
        var shouldThrow: Boolean = false
        var gate: CompletableDeferred<Unit>? = null
        val recognizedPaths = mutableListOf<String>()

        override suspend fun recognizeText(imagePath: String): List<OcrLine> {
            recognizedPaths.add(imagePath)
            gate?.await()
            if (shouldThrow) {
                throw IllegalStateException("Simulated OCR failure")
            }
            return resultLines ?: resultText.lines().map {
                OcrLine(text = it, left = 0, top = 0, right = 0, bottom = 0)
            }
        }
    }

    private class FakeReceiptImageStore : ReceiptImageStore {
        var nextPath: String = "/tmp/capture.jpg"
        var copiedPath: String = "/tmp/copied.jpg"
        var shouldThrowOnNewPath: Boolean = false
        var shouldThrowOnCopyUri: Boolean = false
        val copiedUris = mutableListOf<String>()
        val deletedPaths = mutableListOf<String>()

        override suspend fun newCapturePath(): String {
            if (shouldThrowOnNewPath) {
                throw IllegalStateException("Simulated store failure")
            }
            return nextPath
        }

        override suspend fun copyUriToCapture(uriString: String): String {
            copiedUris.add(uriString)
            if (shouldThrowOnCopyUri) {
                throw IllegalStateException("Simulated copy failure")
            }
            return copiedPath
        }

        override suspend fun deleteCapture(imagePath: String) {
            deletedPaths.add(imagePath)
        }
    }
}
