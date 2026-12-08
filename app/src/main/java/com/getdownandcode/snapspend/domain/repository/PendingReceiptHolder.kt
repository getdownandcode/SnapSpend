package com.getdownandcode.snapspend.domain.repository

import com.getdownandcode.snapspend.domain.model.ReceiptDetails

interface PendingReceiptHolder {
    fun set(receipt: ReceiptDetails?)
    fun consume(): ReceiptDetails?
    fun clear()
}
