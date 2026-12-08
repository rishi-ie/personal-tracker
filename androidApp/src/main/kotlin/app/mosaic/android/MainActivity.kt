package app.mosaic.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import app.mosaic.core.Now
import app.mosaic.ui.App
import app.mosaic.ui.Platform

class MainActivity : ComponentActivity(), Platform {
    private val link = mutableStateOf<String?>(null)
    private var pendingExport: String? = null
    private var pendingImport: ((String) -> Unit)? = null

    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val json = pendingExport ?: return@registerForActivityResult
        pendingExport = null
        if (uri != null) contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
    }

    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val cb = pendingImport ?: return@registerForActivityResult
        pendingImport = null
        if (uri != null) {
            val text = contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            if (text != null) cb(text)
        }
    }

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        link.value = intent?.getStringExtra(EXTRA_LINK)
        val store = MosaicApp.store(this)
        setContent {
            App(store, this, link.value) { link.value = null }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_LINK)?.let { link.value = it }
    }

    override fun exportData(json: String) {
        pendingExport = json
        exportLauncher.launch("mosaic-backup-${Now.today()}.json")
    }

    override fun importData(onText: (String) -> Unit) {
        pendingImport = onText
        importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
    }

    override fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onThemeResolved(dark: Boolean) {
        val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
        else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(style, style)
    }

    companion object {
        const val EXTRA_LINK = "link"
    }
}
