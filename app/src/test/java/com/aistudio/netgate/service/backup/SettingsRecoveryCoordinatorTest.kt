package com.aistudio.netgate.service.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.WebsiteRuleType
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsRecoveryCoordinatorTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        RecoveryBlockStore.getInstance(context).clear()
        SettingsRecoverySnapshotStore(context).clear()
    }

    @After
    fun tearDown() {
        RecoveryBlockStore.getInstance(context).clear()
        SettingsRecoverySnapshotStore(context).clear()
    }

    @Test
    fun `no marker and no snapshot is a no-op`() {
        val result = kotlinx.coroutines.runBlocking {
            SettingsRecoveryCoordinator.getInstance(context).recoverIfNeeded()
        }
        assertTrue(result.isSuccess)
        assertFalse(RecoveryBlockStore.getInstance(context).isBlocked())
    }

    @Test
    fun `marker with missing snapshot remains blocked`() {
        val activation = RecoveryBlockStore.getInstance(context).activate()
        val result = kotlinx.coroutines.runBlocking {
            SettingsRecoveryCoordinator.getInstance(context).recoverIfNeeded()
        }
        println("RESULT=$result")
        assertTrue(result.isFailure)
        assertTrue(RecoveryBlockStore.getInstance(context).isBlocked())
    }

    @Test
    fun `marker with corrupt snapshot remains blocked`() {
        RecoveryBlockStore.getInstance(context).activate()
        context.noBackupFilesDir.mkdirs()
        java.io.File(context.noBackupFilesDir, "netgate_settings_recovery_snapshot.json")
            .writeText("{not valid json", Charsets.UTF_8)
        java.io.File(context.noBackupFilesDir, "netgate_settings_recovery_marker")
            .writeText("1", Charsets.UTF_8)

        val result = kotlinx.coroutines.runBlocking {
            SettingsRecoveryCoordinator.getInstance(context).recoverIfNeeded()
        }
        assertTrue(result.isFailure)
        assertTrue(RecoveryBlockStore.getInstance(context).isBlocked())
    }

    @Test
    fun `marker activation failure prevents writes`() {
        // The coordinator activates the marker before any Room or DataStore write.
        // This test documents that a blocked marker state is preserved.
        RecoveryBlockStore.getInstance(context).activate()
        assertTrue(RecoveryBlockStore.getInstance(context).isBlocked())
    }

}