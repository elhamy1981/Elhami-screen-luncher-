package com.cherokee.launcher.ui

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.cherokee.launcher.data.Prefs

/**
 * Home: 3 swipeable pages x 2 slots. Each slot can hold an Android widget, the Drive card or the OBD card.
 * Tap an empty slot to add; long-press a filled slot to remove.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(host: AppWidgetHost) {
    val ctx = LocalContext.current
    val mgr = remember { AppWidgetManager.getInstance(ctx) }
    var version by remember { mutableIntStateOf(0) }
    var pendingSlot by remember { mutableIntStateOf(-1) }
    var pendingId by remember { mutableIntStateOf(-1) }
    var chooseSlot by remember { mutableIntStateOf(-1) }
    var removeSlot by remember { mutableIntStateOf(-1) }

    fun slotType(slot: Int): String {
        Prefs.get(ctx, "slot_type_$slot")?.let { return it }
        if (slot != 0 && Prefs.getInt(ctx, "widget_$slot") >= 0) return "widget"
        return if (slot == 0) "drive" else "empty"
    }
    var pickerSlot by remember { mutableIntStateOf(-1) }

    fun finish(slot: Int, id: Int) {
        Prefs.setInt(ctx, "widget_$slot", id)
        Prefs.set(ctx, "slot_type_$slot", "widget")
        version++
    }

    val configLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) finish(pendingSlot, pendingId)
        else { host.deleteAppWidgetId(pendingId); Toast.makeText(ctx, "Widget setup cancelled", Toast.LENGTH_SHORT).show() }
    }

    fun afterBound(slot: Int, id: Int) {
        val info = mgr.getAppWidgetInfo(id)
        if (info == null) {
            host.deleteAppWidgetId(id)
            Toast.makeText(ctx, "Widget could not be bound", Toast.LENGTH_LONG).show()
            return
        }
        if (info.configure != null) {
            try {
                configLauncher.launch(
                    Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setComponent(info.configure)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                )
                return
            } catch (e: Exception) {
                Toast.makeText(ctx, "Added without its settings screen", Toast.LENGTH_SHORT).show()
            }
        }
        finish(slot, id)
    }

    val bindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) afterBound(pendingSlot, pendingId)
        else { host.deleteAppWidgetId(pendingId); Toast.makeText(ctx, "Widget permission denied", Toast.LENGTH_LONG).show() }
    }

    fun startWidget(slot: Int, provider: android.appwidget.AppWidgetProviderInfo) {
        pendingSlot = slot
        pendingId = host.allocateAppWidgetId()
        val ok = try { mgr.bindAppWidgetIdIfAllowed(pendingId, provider.provider) } catch (e: Exception) { false }
        if (ok) afterBound(slot, pendingId)
        else try {
            bindLauncher.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingId)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
            )
        } catch (e: Exception) {
            host.deleteAppWidgetId(pendingId)
            Toast.makeText(ctx, "This head unit cannot add widgets", Toast.LENGTH_LONG).show()
        }
    }

    fun addWidget(slot: Int) { pickerSlot = slot }

    val pager = rememberPagerState(pageCount = { 3 })
    Column(Modifier.fillMaxSize()) {
        HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
            Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (k in 0..1) {
                    val slot = page * 2 + k
                    val type = remember(version, slot) { slotType(slot) }
                    val id = remember(version, slot) { Prefs.getInt(ctx, "widget_$slot") }
                    val info = if (type == "widget" && id >= 0) mgr.getAppWidgetInfo(id) else null
                    val empty = type == "empty" || (type == "widget" && info == null)
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .combinedClickable(
                                onClick = { if (empty) chooseSlot = slot },
                                onLongClick = { if (!empty) removeSlot = slot }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (type == "drive") {
                            DriveCard(Modifier.fillMaxSize())
                        } else if (type == "obd") {
                            ObdCard(Modifier.fillMaxSize())
                        } else if (type == "trip") {
                            TripCard(Modifier.fillMaxSize())
                        } else if (type == "park") {
                            ParkCard(Modifier.fillMaxSize())
                        } else if (type == "comfort") {
                            ComfortCard(Modifier.fillMaxSize())
                        } else if (type == "radio") {
                            RadioCard(Modifier.fillMaxSize())
                        } else if (info != null) {
                            Box(
                                Modifier.fillMaxSize()
                                    .background(UC.Panel, RoundedCornerShape(6.dp))
                                    .border(1.dp, UC.Border, RoundedCornerShape(6.dp))
                            ) {
                                AndroidView(factory = { host.createView(it, id, info) }, modifier = Modifier.fillMaxSize().padding(6.dp))
                            }
                        } else {
                            Box(
                                Modifier.fillMaxSize()
                                    .background(UC.Panel, RoundedCornerShape(6.dp))
                                    .border(1.dp, UC.Border, RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Filled.Add, "Add", tint = Color.White, modifier = Modifier.size(48.dp))
                                    Text("Add Widget", color = Color.White, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.Center) {
            for (i in 0..2) {
                Box(
                    Modifier.padding(4.dp).size(8.dp)
                        .background(if (pager.currentPage == i) Color.White else UC.Border, CircleShape)
                )
            }
        }
    }

    if (pickerSlot >= 0) {
        val slot = pickerSlot
        val providers = remember {
            mgr.installedProviders.sortedBy { (it.loadLabel(ctx.packageManager) ?: "").lowercase() }
        }
        var pg by remember { mutableIntStateOf(0) }
        val per = 6
        val pages = maxOf(1, (providers.size + per - 1) / per)
        AlertDialog(
            onDismissRequest = { pickerSlot = -1 },
            title = { Text("Choose widget  ${pg + 1}/$pages") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(enabled = pg > 0, onClick = { pg-- }) { Text("Prev") }
                        TextButton(enabled = pg < pages - 1, onClick = { pg++ }) { Text("Next") }
                    }
                    for (p in providers.drop(pg * per).take(per)) {
                        Button(onClick = { pickerSlot = -1; startWidget(slot, p) }) {
                            Text((p.loadLabel(ctx.packageManager) ?: p.provider.shortClassName).take(34))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickerSlot = -1 }) { Text("Cancel") } }
        )
    }
    if (chooseSlot >= 0) {
        val slot = chooseSlot
        AlertDialog(
            onDismissRequest = { chooseSlot = -1 },
            title = { Text("Add to Home") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { chooseSlot = -1; addWidget(slot) }) { Text("Android widget") }
                    Button(onClick = {
                        Prefs.set(ctx, "slot_type_$slot", "drive"); chooseSlot = -1; version++
                    }) { Text("Drive card (speed, time, location, Maps)") }
                    Button(onClick = {
                        Prefs.set(ctx, "slot_type_$slot", "obd"); chooseSlot = -1; version++
                    }) { Text("OBD gauges") }
                    for ((k, label) in listOf("trip" to "Trip computer", "park" to "Parking spot", "comfort" to "Comfort panel", "radio" to "Radio stations")) {
                        Button(onClick = { Prefs.set(ctx, "slot_type_$slot", k); chooseSlot = -1; version++ }) { Text(label) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { chooseSlot = -1 }) { Text("Cancel") } }
        )
    }
    if (removeSlot >= 0) {
        val slot = removeSlot
        AlertDialog(
            onDismissRequest = { removeSlot = -1 },
            title = { Text("Remove this item from Home?") },
            confirmButton = {
                TextButton(onClick = {
                    val id = Prefs.getInt(ctx, "widget_$slot")
                    if (id >= 0) host.deleteAppWidgetId(id)
                    Prefs.remove(ctx, "widget_$slot")
                    Prefs.set(ctx, "slot_type_$slot", "empty")
                    removeSlot = -1; version++
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { removeSlot = -1 }) { Text("Cancel") } }
        )
    }
}
