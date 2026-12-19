package com.jsnu.laundry

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jsnu.laundry.system.AlarmHelper
import com.jsnu.laundry.system.LaunchHaierHelper
import com.jsnu.laundry.ui.MainScreen
import com.jsnu.laundry.ui.StationPicker
import androidx.compose.runtime.LaunchedEffect
import com.jsnu.laundry.ui.theme.JSNULaundryTheme
import com.jsnu.laundry.viewmodel.LaundryViewModel
import com.jsnu.laundry.watch.PollWorker

class MainActivity : ComponentActivity() {

    private val viewModel: LaundryViewModel by viewModels()

    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleWidgetIntent(intent)
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val darkTheme = when (state.pref.themeMode) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }
            JSNULaundryTheme(darkTheme = darkTheme) {
                when {
                    !state.prefsReady -> Unit
                    state.pref.watchPoints.isEmpty() -> StationPicker(onPick = viewModel::addPoint)
                    else -> {
                        LaunchedEffect(Unit) {
                            PollWorker.schedule(this@MainActivity)
                            if (!state.pref.hasSeenOnboarding) {
                                viewModel.setOnboardingDone()
                                maybeRequestNotifPermission()
                            }
                        }
                        MainScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWidgetIntent(intent)
    }

    /**
     * 桌面卡片按钮通过 PendingIntent.getActivity 打开本页并携带 action，
     * 在此统一处理（比 BroadcastReceiver 在 ColorOS 上更可靠，不会被后台限制拦截）。
     */
    private fun handleWidgetIntent(intent: Intent?) {
        val action = intent?.getStringExtra(EXTRA_WIDGET_ACTION) ?: return
        when (action) {
            ACTION_REFRESH -> viewModel.manualRefresh()
            ACTION_TOGGLE_WATCH -> viewModel.toggleWatch()
            ACTION_LAUNCH_HAIER -> {
                LaunchHaierHelper.launch(this)
                finish()
            }
            ACTION_WIDGET_ALARM -> {
                val tracked = viewModel.uiState.value.pref.trackedIds
                val device = viewModel.uiState.value.devices.firstOrNull { it.id in tracked }
                if (device != null) {
                    AlarmHelper.createAlarm(this, device.finishTime, "${device.name} · 洗完")
                }
            }
            ACTION_CANCEL_TRACK -> {
                val tracked = viewModel.uiState.value.pref.trackedIds
                val device = viewModel.uiState.value.devices.firstOrNull { it.id in tracked }
                if (device != null) viewModel.toggleTracked(device.id)
            }
        }
        intent.removeExtra(EXTRA_WIDGET_ACTION)
    }

    private fun maybeRequestNotifPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    companion object {
        const val EXTRA_WIDGET_ACTION = "widget_action"
        const val ACTION_REFRESH = "refresh"
        const val ACTION_TOGGLE_WATCH = "toggle_watch"
        const val ACTION_LAUNCH_HAIER = "launch_haier"
        const val ACTION_WIDGET_ALARM = "widget_alarm"
        const val ACTION_CANCEL_TRACK = "cancel_track"
    }
}
