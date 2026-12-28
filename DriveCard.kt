package com.cherokee.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
