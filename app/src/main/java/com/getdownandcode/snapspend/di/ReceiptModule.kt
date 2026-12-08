package com.getdownandcode.snapspend.di

import com.getdownandcode.snapspend.data.receipt.AppReceiptImageStore
import com.getdownandcode.snapspend.data.receipt.InMemoryPendingReceiptHolder
import com.getdownandcode.snapspend.data.receipt.MlKitReceiptTextRecognizer
import com.getdownandcode.snapspend.domain.repository.PendingReceiptHolder
import com.getdownandcode.snapspend.domain.repository.ReceiptImageStore
import com.getdownandcode.snapspend.domain.repository.ReceiptTextRecognizer
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ReceiptModule {

    @Binds
    @Singleton
    abstract fun bindReceiptTextRecognizer(
        impl: MlKitReceiptTextRecognizer,
    ): ReceiptTextRecognizer

    @Binds
    @Singleton
    abstract fun bindReceiptImageStore(
        impl: AppReceiptImageStore,
    ): ReceiptImageStore

    @Binds
    @Singleton
    abstract fun bindPendingReceiptHolder(
        impl: InMemoryPendingReceiptHolder,
    ): PendingReceiptHolder
}
