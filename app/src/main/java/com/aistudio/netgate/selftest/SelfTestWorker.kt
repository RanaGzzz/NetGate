package com.aistudio.netgate.selftest

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.aistudio.netgate.service.AppLogCollector
import kotlinx.coroutines.flow.toList

class SelfTestWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            AppLogCollector.info(
                tag = "SelfTestWorker",
                title = "Scheduled self-test started"
            )
            if (SelfTestViewModel.isRunning()) {
                AppLogCollector.info(
                    tag = "SelfTestWorker",
                    title = "Scheduled self-test skipped: manual run in progress"
                )
                return Result.success()
            }
            val checks = SelfTestChecks.all(applicationContext).filter { !it.active }
            val startedAtMs = System.currentTimeMillis()
            val results = SelfTestRunner().run(checks).toList()
            SelfTestViewModel.persistRun(applicationContext, startedAtMs, results)

            val summary = TestSummary.of(results)
            AppLogCollector.info(
                tag = "SelfTestWorker",
                title = "Scheduled self-test finished: ${summary.pass} passed, ${summary.fail} failed, ${summary.skip} skipped"
            )

            val failed = results.filter { it.isFailing }
            if (SelfTestNotifier.shouldNotify(failed.size)) {
                SelfTestNotifier.notifyIfNeeded(applicationContext, failed)
            }
            Result.success()
        } catch (t: Throwable) {
            runCatching {
                AppLogCollector.warn(
                    tag = "SelfTestWorker",
                    title = "Scheduled self-test error: ${t::class.simpleName ?: "Throwable"}"
                )
            }
            Result.success()
        }
    }
}
