package com.getdownandcode.snapspend.domain.usecase

import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.money.SupportedCurrencies
import com.getdownandcode.snapspend.domain.receipt.OcrLine
import com.getdownandcode.snapspend.domain.receipt.ReceiptParser
import javax.inject.Inject

class ParseReceiptTextUseCase @Inject constructor() {
    operator fun invoke(
        rawText: String,
        currencyCode: String = SupportedCurrencies.DEFAULT_CURRENCY_CODE,
    ): ReceiptDetails = ReceiptParser.parse(
        rawText = rawText,
        currencyCode = currencyCode,
    )

    operator fun invoke(
        lines: List<OcrLine>,
        currencyCode: String = SupportedCurrencies.DEFAULT_CURRENCY_CODE,
    ): ReceiptDetails = ReceiptParser.parseOcrLines(
        lines = lines,
        currencyCode = currencyCode,
    )
}
