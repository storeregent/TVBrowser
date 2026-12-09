package dev.tvbrowse.browser.di

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.tvbrowse.browser.BuildConfig
import dev.tvbrowse.browser.core.data.DataStoreBrowserPreferences
import dev.tvbrowse.browser.core.engine.BrowserPreferences
import dev.tvbrowse.browser.core.engine.Distribution
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class PreferencesIo

/** A single DataStore owns the private preferences file for the lifetime of the application. */
@Module
@InstallIn(SingletonComponent::class)
object PreferencesModule {
    @Provides
    @PreferencesIo
    fun providePreferencesIo(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    fun provideBrowserPreferences(
        @ApplicationContext context: Context,
        @PreferencesIo io: CoroutineDispatcher,
    ): BrowserPreferences {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(SupervisorJob() + io),
            produceFile = { context.preferencesDataStoreFile("browser") },
        )
        return DataStoreBrowserPreferences(dataStore, Distribution.fromFlavor(BuildConfig.FLAVOR))
    }
}
