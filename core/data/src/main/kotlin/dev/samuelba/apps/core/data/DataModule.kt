package dev.samuelba.apps.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dev.samuelba.apps.core.data.local.CodeRecordDao
import dev.samuelba.apps.core.data.local.HistoryDatabase
import dev.samuelba.apps.core.domain.repository.HistoryRepository
import dev.samuelba.apps.core.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DataBindings {
    @Binds
    abstract fun historyRepository(impl: OfflineHistoryRepository): HistoryRepository

    @Binds
    abstract fun settingsRepository(impl: DataStoreSettingsRepository): SettingsRepository
}

@Module
@InstallIn(SingletonComponent::class)
internal object DataProviders {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): HistoryDatabase =
        Room.databaseBuilder(context, HistoryDatabase::class.java, "qrscanner-history.db").build()

    @Provides
    fun codeRecordDao(database: HistoryDatabase): CodeRecordDao = database.codeRecordDao()

    @Provides
    @Singleton
    fun preferences(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("qrscanner-settings") }

    @Provides
    fun clock(): Clock = Clock { System.currentTimeMillis() }
}
