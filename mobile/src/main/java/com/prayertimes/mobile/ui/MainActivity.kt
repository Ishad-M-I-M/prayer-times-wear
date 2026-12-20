package com.prayertimes.mobile.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.prayertimes.mobile.ui.screens.RemindersScreen
import com.prayertimes.mobile.ui.screens.SourceScreen
import com.prayertimes.mobile.ui.screens.TodayScreen
import com.prayertimes.mobile.ui.screens.WatchHubScreen
import com.prayertimes.mobile.ui.theme.PrayerTimesTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PrayerTimesTheme {
                PrayerTimesAppRoot(viewModel)
            }
        }
    }
}

@Composable
private fun PrayerTimesAppRoot(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            viewModel.detectGpsLocation()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatus()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Outlined.WbSunny, contentDescription = "Today") },
                    label = { Text("Today") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Outlined.Notifications, contentDescription = "Reminders") },
                    label = { Text("Reminders") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Outlined.LocationOn, contentDescription = "Source") },
                    label = { Text("Source") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Outlined.Watch, contentDescription = "Watch") },
                    label = { Text("Watch") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> TodayScreen(
                    state = state,
                    onPrayerOffset = viewModel::setPrayerOffset,
                    onPrayerAtTime = viewModel::setPrayerAtTime,
                    onOpenWatchTab = { selectedTab = 3 }
                )
                1 -> RemindersScreen(
                    state = state,
                    onRoutingChange = viewModel::setRouting,
                    onHapticChange = viewModel::setHaptics,
                    onFridayModeChange = viewModel::setFridayMode,
                    onShowCountdownChange = viewModel::setShowCountdownOnWatchFace,
                    onPrayerEnabled = viewModel::setPrayerEnabled,
                    onPrayerOffset = viewModel::setPrayerOffset,
                    onPrayerAtTime = viewModel::setPrayerAtTime
                )
                2 -> SourceScreen(
                    state = state,
                    onSourceModeChange = viewModel::setSourceMode,
                    onDetectGps = {
                        val hasFine = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        val hasCoarse = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasFine || hasCoarse) {
                            viewModel.detectGpsLocation()
                        } else {
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    onAcjuZoneChange = viewModel::setAcjuZone,
                    onMadhabChange = viewModel::setMadhab,
                    onElevationChange = viewModel::setElevationBand,
                    onCalcMethodChange = viewModel::setCalcMethod,
                    onRefreshAlAdhan = viewModel::refreshRemoteMonth,
                    onTestCustomEndpoint = viewModel::testCustomEndpoint,
                    onApplyCustomEndpoint = viewModel::applyCustomEndpoint
                )
                3 -> WatchHubScreen(
                    state = state,
                    onSyncNow = viewModel::syncToWatchNow,
                    onOpenWatchFace = viewModel::openWatchFaceOnWatch,
                    onUse24HourChange = viewModel::setUse24Hour
                )
            }
        }
    }
}
