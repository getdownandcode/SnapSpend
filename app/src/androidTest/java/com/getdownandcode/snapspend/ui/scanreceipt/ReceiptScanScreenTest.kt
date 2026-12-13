package com.getdownandcode.snapspend.ui.scanreceipt

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import com.getdownandcode.snapspend.domain.money.MoneyParser
import com.getdownandcode.snapspend.domain.receipt.ReceiptValidationCode
import com.getdownandcode.snapspend.domain.receipt.ReceiptValidationIssue
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceiptScanScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun permissionDeniedWithRationale_showsBodyRationaleAndInvokesGrantCallback() {
        var grantClicks = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = false,
                        shouldShowPermissionRationale = true,
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = { grantClicks++ },
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithText(activity.getString(R.string.camera_permission_title))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.camera_permission_body))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.camera_permission_rationale))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.GRANT_CAMERA_PERMISSION_BUTTON)
            .assertIsDisplayed()
            .assertTextContains(activity.getString(R.string.grant_camera_permission_button))
            .performClick()

        assertEquals(1, grantClicks)
    }

    @Test
    fun permissionDeniedWithoutRationale_hidesRationale() {
        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = false,
                        shouldShowPermissionRationale = false,
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithText(activity.getString(R.string.camera_permission_body))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.camera_permission_rationale))
            .assertDoesNotExist()
    }

    @Test
    fun permanentlyDenied_showsOpenAppSettingsButtonAndInvokesCallback() {
        var settingsClicks = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = false,
                        shouldShowPermissionRationale = false,
                        hasRequestedCameraPermission = true,
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = { settingsClicks++ },
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithText(activity.getString(R.string.camera_permission_rationale))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.GRANT_CAMERA_PERMISSION_BUTTON)
            .assertIsDisplayed()
            .assertTextContains(activity.getString(R.string.open_app_settings_button))
            .performClick()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.UPLOAD_IMAGE_BUTTON)
            .assertIsDisplayed()

        assertEquals(1, settingsClicks)
    }

    @Test
    fun readyState_showsEnabledCaptureButtonAndFlashToggleAndInvokesCallbacks() {
        var captureClicks = 0
        var flashToggles = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                var isFlashOn by remember { mutableStateOf(false) }
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = true,
                        isFlashOn = isFlashOn,
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = { captureClicks++ },
                    onFlashToggle = {
                        flashToggles++
                        isFlashOn = !isFlashOn
                    },
                    onUploadClick = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithText(activity.getString(R.string.scan_hint))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.FLASH_TOGGLE_BUTTON)
            .assertIsDisplayed()
            .assertTextContains(activity.getString(R.string.flash_state_off))
            .performClick()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.FLASH_TOGGLE_BUTTON)
            .assertTextContains(activity.getString(R.string.flash_state_on))

        composeTestRule.onNodeWithTag(SnapSpendTestTags.CAPTURE_RECEIPT_BUTTON)
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()

        assertEquals(1, flashToggles)
        assertEquals(1, captureClicks)
    }

    @Test
    fun recognizingState_showsProgressTextAndHidesCaptureButton() {
        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = true,
                        isRecognizing = true,
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithText(activity.getString(R.string.recognizing_text))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.CAPTURE_RECEIPT_BUTTON)
            .assertDoesNotExist()
    }

    @Test
    fun capturingState_showsCapturingTextAndHidesCaptureButton() {
        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = true,
                        isCapturing = true,
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithText(activity.getString(R.string.capturing_receipt))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.CAPTURE_RECEIPT_BUTTON)
            .assertDoesNotExist()
    }

    @Test
    fun reviewStateWithBlankText_disablesContinueButton() {
        var continueClicks = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = true,
                        capturedImagePath = "/tmp/receipt.jpg",
                        recognizedText = "   ",
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onContinueClick = { continueClicks++ },
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.USE_RECOGNIZED_TEXT_BUTTON)
            .performScrollTo()
            .assertIsNotEnabled()
            .performClick()

        assertEquals(0, continueClicks)
    }

    @Test
    fun reviewStateWithParsedReceipt_enablesContinueAndInvokesCallback() {
        var continueClicks = 0
        val raw = "Fresh Mart\nTotal 320.00"

        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = true,
                        capturedImagePath = "/tmp/receipt.jpg",
                        recognizedText = raw,
                        parsedReceipt = ReceiptDetails(
                            merchant = "Fresh Mart",
                            totalAmountMinor = 32000L,
                            occurredAt = null,
                            currencyCode = "INR",
                            items = emptyList(),
                            rawOcrText = raw,
                        ),
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onContinueClick = { continueClicks++ },
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Fresh Mart")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("320.00")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.USE_RECOGNIZED_TEXT_BUTTON)
            .performScrollTo()
            .assertIsEnabled()
            .performClick()

        assertEquals(1, continueClicks)
    }
    @Test
    fun reviewStateWithParsedReceipt_showsStructuredSectionsAndScannedTextToggle() {
        val raw = "Fresh Mart\nApple 500.00\nBread 734.50\nTotal 1,234.50"
        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = true,
                        capturedImagePath = "/tmp/receipt.jpg",
                        recognizedText = raw,
                        parsedReceipt = ReceiptDetails(
                            merchant = "Fresh Mart",
                            totalAmountMinor = 123450L,
                            occurredAt = null,
                            currencyCode = "INR",
                            items = listOf(
                                ReceiptLineItem(description = "Apple", lineTotalMinor = 50000L),
                                ReceiptLineItem(description = "Bread", lineTotalMinor = 73450L),
                            ),
                            rawOcrText = raw,
                        ),
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithText("Fresh Mart")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("1,234.50")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Apple")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Bread")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.RECEIPT_RAW_TEXT)
            .assertDoesNotExist()
        composeTestRule.onNodeWithText(activity.getString(R.string.show_text_button))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.RECEIPT_RAW_TEXT)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(raw).assertIsDisplayed()
    }
    @Test
    fun reviewStateWithoutParsedValues_hidesItemRowsAndConfidenceWarnings() {
        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = true,
                        capturedImagePath = "/tmp/receipt.jpg",
                        recognizedText = "12345",
                        parsedReceipt = ReceiptDetails(
                            merchant = null,
                            totalAmountMinor = null,
                            subtotalAmountMinor = null,
                            taxAmountMinor = null,
                            tipAmountMinor = null,
                            transactionId = null,
                            receiptNumber = null,
                            paymentMethod = null,
                            occurredAt = null,
                            currencyCode = "INR",
                            items = emptyList(),
                            rawOcrText = "12345",
                        ),
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithText(activity.getString(R.string.item_description_label))
            .assertDoesNotExist()
        composeTestRule.onNodeWithText(activity.getString(R.string.low_confidence_text))
            .assertDoesNotExist()
    }

    @Test
    fun reviewState_editingMerchantAndItemTotalsInvokesDraftCallbacks() {
        var merchantText = ""
        var itemTotalText = ""
        val raw = "Fresh Mart\nApple 500.00\nTotal 500.00"

        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = true,
                        capturedImagePath = "/tmp/receipt.jpg",
                        recognizedText = raw,
                        parsedReceipt = ReceiptDetails(
                            merchant = "Fresh Mart",
                            totalAmountMinor = 60000L,
                            occurredAt = null,
                            currencyCode = "INR",
                            items = listOf(
                                ReceiptLineItem(description = "Apple", lineTotalMinor = 50000L),
                            ),
                            rawOcrText = raw,
                        ),
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    draftCallbacks = ReceiptDraftCallbacks.Empty.copy(
                        onMerchantChange = { merchantText = it },
                        onItemLineTotalChange = { _, text -> itemTotalText = text },
                    ),
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Fresh Mart")
            .performScrollTo()
            .performTextReplacement("New Mart")
        assertEquals("New Mart", merchantText)

        composeTestRule.onNodeWithText("500.00")
            .performScrollTo()
            .performTextReplacement("550.00")
        assertEquals("550.00", itemTotalText)
    }
    @Test
    fun errorState_showsMappedMessagesAndInvokesScanAgainCallback() {
        var scanAgainClicks = 0
        val errorState = mutableStateOf(ReceiptScanError.NO_TEXT_FOUND)

        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = true,
                        error = errorState.value,
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onContinueClick = {},
                    onScanAgainClick = { scanAgainClicks++ },
                    cameraPreview = {},
                )
            }
        }

        val activity = composeTestRule.activity
        val expectedByError = mapOf(
            ReceiptScanError.NO_TEXT_FOUND to R.string.error_no_text_found,
            ReceiptScanError.CAPTURE_FAILED to R.string.error_capture_failed,
            ReceiptScanError.CAMERA_UNAVAILABLE to R.string.error_camera_unavailable,
            ReceiptScanError.RECOGNITION_FAILED to R.string.error_recognition_failed,
        )
        for ((error, stringRes) in expectedByError) {
            composeTestRule.runOnIdle { errorState.value = error }
            composeTestRule.onNodeWithTag(SnapSpendTestTags.RECEIPT_SCAN_ERROR)
                .assertIsDisplayed()
            composeTestRule.onNodeWithText(activity.getString(stringRes))
                .assertIsDisplayed()
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.SCAN_AGAIN_BUTTON)
            .assertIsDisplayed()
            .performClick()

        assertEquals(1, scanAgainClicks)
    }

    @Test
    fun permissionDeniedState_showsUploadButtonAndInvokesCallback() {
        var uploadClicks = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = false,
                        shouldShowPermissionRationale = false,
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = { uploadClicks++ },
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.UPLOAD_IMAGE_BUTTON)
            .assertIsDisplayed()
            .assertTextContains(activity.getString(R.string.upload_image_button))
            .performClick()

        assertEquals(1, uploadClicks)
    }

    @Test
    fun readyState_showsUploadButtonAndInvokesCallback() {
        var uploadClicks = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(hasCameraPermission = true),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = { uploadClicks++ },
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.UPLOAD_IMAGE_BUTTON)
            .assertIsDisplayed()
            .assertTextContains(activity.getString(R.string.upload_image_button))
            .performClick()

        assertEquals(1, uploadClicks)
    }

    @Test
    fun errorState_showsUploadButtonAndInvokesCallback() {
        var uploadClicks = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = false,
                        error = ReceiptScanError.NO_TEXT_FOUND,
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = { uploadClicks++ },
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.RECEIPT_SCAN_ERROR)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.UPLOAD_IMAGE_BUTTON)
            .assertIsDisplayed()
            .assertTextContains(activity.getString(R.string.upload_image_button))
            .performClick()

        assertEquals(1, uploadClicks)
    }

    @Test
    fun readyState_placesCaptureAboveEqualFlashAndUploadRow() {
        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(hasCameraPermission = true),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        val captureBounds = composeTestRule
            .onNodeWithTag(SnapSpendTestTags.CAPTURE_RECEIPT_BUTTON)
            .getUnclippedBoundsInRoot()
        val flashBounds = composeTestRule
            .onNodeWithTag(SnapSpendTestTags.FLASH_TOGGLE_BUTTON)
            .getUnclippedBoundsInRoot()
        val uploadBounds = composeTestRule
            .onNodeWithTag(SnapSpendTestTags.UPLOAD_IMAGE_BUTTON)
            .getUnclippedBoundsInRoot()

        assertTrue(
            "Expected Capture ($captureBounds) above Flash ($flashBounds)",
            captureBounds.bottom < flashBounds.top,
        )
        assertTrue(
            "Expected Capture ($captureBounds) above Upload ($uploadBounds)",
            captureBounds.bottom < uploadBounds.top,
        )
        assertTrue(
            "Expected Flash ($flashBounds) and Upload ($uploadBounds) side-by-side",
            flashBounds.right < uploadBounds.left,
        )
        assertTrue(
            "Expected Flash and Upload same row vertical alignment ($flashBounds vs $uploadBounds)",
            abs(flashBounds.top.value - uploadBounds.top.value) <= 1f,
        )
        assertTrue(
            "Expected equal widths for Flash (${flashBounds.width}) and Upload (${uploadBounds.width})",
            abs(flashBounds.width.value - uploadBounds.width.value) <= 1f,
        )
        assertTrue(
            "Expected full-width Capture (${captureBounds.width}) wider than Flash (${flashBounds.width})",
            captureBounds.width > flashBounds.width + 16.dp,
        )
        assertTrue(
            "Expected Capture height >= 52dp, got ${captureBounds.height}",
            captureBounds.height >= 51.dp,
        )
        assertTrue(
            "Expected Flash/Upload height >= 48dp, got ${flashBounds.height} / ${uploadBounds.height}",
            flashBounds.height >= 47.dp && uploadBounds.height >= 47.dp,
        )
    }

    @Test
    fun reviewStateWithoutCameraPermission_showsReviewAndHidesUploadButton() {
        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = false,
                        capturedImagePath = "/tmp/uploaded.jpg",
                        recognizedText = "Cafe\nTotal 100.00",
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.USE_RECOGNIZED_TEXT_BUTTON)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.UPLOAD_IMAGE_BUTTON)
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.GRANT_CAMERA_PERMISSION_BUTTON)
            .assertDoesNotExist()
    }

    @Test
    fun reviewState_showsValidationWarningAndAddRemoveItemCallbacks() {
        var addClicks = 0
        var removeClicks = 0
        val raw = "Fresh Mart\nApple 500.00\nTotal 900.00"

        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = true,
                        capturedImagePath = "/tmp/receipt.jpg",
                        recognizedText = raw,
                        parsedReceipt = ReceiptDetails(
                            merchant = "Fresh Mart",
                            totalAmountMinor = 90000L,
                            occurredAt = null,
                            currencyCode = "INR",
                            items = listOf(
                                ReceiptLineItem(description = "Apple", lineTotalMinor = 50000L),
                            ),
                            rawOcrText = raw,
                        ),
                        validationIssues = listOf(
                            ReceiptValidationIssue(
                                code = ReceiptValidationCode.TOTAL_MISMATCH,
                                expectedMinor = 50000L,
                                actualMinor = 90000L,
                            ),
                        ),
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    draftCallbacks = ReceiptDraftCallbacks.Empty.copy(
                        onAddItem = { addClicks++ },
                        onRemoveItem = { removeClicks++ },
                    ),
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithText(
            activity.getString(
                R.string.validation_total_mismatch,
                activity.getString(R.string.expense_amount_format, "INR", "500.00"),
                activity.getString(R.string.expense_amount_format, "INR", "900.00"),
            ),
        ).performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithText(activity.getString(R.string.add_item_button))
            .performScrollTo()
            .performClick()
        assertEquals(1, addClicks)

        composeTestRule.onNodeWithText(activity.getString(R.string.remove_item_button))
            .performScrollTo()
            .performClick()
        assertEquals(1, removeClicks)
    }

    @Test
    fun reviewState_moneyFieldKeepsLocalInputWhileFocusedAndResyncsOnBlur() {
        val raw = "Fresh Mart\nSubtotal 100.00\nTotal 120.00"
        composeTestRule.setContent {
            SnapSpendTheme {
                var parsed by remember {
                    mutableStateOf(
                        ReceiptDetails(
                            merchant = "Fresh Mart",
                            subtotalAmountMinor = 10000L,
                            totalAmountMinor = 12000L,
                            occurredAt = null,
                            currencyCode = "INR",
                            items = emptyList(),
                            rawOcrText = raw,
                        ),
                    )
                }
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = true,
                        capturedImagePath = "/tmp/receipt.jpg",
                        recognizedText = raw,
                        parsedReceipt = parsed,
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                    draftCallbacks = ReceiptDraftCallbacks.Empty.copy(
                        onSubtotalChange = { text ->
                            val minor = if (text.isBlank()) {
                                null
                            } else {
                                MoneyParser.parseToMinorUnits(text, "INR") ?: return@copy
                            }
                            parsed = parsed.copy(subtotalAmountMinor = minor)
                        },
                    ),
                )
            }
        }

        composeTestRule.onNodeWithText("100.00")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText("100.00")
            .performTextReplacement("12")
        composeTestRule.onNodeWithText("12").assertIsDisplayed()
        composeTestRule.onNodeWithText("12.00").assertDoesNotExist()

        composeTestRule.onNodeWithText("Fresh Mart")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText("12.00")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun reviewState_editingDatePreservesInProgressTimeText() {
        val raw = "Fresh Mart\nTotal 120.00"
        val zoneId = ZoneId.systemDefault()
        val initialOccurredAt = LocalDateTime.of(2026, 12, 10, 12, 22).atZone(zoneId).toInstant()
        composeTestRule.setContent {
            SnapSpendTheme {
                var parsed by remember {
                    mutableStateOf(
                        ReceiptDetails(
                            merchant = "Fresh Mart",
                            totalAmountMinor = 12000L,
                            occurredAt = initialOccurredAt,
                            currencyCode = "INR",
                            items = emptyList(),
                            rawOcrText = raw,
                        ),
                    )
                }
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = true,
                        capturedImagePath = "/tmp/receipt.jpg",
                        recognizedText = raw,
                        parsedReceipt = parsed,
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                    draftCallbacks = ReceiptDraftCallbacks.Empty.copy(
                        onDateChange = { text ->
                            val date = try {
                                LocalDate.parse(text.trim())
                            } catch (_: Exception) {
                                return@copy
                            }
                            val time = parsed.occurredAt!!.atZone(zoneId).toLocalTime()
                            parsed = parsed.copy(
                                occurredAt = LocalDateTime.of(date, time).atZone(zoneId).toInstant(),
                            )
                        },
                    ),
                )
            }
        }

        composeTestRule.onNodeWithText("12:22")
            .performScrollTo()
            .performTextReplacement("14:3")
        composeTestRule.onNodeWithText("2026-12-10")
            .performScrollTo()
            .performTextReplacement("2026-12-11")

        composeTestRule.onNodeWithText("2026-12-11")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("14:3")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
