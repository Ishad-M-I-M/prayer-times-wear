package com.prayertimes.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prayertimes.core.model.AlertRouting
import com.prayertimes.core.model.PrayerName
import com.prayertimes.core.model.PrayerReminderRule
import com.prayertimes.core.model.WatchHapticPattern
import com.prayertimes.mobile.ui.MainUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemindersScreen(
    state: MainUiState,
    onRoutingChange: (AlertRouting) -> Unit,
    onHapticChange: (WatchHapticPattern) -> Unit,
    onFridayModeChange: (Boolean) -> Unit,
    onShowCountdownChange: (Boolean) -> Unit,
    onPrayerEnabled: (PrayerName, Boolean) -> Unit,
    onPrayerOffset: (PrayerName, Int) -> Unit,
    onPrayerAtTime: (PrayerName, Boolean) -> Unit
) {
    val settings = state.settings

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Reminders & Watch Alerts",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        // Alert Routing
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ALERT ROUTING",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AlertRouting.entries.forEach { routing ->
                            FilterChip(
                                selected = settings.routing == routing,
                                onClick = { onRoutingChange(routing) },
                                label = { Text(routing.displayName) }
                            )
                        }
                    }
                    Text(
                        text = settings.routing.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Special Watch Options
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Friday Jumu'ah Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Uses Jumu'ah label & min ${settings.fridayJumahPreReminderMinutes}m reminder on Fridays",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = settings.fridayJumahMode, onCheckedChange = onFridayModeChange)
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Countdown on Watch Face", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Switch outer ring & hero pill to amber during reminder window",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = settings.showCountdownOnWatchFace, onCheckedChange = onShowCountdownChange)
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    Text("Watch Haptic Pattern", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WatchHapticPattern.entries.forEach { pattern ->
                            FilterChip(
                                selected = settings.hapticPattern == pattern,
                                onClick = { onHapticChange(pattern) },
                                label = { Text(pattern.displayName) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "PER-PRAYER RULES",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(PrayerName.entries) { prayer ->
            val rule = settings.reminderRules[prayer] ?: PrayerReminderRule(enabled = false, preReminderMinutes = 0)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(prayer.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = when {
                                    !rule.enabled -> "Disabled"
                                    rule.preReminderMinutes > 0 -> "${rule.preReminderMinutes}m pre-reminder countdown"
                                    else -> "Exact prayer time only"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = rule.enabled, onCheckedChange = { onPrayerEnabled(prayer, it) })
                    }

                    if (rule.enabled) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(5, 10, 15, 20, 30, 45).forEach { mins ->
                                FilterChip(
                                    selected = rule.preReminderMinutes == mins,
                                    onClick = { onPrayerOffset(prayer, mins) },
                                    label = { Text("${mins}m") }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Alert at exact prayer time", style = MaterialTheme.typography.bodySmall)
                            Checkbox(checked = rule.alertAtPrayerTime, onCheckedChange = { onPrayerAtTime(prayer, it) })
                        }
                    }
                }
            }
        }
    }
}
