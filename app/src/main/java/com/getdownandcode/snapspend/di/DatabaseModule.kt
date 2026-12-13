package com.getdownandcode.snapspend.di

import android.content.Context
import androidx.room.Room
import com.getdownandcode.snapspend.data.local.ExpenseDao
import com.getdownandcode.snapspend.data.local.MIGRATION_1_2
import com.getdownandcode.snapspend.data.local.MIGRATION_2_3
import com.getdownandcode.snapspend.data.local.MIGRATION_3_4
import com.getdownandcode.snapspend.data.local.MIGRATION_4_5
import com.getdownandcode.snapspend.data.local.SnapSpendDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideSnapSpendDatabase(
        @ApplicationContext context: Context,
    ): SnapSpendDatabase = Room.databaseBuilder(
        context,
        SnapSpendDatabase::class.java,
        "snapspend",
    ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build()

    @Provides
    fun provideExpenseDao(database: SnapSpendDatabase): ExpenseDao = database.expenseDao()
}
