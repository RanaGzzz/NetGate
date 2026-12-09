package com.aistudio.netgate.ui.update

import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.model.AppUpdateStatus
import com.aistudio.netgate.data.model.OtaBuildInfo
import com.aistudio.netgate.data.model.OtaCheckResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AppUpdateControllerTest {

    @Test
    fun `second check while CHECKING is ignored and state leaves CHECKING`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher)
        val gate = CompletableDeferred<Unit>()
        val controller = AppUpdateController(
            appContext = ApplicationProvider.getApplicationContext(),
            scope = scope,
            sendSnackbar = {},
            readOtaManifestUrl = suspend { "https://example.com/ota.json" },
            readIncludeBeta = { false },
            checkOta = { _, _, _, _ ->
                gate.await()
                Result.success(OtaCheckResult(OtaBuildInfo(versionName = "1.0", versionCode = 1), false, "up to date"))
            },
            checkGitHub = { null }
        )

        controller.checkForGitHubUpdates()
        // The first check is still running, so the second call must be ignored.
        controller.checkForGitHubUpdates()
        assertTrue(controller.state.value.status == AppUpdateStatus.CHECKING)

        gate.complete(Unit)
        advanceUntilIdle()

        assertNotEquals(AppUpdateStatus.CHECKING, controller.state.value.status)
    }

    @Test
    fun `state is not CHECKING after a check ends`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher)
        val controller = AppUpdateController(
            appContext = ApplicationProvider.getApplicationContext(),
            scope = scope,
            sendSnackbar = {},
            readOtaManifestUrl = suspend { "https://example.com/ota.json" },
            readIncludeBeta = { false },
            checkOta = { _, _, _, _ ->
                Result.success(OtaCheckResult(OtaBuildInfo(versionName = "1.0", versionCode = 1), false, "up to date"))
            },
            checkGitHub = { null }
        )

        controller.checkForGitHubUpdates()
        advanceUntilIdle()

        assertTrue(controller.state.value.status != AppUpdateStatus.CHECKING)
    }
}
