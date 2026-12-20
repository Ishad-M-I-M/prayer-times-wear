package com.prayertimes.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prayertimes.core.data.acju.SriLankaZoneResolver
import com.prayertimes.core.model.AcjuElevationBand
import com.prayertimes.core.model.AsrMadhab
import com.prayertimes.core.model.CalcMethod
import com.prayertimes.core.model.CustomEndpointConfig
import com.prayertimes.core.model.PrayerSourceMode
import com.prayertimes.core.model.TimeFormatUtils
import com.prayertimes.mobile.ui.MainUiState

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SourceScreen(
    state: MainUiState,
    onSourceModeChange: (PrayerSourceMode) -> Unit,
    onDetectGps: () -> Unit,
    onAcjuZoneChange: (String) -> Unit,
    onMadhabChange: (AsrMadhab) -> Unit,
    onElevationChange: (AcjuElevationBand) -> Unit,
    onCalcMethodChange: (CalcMethod) -> Unit,
    onRefreshAlAdhan: () -> Unit,
    onTestCustomEndpoint: (CustomEndpointConfig) -> Unit,
    onApplyCustomEndpoint: (CustomEndpointConfig) -> Unit
) {
    val settings = state.settings
    var customDraft by remember(settings.customEndpoint) { mutableStateOf(settings.customEndpoint) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Location & Source",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(onClick = onDetectGps) {
                    Text("Detect GPS")
                }
            }
        }

        // Source Mode Selector
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    PrayerSourceMode.AUTO to "Auto",
                    PrayerSourceMode.ACJU_SRI_LANKA to "Sri Lanka (ACJU)",
                    PrayerSourceMode.ALADHAN_API to "Global (AlAdhan)",
                    PrayerSourceMode.CUSTOM_ENDPOINT to "Custom API",
                    PrayerSourceMode.OFFLINE_CALC to "Offline Calc"
                ).forEach { (mode, label) ->
                    FilterChip(
                        selected = settings.sourceMode == mode,
                        onClick = { onSourceModeChange(mode) },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Active Sri Lanka ACJU Config
        if (settings.sourceMode == PrayerSourceMode.ACJU_SRI_LANKA ||
            (settings.sourceMode == PrayerSourceMode.AUTO && state.effectiveMode == PrayerSourceMode.ACJU_SRI_LANKA)
        ) {
            item {
                var zoneExpanded by remember { mutableStateOf(false) }
                var elevExpanded by remember { mutableStateOf(false) }
                val activeZone = SriLankaZoneResolver.getZone(settings.acjuZoneId)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "ACJU Official Dataset (13 Zones × 366 Days · Offline)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )

                        ExposedDropdownMenuBox(
                            expanded = zoneExpanded,
                            onExpandedChange = { zoneExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = activeZone.displayLabel,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("ACJU Solar Zone") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = zoneExpanded) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            )
                            ExposedDropdownMenu(
                                expanded = zoneExpanded,
                                onDismissRequest = { zoneExpanded = false }
                            ) {
                                SriLankaZoneResolver.ZONES.forEach { zone ->
                                    DropdownMenuItem(
                                        text = { Text(zone.displayLabel) },
                                        onClick = {
                                            onAcjuZoneChange(zone.id)
                                            zoneExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Text("Asr Madhab", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AsrMadhab.entries.forEach { m ->
                                FilterChip(
                                    selected = settings.madhab == m,
                                    onClick = { onMadhabChange(m) },
                                    label = { Text(m.displayName) }
                                )
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = elevExpanded,
                            onExpandedChange = { elevExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = settings.elevationBand.displayName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Apartment / Elevation Adjustment") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = elevExpanded) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            )
                            ExposedDropdownMenu(
                                expanded = elevExpanded,
                                onDismissRequest = { elevExpanded = false }
                            ) {
                                AcjuElevationBand.entries.forEach { band ->
                                    DropdownMenuItem(
                                        text = { Text(band.displayName) },
                                        onClick = {
                                            onElevationChange(band)
                                            elevExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Global AlAdhan / Offline Calc Config
        if (settings.sourceMode == PrayerSourceMode.ALADHAN_API ||
            settings.sourceMode == PrayerSourceMode.OFFLINE_CALC ||
            (settings.sourceMode == PrayerSourceMode.AUTO && state.effectiveMode == PrayerSourceMode.ALADHAN_API)
        ) {
            item {
                var methodExpanded by remember { mutableStateOf(false) }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "${settings.locationName} (${String.format("%.3f", settings.latitude)}, ${String.format("%.3f", settings.longitude)})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )

                        ExposedDropdownMenuBox(
                            expanded = methodExpanded,
                            onExpandedChange = { methodExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = settings.calcMethod.displayName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Calculation Method") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = methodExpanded) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            )
                            ExposedDropdownMenu(
                                expanded = methodExpanded,
                                onDismissRequest = { methodExpanded = false }
                            ) {
                                CalcMethod.entries.forEach { method ->
                                    DropdownMenuItem(
                                        text = { Text(method.displayName) },
                                        onClick = {
                                            onCalcMethodChange(method)
                                            methodExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AsrMadhab.entries.forEach { m ->
                                FilterChip(
                                    selected = settings.madhab == m,
                                    onClick = { onMadhabChange(m) },
                                    label = { Text(m.displayName) }
                                )
                            }
                        }

                        if (settings.sourceMode != PrayerSourceMode.OFFLINE_CALC) {
                            Button(onClick = onRefreshAlAdhan, modifier = Modifier.fillMaxWidth()) {
                                Text("Cache Full Month for Offline Use")
                            }
                        }
                    }
                }
            }
        }

        // Custom Endpoint Editor
        if (settings.sourceMode == PrayerSourceMode.CUSTOM_ENDPOINT) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Custom REST Endpoint",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Supports {lat}, {lng}, {date}, {day}, {month}, {year}, {zone}, {method}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = customDraft.urlTemplate,
                            onValueChange = { customDraft = customDraft.copy(urlTemplate = it) },
                            label = { Text("URL Template") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = false
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = customDraft.headerName,
                                onValueChange = { customDraft = customDraft.copy(headerName = it) },
                                label = { Text("Header Name") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = customDraft.headerValue,
                                onValueChange = { customDraft = customDraft.copy(headerValue = it) },
                                label = { Text("Header Value") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }

                        Text("JSONPath Mapping", style = MaterialTheme.typography.labelMedium)
                        OutlinedTextField(
                            value = customDraft.fajrPath,
                            onValueChange = { customDraft = customDraft.copy(fajrPath = it) },
                            label = { Text("Fajr path") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = customDraft.sunrisePath,
                            onValueChange = { customDraft = customDraft.copy(sunrisePath = it) },
                            label = { Text("Sunrise path") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = customDraft.dhuhrPath,
                            onValueChange = { customDraft = customDraft.copy(dhuhrPath = it) },
                            label = { Text("Dhuhr path") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = customDraft.asrPath,
                            onValueChange = { customDraft = customDraft.copy(asrPath = it) },
                            label = { Text("Asr path") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = customDraft.maghribPath,
                            onValueChange = { customDraft = customDraft.copy(maghribPath = it) },
                            label = { Text("Maghrib path") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = customDraft.ishaPath,
                            onValueChange = { customDraft = customDraft.copy(ishaPath = it) },
                            label = { Text("Isha path") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onTestCustomEndpoint(customDraft) },
                                enabled = !state.isTestingEndpoint,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (state.isTestingEndpoint) "Testing..." else "Test & Preview")
                            }
                            Button(
                                onClick = { onApplyCustomEndpoint(customDraft) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Save & Sync")
                            }
                        }

                        state.customTestResult?.let { res ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (res.success) {
                                            "HTTP ${res.httpCode} OK · ${res.latencyMs}ms"
                                        } else {
                                            "Failed: ${res.errorMessage}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (res.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold
                                    )
                                    res.prayerDay?.let { day ->
                                        Text(
                                            text = "Fajr ${TimeFormatUtils.formatMinutes(day.fajr, false)} · " +
                                                "Dhuhr ${TimeFormatUtils.formatMinutes(day.dhuhr, false)} · " +
                                                "Asr ${TimeFormatUtils.formatMinutes(day.asr, false)} · " +
                                                "Maghrib ${TimeFormatUtils.formatMinutes(day.maghrib, false)} · " +
                                                "Isha ${TimeFormatUtils.formatMinutes(day.isha, false)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    if (res.rawSnippet.isNotBlank()) {
                                        Text(
                                            text = res.rawSnippet.take(260),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace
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
}
