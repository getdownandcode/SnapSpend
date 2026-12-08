package com.getdownandcode.snapspend.domain.usecase

import com.getdownandcode.snapspend.domain.model.ParsedReceipt
import com.getdownandcode.snapspend.domain.receipt.ReceiptParser
import javax.inject.Inject

class ParseReceiptTextUseCase @Inject constructor() {
    operator fun invoke(
        rawText: String,
        currencyCode: String = DEFAULT_CURRENCY_CODE,
    ): ParsedReceipt = ReceiptParser.parse(
        rawText = rawText,
        currencyCode = currencyCode,
    )

    private companion object {
        const val DEFAULT_CURRENCY_CODE = "INR"
    }
}
