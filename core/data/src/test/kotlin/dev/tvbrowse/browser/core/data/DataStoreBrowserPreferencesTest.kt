package dev.tvbrowse.browser.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.tvbrowse.browser.core.engine.BrowserPreferenceValues
import dev.tvbrowse.browser.core.engine.Distribution
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.core.engine.SearchEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DataStoreBrowserPreferencesTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun defaultsMatchEachDistribution() = runBlocking {
        for (flavor in Distribution.entries) {
            val job = SupervisorJob()
            try {
                val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) {
                    File(temp.root, "${flavor.name}.preferences_pb")
                }
                assertEquals(
                    BrowserPreferenceValues.defaults(flavor),
                    DataStoreBrowserPreferences(store, flavor).values.first(),
                )
            } finally {
                job.cancelAndJoin()
            }
        }
    }

    @Test
    fun choicesRoundTripThroughTheFile() = runBlocking {
        val file = File(temp.root, "roundtrip.preferences_pb")
        val firstJob = SupervisorJob()
        try {
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(firstJob + Dispatchers.IO)) { file }
            val prefs = DataStoreBrowserPreferences(store, Distribution.Gms)
            prefs.completeFirstRun(SearchEngine.Ecosia, suggestionsEnabled = false)
            prefs.setSafeBrowsingEnabled(false)
            assertEquals(BrowserPreferenceValues(true, SearchEngine.Ecosia, false, false), prefs.values.first())
        } finally {
            firstJob.cancelAndJoin()
        }
        val secondJob = SupervisorJob()
        try {
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(secondJob + Dispatchers.IO)) { file }
            val prefs = DataStoreBrowserPreferences(store, Distribution.Gms)
            assertEquals(BrowserPreferenceValues(true, SearchEngine.Ecosia, false, false), prefs.values.first())
            prefs.setSearchEngine(SearchEngine.Bing)
            prefs.setSuggestionsEnabled(true)
            prefs.setSafeBrowsingEnabled(true)
            assertEquals(BrowserPreferenceValues(true, SearchEngine.Bing, true, true), prefs.values.first())
            prefs.setSearchEngine(null)
            assertNull(prefs.values.first().engine)
        } finally {
            secondJob.cancelAndJoin()
        }
    }

    @Test
    fun legacyScrollModeMigratesToCursorAndIsNotPersisted() = runBlocking {
        val file = File(temp.root, "mode.preferences_pb")
        val firstJob = SupervisorJob()
        try {
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(firstJob + Dispatchers.IO)) { file }
            store.edit { it[stringPreferencesKey("page_input_mode")] = "Scroll" }
        } finally {
            firstJob.cancelAndJoin()
        }
        val secondJob = SupervisorJob()
        try {
            val prefs = DataStoreBrowserPreferences.create(
                { file },
                CoroutineScope(secondJob + Dispatchers.IO),
                Distribution.Gms,
            )
            assertEquals(PageInputMode.Cursor, prefs.values.first().pageInputMode)
            prefs.setPageInputMode(PageInputMode.Scroll)
            assertEquals(PageInputMode.Cursor, prefs.values.first().pageInputMode)
        } finally {
            secondJob.cancelAndJoin()
        }
        val thirdJob = SupervisorJob()
        try {
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(thirdJob + Dispatchers.IO)) { file }
            assertEquals("Cursor", store.data.first()[stringPreferencesKey("page_input_mode")])
        } finally {
            thirdJob.cancelAndJoin()
        }
    }

    @Test
    fun focusChoiceSurvivesReopeningAndScrollDoesNotOverwriteIt() = runBlocking {
        val file = File(temp.root, "focus-mode.preferences_pb")
        val firstJob = SupervisorJob()
        try {
            val prefs = DataStoreBrowserPreferences.create(
                { file },
                CoroutineScope(firstJob + Dispatchers.IO),
                Distribution.Gms,
            )
            prefs.setPageInputMode(PageInputMode.Focus)
            prefs.setPageInputMode(PageInputMode.Scroll)
            assertEquals(PageInputMode.Focus, prefs.values.first().pageInputMode)
        } finally {
            firstJob.cancelAndJoin()
        }
        val secondJob = SupervisorJob()
        try {
            val prefs = DataStoreBrowserPreferences.create(
                { file },
                CoroutineScope(secondJob + Dispatchers.IO),
                Distribution.Gms,
            )
            assertEquals(PageInputMode.Focus, prefs.values.first().pageInputMode)
            prefs.setPageInputMode(PageInputMode.Cursor)
            assertEquals(PageInputMode.Cursor, prefs.values.first().pageInputMode)
        } finally {
            secondJob.cancelAndJoin()
        }
    }

    @Test
    fun corruptFileIsReplacedWithDefaultsAndAllowsFirstRunAgain() = runBlocking {
        val file = File(temp.root, "corrupt.preferences_pb")
        file.writeBytes(byteArrayOf(0x80.toByte()))
        val job = SupervisorJob()
        try {
            val prefs = DataStoreBrowserPreferences.create(
                produceFile = { file },
                scope = CoroutineScope(job + Dispatchers.IO),
                distribution = Distribution.Gms,
            )
            assertEquals(BrowserPreferenceValues.defaults(Distribution.Gms), prefs.values.first())
            prefs.completeFirstRun(SearchEngine.Bing, true)
            assertEquals(BrowserPreferenceValues(true, SearchEngine.Bing, true, true), prefs.values.first())
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun unknownEngineAndNogmsSafeBrowsingDoNotEnableUnexpectedFeatures() = runBlocking {
        val job = SupervisorJob()
        try {
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) {
                File(temp.root, "unknown.preferences_pb")
            }
            store.edit {
                it[stringPreferencesKey("search_engine")] = "removed_engine"
                it[stringPreferencesKey("page_input_mode")] = "removed_mode"
            }
            val prefs = DataStoreBrowserPreferences(store, Distribution.Nogms)
            assertNull(prefs.values.first().engine)
            assertEquals(PageInputMode.Cursor, prefs.values.first().pageInputMode)
            prefs.setSafeBrowsingEnabled(true)
            assertFalse(prefs.values.first().safeBrowsingEnabled)
        } finally {
            job.cancelAndJoin()
        }
    }
}
