package com.cherokee.launcher

import android.Manifest
import android.appwidget.AppWidgetHost
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cherokee.launcher.data.AppRepo
import com.cherokee.launcher.ui.*

class MainActivity : ComponentActivity() {
    private lateinit var host: AppWidgetHost
    private var pendingTab by mutableStateOf<String?>(null)
    private var nonce by mutableIntStateOf(0)
    private val locPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) com.cherokee.launcher.data.DriveInfo.start(this)
    }

    private fun handleIntent(i: Intent?) {
        val t = i?.getStringExtra("tab") ?: return
        pendingTab = t
        nonce++
    }

    private fun ensureOverlay() {
        if (com.cherokee.launcher.data.Prefs.get(this, "overlay_off") != null) {
            stopService(Intent(this, OverlayBarService::class.java))
            return
        }
        if (Settings.canDrawOverlays(this)) {
            startService(Intent(this, OverlayBarService::class.java))
        } else if (com.cherokee.launcher.data.Prefs.get(this, "overlay_asked") == null) {
            com.cherokee.launcher.data.Prefs.set(this, "overlay_asked", "1")
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } catch (e: Exception) {
                Toast.makeText(this, "Enable Display over other apps for Cherokee Launcher in Settings > Apps", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        host = AppWidgetHost(this, 1024)
        com.cherokee.launcher.data.Prefs.get(this, "obd_target")?.let {
            runCatching { com.cherokee.launcher.data.ObdManager.connect(this, it) }
        }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            com.cherokee.launcher.data.DriveInfo.start(this)
        } else locPerm.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        handleIntent(intent)
        setContent {
            val ctx = LocalContext.current
            var tab by remember { mutableStateOf(Tab.Home) }
            var apps by remember { mutableStateOf(emptyList<com.cherokee.launcher.data.AppInfo>()) }
            LaunchedEffect(Unit) { apps = AppRepo.load(ctx) }
            LaunchedEffect(pendingTab) {
                pendingTab?.let { n -> Tab.values().firstOrNull { it.name == n }?.let { tab = it }; pendingTab = null }
            }
            LaunchedEffect(tab) { OverlayBarService.markCurrent(tab.name) }

            var panel by remember { mutableStateOf(false) }
            var settings by remember { mutableStateOf(false) }
            Box(Modifier.fillMaxSize().background(UC.Background)) {
            Column(Modifier.fillMaxSize()) {
                StatusBar(onToggle = { panel = !panel }, onOpen = { panel = true }, onSettings = { settings = true })
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    key(nonce) { when (tab) {
                        Tab.Home -> HomeScreen(host)
                        Tab.Media -> LaunchSlotScreen("media", "Media", apps)
                        Tab.Comfort -> LaunchSlotScreen("comfort", "Comfort / Climate", apps)
                        Tab.Obd -> ObdScreen()
                        Tab.Nav -> LaunchSlotScreen("nav", "Navigation", apps)
                        Tab.CarPlay -> LaunchSlotScreen("carplay", "CarPlay", apps)
                        Tab.Vehicle -> VehicleScreen(apps)
                        Tab.Apps -> AppsScreen(apps)
                    } }
                }
                BottomBar(tab) { tab = it; panel = false }
            }
            Column(Modifier.padding(top = 44.dp)) { ShortcutsPanel(panel, apps) { panel = false } }
            if (settings) SettingsDialog(apps, { settings = false }) { ensureOverlay() }
            }
        }
    }

    override fun onStart() {
        super.onStart(); host.startListening()
        ensureOverlay()
        OverlayBarService.setVisible(false)
    }
    override fun onStop() {
        super.onStop(); host.stopListening()
        OverlayBarService.setVisible(true)
    }
}
