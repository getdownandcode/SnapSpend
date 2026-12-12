package com.getdownandcode.snapspend.domain.export

import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.formatQuantityMilli
import com.getdownandcode.snapspend.domain.model.formatRateBasisPoints
import com.getdownandcode.snapspend.domain.money.MoneyFormatter

object ReceiptCsvExporter {

    fun toCsv(expense: Expense): String {
        val receipt = expense.receipt
        val currencyCode = expense.currencyCode
        val lines = mutableListOf<String>()

        fun row(vararg columns: String) {
            lines.add(columns.joinToString(separator = ",") { escape(it) })
        }

        fun money(minor: Long?): String =
            minor?.let { MoneyFormatter.formatAmount(it, currencyCode) } ?: ""

        row("SnapSpend receipt export")
        row("Merchant", expense.merchant)
        row("Amount", money(expense.amountMinor), currencyCode)
        row("Date", expense.occurredAt.toString())
        row("Note", expense.note.orEmpty())

        if (receipt != null) {
            row("Merchant address", receipt.merchantAddress.orEmpty())
            row("Merchant phone", receipt.merchantPhone.orEmpty())
            row("Merchant tax ID", receipt.merchantTaxId.orEmpty())
            row("Transaction ID", receipt.transactionId.orEmpty())
            row("Order number", receipt.orderNumber.orEmpty())
            row("Receipt number", receipt.receiptNumber.orEmpty())
            row("Table", receipt.tableNumber.orEmpty())
            row("Cashier", receipt.cashier.orEmpty())
            row("Subtotal", money(receipt.subtotalAmountMinor), currencyCode)
            row("Discount", money(receipt.discountAmountMinor), currencyCode)
            row("Service charge", money(receipt.serviceChargeAmountMinor), currencyCode)
            row("Tax total", money(receipt.taxAmountMinor), currencyCode)
            row("Tip", money(receipt.tipAmountMinor), currencyCode)
            row("Round off", money(receipt.roundOffMinor), currencyCode)
            row("Grand total", money(receipt.totalAmountMinor), currencyCode)
            row("Payment method", receipt.paymentMethod.orEmpty())
            row("Card last 4", receipt.cardLast4.orEmpty())
            row("Amount tendered", money(receipt.amountTenderedMinor), currencyCode)
            row("Change given", money(receipt.changeGivenMinor), currencyCode)
            row("Currency", receipt.currencyCode)

            lines.add("")
            row("Items")
            row("Description", "Quantity", "Unit price", "Line total", "Discount")
            receipt.items.forEach { item ->
                row(
                    item.description,
                    item.quantityMilli?.let { formatQuantityMilli(it) } ?: "",
                    money(item.unitPriceMinor),
                    money(item.lineTotalMinor),
                    money(item.discountMinor),
                )
            }

            if (receipt.taxLines.isNotEmpty()) {
                lines.add("")
                row("Tax breakdown")
                row("Name", "Rate %", "Amount")
                receipt.taxLines.forEach { taxLine ->
                    row(
                        taxLine.name,
                        taxLine.rateBasisPoints?.let { formatRateBasisPoints(it) } ?: "",
                        money(taxLine.amountMinor),
                    )
                }
            }

            if (receipt.rawOcrText.isNotBlank()) {
                lines.add("")
                row("Scanned text", receipt.rawOcrText)
            }
        }

        return lines.joinToString(separator = "\n")
    }

    private fun escape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
}
