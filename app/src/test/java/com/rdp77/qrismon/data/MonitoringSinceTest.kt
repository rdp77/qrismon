package com.rdp77.qrismon.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class MonitoringSinceTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun movesOnlyWhenTheSetOfCollectedPaymentsChanges() = runBlocking {
        val repository = SettingsRepository(PreferenceDataStoreFactory.create { File(folder.root, "test.preferences_pb") })
        assertEquals("first scan never picks up older notifications", 100L, repository.monitoringSince(now = 100L))
        assertEquals(100L, repository.monitoringSince(now = 200L))

        val active = AppSettings(selectedMerchantIds = setOf("dana_bisnis"))
        repository.updateSettings(active, now = 300L)
        assertEquals("merchant turned on", 300L, repository.monitoringSince(now = 999L))

        repository.updateSettings(active.copy(webhooks = listOf(WebhookEndpoint("w", "W", "https://x.test"))), now = 400L)
        assertEquals("webhook edits do not hide missed payments", 300L, repository.monitoringSince(now = 999L))

        repository.updateSettings(active.copy(qrismonActive = false), now = 500L)
        repository.updateSettings(active, now = 600L)
        assertEquals("payments during a pause stay ignored", 600L, repository.monitoringSince(now = 999L))
    }
}
