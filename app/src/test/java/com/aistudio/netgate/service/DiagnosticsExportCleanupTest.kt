package com.aistudio.netgate.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DiagnosticsExportCleanupTest {

    @Test
    fun `keeps only latest five diagnostics exports`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dir = File(context.cacheDir, "diagnostics").apply { mkdirs() }
        // Pre-populate with 6 older exports.
        repeat(6) { index ->
            File(dir, "netgate-diagnostics-20200101-00000$index.txt").writeText("old $index")
        }
        AppLogCollector.exportDiagnosticsToCacheFile(context, "new report")
        val remaining = dir.listFiles()?.filter { it.name.startsWith("netgate-diagnostics-") } ?: emptyList()
        assertEquals(5, remaining.size)
    }
}
