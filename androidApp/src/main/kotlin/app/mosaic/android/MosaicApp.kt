package app.mosaic.android

import android.app.Application
import android.content.Context
import app.mosaic.android.widgets.Widgets
import app.mosaic.core.MosaicStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MosaicApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var refreshJob: Job? = null

    val store: MosaicStore by lazy {
        MosaicStore(filesDir.path).also { s ->
            // Any change (app, widget, notification) refreshes widgets and reminder alarms.
            s.onChanged = { scheduleRefresh() }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannel(this)
        Reminders.scheduleAll(this, store.data.value)
    }

    private fun scheduleRefresh() {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            delay(250)
            Widgets.updateAll(this@MosaicApp)
            Reminders.scheduleAll(this@MosaicApp, store.data.value)
        }
    }

    companion object {
        fun store(context: Context): MosaicStore = (context.applicationContext as MosaicApp).store
    }
}
