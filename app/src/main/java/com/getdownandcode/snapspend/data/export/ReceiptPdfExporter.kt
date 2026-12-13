package com.getdownandcode.snapspend.data.export

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.getdownandcode.snapspend.domain.model.Expense
import com.getdownandcode.snapspend.domain.model.formatQuantityMilli
import com.getdownandcode.snapspend.domain.model.formatRateBasisPoints
import com.getdownandcode.snapspend.domain.money.MoneyFormatter
import java.io.File

object ReceiptPdfExporter {

    fun writeToCache(context: Context, expense: Expense): File {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportsDir, "receipt-${expense.id}.pdf")
        val document = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12f
            typeface = Typeface.MONOSPACE
        }
        val titlePaint = Paint(paint).apply {
            textSize = 16f
            isFakeBoldText = true
        }
        val lines = buildLines(expense)
        try {
            var pageNumber = 1
            var index = 0
            while (index < lines.size || pageNumber == 1) {
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                val page = document.startPage(pageInfo)
                val canvas = page.canvas
                var y = 48f
                val pageLines = lines.subList(index, minOf(index + LINES_PER_PAGE, lines.size))
                pageLines.forEachIndexed { lineIndex, line ->
                    val linePaint = if (pageNumber == 1 && lineIndex == 0) titlePaint else paint
                    canvas.drawText(line, 40f, y, linePaint)
                    y += 18f
                }
                document.finishPage(page)
                index += pageLines.size
                pageNumber++
                if (pageLines.isEmpty()) break
            }
            file.outputStream().use { output ->
                document.writeTo(output)
            }
        } finally {
            document.close()
        }
        return file
    }

    private fun buildLines(expense: Expense): List<String> {
        val receipt = expense.receipt
        val currencyCode = expense.currencyCode

        fun money(minor: Long?): String =
            minor?.let { MoneyFormatter.formatAmount(it, currencyCode) } ?: ""

        val lines = mutableListOf<String>()
        fun add(value: String?) {
            if (!value.isNullOrBlank()) {
                value.lines().forEach { lines.addAll(wrap(it)) }
            }
        }
        fun addRow(label: String, value: String?) {
            if (!value.isNullOrBlank()) add("$label: $value")
        }
        fun addMoneyRow(label: String, minor: Long?) {
            if (minor != null) add("$label: ${money(minor)} $currencyCode")
        }

        add(expense.merchant)
        add("Amount: ${money(expense.amountMinor)} $currencyCode")
        add("Date: ${expense.occurredAt}")
        if (receipt != null) {
            addRow("Address", receipt.merchantAddress)
            addRow("Phone", receipt.merchantPhone)
            addRow("Tax ID", receipt.merchantTaxId)
            addRow("Transaction ID", receipt.transactionId)
            addRow("Order number", receipt.orderNumber)
            addRow("Receipt number", receipt.receiptNumber)
            addRow("Table", receipt.tableNumber)
            addRow("Cashier", receipt.cashier)
            if (receipt.items.isNotEmpty()) {
                lines.add("")
                add("Items")
                receipt.items.forEach { item ->
                    val qty = item.quantityMilli?.let { " x${formatQuantityMilli(it)}" } ?: ""
                    val unitPrice = item.unitPriceMinor?.let { " @ ${money(it)}" } ?: ""
                    val discount = item.discountMinor?.let { " (discount -${money(it)})" } ?: ""
                    add("${item.description}$qty$unitPrice = ${money(item.lineTotalMinor)}$discount")
                }
            }
            val hasSummary = receipt.subtotalAmountMinor != null ||
                receipt.discountAmountMinor != null ||
                receipt.serviceChargeAmountMinor != null ||
                receipt.taxAmountMinor != null ||
                receipt.taxLines.isNotEmpty() ||
                receipt.tipAmountMinor != null ||
                receipt.roundOffMinor != null ||
                receipt.totalAmountMinor != null
            if (hasSummary) {
                lines.add("")
                add("Summary")
                addMoneyRow("Subtotal", receipt.subtotalAmountMinor)
                addMoneyRow("Discount", receipt.discountAmountMinor)
                addMoneyRow("Service charge", receipt.serviceChargeAmountMinor)
                addMoneyRow("Tax", receipt.taxAmountMinor)
                receipt.taxLines.forEach { taxLine ->
                    val rate = taxLine.rateBasisPoints?.let { " (${formatRateBasisPoints(it)}%)" } ?: ""
                    add("${taxLine.name}$rate: ${money(taxLine.amountMinor)} $currencyCode")
                }
                addMoneyRow("Tip", receipt.tipAmountMinor)
                addMoneyRow("Round off", receipt.roundOffMinor)
                addMoneyRow("Grand total", receipt.totalAmountMinor)
            }
            lines.add("")
            add("Payment")
            addRow("Method", receipt.paymentMethod)
            addRow("Card last 4", receipt.cardLast4)
            addMoneyRow("Amount tendered", receipt.amountTenderedMinor)
            addMoneyRow("Change given", receipt.changeGivenMinor)
            addRow("Currency", receipt.currencyCode)
            if (receipt.rawOcrText.isNotBlank()) {
                lines.add("")
                add("Scanned text")
                receipt.rawOcrText.lines().forEach { add(it) }
            }
        }
        if (!expense.note.isNullOrBlank()) {
            lines.add("")
            add("Note: ${expense.note}")
        }
        return lines.ifEmpty { listOf(expense.merchant) }
    }

    private fun wrap(text: String): List<String> =
        text.chunked(MAX_LINE_CHARS).ifEmpty { listOf("") }

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val LINES_PER_PAGE = 42
    private const val MAX_LINE_CHARS = 95
}
