package com.getdownandcode.snapspend.ui.addexpense

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.getdownandcode.snapspend.domain.model.NewExpense
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.money.MoneyFormatter
import com.getdownandcode.snapspend.domain.money.MoneyParser
import com.getdownandcode.snapspend.domain.money.resolveFractionDigits
import com.getdownandcode.snapspend.domain.repository.PendingReceiptHolder
import com.getdownandcode.snapspend.domain.usecase.AddExpenseUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class AddExpenseViewModel @Inject constructor(
    private val addExpenseUseCase: AddExpenseUseCase,
    private val pendingReceiptHolder: PendingReceiptHolder,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddExpenseUiState())
    val uiState: StateFlow<AddExpenseUiState> = _uiState.asStateFlow()

    private var pendingReceipt: ReceiptDetails? = null

    fun onAmountChange(value: String) {
        _uiState.update {
            it.copy(
                amountInput = value,
                amountError = null,
                saveFailed = false,
            )
        }
    }

    fun onMerchantChange(value: String) {
        _uiState.update {
            it.copy(
                merchantInput = value,
                isMerchantError = false,
                saveFailed = false,
            )
        }
    }

    fun onNoteChange(value: String) {
        _uiState.update {
            it.copy(
                noteInput = value,
                saveFailed = false,
            )
        }
    }

    fun onCurrencyChange(code: String) {
        if (_uiState.value.isSaving) return
        val normalized = code.trim().uppercase(Locale.ROOT)
        if (resolveFractionDigits(normalized) == null) return
        _uiState.update {
            it.copy(
                currencyCode = normalized,
                amountError = null,
                saveFailed = false,
            )
        }
    }

    fun consumePendingReceipt() {
        val receipt = pendingReceiptHolder.consume() ?: return
        if (_uiState.value.isSaving) return
        pendingReceipt = receipt

        val trimmedMerchant = receipt.merchant?.trim().orEmpty()
        val normalizedCurrency = receipt.currencyCode
            .trim()
            .uppercase(Locale.ROOT)
            .takeIf { resolveFractionDigits(it) != null }

        _uiState.update { state ->
            if (state.isSaving) return@update state

            val nextMerchant = if (state.merchantInput.isBlank() && trimmedMerchant.isNotEmpty()) {
                trimmedMerchant
            } else {
                state.merchantInput
            }
            val prefillAmountMinor = receipt.totalAmountMinor?.takeIf {
                it > 0L && state.amountInput.isBlank()
            }
            val effectiveCurrency = normalizedCurrency ?: state.currencyCode
            val nextAmount = if (prefillAmountMinor != null) {
                MoneyFormatter.formatAmount(prefillAmountMinor, effectiveCurrency)
            } else {
                state.amountInput
            }
            val nextCurrency = if (prefillAmountMinor != null) {
                effectiveCurrency
            } else {
                state.currencyCode
            }
            val nextDate = state.expenseDate ?: receipt.occurredAt

            state.copy(
                amountInput = nextAmount,
                merchantInput = nextMerchant,
                currencyCode = nextCurrency,
                expenseDate = nextDate,
            )
        }
    }

    fun onSaveClick() {
        val currentState = _uiState.value
        if (currentState.isSaving) return

        val parsedMinor = if (currentState.amountInput.isBlank()) {
            null
        } else {
            MoneyParser.parseToMinorUnits(
                raw = currentState.amountInput,
                currencyCode = currentState.currencyCode,
            )
        }

        val amountError = when {
            currentState.amountInput.isBlank() -> AmountValidationError.BLANK
            parsedMinor == null || parsedMinor <= 0L -> AmountValidationError.INVALID
            else -> null
        }
        val isMerchantError = currentState.merchantInput.isBlank()

        if (amountError != null || isMerchantError) {
            _uiState.update {
                it.copy(
                    amountError = amountError,
                    isMerchantError = isMerchantError,
                    saveFailed = false,
                )
            }
            return
        }

        val validAmountMinor = parsedMinor ?: return
        val newExpense = NewExpense(
            amountMinor = validAmountMinor,
            currencyCode = currentState.currencyCode,
            merchant = currentState.merchantInput.trim(),
            note = currentState.noteInput.trim().takeIf { it.isNotEmpty() },
            occurredAt = pendingReceipt?.occurredAt ?: currentState.expenseDate ?: Instant.now(),
            receipt = pendingReceipt,
        )

        _uiState.update {
            it.copy(
                amountError = null,
                isMerchantError = false,
                saveFailed = false,
                isSaving = true,
            )
        }

        viewModelScope.launch {
            try {
                addExpenseUseCase(newExpense)
                pendingReceipt = null
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        navigateBack = true,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveFailed = true,
                    )
                }
            }
        }
    }

    fun onNavigationHandled() {
        _uiState.update { it.copy(navigateBack = false) }
    }
}
