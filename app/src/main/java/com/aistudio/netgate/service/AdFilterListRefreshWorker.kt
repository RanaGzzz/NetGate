package com.aistudio.netgate.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.repository.FirewallRepository

class AdFilterListRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        internal var refreshOverride: (suspend () -> Result)? = null
    }

    override suspend fun doWork(): Result {
        refreshOverride?.let { return it() }
        val database = NetGateDatabase.getInstance(applicationContext)
        val preferences = FirewallPreferences(applicationContext)
        val repository = FirewallRepository(
            context = applicationContext,
            ruleDao = database.appNetworkRuleDao(),
            trafficUsageDao = database.appTrafficUsageDao(),
            websiteRuleDao = database.websiteRuleDao(),
            appTimerDao = database.appTimerDao(),
            adFilterListDao = database.adFilterListDao(),
            connectionHistoryDao = database.connectionHistoryDao(),
            preferences = preferences
        )
        repository.ensureDefaultAdFilterListsSeeded()

        val manager = AdFilterListRefreshManager(
            dao = database.adFilterListDao(),
            download = { list -> AdBlockFilterEngine.downloadAndCacheFilterList(applicationContext, list) }
        )

        return if (manager.refreshEnabled().isSuccess) {
            Result.success()
        } else {
            Result.retry()
        }
    }
}
