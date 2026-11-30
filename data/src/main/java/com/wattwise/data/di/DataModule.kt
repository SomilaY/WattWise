package com.wattwise.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.wattwise.data.local.AlertLogDao
import com.wattwise.data.local.ApplianceDao
import com.wattwise.data.local.MIGRATION_1_2
import com.wattwise.data.local.PurchaseDao
import com.wattwise.data.local.ReadingDao
import com.wattwise.data.local.WattWiseDatabase
import com.wattwise.data.repository.AlertLogRepositoryImpl
import com.wattwise.data.repository.ApplianceRepositoryImpl
import com.wattwise.data.repository.PurchaseRepositoryImpl
import com.wattwise.data.repository.ReadingRepositoryImpl
import com.wattwise.data.settings.SettingsRepositoryImpl
import com.wattwise.domain.repository.AlertLogRepository
import com.wattwise.domain.repository.ApplianceRepository
import com.wattwise.domain.repository.PurchaseRepository
import com.wattwise.domain.repository.ReadingRepository
import com.wattwise.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

// Creates the DataStore file once for the whole app.
// It must live at the top level, outside any class.
private val Context.settingsDataStore: DataStore<Preferences>
        by preferencesDataStore(name = "wattwise_settings")

// PROVIDES = "here's how to BUILD this thing"
@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides @Singleton
    fun provideDatabase(@ApplicationContext context: Context): WattWiseDatabase =
// In provideDatabase(...): add the migration to the builder
        Room.databaseBuilder(context, WattWiseDatabase::class.java, "wattwise.db")
            .addMigrations(MIGRATION_1_2)
            .build()

    // Next to the other DAO providers:
    @Provides fun provideAlertLogDao(db: WattWiseDatabase): AlertLogDao = db.alertLogDao()

    @Provides fun provideReadingDao(db: WattWiseDatabase): ReadingDao = db.readingDao()
    @Provides fun providePurchaseDao(db: WattWiseDatabase): PurchaseDao = db.purchaseDao()
    @Provides fun provideApplianceDao(db: WattWiseDatabase): ApplianceDao = db.applianceDao()

    @Provides @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.settingsDataStore
}

// BINDS = "when someone asks for this INTERFACE, give them this IMPLEMENTATION"
// This is what lets screens depend on the menu (domain) and never the kitchen (data).
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun bindAlertLog(impl: AlertLogRepositoryImpl): AlertLogRepository
    @Binds abstract fun bindReadings(impl: ReadingRepositoryImpl): ReadingRepository
    @Binds abstract fun bindPurchases(impl: PurchaseRepositoryImpl): PurchaseRepository
    @Binds abstract fun bindAppliances(impl: ApplianceRepositoryImpl): ApplianceRepository
    @Binds abstract fun bindSettings(impl: SettingsRepositoryImpl): SettingsRepository
}