package com.getdownandcode.snapspend.domain.export

import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.model.ReceiptLineItem
import com.getdownandcode.snapspend.domain.model.formatQuantityMilli
import com.getdownandcode.snapspend.domain.model.formatRateBasisPoints
import com.getdownandcode.snapspend.domain.money.MoneyFormatter

/**
 * Builds tidy CSV exports with plain ungrouped amounts so spreadsheets and AI chats
 * (ChatGPT, Claude, Gemini) can parse them directly. The raw OCR text is excluded;
 * it remains available on the details screen and in the PDF export.
 */
object ReceiptCsvExporter {

    private val SINGLE_RECEIPT_HEADERS = listOf(
        "date",
        "merchant",
        "category",
        "merchant_address",
        "merchant_phone",
        "merchant_tax_id",
        "amount",
        "currency",
        "subtotal",
        "discount",
        "service_charge",
        "tax",
        "tip",
        "round_off",
        "grand_total",
        "payment_method",
        "card_last4",
        "amount_tendered",
        "change_given",
        "transaction_id",
        "order_number",
        "receipt_number",
        "table_number",
        "cashier",
        "item_description",
        "item_quantity",
        "item_unit_price",
        "item_line_total",
        "item_discount",
        "tax_breakdown",
        "note",
    )

    private val BULK_HEADERS = listOf(
        "date",
        "merchant",
        "category",
        "amount",
        "currency",
        "subtotal",
        "discount",
        "service_charge",
        "tax",
        "tip",
        "round_off",
        "grand_total",
        "payment_method",
        "card_last4",
        "amount_tendered",
        "change_given",
        "transaction_id",
        "order_number",
        "receipt_number",
        "table_number",
        "cashier",
        "items_count",
        "items_summary",
        "tax_breakdown",
        "note",
    )

    /** Returns a flat CSV with one row per line item for a single [expense]. */
    fun toCsv(expense: Expense): String {
        val receipt = expense.receipt
        val currencyCode = expense.currencyCode
        val lines = mutableListOf<String>()
        val taxBreakdown = formatTaxBreakdown(receipt, currencyCode)

        val base = listOf(
            expense.occurredAt.toString(),
            expense.merchant,
            expense.category.orEmpty(),
            receipt?.merchantAddress.orEmpty(),
            receipt?.merchantPhone.orEmpty(),
            receipt?.merchantTaxId.orEmpty(),
            formatMoney(expense.amountMinor, currencyCode),
            receipt?.currencyCode ?: currencyCode,
            formatMoney(receipt?.subtotalAmountMinor, currencyCode),
            formatMoney(receipt?.discountAmountMinor, currencyCode),
            formatMoney(receipt?.serviceChargeAmountMinor, currencyCode),
            formatMoney(receipt?.taxAmountMinor, currencyCode),
            formatMoney(receipt?.tipAmountMinor, currencyCode),
            formatMoney(receipt?.roundOffMinor, currencyCode),
            formatMoney(receipt?.totalAmountMinor, currencyCode),
            receipt?.paymentMethod.orEmpty(),
            receipt?.cardLast4.orEmpty(),
            formatMoney(receipt?.amountTenderedMinor, currencyCode),
            formatMoney(receipt?.changeGivenMinor, currencyCode),
            receipt?.transactionId.orEmpty(),
            receipt?.orderNumber.orEmpty(),
            receipt?.receiptNumber.orEmpty(),
            receipt?.tableNumber.orEmpty(),
            receipt?.cashier.orEmpty(),
        )

        lines.add(csvRow(SINGLE_RECEIPT_HEADERS))
        val items = receipt?.items.orEmpty()
        if (items.isEmpty()) {
            lines.add(csvRow(base + listOf("", "", "", "", "", taxBreakdown, expense.note.orEmpty())))
        } else {
            items.forEach { item ->
                lines.add(
                    csvRow(
                        base + listOf(
                            item.description,
                            item.quantityMilli?.let { formatQuantityMilli(it) } ?: "",
                            formatMoney(item.unitPriceMinor, currencyCode),
                            formatMoney(item.lineTotalMinor, currencyCode),
                            formatMoney(item.discountMinor, currencyCode),
                            taxBreakdown,
                            expense.note.orEmpty(),
                        ),
                    ),
                )
            }
        }

        return lines.joinToString(separator = "\n")
    }

    /** Returns a CSV with a single header row and one row per expense in [expenses]. */
    fun toCsv(expenses: List<Expense>): String {
        val lines = ArrayList<String>(expenses.size + 1)
        lines.add(csvRow(BULK_HEADERS))
        expenses.forEach { expense ->
            val receipt = expense.receipt
            val currencyCode = expense.currencyCode
            lines.add(
                csvRow(
                    listOf(
                        expense.occurredAt.toString(),
                        expense.merchant,
                        expense.category.orEmpty(),
                        formatMoney(expense.amountMinor, currencyCode),
                        receipt?.currencyCode ?: currencyCode,
                        formatMoney(receipt?.subtotalAmountMinor, currencyCode),
                        formatMoney(receipt?.discountAmountMinor, currencyCode),
                        formatMoney(receipt?.serviceChargeAmountMinor, currencyCode),
                        formatMoney(receipt?.taxAmountMinor, currencyCode),
                        formatMoney(receipt?.tipAmountMinor, currencyCode),
                        formatMoney(receipt?.roundOffMinor, currencyCode),
                        formatMoney(receipt?.totalAmountMinor, currencyCode),
                        receipt?.paymentMethod.orEmpty(),
                        receipt?.cardLast4.orEmpty(),
                        formatMoney(receipt?.amountTenderedMinor, currencyCode),
                        formatMoney(receipt?.changeGivenMinor, currencyCode),
                        receipt?.transactionId.orEmpty(),
                        receipt?.orderNumber.orEmpty(),
                        receipt?.receiptNumber.orEmpty(),
                        receipt?.tableNumber.orEmpty(),
                        receipt?.cashier.orEmpty(),
                        receipt?.items?.size?.toString().orEmpty(),
                        formatItemsSummary(receipt, currencyCode),
                        formatTaxBreakdown(receipt, currencyCode),
                        expense.note.orEmpty(),
                    ),
                ),
            )
        }
        return lines.joinToString(separator = "\n")
    }

    private fun formatMoney(minor: Long?, currencyCode: String): String =
        minor?.let { MoneyFormatter.formatPlainAmount(it, currencyCode) } ?: ""

    private fun formatTaxBreakdown(receipt: ReceiptDetails?, currencyCode: String): String =
        receipt?.taxLines?.joinToString(separator = "; ") { taxLine ->
            val rate = taxLine.rateBasisPoints?.let { " ${formatRateBasisPoints(it)}%" } ?: ""
            "${taxLine.name}$rate = ${formatMoney(taxLine.amountMinor, currencyCode)}"
        }.orEmpty()

    private fun formatItemsSummary(receipt: ReceiptDetails?, currencyCode: String): String =
        receipt?.items?.joinToString(separator = "; ") { item ->
            formatItemSummary(item, currencyCode)
        }.orEmpty()

    private fun formatItemSummary(item: ReceiptLineItem, currencyCode: String): String {
        val qty = item.quantityMilli?.let(::formatQuantityMilli)
        val unit = item.unitPriceMinor?.let { MoneyFormatter.formatPlainAmount(it, currencyCode) }
        val lineTotal = MoneyFormatter.formatPlainAmount(item.lineTotalMinor, currencyCode)
        val breakdown = when {
            qty != null && unit != null -> "$qty x $unit = $lineTotal"
            qty != null -> "$qty = $lineTotal"
            unit != null -> "$unit = $lineTotal"
            else -> lineTotal
        }
        return "${item.description} ($breakdown)"
    }

    private fun csvRow(columns: List<String>): String =
        columns.joinToString(separator = ",") { escape(it) }

    private fun escape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
}
