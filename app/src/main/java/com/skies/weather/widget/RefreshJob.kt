package com.skies.weather.widget

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.skies.weather.data.Store

/**
 * Background refresh: every 30 minutes (when online) re-downloads the forecast for saved
 * locations and redraws all home screen widgets. Also used for a one-off refresh right after
 * a widget is placed, since some launchers never send the initial APPWIDGET_UPDATE.
 */
class RefreshJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        Thread {
            val store = Store(this)
            store.places().forEach { runCatching { store.load(it) } }
            WidgetUpdater.updateAll(this)
            jobFinished(params, false)
        }.start()
        return true
    }

    override fun onStopJob(params: JobParameters) = true

    companion object {
        private const val PERIODIC = 1
        private const val ONCE = 2

        fun schedulePeriodic(ctx: Context) {
            val js = ctx.getSystemService(JobScheduler::class.java) ?: return
            if (js.getPendingJob(PERIODIC) != null) return
            runCatching { js.schedule(
                JobInfo.Builder(PERIODIC, ComponentName(ctx, RefreshJob::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(30 * 60_000L, 10 * 60_000L)
                    .setPersisted(true)
                    .build()
            ) }
        }

        fun runSoon(ctx: Context) {
            val js = ctx.getSystemService(JobScheduler::class.java) ?: return
            runCatching { js.schedule(
                JobInfo.Builder(ONCE, ComponentName(ctx, RefreshJob::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setOverrideDeadline(5_000)
                    .build()
            ) }
        }
    }
}
