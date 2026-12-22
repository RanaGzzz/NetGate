package com.aistudio.netgate

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.model.WifiDiagnosticsUiState
import com.aistudio.netgate.data.model.WifiSavedAccessStatus
import com.aistudio.netgate.data.network.LocationAccessPermission
import com.aistudio.netgate.data.network.LocationAccessStatus
import com.aistudio.netgate.ui.components.LocationAccessPermissionItem
import com.aistudio.netgate.ui.components.LocationAccessPermissionRow
import com.aistudio.netgate.ui.components.WifiAnalysisContent
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class LocationAccessPermissionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("netgate_wifi_permission", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    private class TestOwner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    /** Activity that reports rationale for the permissions set in [rationalePermissions]. */
    class RationaleActivity : Activity() {
        var rationalePermissions: Set<String> = emptySet()

        override fun shouldShowRequestPermissionRationale(permission: String): Boolean =
            permission in rationalePermissions

        override fun getSharedPreferences(name: String?, mode: Int) =
            applicationContext.getSharedPreferences(name, mode)
    }

    /** Captures launcher calls and delivers permission results without opening a system dialog. */
    private class TestActivityResultRegistry : ActivityResultRegistry() {
        var launchCount = 0
            private set
        private var lastRequestCode: Int? = null

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?
        ) {
            launchCount++
            lastRequestCode = requestCode
        }

        fun deliverPermissionResult(grants: Map<String, Boolean>) {
            val requestCode = checkNotNull(lastRequestCode) {
                "Cannot deliver a permission result before a request is launched"
            }
            val permissions = grants.keys.toTypedArray()
            val grantResults = IntArray(permissions.size) { index ->
                if (grants.getValue(permissions[index])) {
                    PackageManager.PERMISSION_GRANTED
                } else {
                    PackageManager.PERMISSION_DENIED
                }
            }
            val data = Intent()
                .putExtra(
                    ActivityResultContracts.RequestMultiplePermissions.EXTRA_PERMISSIONS,
                    permissions
                )
                .putExtra(
                    ActivityResultContracts.RequestMultiplePermissions.EXTRA_PERMISSION_GRANT_RESULTS,
                    grantResults
                )
            lastRequestCode = null
            dispatchResult(requestCode, Activity.RESULT_OK, data)
        }

        fun deliverPermissionResult(granted: Boolean) {
            val permissions = LocationAccessPermission.requestedPermissions()
            deliverPermissionResult(permissions.associateWith { granted })
        }

        /** Delivers a result with no permission data, which parses to an empty map. */
        fun deliverEmptyPermissionResult() {
            val requestCode = checkNotNull(lastRequestCode) {
                "Cannot deliver a permission result before a request is launched"
            }
            lastRequestCode = null
            dispatchResult(requestCode, Activity.RESULT_OK, Intent())
        }
    }

    private fun registryOwner(registry: ActivityResultRegistry): ActivityResultRegistryOwner =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = registry
        }

    private fun deniedWifiState() = WifiDiagnosticsUiState(
        isWifiEnabled = true,
        hasLocationPermission = false,
        accessStatus = WifiSavedAccessStatus.PERMISSION_NEEDED
    )

    @Test
    fun `permission evaluation distinguishes all three states`() {
        assertEquals(
            LocationAccessStatus.GRANTED,
            LocationAccessPermission.evaluate(granted = true, requested = false, shouldShowRationale = false)
        )
        assertEquals(
            LocationAccessStatus.DENIED_REQUESTABLE,
            LocationAccessPermission.evaluate(granted = false, requested = false, shouldShowRationale = false)
        )
        assertEquals(
            LocationAccessStatus.DENIED_REQUESTABLE,
            LocationAccessPermission.evaluate(granted = false, requested = true, shouldShowRationale = true)
        )
        assertEquals(
            LocationAccessStatus.PERMANENTLY_DENIED,
            LocationAccessPermission.evaluate(granted = false, requested = true, shouldShowRationale = false)
        )
        assertEquals(
            LocationAccessStatus.DENIED_REQUESTABLE,
            LocationAccessPermission.evaluate(granted = false, requested = true, shouldShowRationale = null)
        )
    }

    @Test
    fun `request history is durable and permission accepts fine or coarse grant`() {
        assertFalse(LocationAccessPermission.hasRequested(app))
        assertFalse(LocationAccessPermission.isGranted(app))

        LocationAccessPermission.markRequested(app)
        assertTrue(LocationAccessPermission.hasRequested(app))

        // A new context reads the same SharedPreferences file.
        assertEquals(
            true,
            ContextWrapper(app).getSharedPreferences("netgate_wifi_permission", Context.MODE_PRIVATE)
                .getBoolean("location_permission_requested", false)
        )

        val shadow = Shadows.shadowOf(app)
        shadow.grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        assertTrue(LocationAccessPermission.isGranted(app))
        assertEquals(LocationAccessStatus.GRANTED, LocationAccessPermission.status(app, null))

        shadow.denyPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        shadow.grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        assertTrue(LocationAccessPermission.isGranted(app))
    }

    @Test
    fun `requestable row offers request action only`() {
        var requests = 0
        var settings = 0
        composeRule.setContent {
            NetGateTheme(dynamicColor = false) {
                LocationAccessPermissionRow(
                    status = LocationAccessStatus.DENIED_REQUESTABLE,
                    onRequest = { requests++ },
                    onOpenSettings = { settings++ }
                )
            }
        }

        composeRule.onNodeWithText("Denied, requestable").assertIsDisplayed()
        composeRule.onNodeWithTag("location_access_request_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, requests)
        assertEquals(0, settings)
    }

    @Test
    fun `permanent denial row offers app settings action only`() {
        var requests = 0
        var settings = 0
        composeRule.setContent {
            NetGateTheme(dynamicColor = false) {
                LocationAccessPermissionRow(
                    status = LocationAccessStatus.PERMANENTLY_DENIED,
                    onRequest = { requests++ },
                    onOpenSettings = { settings++ }
                )
            }
        }

        composeRule.onNodeWithText("Permanently denied").assertIsDisplayed()
        composeRule.onNodeWithTag("location_access_settings_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(0, requests)
        assertEquals(1, settings)
    }

    @Test
    fun `device permissions result callback records history for granted result`() {
        val registry = TestActivityResultRegistry()
        var changes = 0
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner(registry)) {
                NetGateTheme(dynamicColor = false) {
                    LocationAccessPermissionItem(
                        context = app,
                        onPermissionChanged = { changes++ }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("location_access_request_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, registry.launchCount)
        assertFalse(
            "history must not be recorded before the permission result arrives",
            LocationAccessPermission.hasRequested(app)
        )

        composeRule.runOnIdle {
            Shadows.shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        composeRule.runOnIdle { registry.deliverPermissionResult(granted = true) }
        composeRule.waitForIdle()

        assertTrue(LocationAccessPermission.hasRequested(app))
        composeRule.onNodeWithText("Granted").assertIsDisplayed()
        assertTrue(changes > 0)
    }

    @Test
    fun `device permissions result callback records history for denied result`() {
        val registry = TestActivityResultRegistry()
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner(registry)) {
                NetGateTheme(dynamicColor = false) {
                    LocationAccessPermissionItem(context = app)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("location_access_request_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, registry.launchCount)
        assertFalse(LocationAccessPermission.hasRequested(app))

        composeRule.runOnIdle { registry.deliverPermissionResult(granted = false) }
        composeRule.waitForIdle()

        assertTrue(LocationAccessPermission.hasRequested(app))
        composeRule.onNodeWithText("Denied, requestable").assertIsDisplayed()
        assertEquals(
            LocationAccessStatus.DENIED_REQUESTABLE,
            LocationAccessPermission.status(app, null)
        )
    }

    @Test
    fun `permission registry refuses to deliver a result before a launch`() {
        val registry = TestActivityResultRegistry()
        val error = runCatching { registry.deliverPermissionResult(granted = true) }.exceptionOrNull()
        assertTrue(error is IllegalStateException)
        assertEquals(0, registry.launchCount)
    }

    @Test
    fun `shared status evaluates rationale across fine and coarse permissions`() {
        val shadow = Shadows.shadowOf(app)
        shadow.denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        shadow.denyPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        LocationAccessPermission.markRequested(app)
        assertEquals(
            setOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ),
            LocationAccessPermission.requestedPermissions().toSet()
        )
        val activity = Robolectric.buildActivity(RationaleActivity::class.java).setup().get()

        // Rationale on FINE only still keeps the state requestable.
        activity.rationalePermissions = setOf(Manifest.permission.ACCESS_FINE_LOCATION)
        assertEquals(
            LocationAccessStatus.DENIED_REQUESTABLE,
            LocationAccessPermission.status(app, activity)
        )

        // Rationale on COARSE only also keeps the state requestable.
        activity.rationalePermissions = setOf(Manifest.permission.ACCESS_COARSE_LOCATION)
        assertEquals(
            LocationAccessStatus.DENIED_REQUESTABLE,
            LocationAccessPermission.status(app, activity)
        )

        // No rationale on either permission with recorded history becomes permanent denial.
        activity.rationalePermissions = emptySet()
        assertEquals(
            LocationAccessStatus.PERMANENTLY_DENIED,
            LocationAccessPermission.status(app, activity)
        )
    }

    @Test
    fun `device permissions coarse-only grant shows granted`() {
        val registry = TestActivityResultRegistry()
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner(registry)) {
                NetGateTheme(dynamicColor = false) {
                    LocationAccessPermissionItem(context = app)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("location_access_request_button").performClick()
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            Shadows.shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
            Shadows.shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
            registry.deliverPermissionResult(
                mapOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION to true,
                    Manifest.permission.ACCESS_FINE_LOCATION to false
                )
            )
        }
        composeRule.waitForIdle()

        assertTrue(LocationAccessPermission.hasRequested(app))
        assertEquals(LocationAccessStatus.GRANTED, LocationAccessPermission.status(app, null))
        composeRule.onNodeWithText("Granted").assertIsDisplayed()
    }

    @Test
    fun `device permissions empty result does not record request history`() {
        val registry = TestActivityResultRegistry()
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner(registry)) {
                NetGateTheme(dynamicColor = false) {
                    LocationAccessPermissionItem(context = app)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("location_access_request_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, registry.launchCount)

        composeRule.runOnIdle { registry.deliverEmptyPermissionResult() }
        composeRule.waitForIdle()

        assertFalse(LocationAccessPermission.hasRequested(app))
        composeRule.onNodeWithText("Denied, requestable").assertIsDisplayed()
    }

    @Test
    fun `device permissions empty result preserves existing request history`() {
        val activity = Robolectric.buildActivity(RationaleActivity::class.java).setup().get()
        activity.rationalePermissions = setOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        LocationAccessPermission.markRequested(app)
        val registry = TestActivityResultRegistry()
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner(registry)) {
                NetGateTheme(dynamicColor = false) {
                    LocationAccessPermissionItem(context = activity)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("location_access_request_button").performClick()
        composeRule.waitForIdle()

        composeRule.runOnIdle { registry.deliverEmptyPermissionResult() }
        composeRule.waitForIdle()

        assertTrue(LocationAccessPermission.hasRequested(app))
        composeRule.onNodeWithText("Denied, requestable").assertIsDisplayed()
    }

    @Test
    fun `opening device permissions does not launch a permission request`() {
        val registry = TestActivityResultRegistry()
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner(registry)) {
                NetGateTheme(dynamicColor = false) {
                    LocationAccessPermissionItem(context = app)
                }
            }
        }
        composeRule.waitForIdle()

        assertEquals(0, registry.launchCount)
        assertFalse(LocationAccessPermission.hasRequested(app))
        composeRule.onNodeWithText("Denied, requestable").assertIsDisplayed()
    }

    @Test
    fun `opening wifi diagnostics does not launch a permission request`() {
        val registry = TestActivityResultRegistry()
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner(registry)) {
                NetGateTheme(dynamicColor = false) {
                    WifiAnalysisContent(
                        state = deniedWifiState(),
                        onRefreshWifi = {},
                        onClearObservedHistory = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        assertEquals(0, registry.launchCount)
        assertFalse(LocationAccessPermission.hasRequested(app))
    }

    @Test
    fun `wifi diagnostics result callback records history and refreshes`() {
        val registry = TestActivityResultRegistry()
        var refreshes = 0
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner(registry)) {
                NetGateTheme(dynamicColor = false) {
                    WifiAnalysisContent(
                        state = deniedWifiState(),
                        onRefreshWifi = { refreshes++ },
                        onClearObservedHistory = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wifi_analysis_screen")
            .performScrollToNode(hasTestTag("wifi_location_diagnostic_card"))
        composeRule.onNodeWithTag("wifi_location_permission_action").performClick()
        composeRule.waitForIdle()

        assertEquals(1, registry.launchCount)
        assertFalse(LocationAccessPermission.hasRequested(app))

        composeRule.runOnIdle {
            Shadows.shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        composeRule.runOnIdle { registry.deliverPermissionResult(granted = true) }
        composeRule.waitForIdle()

        assertTrue(LocationAccessPermission.hasRequested(app))
        assertTrue("permission result must refresh Wi-Fi diagnostics", refreshes > 0)
        composeRule.onNodeWithText("Granted").assertIsDisplayed()
    }

    @Test
    fun `wifi diagnostics empty result does not record history or refresh`() {
        val registry = TestActivityResultRegistry()
        var refreshes = 0
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner(registry)) {
                NetGateTheme(dynamicColor = false) {
                    WifiAnalysisContent(
                        state = deniedWifiState(),
                        onRefreshWifi = { refreshes++ },
                        onClearObservedHistory = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wifi_analysis_screen")
            .performScrollToNode(hasTestTag("wifi_location_diagnostic_card"))
        composeRule.onNodeWithTag("wifi_location_permission_action").performClick()
        composeRule.waitForIdle()
        assertEquals(1, registry.launchCount)

        composeRule.runOnIdle { registry.deliverEmptyPermissionResult() }
        composeRule.waitForIdle()

        assertFalse(LocationAccessPermission.hasRequested(app))
        assertEquals(0, refreshes)
        composeRule.onNodeWithText("Denied, requestable").assertIsDisplayed()
    }

    @Test
    fun `location item refreshes from resume after permission is granted`() {
        LocationAccessPermission.markRequested(app)
        val owner = TestOwner()
        owner.registry.currentState = Lifecycle.State.RESUMED
        var changes = 0

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                NetGateTheme(dynamicColor = false) {
                    LocationAccessPermissionItem(
                        context = app,
                        onPermissionChanged = { changes++ }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Denied, requestable").assertIsDisplayed()

        composeRule.runOnIdle {
            Shadows.shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
            owner.registry.currentState = Lifecycle.State.CREATED
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Granted").assertIsDisplayed()
        assertTrue("resume must notify the caller when permission state changes", changes > 0)
    }

    @Test
    fun `wifi diagnostics shows location states and refreshes after settings return`() {
        LocationAccessPermission.markRequested(app)
        val owner = TestOwner()
        owner.registry.currentState = Lifecycle.State.RESUMED
        var refreshes = 0

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                NetGateTheme(dynamicColor = false) {
                    WifiAnalysisContent(
                        state = deniedWifiState(),
                        onRefreshWifi = { refreshes++ },
                        onClearObservedHistory = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wifi_analysis_screen")
            .performScrollToNode(hasTestTag("wifi_location_diagnostic_card"))
        composeRule.onNodeWithTag("wifi_location_diagnostic_card").assertIsDisplayed()
        composeRule.onNodeWithText("Permanently denied").assertIsDisplayed()
        composeRule.onNodeWithText("Open App Settings").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Simulated lifecycle change: this does not prove a real Android Settings round trip.
        composeRule.runOnIdle {
            Shadows.shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
            owner.registry.currentState = Lifecycle.State.CREATED
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Granted").assertIsDisplayed()
        assertTrue("returning from Settings must refresh Wi-Fi diagnostics", refreshes > 0)
    }

    @Test
    fun `opening app settings fallback always starts a settings screen`() {
        val started = mutableListOf<Intent>()
        val wrapper = object : ContextWrapper(app) {
            override fun startActivity(intent: Intent) {
                started += intent
            }
        }
        LocationAccessPermission.openAppDetailsSettings(wrapper)
        assertTrue(started.isNotEmpty())
        assertTrue(started.first().action == android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
    }

    @Test
    fun `findActivity returns null for application context`() {
        assertNull(LocationAccessPermission.findActivity(app))
    }
}
