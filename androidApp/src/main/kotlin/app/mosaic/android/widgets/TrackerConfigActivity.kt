package app.mosaic.android.widgets

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.lifecycleScope
import app.mosaic.android.MainActivity
import app.mosaic.android.MosaicApp
import app.mosaic.ui.screens.WidgetPicker
import app.mosaic.ui.theme.MosaicTheme
import kotlinx.coroutines.launch

/** Shown when a "Habit or goal" widget is placed, and again from the widget's settings. */
class TrackerConfigActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        appWidgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Backing out without choosing cancels placing the widget.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        val store = MosaicApp.store(this)
        setContent {
            val data by store.data.collectAsState()
            MosaicTheme(data.prefs.theme, data.prefs.accent, data.prefs.reduceMotion) {
                WidgetPicker(data, ::choose) {
                    startActivity(Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_LINK, "goals"))
                }
            }
        }
    }

    private fun choose(target: String) {
        lifecycleScope.launch {
            val glanceId = GlanceAppWidgetManager(this@TrackerConfigActivity).getGlanceIdBy(appWidgetId)
            updateAppWidgetState(this@TrackerConfigActivity, glanceId) { it[TrackerTargetKey] = target }
            TrackerWidget().update(this@TrackerConfigActivity, glanceId)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }
}
