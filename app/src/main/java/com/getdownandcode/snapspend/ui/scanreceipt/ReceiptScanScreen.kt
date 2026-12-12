package com.getdownandcode.snapspend.ui.scanreceipt

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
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
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import com.getdownandcode.snapspend.domain.money.MoneyFormatter
import com.getdownandcode.snapspend.domain.model.formatQuantityMilli
import com.getdownandcode.snapspend.domain.model.formatRateBasisPoints
import com.getdownandcode.snapspend.domain.receipt.ReceiptValidationCode
import com.getdownandcode.snapspend.domain.receipt.ReceiptValidationIssue
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.getdownandcode.snapspend.ui.components.SnapSpendTestTags
import com.getdownandcode.snapspend.ui.theme.SnapSpendTheme
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun ReceiptScanRoute(
    onNavigateBack: () -> Unit,
    onUseText: () -> Unit,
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
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .build()
    }

    var currentCamera by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(currentCamera, uiState.isTorchOn) {
        imageCapture.flashMode = if (uiState.isTorchOn) {
            ImageCapture.FLASH_MODE_ON
        } else {
            ImageCapture.FLASH_MODE_OFF
        }
        try {
            currentCamera?.cameraControl?.enableTorch(uiState.isTorchOn)
        } catch (_: Exception) {
            // Devices/emulators without a flash unit: torch is best-effort.
        }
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

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            viewModel.onImagePicked(uri.toString())
        }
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
            return@DisposableEffect onDispose {
                currentCamera = null
            }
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
                    val camera = provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture,
                    )
                    if (!disposed) {
                        currentCamera = camera
                    }
                } catch (_: Exception) {
                    if (!disposed) {
                        currentCamera = null
                        viewModel.onCameraBindingFailed()
                    }
                }
            },
            mainExecutor,
        )

        onDispose {
            // CameraX unbinds automatically when the back-stack lifecycle is destroyed.
            disposed = true
            try {
                currentCamera?.cameraControl?.enableTorch(false)
            } catch (_: Exception) {
                // Devices/emulators without a flash unit: torch is best-effort.
            }
            currentCamera = null
        }
    }

    val receiptImage = remember(uiState.capturedImagePath) {
        uiState.capturedImagePath?.let { decodeSampledBitmap(it) }
    }

    ReceiptScanScreen(
        uiState = uiState,
        onBackClick = onNavigateBack,
        onRequestPermissionClick = {
            if (uiState.isPermanentlyDenied) {
                val settingsIntent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                ).apply {
                    if (activity == null) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(settingsIntent)
            } else {
                viewModel.onPermissionRequested()
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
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
        onFlashToggle = viewModel::onFlashToggle,
        onUploadClick = {
            if (!uiState.isCapturing && !uiState.isRecognizing) {
                pickImageLauncher.launch("image/*")
            }
        },
        draftCallbacks = ReceiptDraftCallbacks(
            onMerchantChange = viewModel::onMerchantChange,
            onMerchantAddressChange = viewModel::onMerchantAddressChange,
            onMerchantPhoneChange = viewModel::onMerchantPhoneChange,
            onMerchantTaxIdChange = viewModel::onMerchantTaxIdChange,
            onTransactionIdChange = viewModel::onTransactionIdChange,
            onOrderNumberChange = viewModel::onOrderNumberChange,
            onReceiptNumberChange = viewModel::onReceiptNumberChange,
            onTableNumberChange = viewModel::onTableNumberChange,
            onCashierChange = viewModel::onCashierChange,
            onPaymentMethodChange = viewModel::onPaymentMethodChange,
            onCardLast4Change = viewModel::onCardLast4Change,
            onDateChange = viewModel::onDateChange,
            onTimeChange = viewModel::onTimeChange,
            onSubtotalChange = viewModel::onSubtotalChange,
            onDiscountChange = viewModel::onDiscountChange,
            onServiceChargeChange = viewModel::onServiceChargeChange,
            onTipChange = viewModel::onTipChange,
            onRoundOffChange = viewModel::onRoundOffChange,
            onGrandTotalChange = viewModel::onGrandTotalChange,
            onAmountTenderedChange = viewModel::onAmountTenderedChange,
            onChangeGivenChange = viewModel::onChangeGivenChange,
            onItemDescriptionChange = viewModel::onItemDescriptionChange,
            onItemQuantityChange = viewModel::onItemQuantityChange,
            onItemUnitPriceChange = viewModel::onItemUnitPriceChange,
            onItemLineTotalChange = viewModel::onItemLineTotalChange,
            onItemDiscountChange = viewModel::onItemDiscountChange,
            onAddItem = viewModel::onAddItem,
            onRemoveItem = viewModel::onRemoveItem,
            onTaxNameChange = viewModel::onTaxNameChange,
            onTaxRateChange = viewModel::onTaxRateChange,
            onTaxAmountChange = viewModel::onTaxAmountChange,
            onAddTaxLine = viewModel::onAddTaxLine,
            onRemoveTaxLine = viewModel::onRemoveTaxLine,
        ),
        receiptImage = receiptImage,
        onContinueClick = {
            viewModel.prepareContinue()
            onUseText()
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
    onFlashToggle: () -> Unit,
    onUploadClick: () -> Unit,
    draftCallbacks: ReceiptDraftCallbacks = ReceiptDraftCallbacks.Empty,
    receiptImage: ImageBitmap? = null,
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
                    Button(
                        onClick = onScanAgainClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(SnapSpendTestTags.SCAN_AGAIN_BUTTON),
                    ) {
                        Text(text = stringResource(R.string.scan_again_button))
                    }
                    OutlinedButton(
                        onClick = onUploadClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(SnapSpendTestTags.UPLOAD_IMAGE_BUTTON),
                    ) {
                        Text(text = stringResource(R.string.upload_image_button))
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
                val parsed = uiState.parsedReceipt
                var showImageDialog by remember { mutableStateOf(false) }
                var showScannedText by rememberSaveable { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (receiptImage != null) {
                        Image(
                            bitmap = receiptImage,
                            contentDescription = stringResource(R.string.receipt_image_cd),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showImageDialog = true },
                            contentScale = ContentScale.Crop,
                        )
                    }
                    if (parsed != null) {
                        val currencyCode = parsed.currencyCode
                        val merchantLowConf = (parsed.confidence["merchant"] ?: 1f) < 0.7f
                        val totalLowConf = (parsed.confidence["total"] ?: 1f) < 0.7f
                        val dateLowConf = (parsed.confidence["date"] ?: 1f) < 0.7f
                        val dateText = remember(parsed.occurredAt) {
                            parsed.occurredAt?.atZone(ZoneId.systemDefault())?.toLocalDate()?.toString() ?: ""
                        }
                        val timeText = remember(parsed.occurredAt) {
                            parsed.occurredAt?.atZone(ZoneId.systemDefault())?.toLocalTime()
                                ?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: ""
                        }

                        DraftSectionCard(title = stringResource(R.string.merchant_label)) {
                            DraftTextField(
                                label = stringResource(R.string.merchant_label),
                                value = parsed.merchant.orEmpty(),
                                onValueChange = draftCallbacks.onMerchantChange,
                                modifier = Modifier.fillMaxWidth(),
                                isError = merchantLowConf,
                                supportingText = if (merchantLowConf) {
                                    stringResource(R.string.low_confidence_text)
                                } else {
                                    null
                                },
                            )
                            DraftTextField(
                                label = stringResource(R.string.merchant_address_label),
                                value = parsed.merchantAddress.orEmpty(),
                                onValueChange = draftCallbacks.onMerchantAddressChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DraftTextField(
                                label = stringResource(R.string.merchant_phone_label),
                                value = parsed.merchantPhone.orEmpty(),
                                onValueChange = draftCallbacks.onMerchantPhoneChange,
                                modifier = Modifier.fillMaxWidth(),
                                keyboardType = KeyboardType.Phone,
                            )
                            DraftTextField(
                                label = stringResource(R.string.merchant_tax_id_label),
                                value = parsed.merchantTaxId.orEmpty(),
                                onValueChange = draftCallbacks.onMerchantTaxIdChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        DraftSectionCard(title = stringResource(R.string.details_title)) {
                            DraftTextField(
                                label = stringResource(R.string.transaction_id_label),
                                value = parsed.transactionId.orEmpty(),
                                onValueChange = draftCallbacks.onTransactionIdChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DraftTextField(
                                label = stringResource(R.string.order_number_label),
                                value = parsed.orderNumber.orEmpty(),
                                onValueChange = draftCallbacks.onOrderNumberChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DraftTextField(
                                label = stringResource(R.string.receipt_number_label),
                                value = parsed.receiptNumber.orEmpty(),
                                onValueChange = draftCallbacks.onReceiptNumberChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DraftTextField(
                                label = stringResource(R.string.table_number_label),
                                value = parsed.tableNumber.orEmpty(),
                                onValueChange = draftCallbacks.onTableNumberChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DraftTextField(
                                label = stringResource(R.string.cashier_label),
                                value = parsed.cashier.orEmpty(),
                                onValueChange = draftCallbacks.onCashierChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DraftLocalTextField(
                                    label = stringResource(R.string.date_label),
                                    initialValue = dateText,
                                    valueKey = parsed.occurredAt,
                                    onValueChange = draftCallbacks.onDateChange,
                                    modifier = Modifier.weight(1f),
                                    isError = dateLowConf,
                                    supportingText = if (dateLowConf) {
                                        stringResource(R.string.low_confidence_text)
                                    } else {
                                        null
                                    },
                                )
                                DraftLocalTextField(
                                    label = stringResource(R.string.time_label),
                                    initialValue = timeText,
                                    valueKey = parsed.occurredAt,
                                    onValueChange = draftCallbacks.onTimeChange,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    if (parsed != null) {
                        val currencyCode = parsed.currencyCode
                        val totalLowConf = (parsed.confidence["total"] ?: 1f) < 0.7f

                        DraftSectionCard(title = stringResource(R.string.items_title)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(SnapSpendTestTags.RECEIPT_ITEMS_LIST),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                parsed.items.forEachIndexed { index, item ->
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        DraftTextField(
                                            label = stringResource(R.string.item_description_label),
                                            value = item.description,
                                            onValueChange = {
                                                draftCallbacks.onItemDescriptionChange(index, it)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            DraftQuantityField(
                                                label = stringResource(R.string.quantity_label),
                                                quantityMilli = item.quantityMilli,
                                                onTextChange = {
                                                    draftCallbacks.onItemQuantityChange(index, it)
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                            DraftMoneyField(
                                                label = stringResource(R.string.unit_price_label),
                                                minor = item.unitPriceMinor,
                                                currencyCode = currencyCode,
                                                onTextChange = {
                                                    draftCallbacks.onItemUnitPriceChange(index, it)
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                            DraftMoneyField(
                                                label = stringResource(R.string.item_discount_label),
                                                minor = item.discountMinor,
                                                currencyCode = currencyCode,
                                                onTextChange = {
                                                    draftCallbacks.onItemDiscountChange(index, it)
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            DraftMoneyField(
                                                label = stringResource(R.string.line_total_label),
                                                minor = item.lineTotalMinor,
                                                currencyCode = currencyCode,
                                                onTextChange = {
                                                    draftCallbacks.onItemLineTotalChange(index, it)
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                            TextButton(onClick = { draftCallbacks.onRemoveItem(index) }) {
                                                Text(
                                                    text = stringResource(R.string.remove_item_button),
                                                    color = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                        }
                                    }
                                    if (index < parsed.items.lastIndex) {
                                        HorizontalDivider()
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = draftCallbacks.onAddItem,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(text = stringResource(R.string.add_item_button))
                            }
                        }

                        DraftSectionCard(title = stringResource(R.string.summary_title)) {
                            DraftMoneyField(
                                label = stringResource(R.string.subtotal_label),
                                minor = parsed.subtotalAmountMinor,
                                currencyCode = currencyCode,
                                onTextChange = draftCallbacks.onSubtotalChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DraftMoneyField(
                                label = stringResource(R.string.discount_label),
                                minor = parsed.discountAmountMinor?.let { -it },
                                currencyCode = currencyCode,
                                onTextChange = draftCallbacks.onDiscountChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DraftMoneyField(
                                label = stringResource(R.string.service_charge_label),
                                minor = parsed.serviceChargeAmountMinor,
                                currencyCode = currencyCode,
                                onTextChange = draftCallbacks.onServiceChargeChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DraftMoneyField(
                                label = stringResource(R.string.tip_label),
                                minor = parsed.tipAmountMinor,
                                currencyCode = currencyCode,
                                onTextChange = draftCallbacks.onTipChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DraftMoneyField(
                                label = stringResource(R.string.round_off_label),
                                minor = parsed.roundOffMinor,
                                currencyCode = currencyCode,
                                onTextChange = draftCallbacks.onRoundOffChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DraftMoneyField(
                                label = stringResource(R.string.total_label),
                                minor = parsed.totalAmountMinor,
                                currencyCode = currencyCode,
                                onTextChange = draftCallbacks.onGrandTotalChange,
                                modifier = Modifier.fillMaxWidth(),
                                isError = totalLowConf,
                                supportingText = if (totalLowConf) {
                                    stringResource(R.string.low_confidence_text)
                                } else {
                                    null
                                },
                            )
                        }

                        if (uiState.validationIssues.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    uiState.validationIssues.forEach { issue ->
                                        Text(
                                            text = validationIssueText(issue, currencyCode),
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        }

                        DraftSectionCard(title = stringResource(R.string.tax_breakdown_title)) {
                            parsed.taxLines.forEachIndexed { index, taxLine ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    DraftTextField(
                                        label = stringResource(R.string.tax_label),
                                        value = taxLine.name,
                                        onValueChange = {
                                            draftCallbacks.onTaxNameChange(index, it)
                                        },
                                        modifier = Modifier.weight(1.2f),
                                    )
                                    DraftRateField(
                                        rateBasisPoints = taxLine.rateBasisPoints,
                                        onTextChange = { draftCallbacks.onTaxRateChange(index, it) },
                                        modifier = Modifier.weight(0.8f),
                                    )
                                    DraftMoneyField(
                                        label = stringResource(R.string.tax_label),
                                        minor = taxLine.amountMinor,
                                        currencyCode = currencyCode,
                                        onTextChange = { draftCallbacks.onTaxAmountChange(index, it) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { draftCallbacks.onRemoveTaxLine(index) }) {
                                        Text(
                                            text = stringResource(R.string.remove_item_button),
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = draftCallbacks.onAddTaxLine,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(text = stringResource(R.string.add_tax_line_button))
                            }
                        }

                        DraftSectionCard(title = stringResource(R.string.payment_title)) {
                            DraftTextField(
                                label = stringResource(R.string.payment_method_label),
                                value = parsed.paymentMethod.orEmpty(),
                                onValueChange = draftCallbacks.onPaymentMethodChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DraftTextField(
                                label = stringResource(R.string.card_last4_label),
                                value = parsed.cardLast4.orEmpty(),
                                onValueChange = draftCallbacks.onCardLast4Change,
                                modifier = Modifier.fillMaxWidth(),
                                keyboardType = KeyboardType.Number,
                            )
                            DraftMoneyField(
                                label = stringResource(R.string.amount_tendered_label),
                                minor = parsed.amountTenderedMinor,
                                currencyCode = currencyCode,
                                onTextChange = draftCallbacks.onAmountTenderedChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DraftMoneyField(
                                label = stringResource(R.string.change_given_label),
                                minor = parsed.changeGivenMinor,
                                currencyCode = currencyCode,
                                onTextChange = draftCallbacks.onChangeGivenChange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Text(
                            text = stringResource(R.string.currency_format, currencyCode),
                            style = MaterialTheme.typography.bodyMedium,
                        )

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = stringResource(R.string.raw_text_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { showScannedText = !showScannedText }) {
                                        Text(
                                            text = stringResource(
                                                if (showScannedText) {
                                                    R.string.hide_text_button
                                                } else {
                                                    R.string.show_text_button
                                                },
                                            ),
                                        )
                                    }
                                }
                                if (showScannedText) {
                                    SelectionContainer {
                                        Text(
                                            text = parsed.rawOcrText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag(SnapSpendTestTags.RECEIPT_RAW_TEXT),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Button(
                        onClick = onContinueClick,
                        enabled = parsed != null,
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
                if (showImageDialog && receiptImage != null) {
                    Dialog(onDismissRequest = { showImageDialog = false }) {
                        Image(
                            bitmap = receiptImage,
                            contentDescription = stringResource(R.string.receipt_image_cd),
                            modifier = Modifier.fillMaxWidth(),
                            contentScale = ContentScale.FillWidth,
                        )
                    }
                }
            }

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
                    if (uiState.shouldShowPermissionRationale || uiState.isPermanentlyDenied) {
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
                        Text(
                            text = stringResource(
                                if (uiState.isPermanentlyDenied) {
                                    R.string.open_app_settings_button
                                } else {
                                    R.string.grant_camera_permission_button
                                },
                            ),
                        )
                    }
                    OutlinedButton(
                        onClick = onUploadClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(SnapSpendTestTags.UPLOAD_IMAGE_BUTTON),
                    ) {
                        Text(text = stringResource(R.string.upload_image_button))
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
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 64.dp)
                            .aspectRatio(0.78f)
                            .border(
                                width = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(16.dp),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(
                                text = stringResource(R.string.scan_hint),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        Button(
                            onClick = onCaptureClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag(SnapSpendTestTags.CAPTURE_RECEIPT_BUTTON),
                        ) {
                            Text(text = stringResource(R.string.capture_receipt_button))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onFlashToggle,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag(SnapSpendTestTags.FLASH_TOGGLE_BUTTON),
                            ) {
                                Text(
                                    text = stringResource(
                                        if (uiState.isFlashOn) {
                                            R.string.flash_state_on
                                        } else {
                                            R.string.flash_state_off
                                        },
                                    ),
                                )
                            }
                            OutlinedButton(
                                onClick = onUploadClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag(SnapSpendTestTags.UPLOAD_IMAGE_BUTTON),
                            ) {
                                Text(text = stringResource(R.string.upload_image_button))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DraftSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            content()
        }
    }
}

@Composable
private fun DraftTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    isError: Boolean = false,
    supportingText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(text = label) },
        singleLine = true,
        modifier = modifier.then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        isError = isError,
        supportingText = supportingText?.let { text -> { Text(text = text) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
    )
}

@Composable
private fun DraftLocalTextField(
    label: String,
    initialValue: String,
    valueKey: Any?,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    supportingText: String? = null,
) {
    var text by remember(valueKey) { mutableStateOf(initialValue) }
    DraftTextField(
        label = label,
        value = text,
        onValueChange = { incoming ->
            text = incoming
            onValueChange(incoming)
        },
        modifier = modifier,
        isError = isError,
        supportingText = supportingText,
    )
}

@Composable
private fun DraftMoneyField(
    label: String,
    minor: Long?,
    currencyCode: String,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    isError: Boolean = false,
    supportingText: String? = null,
) {
    var text by remember(minor, currencyCode) {
        mutableStateOf(minor?.let { MoneyFormatter.formatAmount(it, currencyCode) } ?: "")
    }
    OutlinedTextField(
        value = text,
        onValueChange = { incoming ->
            text = incoming
            onTextChange(incoming)
        },
        label = { Text(text = label) },
        singleLine = true,
        modifier = modifier.then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        isError = isError,
        supportingText = supportingText?.let { supporting -> { Text(text = supporting) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

@Composable
private fun DraftQuantityField(
    label: String,
    quantityMilli: Long?,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by remember(quantityMilli) {
        mutableStateOf(quantityMilli?.let { formatQuantityMilli(it) } ?: "")
    }
    OutlinedTextField(
        value = text,
        onValueChange = { incoming ->
            text = incoming
            onTextChange(incoming)
        },
        label = { Text(text = label) },
        singleLine = true,
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

@Composable
private fun DraftRateField(
    rateBasisPoints: Int?,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by remember(rateBasisPoints) {
        mutableStateOf(rateBasisPoints?.let { formatRateBasisPoints(it) } ?: "")
    }
    OutlinedTextField(
        value = text,
        onValueChange = { incoming ->
            text = incoming
            onTextChange(incoming)
        },
        label = { Text(text = stringResource(R.string.tax_rate_label)) },
        singleLine = true,
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

@Composable
private fun validationIssueText(issue: ReceiptValidationIssue, currencyCode: String): String {
    val expectedText = stringResource(
        R.string.expense_amount_format,
        currencyCode,
        MoneyFormatter.formatAmount(issue.expectedMinor, currencyCode),
    )
    val actualText = stringResource(
        R.string.expense_amount_format,
        currencyCode,
        MoneyFormatter.formatAmount(issue.actualMinor, currencyCode),
    )
    return when (issue.code) {
        ReceiptValidationCode.ITEMS_SUM_MISMATCH -> stringResource(
            R.string.validation_items_mismatch,
            actualText,
            expectedText,
        )
        ReceiptValidationCode.TOTAL_MISMATCH -> stringResource(
            R.string.validation_total_mismatch,
            expectedText,
            actualText,
        )
        ReceiptValidationCode.ITEM_LINE_MISMATCH -> stringResource(
            R.string.validation_item_line_mismatch,
            (issue.itemIndex ?: 0) + 1,
        )
    }
}

private fun decodeSampledBitmap(path: String): ImageBitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            null
        } else {
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > 1080) {
                sampleSize *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(path, options)?.asImageBitmap()
        }
    } catch (_: Exception) {
        null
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
            onFlashToggle = {},
            onUploadClick = {},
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
        val raw = "Blue Tokai Coffee\nLatte 250.00\nTotal 250.00"
        ReceiptScanScreen(
            uiState = ReceiptScanUiState(
                hasCameraPermission = true,
                capturedImagePath = "/tmp/receipt.jpg",
                recognizedText = raw,
                parsedReceipt = ReceiptDetails(
                    merchant = "Blue Tokai Coffee",
                    totalAmountMinor = 25000L,
                    subtotalAmountMinor = null,
                    taxAmountMinor = null,
                    tipAmountMinor = null,
                    transactionId = null,
                    receiptNumber = null,
                    paymentMethod = null,
                    occurredAt = null,
                    currencyCode = "INR",
                    items = listOf(
                        ReceiptLineItem(
                            description = "Latte",
                            lineTotalMinor = 25000L,
                        ),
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
