package com.projo.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import com.projo.launcher.ui.LauncherHomeScreen
import com.projo.launcher.ui.LauncherViewModel
import com.projo.launcher.ui.LocalUiSound
import com.projo.launcher.ui.ProjoColors

class MainActivity : ComponentActivity() {

    private val vm: LauncherViewModel by viewModels()

    private val pkgReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            vm.refreshAll()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        registerReceiver(pkgReceiver, filter)

        setContent {
            CompositionLocalProvider(LocalUiSound provides vm.soundEngine) {
                MaterialTheme(
                    colorScheme = darkColorScheme(
                        primary = ProjoColors.Accent,
                        secondary = ProjoColors.FocusAmber,
                        background = ColorBackground,
                        surface = ProjoColors.Surface
                    )
                ) {
                    BackHandler(enabled = true) { }
                    LauncherHomeScreen(vm = vm)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshAll()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pkgReceiver) }
        super.onDestroy()
    }

    companion object {
        private val ColorBackground = androidx.compose.ui.graphics.Color(0xFF05070B)
    }
}
