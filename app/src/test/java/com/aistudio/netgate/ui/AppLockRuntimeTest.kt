package com.aistudio.netgate.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.security.BiometricAreaSettings
import com.aistudio.netgate.security.BiometricLockController
import com.aistudio.netgate.ui.theme.NetGateTheme
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppLockRuntimeTest {

    @get:Rule
    val composeRule = androidx.compose.ui.test.junit4.createComposeRule()

    private lateinit var context: Context
    private lateinit var application: Application

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        application = context as Application
        BiometricAreaSettings.setProtected(context, "app_lock", false)
        val config = androidx.work.Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.DEBUG)
            .build()
        runCatching { androidx.work.WorkManager.initialize(context, config) }
    }

    @After
    fun tearDown() {
        BiometricAreaSettings.setProtected(context, "app_lock", false)
    }

    @Test
    fun overlayShownWhenLocked() {
        val viewModel = FirewallViewModel(application)
        viewModel.lockApp()

        composeRule.setContent {
            NetGateTheme(dynamicColor = false) {
                AppLockOverlay(
                    isAppLocked = true,
                    context = context,
                    viewModel = viewModel
                )
            }
        }

        composeRule.onNodeWithText(context.getString(com.aistudio.netgate.R.string.firewall_screen_locked_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(com.aistudio.netgate.R.string.firewall_screen_unlock))
            .assertIsDisplayed()
    }

    @Test
    fun overlayHiddenWhenUnlocked() {
        val viewModel = FirewallViewModel(application)

        composeRule.setContent {
            NetGateTheme(dynamicColor = false) {
                AppLockOverlay(
                    isAppLocked = false,
                    context = context,
                    viewModel = viewModel
                )
            }
        }

        composeRule.onNodeWithText(context.getString(com.aistudio.netgate.R.string.firewall_screen_locked_title))
            .assertDoesNotExist()
    }

    @Test
    fun startupLocksWhenAppLockProtected() {
        BiometricAreaSettings.setProtected(context, "app_lock", true)
        val viewModel = FirewallViewModel(application)

        runBlocking {
            withTimeout(5_000) {
                viewModel.isAppLocked.first { it }
            }
        }

        assertTrue(viewModel.isAppLocked.value)
    }

    @Test
    fun appLockDismissesPendingSettingsImport() {
        val viewModel = FirewallViewModel(application)
        val uri = writeSettingsImportFile()
        viewModel.importSettingsFrom(uri)
        runBlocking {
            withTimeout(5_000) {
                viewModel.settingsImportPending.first { it }
            }
        }
        assertTrue(viewModel.settingsImportPending.value)

        composeRule.setContent {
            NetGateTheme(dynamicColor = false) {
                LockSensitiveUiEffect(
                    isAppLocked = true,
                    viewModel = viewModel,
                    onClearLocalDialogs = {}
                )
            }
        }
        composeRule.waitForIdle()

        assertFalse(viewModel.settingsImportPending.value)
    }

    @Test
    fun pendingSettingsImportStaysAvailableWhileUnlocked() {
        val viewModel = FirewallViewModel(application)
        val uri = writeSettingsImportFile()
        viewModel.importSettingsFrom(uri)
        runBlocking {
            withTimeout(5_000) {
                viewModel.settingsImportPending.first { it }
            }
        }

        composeRule.setContent {
            NetGateTheme(dynamicColor = false) {
                LockSensitiveUiEffect(
                    isAppLocked = false,
                    viewModel = viewModel,
                    onClearLocalDialogs = {}
                )
            }
        }
        composeRule.waitForIdle()

        assertTrue(viewModel.settingsImportPending.value)

        viewModel.dismissSettingsImport()
        assertFalse(viewModel.settingsImportPending.value)
    }

    private fun writeSettingsImportFile(): Uri {
        val file = File.createTempFile("netgate-settings", ".json")
        file.writeText(
            """{"format":"netgate_settings","schemaVersion":1,"preferences":{}}"""
        )
        file.deleteOnExit()
        return Uri.fromFile(file)
    }

    @Test
    fun unavailableAuthenticationDoesNotSucceed() {
        val activity = org.robolectric.Robolectric.buildActivity(androidx.fragment.app.FragmentActivity::class.java)
            .setup()
            .get()

        var result: Boolean? = null
        BiometricLockController.authenticate(
            activity,
            "Unlock NetGate",
            availabilityOverride = false
        ) { success -> result = success }

        org.junit.Assert.assertEquals(false, result)
    }
}
