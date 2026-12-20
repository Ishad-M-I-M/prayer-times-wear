package com.prayertimes.wear.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.prayertimes.core.domain.PrayerTimelineEngine
import com.prayertimes.core.domain.TimelinePhase
import com.prayertimes.core.model.PrayerName
import com.prayertimes.core.model.PrayerReminderRule
import com.prayertimes.core.model.TimeFormatUtils
import com.prayertimes.wear.WearApp
import com.prayertimes.wear.alarm.WatchAlarmScheduler
import com.prayertimes.wear.complications.ComplicationUpdater
import com.prayertimes.wear.sync.WearSyncClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Best effort */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val app = application as WearApp
        setContent {
            MaterialTheme {
                WearPrayerScreen(app = app, onTestAlert = { label, prayerMs, token ->
                    startActivity(
                        Intent(this, ReminderAlertActivity::class.java).apply {
                            putExtra(WatchAlarmScheduler.EXTRA_LABEL, label)
                            putExtra(WatchAlarmScheduler.EXTRA_MINUTES_BEFORE, 12)
                            putExtra(WatchAlarmScheduler.EXTRA_PRAYER_TIME_MS, prayerMs)
                            putExtra(WatchAlarmScheduler.EXTRA_TOKEN, token)
                        }
                    )
                })
            }
        }
    }
}

@Composable
private fun WearPrayerScreen(
    app: WearApp,
    onTestAlert: (label: String, prayerMs: Long, token: String) -> Unit
) {
    val settings by app.settingsStore.settingsFlow.collectAsState(initial = com.prayertimes.core.model.AppSettings())
    val dismissedToken by app.settingsStore.dismissedPrayerTokenFlow.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val zoneId = remember(settings.zoneId) { app.prayerRepository.resolveZoneId(settings) }
    val now = Instant.ofEpochMilli(nowMillis)
    val todayDate = LocalDate.now(zoneId)
    val today = remember(todayDate, settings) { app.prayerRepository.resolveDayOfflineFirst(todayDate, settings) }
    val tomorrow = remember(todayDate, settings) { app.prayerRepository.resolveDayOfflineFirst(todayDate.plusDays(1), settings) }
    val snap = PrayerTimelineEngine.computeSnapshot(now, today, tomorrow, zoneId, settings, dismissedToken)

    val emerald = Color(0xFF10B981)
    val amber = Color(0xFFF59E0B)
    val accent = if (snap.phase == TimelinePhase.NORMAL) emerald else amber

    ScalingLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Prayer Times",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = today.sourceLabel,
                    fontSize = 11.sp,
                    color = Color(0xFF9CA3AF)
                )
            }
        }

        // Hero Countdown Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent, RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (snap.phase == TimelinePhase.REMINDER_ACTIVE) "REMINDER ACTIVE" else "NEXT PRAYER",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Text(
                        text = "${snap.nextLabel} · ${TimeFormatUtils.formatDuration(snap.timeUntilNext)}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // 6 Prayer Rows with Live Reminder Toggle
        items(PrayerName.entries) { prayer ->
            val rule = settings.reminderRules[prayer] ?: PrayerReminderRule(enabled = false, preReminderMinutes = 0)
            val isNext = snap.nextPrayer == prayer && !snap.rolledToTomorrow
            val timeStr = TimeFormatUtils.formatMinutes(today.minutesFor(prayer), settings.use24HourFormat)
            val label = prayer.labelForDate(todayDate, settings.fridayJumahMode)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isNext) Color(0xFF1F2B27) else Color(0xFF141617))
                    .border(1.dp, if (isNext) accent else Color(0xFF262A2C), RoundedCornerShape(16.dp))
                    .clickable {
                        scope.launch {
                            val updated = !rule.enabled
                            val nextOffset = if (updated && rule.preReminderMinutes == 0) 15 else rule.preReminderMinutes
                            app.settingsStore.updateSettings { s ->
                                val map = s.reminderRules.toMutableMap()
                                map[prayer] = rule.copy(enabled = updated, preReminderMinutes = nextOffset)
                                s.copy(reminderRules = map)
                            }
                            app.settingsStore.setDismissedPrayerToken(null)
                            WatchAlarmScheduler.rescheduleNext(app)
                            ComplicationUpdater.requestAll(app)
                            WearSyncClient.notifyPhoneReminderToggled(app, prayer, updated)
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    Text(
                        text = if (rule.enabled && rule.preReminderMinutes > 0) "$timeStr · -${rule.preReminderMinutes}m" else timeStr,
                        fontSize = 11.sp,
                        color = Color(0xFF9CA3AF)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (rule.enabled) accent else Color(0xFF3F3F46)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (rule.enabled) "✓" else "", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    scope.launch {
                        val ok = WearSyncClient.requestPhoneSync(app)
                        Toast.makeText(
                            app,
                            if (ok) "Sync requested from phone" else "Phone not connected (using offline data)",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F2937)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Sync with Phone", fontSize = 12.sp, color = Color.White)
            }
        }

        item {
            Button(
                onClick = { onTestAlert(snap.nextLabel, snap.nextInstant.toEpochMilli(), snap.token) },
                colors = ButtonDefaults.buttonColors(containerColor = amber.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Preview Alert", fontSize = 12.sp, color = amber)
            }
        }
    }
}
