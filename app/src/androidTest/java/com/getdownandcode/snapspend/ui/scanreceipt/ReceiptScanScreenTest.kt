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
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme
import org.junit.Assert.assertEquals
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
    fun readyState_showsEnabledCaptureButtonAndInvokesCallback() {
        var captureClicks = 0

        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(hasCameraPermission = true),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = { captureClicks++ },
                    onRecognizedTextChange = {},
                    onContinueClick = {},
                    onScanAgainClick = {},
                    cameraPreview = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(SnapSpendTestTags.CAPTURE_RECEIPT_BUTTON)
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()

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
    fun reviewStateWithParsedValues_showsMerchantAndTotalPreview() {
        composeTestRule.setContent {
            SnapSpendTheme {
                ReceiptScanScreen(
                    uiState = ReceiptScanUiState(
                        hasCameraPermission = true,
                        capturedImagePath = "/tmp/receipt.jpg",
                        recognizedText = "Fresh Mart\nTotal 1,234.50",
                        parsedMerchant = "Fresh Mart",
                        parsedTotalAmountMinor = 123450L,
                        parsedCurrencyCode = "INR",
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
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
                        parsedMerchant = null,
                        parsedTotalAmountMinor = null,
                    ),
                    onBackClick = {},
                    onRequestPermissionClick = {},
                    onCaptureClick = {},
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
}
