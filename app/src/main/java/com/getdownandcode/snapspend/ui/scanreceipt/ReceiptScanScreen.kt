package com.getdownandcode.snapspend.ui.scanreceipt

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.getdownandcode.snapspend.R
import com.getdownandcode.snapspend.domain.money.MoneyFormatter
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun ReceiptScanRoute(
    onNavigateBack: () -> Unit,
    onUseText: (merchant: String?, totalAmountMinor: Long?, currencyCode: String, note: String) -> Unit,
    viewModel: ReceiptScanViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = remember(context) { context.findActivity() }
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val coroutineScope = rememberCoroutineScope()
    val previewView = remember(context) { PreviewView(context) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val shouldShow = !granted &&
            activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.CAMERA,
            )
        viewModel.onPermissionChanged(
            granted = granted,
            shouldShowRationale = shouldShow,
        )
    }

    DisposableEffect(lifecycleOwner, context, activity) {
        fun syncPermission() {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED
            val shouldShow = !granted &&
                activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.CAMERA,
                )
            viewModel.onPermissionChanged(
                granted = granted,
                shouldShowRationale = shouldShow,
            )
        }

        syncPermission()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                syncPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(lifecycleOwner, uiState.hasCameraPermission, uiState.error == null) {
        if (!uiState.hasCameraPermission || uiState.error != null) {
            return@DisposableEffect onDispose {}
        }

        var disposed = false
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener(
            {
                if (disposed) return@addListener
                try {
                    val provider = cameraProviderFuture.get()
                    if (disposed) return@addListener
                    val preview = CameraPreview.Builder().build().apply {
                        surfaceProvider = previewView.surfaceProvider
                    }
                    provider.unbindAll()
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture,
                    )
                } catch (_: Exception) {
                    if (!disposed) {
                        viewModel.onCameraBindingFailed()
                    }
                }
            },
            mainExecutor,
        )

        onDispose {
            // CameraX unbinds automatically when the back-stack lifecycle is destroyed.
            disposed = true
        }
    }

    ReceiptScanScreen(
        uiState = uiState,
        onBackClick = onNavigateBack,
        onRequestPermissionClick = {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        },
        onCaptureClick = {
            if (!uiState.isCapturing && !uiState.isRecognizing) {
                coroutineScope.launch {
                    val path = viewModel.newCapturePath() ?: return@launch
                    viewModel.onCaptureStarted(path)
                    val outputOptions = ImageCapture.OutputFileOptions.Builder(File(path)).build()
                    imageCapture.takePicture(
                        outputOptions,
                        mainExecutor,
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(
                                outputFileResults: ImageCapture.OutputFileResults,
                            ) {
                                viewModel.onPhotoCaptured(path)
                            }

                            override fun onError(exception: ImageCaptureException) {
                                viewModel.onCaptureFailed()
                            }
                        },
                    )
                }
            }
        },
        onRecognizedTextChange = viewModel::onRecognizedTextChange,
        onContinueClick = {
            onUseText(
                uiState.parsedMerchant,
                uiState.parsedTotalAmountMinor,
                uiState.parsedCurrencyCode,
                uiState.recognizedText,
            )
        },
        onScanAgainClick = viewModel::onScanAgain,
        cameraPreview = {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize(),
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptScanScreen(
    uiState: ReceiptScanUiState,
    onBackClick: () -> Unit,
    onRequestPermissionClick: () -> Unit,
    onCaptureClick: () -> Unit,
    onRecognizedTextChange: (String) -> Unit,
    onContinueClick: () -> Unit,
    onScanAgainClick: () -> Unit,
    cameraPreview: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.scan_receipt_title)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_back_cd),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        when {
            !uiState.hasCameraPermission -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                ) {
                    Text(
                        text = stringResource(R.string.camera_permission_title),
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.camera_permission_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (uiState.shouldShowPermissionRationale) {
                        Text(
                            text = stringResource(R.string.camera_permission_rationale),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Button(
                        onClick = onRequestPermissionClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .testTag(SnapSpendTestTags.GRANT_CAMERA_PERMISSION_BUTTON),
                    ) {
                        Text(text = stringResource(R.string.grant_camera_permission_button))
                    }
                }
            }

            uiState.error != null -> {
                val messageRes = when (uiState.error) {
                    ReceiptScanError.CAPTURE_FAILED -> R.string.error_capture_failed
                    ReceiptScanError.CAMERA_UNAVAILABLE -> R.string.error_camera_unavailable
                    ReceiptScanError.NO_TEXT_FOUND -> R.string.error_no_text_found
                    ReceiptScanError.RECOGNITION_FAILED -> R.string.error_recognition_failed
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(SnapSpendTestTags.RECEIPT_SCAN_ERROR),
                    ) {
                        Text(
                            text = stringResource(messageRes),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    OutlinedButton(
                        onClick = onScanAgainClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(SnapSpendTestTags.SCAN_AGAIN_BUTTON),
                    ) {
                        Text(text = stringResource(R.string.scan_again_button))
                    }
                }
            }

            uiState.isRecognizing || uiState.isCapturing -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        cameraPreview()
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(
                                16.dp,
                                Alignment.CenterVertically,
                            ),
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = stringResource(
                                    if (uiState.isRecognizing) {
                                        R.string.recognizing_text
                                    } else {
                                        R.string.capturing_receipt
                                    },
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            uiState.capturedImagePath != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (uiState.parsedMerchant != null || uiState.parsedTotalAmountMinor != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(SnapSpendTestTags.RECEIPT_PARSED_PREVIEW),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                uiState.parsedMerchant?.let { merchant ->
                                    Text(
                                        text = stringResource(
                                            R.string.parsed_merchant_format,
                                            merchant,
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                                uiState.parsedTotalAmountMinor?.let { total ->
                                    val formattedTotal = remember(
                                        total,
                                        uiState.parsedCurrencyCode,
                                    ) {
                                        MoneyFormatter.formatAmount(
                                            minorUnits = total,
                                            currencyCode = uiState.parsedCurrencyCode,
                                        )
                                    }
                                    Text(
                                        text = stringResource(
                                            R.string.parsed_amount_format,
                                            uiState.parsedCurrencyCode,
                                            formattedTotal,
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = uiState.recognizedText,
                        onValueChange = onRecognizedTextChange,
                        label = { Text(text = stringResource(R.string.recognized_text_label)) },
                        singleLine = false,
                        minLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(SnapSpendTestTags.RECOGNIZED_TEXT_FIELD),
                    )
                    Button(
                        onClick = onContinueClick,
                        enabled = uiState.recognizedText.trim().isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(SnapSpendTestTags.USE_RECOGNIZED_TEXT_BUTTON),
                    ) {
                        Text(text = stringResource(R.string.use_recognized_text_button))
                    }
                    OutlinedButton(
                        onClick = onScanAgainClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(SnapSpendTestTags.SCAN_AGAIN_BUTTON),
                    ) {
                        Text(text = stringResource(R.string.scan_again_button))
                    }
                }
            }

            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        cameraPreview()
                    }
                    Button(
                        onClick = onCaptureClick,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(16.dp)
                            .testTag(SnapSpendTestTags.CAPTURE_RECEIPT_BUTTON),
                    ) {
                        Text(text = stringResource(R.string.capture_receipt_button))
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(showBackground = true)
@Composable
private fun ReceiptScanPermissionPreview() {
    SnapSpendTheme {
        ReceiptScanScreen(
            uiState = ReceiptScanUiState(
                hasCameraPermission = false,
                shouldShowPermissionRationale = true,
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

@Preview(showBackground = true)
@Composable
private fun ReceiptScanReviewPreview() {
    SnapSpendTheme {
        ReceiptScanScreen(
            uiState = ReceiptScanUiState(
                hasCameraPermission = true,
                capturedImagePath = "/tmp/receipt.jpg",
                recognizedText = "Blue Tokai Coffee\nLatte 250.00\nTotal 250.00",
                parsedMerchant = "Blue Tokai Coffee",
                parsedTotalAmountMinor = 25000L,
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
