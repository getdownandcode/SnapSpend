package com.getdownandcode.snapspend.data.receipt

import com.getdownandcode.snapspend.domain.model.ReceiptDetails
import com.getdownandcode.snapspend.domain.repository.PendingReceiptHolder
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InMemoryPendingReceiptHolder @Inject constructor() : PendingReceiptHolder {
    @Volatile
    private var pendingReceipt: ReceiptDetails? = null

    @Synchronized
    override fun set(receipt: ReceiptDetails?) {
        pendingReceipt = receipt
    }

    @Synchronized
    override fun consume(): ReceiptDetails? {
        val current = pendingReceipt
        pendingReceipt = null
        return current
    }

    @Synchronized
    override fun clear() {
        pendingReceipt = null
    }
}
