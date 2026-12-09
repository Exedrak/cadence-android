package dev.exedrak.cadence

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import dev.exedrak.cadence.core.scheduling.AlertSync
import dev.exedrak.cadence.widget.TodayWidgetSync
import javax.inject.Inject

@HiltAndroidApp
class CadenceApplication : Application() {
    @Inject lateinit var alertSync: AlertSync

    @Inject lateinit var todayWidgetSync: TodayWidgetSync

    override fun onCreate() {
        super.onCreate()
        // Reminders are restored on every start, so a force stop (which clears alarms) heals on the next launch.
        alertSync.start()
        todayWidgetSync.start()
    }
}
