package com.getdownandcode.snapspend.di

import com.getdownandcode.snapspend.data.repository.RoomExpenseRepository
import com.getdownandcode.snapspend.domain.repository.ExpenseRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindExpenseRepository(impl: RoomExpenseRepository): ExpenseRepository
}
