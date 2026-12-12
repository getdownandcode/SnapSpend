package com.getdownandcode.snapspend.domain.export

import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.formatQuantityMilli
import com.getdownandcode.snapspend.domain.model.formatRateBasisPoints
import com.getdownandcode.snapspend.domain.money.MoneyFormatter

/**
 * Builds a tidy, flat CSV for one expense: a single header row and one row per
 * line item (expense/receipt fields repeated on each row), one row when there
 * are no items. Amounts are plain numbers without grouping separators, so the
 * file parses directly in spreadsheets and AI chats (ChatGPT, Claude, Gemini)
 * as well as pasting cleanly as text into WhatsApp. The raw OCR text is not
 * included; it remains available on the details screen and in the PDF export.
 */
object ReceiptCsvExporter {

    private val HEADERS = listOf(
        "date",
        "merchant",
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

    fun toCsv(expense: Expense): String {
        val receipt = expense.receipt
        val currencyCode = expense.currencyCode
        val lines = mutableListOf<String>()

        fun money(minor: Long?): String =
            minor?.let { MoneyFormatter.formatPlainAmount(it, currencyCode) } ?: ""

        val taxBreakdown = receipt?.taxLines?.joinToString(separator = "; ") { taxLine ->
            val rate = taxLine.rateBasisPoints?.let { " ${formatRateBasisPoints(it)}%" } ?: ""
            "${taxLine.name}$rate = ${money(taxLine.amountMinor)}"
        }.orEmpty()

        val base = listOf(
            expense.occurredAt.toString(),
            expense.merchant,
            receipt?.merchantAddress.orEmpty(),
            receipt?.merchantPhone.orEmpty(),
            receipt?.merchantTaxId.orEmpty(),
            money(expense.amountMinor),
            receipt?.currencyCode ?: currencyCode,
            money(receipt?.subtotalAmountMinor),
            money(receipt?.discountAmountMinor),
            money(receipt?.serviceChargeAmountMinor),
            money(receipt?.taxAmountMinor),
            money(receipt?.tipAmountMinor),
            money(receipt?.roundOffMinor),
            money(receipt?.totalAmountMinor),
            receipt?.paymentMethod.orEmpty(),
            receipt?.cardLast4.orEmpty(),
            money(receipt?.amountTenderedMinor),
            money(receipt?.changeGivenMinor),
            receipt?.transactionId.orEmpty(),
            receipt?.orderNumber.orEmpty(),
            receipt?.receiptNumber.orEmpty(),
            receipt?.tableNumber.orEmpty(),
            receipt?.cashier.orEmpty(),
        )

        fun row(columns: List<String>) {
            lines.add(columns.joinToString(separator = ",") { escape(it) })
        }

        row(HEADERS)
        val items = receipt?.items.orEmpty()
        if (items.isEmpty()) {
            row(base + listOf("", "", "", "", "", taxBreakdown, expense.note.orEmpty()))
        } else {
            items.forEach { item ->
                row(
                    base + listOf(
                        item.description,
                        item.quantityMilli?.let { formatQuantityMilli(it) } ?: "",
                        money(item.unitPriceMinor),
                        money(item.lineTotalMinor),
                        money(item.discountMinor),
                        taxBreakdown,
                        expense.note.orEmpty(),
                    ),
                )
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
