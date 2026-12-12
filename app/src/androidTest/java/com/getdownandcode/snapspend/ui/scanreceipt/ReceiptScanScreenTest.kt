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
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme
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
                    onRecognizedTextChange = {},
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
                    onRecognizedTextChange = {},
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
                    onRecognizedTextChange = {},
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
                    onRecognizedTextChange = {},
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
                    onRecognizedTextChange = {},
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
                    onRecognizedTextChange = {},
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
                    onRecognizedTextChange = {},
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
    fun reviewStateWithNonBlankText_enablesContinueAndInvokesCallback() {
        var continueClicks = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = true,
                        capturedImagePath = "/tmp/receipt.jpg",
                        recognizedText = "Fresh Mart\nTotal 320.00",
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onRecognizedTextChange = {},
                    onContinueClick = { continueClicks++ },
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.RECOGNIZED_TEXT_FIELD)
            .assertIsDisplayed()
            .assertTextContains("Fresh Mart\nTotal 320.00")
        composeTestRule.onNodeWithTag(SnapSpendTestTags.USE_RECOGNIZED_TEXT_BUTTON)
            .performScrollTo()
            .assertIsEnabled()
            .performClick()

        assertEquals(1, continueClicks)
    }

    @Test
    fun reviewStateWithParsedReceipt_showsMerchantTotalAndItemsPreview() {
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
                            subtotalAmountMinor = null,
                            taxAmountMinor = null,
                            tipAmountMinor = null,
                            transactionId = null,
                            receiptNumber = null,
                            paymentMethod = null,
                            occurredAt = null,
                            currencyCode = "INR",
                            items = listOf(
                                ReceiptLineItem("Apple", null, 50000L),
                                ReceiptLineItem("Bread", null, 73450L),
                            ),
                            rawText = raw,
                        ),
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onRecognizedTextChange = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        val activity = composeTestRule.activity
        composeTestRule.onNodeWithTag(SnapSpendTestTags.RECEIPT_PARSED_PREVIEW)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(
            activity.getString(R.string.parsed_merchant_format, "Fresh Mart"),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(
            activity.getString(R.string.parsed_amount_format, "INR", "1,234.50"),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(
            activity.getString(R.string.parsed_items_format, 2),
        ).assertIsDisplayed()
    }

    @Test
    fun reviewStateWithoutParsedValues_hidesParsedPreview() {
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
                            rawText = "12345",
                        ),
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onRecognizedTextChange = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.RECEIPT_PARSED_PREVIEW)
            .assertDoesNotExist()
    }

    @Test
    fun reviewState_editingRecognizedTextInvokesChangeCallback() {
        var latestText = ""

        composeTestRule.setContent {
            SnapSpendTheme {
                var state by remember {
                    mutableStateOf(
                        ReceiptScanUiState(
                            hasCameraPermission = true,
                            capturedImagePath = "/tmp/receipt.jpg",
                            recognizedText = "",
                        ),
                    )
                }
                ReceiptScanScreen(
                    uiState = state,
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
                    onFlashToggle = {},
                    onUploadClick = {},
                    onRecognizedTextChange = { updated ->
                        latestText = updated
                        state = state.copy(recognizedText = updated)
                    },
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.RECOGNIZED_TEXT_FIELD)
            .performTextInput("Blue Tokai 250")

        assertEquals("Blue Tokai 250", latestText)
        composeTestRule.onNodeWithTag(SnapSpendTestTags.RECOGNIZED_TEXT_FIELD)
            .assertTextContains("Blue Tokai 250")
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
                    onRecognizedTextChange = {},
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
                    onRecognizedTextChange = {},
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
                    onRecognizedTextChange = {},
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
                    onRecognizedTextChange = {},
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
                    onRecognizedTextChange = {},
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
                    onRecognizedTextChange = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.RECOGNIZED_TEXT_FIELD)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.UPLOAD_IMAGE_BUTTON)
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag(SnapSpendTestTags.GRANT_CAMERA_PERMISSION_BUTTON)
            .assertDoesNotExist()
    }
}
