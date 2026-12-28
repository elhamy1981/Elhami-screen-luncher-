package com.cherokee.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cherokee.launcher.data.AppInfo
import com.cherokee.launcher.data.AppRepo
import com.cherokee.launcher.data.DriveInfo
import com.cherokee.launcher.data.ObdManager
import com.cherokee.launcher.data.Prefs
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Built-in Home card: clock, GPS speed, heading, street and a Maps shortcut. */
@Composable
fun DriveCard(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val drive by DriveInfo.state.collectAsState()
    val obd by ObdManager.data.collectAsState()
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000) } }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEE, d MMM", Locale.getDefault()) }

    Column(
        modifier
            .background(UC.Panel, RoundedCornerShape(6.dp))
            .border(1.dp, UC.Border, RoundedCornerShape(6.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(timeFmt.format(now), color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
            Text(dateFmt.format(now), color = UC.Muted, fontSize = 16.sp)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(drive.speedKmh.toString(), color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Bold)
            Text("km/h   " + drive.heading, color = UC.Muted, fontSize = 18.sp)
            val extra = listOfNotNull(
                obd.rpm?.let { "$it rpm" },
                obd.coolant?.let { "$it\u00B0C coolant" }
            ).joinToString("  |  ")
            if (extra.isNotEmpty()) Text(extra, color = UC.Muted, fontSize = 14.sp)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(drive.place, color = Color.White, fontSize = 16.sp, maxLines = 2)
            Spacer(Modifier.height(8.dp))
            Button(onClick = {
                val pkg = Prefs.get(ctx, "nav") ?: "com.google.android.apps.maps"
                AppRepo.launch(ctx, pkg)
            }) { Text("Open Maps") }
        }
    }
}

/** Built-in Home card: live OBD values. Connect from the OBD tab. */
@Composable
fun ObdCard(modifier: Modifier = Modifier) {
    val obd by ObdManager.data.collectAsState()
    Column(
        modifier
            .background(UC.Panel, RoundedCornerShape(6.dp))
            .border(1.dp, UC.Border, RoundedCornerShape(6.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        Text("OBD", color = UC.Muted, fontSize = 16.sp)
        Text((obd.rpm?.toString() ?: "--") + " rpm", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Text((obd.coolant?.toString() ?: "--") + "\u00B0C coolant", color = Color.White, fontSize = 22.sp)
        Text("Fuel " + (obd.fuel?.toString() ?: "--") + "%", color = Color.White, fontSize = 22.sp)
        Text((obd.voltage?.toString() ?: "--") + " V", color = Color.White, fontSize = 22.sp)
        Text(obd.status, color = UC.Muted, fontSize = 14.sp)
    }
}

/** Launcher settings: choose the app for each tab, floating bar, Android settings, reset Home. */
@Composable
fun SettingsDialog(apps: List<AppInfo>, onDismiss: () -> Unit, onOverlayChanged: () -> Unit) {
    val ctx = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    var pickKey by remember { mutableStateOf<String?>(null) }
    var overlayOn by remember { mutableStateOf(Prefs.get(ctx, "overlay_off") == null) }
    val slots = listOf("media" to "Media app", "comfort" to "Comfort app", "nav" to "Navigation app", "carplay" to "CarPlay app")

    fun openSystem(i: Intent) {
        try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Launcher settings") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((key, title) in slots) {
                    val pkg = Prefs.get(ctx, key)
                    val label = apps.firstOrNull { it.pkg == pkg }?.label ?: "Not set"
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(title)
                        OutlinedButton(onClick = { pickKey = key }) { Text(label + (if (version < 0) "" else "")) }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Floating bar over apps")
                    Switch(checked = overlayOn, onCheckedChange = { on ->
                        overlayOn = on
                        Prefs.set(ctx, "overlay_off", if (on) null else "1")
                        onOverlayChanged()
                    })
                }
                Button(onClick = {
                    openSystem(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + ctx.packageName)))
                }) { Text("Allow display over other apps") }
                Button(onClick = { openSystem(Intent(Settings.ACTION_SETTINGS)) }) { Text("Android settings") }
                OutlinedButton(onClick = {
                    for (i in 0..5) { Prefs.remove(ctx, "slot_type_$i"); Prefs.remove(ctx, "widget_$i") }
                    onDismiss()
                }) { Text("Reset Home layout") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
    pickKey?.let { k ->
        AppPickerDialog(apps, "Choose app", { pickKey = null }) {
            Prefs.set(ctx, k, it.pkg); version++; pickKey = null
        }
    }
}
