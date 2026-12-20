package com.prayertimes.wear.ui

import android.app.NotificationManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.prayertimes.core.model.TimeFormatUtils
import com.prayertimes.wear.WearApp
import com.prayertimes.wear.alarm.WatchAlarmReceiver
import com.prayertimes.wear.alarm.WatchAlarmScheduler
import com.prayertimes.wear.complications.ComplicationUpdater
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderAlertActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val label = intent.getStringExtra(WatchAlarmScheduler.EXTRA_LABEL) ?: "Prayer"
        val minsBefore = intent.getIntExtra(WatchAlarmScheduler.EXTRA_MINUTES_BEFORE, 0)
        val prayerTimeMs = intent.getLongExtra(WatchAlarmScheduler.EXTRA_PRAYER_TIME_MS, System.currentTimeMillis())
        val token = intent.getStringExtra(WatchAlarmScheduler.EXTRA_TOKEN).orEmpty()

        val zdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(prayerTimeMs), ZoneId.systemDefault())
        val timeText = TimeFormatUtils.formatMinutes(zdt.hour * 60 + zdt.minute, false)
        val headline = if (minsBefore > 0) "$label in ${minsBefore}m" else "$label Time Now"

        val app = application as WearApp

        setContent {
            MaterialTheme {
                AlertScreen(
                    headline = headline,
                    timeText = timeText,
                    onSnooze = {
                        getSystemService(NotificationManager::class.java)?.cancel(WatchAlarmReceiver.NOTIF_ID)
                        WatchAlarmScheduler.scheduleSnooze(this, label, prayerTimeMs, token, 5)
                        finish()
                    },
                    onDismiss = {
                        getSystemService(NotificationManager::class.java)?.cancel(WatchAlarmReceiver.NOTIF_ID)
                        app.appScope.launch {
                            if (token.isNotEmpty()) {
                                app.settingsStore.setDismissedPrayerToken(token)
                            }
                            ComplicationUpdater.requestAll(app)
                        }
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
private fun AlertScreen(
    headline: String,
    timeText: String,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    val amber = Color(0xFFF59E0B)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(amber.copy(alpha = 0.2f))
                .border(2.dp, amber, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("!", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = amber)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = headline,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            text = timeText,
            fontSize = 13.sp,
            color = Color(0xFFD1D5DB)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF27272A))
                        .border(1.dp, Color(0xFF52525B), CircleShape)
                        .clickable(onClick = onSnooze),
                    contentAlignment = Alignment.Center
                ) {
                    Text("+5m", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text("Snooze", fontSize = 11.sp, color = Color(0xFFA1A1AA))
            }

            Spacer(modifier = Modifier.width(22.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(amber)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✓", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text("Dismiss", fontSize = 11.sp, color = Color(0xFFE5E7EB))
            }
        }
    }
}
