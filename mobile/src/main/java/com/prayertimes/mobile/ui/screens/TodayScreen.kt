package com.prayertimes.mobile.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prayertimes.core.domain.TimelinePhase
import com.prayertimes.core.model.PrayerName
import com.prayertimes.core.model.TimeFormatUtils
import com.prayertimes.mobile.ui.MainUiState
import com.prayertimes.mobile.ui.theme.PrayerColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    state: MainUiState,
    onPrayerOffset: (PrayerName, Int) -> Unit,
    onPrayerAtTime: (PrayerName, Boolean) -> Unit,
    onOpenWatchTab: () -> Unit
) {
    val today = state.today
    val snap = state.snapshot
    val settings = state.settings
    var expandedPrayer by remember { mutableStateOf<PrayerName?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${settings.locationName} · ${today?.sourceLabel ?: "Loading"}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = today?.dateIso ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    onClick = onOpenWatchTab,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.watchInfo.connected) PrayerColors.Emerald
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                        )
                        Text(
                            text = if (state.watchInfo.connected) "Watch Synced" else "Watch Offline",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        // Hero Next Prayer Card
        if (snap != null && today != null) {
            item {
                val isAlert = snap.phase != TimelinePhase.NORMAL
                val accent = if (isAlert) PrayerColors.Amber else MaterialTheme.colorScheme.primary
                val container = if (isAlert) {
                    PrayerColors.Amber.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                }
                val ratio = if (snap.phase == TimelinePhase.REMINDER_ACTIVE) {
                    snap.reminderProgressRemaining
                } else if (snap.phase == TimelinePhase.PRAYER_NOW) {
                    1f
                } else {
                    snap.progressElapsed
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = container),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = when (snap.phase) {
                                TimelinePhase.PRAYER_NOW -> "PRAYER TIME NOW"
                                TimelinePhase.REMINDER_ACTIVE -> "REMINDER ACTIVE"
                                TimelinePhase.NORMAL -> "NEXT PRAYER"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = snap.nextLabel,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = TimeFormatUtils.formatMinutes(
                                        (if (snap.rolledToTomorrow) state.tomorrow else today)
                                            ?.minutesFor(snap.nextPrayer) ?: 0,
                                        settings.use24HourFormat
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (snap.phase == TimelinePhase.PRAYER_NOW) {
                                        "Now"
                                    } else {
                                        TimeFormatUtils.formatDuration(
                                            snap.timeUntilNext,
                                            showSecondsWhenUnderHour = true
                                        )
                                    },
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                                Text(
                                    text = if (snap.phase == TimelinePhase.REMINDER_ACTIVE) {
                                        "Watch face counting down"
                                    } else if (snap.nextRule.enabled && snap.nextRule.preReminderMinutes > 0) {
                                        "Reminder ${snap.nextRule.preReminderMinutes}m before"
                                    } else {
                                        "No pre-reminder"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Progress Bar with Reminder Marker
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(ratio.coerceIn(0f, 1f))
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(accent)
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "TODAY'S SCHEDULE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Tap any row to edit",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (today != null) {
            val todayDate = today.localDate()
            items(PrayerName.entries) { prayer ->
                val isNext = snap?.nextPrayer == prayer && snap.rolledToTomorrow == false
                val rule = settings.effectiveRule(prayer, todayDate)
                val expanded = expandedPrayer == prayer
                val label = prayer.labelForDate(todayDate, settings.fridayJumahMode)
                val asrSuffix = if (prayer == PrayerName.ASR) " (${settings.madhab.displayName})" else ""
                val accent = if (isNext && snap?.phase == TimelinePhase.REMINDER_ACTIVE) {
                    PrayerColors.Amber
                } else {
                    MaterialTheme.colorScheme.primary
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isNext) {
                            accent.copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = BorderStroke(1.dp, if (isNext) accent else MaterialTheme.colorScheme.outline)
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedPrayer = if (expanded) null else prayer }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$label$asrSuffix",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = when {
                                            !rule.enabled -> "Off"
                                            rule.preReminderMinutes > 0 -> "-${rule.preReminderMinutes}m"
                                            else -> "At time"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (rule.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = TimeFormatUtils.formatMinutes(today.minutesFor(prayer), settings.use24HourFormat),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        AnimatedVisibility(visible = expanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                Text(
                                    text = "Pre-prayer reminder (syncs to Watch)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(0, 5, 10, 15, 20, 30, 45).forEach { mins ->
                                        val selected = (mins == 0 && !rule.enabled) || (rule.enabled && rule.preReminderMinutes == mins)
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onPrayerOffset(prayer, mins) },
                                            label = { Text(if (mins == 0) "Off" else "-${mins}m") }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Alert at exact prayer time", style = MaterialTheme.typography.bodySmall)
                                    Checkbox(
                                        checked = rule.alertAtPrayerTime,
                                        onCheckedChange = { onPrayerAtTime(prayer, it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
