package com.cherokee.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cherokee.launcher.data.AppInfo
import com.cherokee.launcher.data.AppRepo
import com.cherokee.launcher.data.DriveInfo
import com.cherokee.launcher.data.ObdManager
import com.cherokee.launcher.data.Prefs
import com.cherokee.launcher.OverlayBarService
import org.xmlpull.v1.XmlPullParser
import java.util.Locale as JLocale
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
            Text(drive.speedKmh.toString(), color = if (drive.overspeed) Color(0xFFFF4D4D) else Color.White, fontSize = 72.sp, fontWeight = FontWeight.Bold)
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
                val limits = listOf("0", "60", "80", "100", "120", "140")
                var limit by remember { mutableStateOf(Prefs.get(ctx, "speed_limit") ?: "0") }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Overspeed alert")
                    OutlinedButton(onClick = {
                        limit = limits[(limits.indexOf(limit) + 1) % limits.size]
                        Prefs.set(ctx, "speed_limit", limit)
                    }) { Text(if (limit == "0") "Off" else "$limit km/h") }
                }
                var night by remember { mutableStateOf(Prefs.get(ctx, "night_dim") == "1") }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Night dim (19:00 - 06:00)")
                    Switch(checked = night, onCheckedChange = {
                        night = it; Prefs.set(ctx, "night_dim", if (it) "1" else null); OverlayBarService.applyDim()
                    })
                }
                var level by remember { mutableStateOf(Prefs.get(ctx, "night_level") ?: "45") }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Night dim strength")
                    OutlinedButton(onClick = {
                        level = when (level) { "25" -> "45"; "45" -> "65"; else -> "25" }
                        Prefs.set(ctx, "night_level", level); OverlayBarService.applyDim()
                    }) { Text("$level%") }
                }
                var diag by remember { mutableStateOf(false) }
                OutlinedButton(onClick = { diag = true }) { Text("Diagnose AC and radio apps") }
                if (diag) DiagDialog { diag = false }
                var probe by remember { mutableStateOf(false) }
                OutlinedButton(onClick = { probe = true }) { Text("Probe AC service (read-only)") }
                if (probe) ProbeDialog { probe = false }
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

private fun findPkgByLabel(ctx: Context, match: (String) -> Boolean): List<String> {
    val pm = ctx.packageManager
    val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(q, 0)
        .filter { match(it.loadLabel(pm).toString().lowercase()) }
        .map { it.activityInfo.packageName }.distinct()
}

/** Reads a package's own manifest and lists components + intent actions, to find hidden control hooks. */
private fun manifestReport(ctx: Context, pkg: String): String {
    val sb = StringBuilder("== $pkg ==\n")
    try {
        val res = ctx.packageManager.getResourcesForApplication(pkg)
        val xml = res.assets.openXmlResourceParser("AndroidManifest.xml")
        val ns = "http://schemas.android.com/apk/res/android"
        var comp = ""
        var ev = xml.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                when (xml.name) {
                    "activity", "service", "receiver", "provider" -> {
                        comp = xml.getAttributeValue(ns, "name") ?: "?"
                        val exp = xml.getAttributeValue(ns, "exported")
                        sb.append(xml.name.take(3)).append(": ").append(comp.substringAfterLast('.'))
                            .append(if (exp == "true") " [exported]" else "").append('\n')
                    }
                    "action" -> {
                        val a = xml.getAttributeValue(ns, "name") ?: ""
                        if (a != "android.intent.action.MAIN") sb.append("    action ").append(a).append('\n')
                    }
                    "uses-permission" -> {
                        val a = xml.getAttributeValue(ns, "name") ?: ""
                        if (a.contains("car", true) || a.contains("vehicle", true) || a.contains("mcu", true) || a.contains("radio", true))
                            sb.append("perm ").append(a).append('\n')
                    }
                }
            }
            ev = xml.next()
        }
    } catch (e: Exception) {
        sb.append("cannot read: ").append(e.javaClass.simpleName).append('\n')
    }
    return sb.toString()
}

@Composable
fun DiagDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val text = remember {
        val pkgs = (findPkgByLabel(ctx) { it.contains("aircondition") || it.contains("air cond") || it == "radio" || it.contains("fm") || it.contains("radio") } +
            listOfNotNull(Prefs.get(ctx, "media"), Prefs.get(ctx, "comfort"))).distinct().take(4)
        if (pkgs.isEmpty()) "No AC or radio app found by name." else pkgs.joinToString("\n") { manifestReport(ctx, it) }.take(9000)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AC / radio apps") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).height(300.dp)) {
                Text(text, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = {
            TextButton(onClick = {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("diag", text))
            }) { Text("Copy") }
        }
    )
}

private fun cardMod(m: Modifier) = m
    .background(UC.Panel, RoundedCornerShape(6.dp))
    .border(1.dp, UC.Border, RoundedCornerShape(6.dp))
    .padding(16.dp)

/** Trip computer: distance, moving time, average and top speed from GPS. */
@Composable
fun TripCard(modifier: Modifier = Modifier) {
    val d by DriveInfo.state.collectAsState()
    Column(cardMod(modifier), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
        Text("TRIP", color = UC.Muted, fontSize = 16.sp)
        Text(String.format(JLocale.US, "%.1f km", d.tripKm), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
        val mins = d.moveSec / 60
        Text("Driving ${mins / 60}h ${mins % 60}m", color = Color.White, fontSize = 20.sp)
        Text("Avg ${d.avgKmh} km/h   Max ${d.maxKmh} km/h", color = Color.White, fontSize = 18.sp)
        OutlinedButton(onClick = { DriveInfo.resetTrip() }) { Text("Reset trip") }
    }
}

/** Saves where the car is parked and navigates back on foot. */
@Composable
fun ParkCard(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val d by DriveInfo.state.collectAsState()
    var saved by remember { mutableStateOf(Prefs.get(ctx, "park_pos")) }
    Column(cardMod(modifier), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
        Text("PARKING", color = UC.Muted, fontSize = 16.sp)
        val parts = saved?.split(",")
        if (parts != null && parts.size == 2) {
            val lat = parts[0].toDouble(); val lon = parts[1].toDouble()
            val res = FloatArray(1)
            if (d.hasFix) android.location.Location.distanceBetween(d.lat, d.lon, lat, lon, res)
            Text(if (d.hasFix) (if (res[0] >= 1000f) String.format(JLocale.US, "%.1f km away", res[0] / 1000f) else "${res[0].toInt()} m away") else "Saved",
                color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Button(onClick = {
                val i = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$lat,$lon&mode=w")).setPackage("com.google.android.apps.maps")
                try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { }
            }) { Text("Walk to car") }
            OutlinedButton(onClick = { Prefs.set(ctx, "park_pos", null); saved = null }) { Text("Clear") }
        } else {
            Text(if (d.hasFix) "Tap to save this spot" else "Waiting for GPS...", color = Color.White, fontSize = 18.sp)
            Button(enabled = d.hasFix, onClick = {
                val v = "${d.lat},${d.lon}"; Prefs.set(ctx, "park_pos", v); saved = v
            }) { Text("Save parking spot") }
        }
    }
}

/** Comfort quick panel: outside temperature, battery, clock, plus one-tap AC and radio. */
@Composable
fun ComfortCard(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val obd by ObdManager.data.collectAsState()
    Column(cardMod(modifier), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
        Text("COMFORT", color = UC.Muted, fontSize = 16.sp)
        Text((obd.ambient?.toString() ?: "--") + "\u00B0C outside", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text("Battery " + (obd.voltage?.toString() ?: "--") + " V", color = Color.White, fontSize = 20.sp)
        Button(onClick = {
            val pkg = Prefs.get(ctx, "comfort") ?: findPkgByLabel(ctx) { it == "aircondition" }.firstOrNull()
            if (pkg != null) AppRepo.launch(ctx, pkg)
        }) { Text("Open AC controls") }
    }
}

/** Radio card: your favourite stations as chips; tapping opens the radio app. */
@Composable
fun RadioCard(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var presets by remember { mutableStateOf((Prefs.get(ctx, "radio_presets") ?: "").split("|").filter { it.isNotBlank() }) }
    var adding by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    fun openRadio() { Prefs.get(ctx, "media")?.let { AppRepo.launch(ctx, it) } }
    Column(cardMod(modifier), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
        Text("RADIO", color = UC.Muted, fontSize = 16.sp)
        Button(onClick = { openRadio() }) { Text("Open radio") }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            for (row in presets.chunked(3)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (p in row) OutlinedButton(onClick = { openRadio() }) { Text(p) }
                }
            }
        }
        TextButton(onClick = { adding = true }) { Text("+ Add station") }
        if (presets.isNotEmpty()) TextButton(onClick = { presets = emptyList(); Prefs.set(ctx, "radio_presets", null) }) { Text("Clear stations") }
    }
    if (adding) {
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Station (e.g. 98.8 Channel)") },
            text = { OutlinedTextField(value = input, onValueChange = { input = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (input.isNotBlank() && presets.size < 9) {
                        presets = presets + input.trim()
                        Prefs.set(ctx, "radio_presets", presets.joinToString("|"))
                    }
                    input = ""; adding = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Cancel") } }
        )
    }
}

@Suppress("DEPRECATION")
private fun probeReport(ctx: Context): String {
    val sb = StringBuilder()
    sb.append("TWUtil: ").append(try { Class.forName("android.tw.john.TWUtil"); "present" } catch (e: Throwable) { "absent" }).append('\n')
    // AC app classes and their constants (command codes)
    try {
        val ai0 = ctx.packageManager.getApplicationInfo("com.tw.ac", 0)
        val names = dalvik.system.DexFile(ai0.sourceDir).entries().toList()
            .filter { it.startsWith("com.tw.ac") && !it.contains("\$R") && !it.endsWith(".R") }.sorted()
        val key = Regex("jeep|chrysler|dodge|cherokee|fiat|grand", RegexOption.IGNORE_CASE)
        val core = names.filter { !it.contains("Compatible") && !it.contains("$") }
        sb.append("-- AC classes: ").append(names.size).append(" total, car-specific --\n")
        sb.append(names.filter { key.containsMatchIn(it) }.joinToString(" ") { it.removePrefix("com.tw.ac.") }.ifBlank { "(none by name)" }).append('\n')
        sb.append("-- core classes --\n")
        sb.append(core.joinToString(" ") { it.removePrefix("com.tw.ac.") }.take(900)).append('\n')
        val cl0 = dalvik.system.PathClassLoader(ai0.sourceDir, ctx.classLoader)
        sb.append("-- AC constants --\n")
        var n = 0
        for (cn in names.filter { key.containsMatchIn(it) || it.endsWith("AirService") || it.endsWith("AirConditionActivity") || it.endsWith("AirReceiver") }) {
            if (n > 150) break
            val c = try { cl0.loadClass(cn) } catch (e: Throwable) { continue }
            val fs = try { c.declaredFields } catch (e: Throwable) { continue }
            for (f in fs) {
                if (n > 150) break
                val mod = f.modifiers
                if (!java.lang.reflect.Modifier.isStatic(mod) || !java.lang.reflect.Modifier.isFinal(mod)) continue
                if (f.type != Int::class.javaPrimitiveType && f.type != String::class.java) continue
                try { f.isAccessible = true; sb.append(cn.substringAfterLast('.')).append('.').append(f.name).append('=').append(f.get(null)).append('\n'); n++ } catch (e: Throwable) { }
            }
        }
    } catch (e: Throwable) { sb.append("AC dex: ").append(e.javaClass.simpleName).append('\n') }

    val latch = java.util.concurrent.CountDownLatch(1)
    var binder: IBinder? = null
    val conn = object : ServiceConnection {
        override fun onServiceConnected(n: ComponentName?, b: IBinder?) { binder = b; latch.countDown() }
        override fun onServiceDisconnected(n: ComponentName?) {}
    }
    val bindIntent = Intent("com.tw.ac.AirService.Bind").setPackage("com.tw.ac")
    val ok = try { ctx.bindService(bindIntent, conn, Context.BIND_AUTO_CREATE) } catch (e: Throwable) { sb.append("bind error: ").append(e.message).append('\n'); false }
    sb.append("bind: ").append(ok).append('\n')
    if (ok) {
        latch.await(5, java.util.concurrent.TimeUnit.SECONDS)
        val b = binder
        if (b == null) sb.append("no binder (timeout)\n") else {
            try {
                val desc = b.interfaceDescriptor ?: ""
                sb.append("descriptor: ").append(desc).append('\n')
                val ai = ctx.packageManager.getApplicationInfo("com.tw.ac", 0)
                val cl = dalvik.system.PathClassLoader(ai.sourceDir, ctx.classLoader)
                val iface = cl.loadClass(desc)
                val stub = cl.loadClass(desc + "\$Stub")
                val obj = stub.getMethod("asInterface", IBinder::class.java).invoke(null, b)
                for (m in iface.declaredMethods.sortedBy { it.name }) {
                    val sig = m.name + "(" + m.parameterTypes.joinToString(",") { t -> t.simpleName } + "):" + m.returnType.simpleName
                    var v = ""
                    if (m.parameterTypes.isEmpty() && (m.name.startsWith("get") || m.name.startsWith("is") || m.name.startsWith("query"))) {
                        v = try { " = " + m.invoke(obj) } catch (e: Throwable) { " ! " + (e.cause ?: e).javaClass.simpleName }
                    }
                    sb.append(sig).append(v).append('\n')
                }
            } catch (e: Throwable) { sb.append("probe error: ").append((e.cause ?: e).toString()).append('\n') }
        }
        try { ctx.unbindService(conn) } catch (e: Throwable) { }
    }
    return sb.toString()
}

@Composable
fun ProbeDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("Probing...") }
    var page by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { probeReport(ctx.applicationContext) }
    }
    val chunks = remember(text) {
        val out = ArrayList<String>()
        var cur = StringBuilder()
        for (ln in text.lines()) {
            val pieces = ln.chunked(70)
            for (pc in pieces) {
                if (cur.length + pc.length > 330) { out.add(cur.toString()); cur = StringBuilder() }
                cur.append(pc).append('\n')
            }
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        out
    }
    val pages = maxOf(1, chunks.size)
    if (page >= pages) page = pages - 1
    val shown = chunks.getOrElse(page) { "" }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AC probe  ${page + 1}/$pages") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(enabled = page > 0, onClick = { page-- }) { Text("Prev") }
                    OutlinedButton(enabled = page < pages - 1, onClick = { page++ }) { Text("Next") }
                }
                Spacer(Modifier.height(8.dp))
                Text(shown, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = {
            TextButton(onClick = {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("probe", text))
            }) { Text("Copy") }
        }
    )
}
