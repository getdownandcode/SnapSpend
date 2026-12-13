package com.getdownandcode.snapspend.ui.addexpense

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.ExpenseCategories
import com.getdownandcode.snapspend.domain.model.NewExpense
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.money.MoneyFormatter
import com.getdownandcode.snapspend.domain.money.MoneyParser
import com.getdownandcode.snapspend.domain.money.SupportedCurrencies
import com.getdownandcode.snapspend.domain.repository.PendingReceiptHolder
import com.getdownandcode.snapspend.domain.usecase.AddExpenseUseCase
import com.getdownandcode.snapspend.domain.usecase.ObserveExpenseUseCase
import com.getdownandcode.snapspend.domain.usecase.UpdateExpenseUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class AddExpenseViewModel @Inject constructor(
    private val addExpenseUseCase: AddExpenseUseCase,
    private val observeExpenseUseCase: ObserveExpenseUseCase,
    private val updateExpenseUseCase: UpdateExpenseUseCase,
    private val pendingReceiptHolder: PendingReceiptHolder,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddExpenseUiState())
    val uiState: StateFlow<AddExpenseUiState> = _uiState.asStateFlow()

    private var pendingReceipt: ReceiptDetails? = null
    private var editingExpense: Expense? = null
    private var editLoadStarted: Boolean = false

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

    fun onCategoryChange(category: String?) {
        if (_uiState.value.isSaving) return
        _uiState.update {
            it.copy(
                selectedCategory = ExpenseCategories.normalizeOrNull(category),
                saveFailed = false,
            )
        }
    }

    fun onCurrencyChange(code: String) {
        if (_uiState.value.isSaving) return
        val normalized = SupportedCurrencies.normalizeCodeOrNull(code) ?: return
        _uiState.update {
            it.copy(
                currencyCode = normalized,
                amountError = null,
                saveFailed = false,
            )
        }
    }

    fun onEditExpenseStarted(id: Long) {
        if (editLoadStarted) return
        editLoadStarted = true
        viewModelScope.launch {
            val expense = try {
                observeExpenseUseCase(id).firstOrNull()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            } ?: return@launch

            editingExpense = expense
            prefillBlankFields(
                amountMinor = expense.amountMinor,
                currencyCode = expense.currencyCode,
                merchant = expense.merchant,
                note = expense.note,
                category = expense.category,
                occurredAt = expense.occurredAt,
                isEditMode = true,
            )
        }
    }

    fun consumePendingReceipt() {
        if (_uiState.value.isEditMode || editingExpense != null || editLoadStarted) return
        val receipt = pendingReceiptHolder.consume() ?: return
        if (_uiState.value.isSaving) return
        pendingReceipt = receipt

        prefillBlankFields(
            amountMinor = receipt.totalAmountMinor,
            currencyCode = receipt.currencyCode,
            merchant = receipt.merchant,
            note = null,
            category = null,
            occurredAt = receipt.occurredAt,
            isEditMode = false,
        )
    }

    private fun prefillBlankFields(
        amountMinor: Long?,
        currencyCode: String,
        merchant: String?,
        note: String?,
        category: String?,
        occurredAt: Instant?,
        isEditMode: Boolean,
    ) {
        val trimmedMerchant = merchant?.trim().orEmpty()
        val trimmedNote = note?.trim().orEmpty()
        val normalizedCurrency = SupportedCurrencies.normalizeCodeOrNull(currencyCode)

        _uiState.update { state ->
            if (state.isSaving || (!isEditMode && state.isEditMode)) return@update state

            val prefillAmountMinor = amountMinor?.takeIf {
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
            val nextMerchant = if (state.merchantInput.isBlank() && trimmedMerchant.isNotEmpty()) {
                trimmedMerchant
            } else {
                state.merchantInput
            }
            val nextNote = if (state.noteInput.isBlank() && trimmedNote.isNotEmpty()) {
                trimmedNote
            } else {
                state.noteInput
            }
            val nextCategory = state.selectedCategory ?: ExpenseCategories.normalizeOrNull(category)
            val nextDate = state.expenseDate ?: occurredAt

            state.copy(
                isEditMode = state.isEditMode || isEditMode,
                amountInput = nextAmount,
                merchantInput = nextMerchant,
                noteInput = nextNote,
                selectedCategory = nextCategory,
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
        val trimmedMerchant = currentState.merchantInput.trim()
        val trimmedNote = currentState.noteInput.trim().takeIf { it.isNotEmpty() }
        val currentEditing = editingExpense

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
                if (currentState.isEditMode && currentEditing != null) {
                    val updatedExpense = Expense(
                        id = currentEditing.id,
                        amountMinor = validAmountMinor,
                        currencyCode = currentState.currencyCode,
                        merchant = trimmedMerchant,
                        note = trimmedNote,
                        occurredAt = currentState.expenseDate
                            ?: currentEditing.receipt?.occurredAt
                            ?: Instant.now(),
                        receipt = currentEditing.receipt,
                        category = currentState.selectedCategory,
                    )
                    updateExpenseUseCase(updatedExpense)
                } else {
                    val newExpense = NewExpense(
                        amountMinor = validAmountMinor,
                        currencyCode = currentState.currencyCode,
                        merchant = trimmedMerchant,
                        note = trimmedNote,
                        occurredAt = pendingReceipt?.occurredAt
                            ?: currentState.expenseDate
                            ?: Instant.now(),
                        receipt = pendingReceipt,
                        category = currentState.selectedCategory,
                    )
                    addExpenseUseCase(newExpense)
                    pendingReceipt = null
                }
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
