package com.projo.launcher.system

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.projo.launcher.MainActivity
import com.projo.launcher.data.LauncherPrefs
import com.projo.launcher.data.RemoteShortcutMode

/**
 * Service d'accessibilité double fonction (mode Xiaomi MIUI TV / FengOS sans root) :
 * 1. Gardien d'accueil :
 *    - Écoute ACTION_CLOSE_SYSTEM_DIALOGS (reason = homekey) pour un rebond immédiat sur Android 9.
 *    - Intercepte l'apparition de com.mitv.tvhome.pub (MainActivityUserMode / NewMyAppActivity),
 *      FallbackHome ou LaunchBoard via onAccessibilityEvent + rootInActiveWindow.
 *    - Intercepte aussi KEYCODE_HOME dans onKeyEvent lorsque le firmware le transmet.
 * 2. Mise au point en plein film : déclenche l'autofocus par raccourci télécommande sans quitter la vidéo.
 */
class FocusShortcutService : AccessibilityService() {

    private lateinit var prefs: LauncherPrefs
    private val mainHandler = Handler(Looper.getMainLooper())

    private var volUpDown = false
    private var volDownDown = false
    private var comboTriggered = false

    private var backLongTriggered = false
    private var lastTriggerTime = 0L
    private var lastHomeRedirectTime = 0L
    private var homeReceiverRegistered = false

    @Suppress("DEPRECATION")
    private val homeKeyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_CLOSE_SYSTEM_DIALOGS) return
            if (!::prefs.isInitialized || !prefs.overrideStockLauncher) return
            val reason = intent.getStringExtra("reason") ?: return
            if (reason == "homekey" || reason == "dream") {
                launchProjoHome(force = true)
                // Re-vérification courte au cas où com.mitv.tvhome.pub repasse devant juste après Home
                mainHandler.postDelayed({
                    if (isStockLauncherInForeground()) {
                        launchProjoHome(force = true)
                    }
                }, 220L)
            }
        }
    }

    private val comboRunnable = Runnable {
        if (volUpDown && volDownDown && !comboTriggered) {
            comboTriggered = true
            fireAutofocus()
        }
    }

    private val longBackRunnable = Runnable {
        backLongTriggered = true
        fireAutofocus()
    }

    @Suppress("DEPRECATION")
    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = LauncherPrefs(applicationContext)
        isRunning = true

        // Renforcement programmatique de la configuration du service (double sécurité sur Android 9 / MIUI TV)
        runCatching {
            val info = serviceInfo ?: AccessibilityServiceInfo()
            info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOWS_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            info.flags = info.flags or
                AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
            info.notificationTimeout = 50L
            serviceInfo = info
        }

        if (!homeReceiverRegistered) {
            runCatching {
                val filter = IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    registerReceiver(homeKeyReceiver, filter, RECEIVER_EXPORTED)
                } else {
                    registerReceiver(homeKeyReceiver, filter)
                }
                homeReceiverRegistered = true
            }
        }

        if (prefs.overrideStockLauncher) {
            mainHandler.postDelayed({ launchProjoHome(force = true) }, 250L)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!::prefs.isInitialized || !prefs.overrideStockLauncher) return

        val evType = event.eventType
        if (evType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            evType != AccessibilityEvent.TYPE_WINDOWS_CHANGED &&
            evType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            return
        }

        val eventPkg = event.packageName?.toString().orEmpty()
        val eventCls = event.className?.toString().orEmpty()
        if (eventPkg == packageName) return

        val rootPkg = runCatching { rootInActiveWindow?.packageName?.toString().orEmpty() }.getOrDefault("")
        if (rootPkg == packageName) return

        val hitByEvent = isStockHome(eventPkg, eventCls)
        val hitByRoot = rootPkg.isNotEmpty() && isStockHome(rootPkg, "")

        if (hitByEvent || hitByRoot) {
            launchProjoHome(force = false)
        }
    }

    override fun onInterrupt() {
        mainHandler.removeCallbacksAndMessages(null)
    }

    override fun onDestroy() {
        isRunning = false
        if (homeReceiverRegistered) {
            runCatching { unregisterReceiver(homeKeyReceiver) }
            homeReceiverRegistered = false
        }
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        val action = event.action

        // Mode apprentissage d'une touche dans les Réglages du Launcher
        val captureCb = keyCaptureCallback
        if (captureCb != null) {
            if (action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && !isNavigationKey(code)) {
                keyCaptureCallback = null
                mainHandler.post { captureCb(code) }
                return true
            }
            return false
        }

        // Interception directe de la touche HOME lorsque le firmware la relaie
        if (code == KeyEvent.KEYCODE_HOME && ::prefs.isInitialized && prefs.overrideStockLauncher) {
            if (action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                launchProjoHome(force = true)
            }
            return true
        }

        val mode = if (::prefs.isInitialized) prefs.remoteShortcutMode else RemoteShortcutMode.OFF
        if (mode == RemoteShortcutMode.OFF) return false

        when (mode) {
            RemoteShortcutMode.VOL_COMBO -> {
                if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) {
                    if (action == KeyEvent.ACTION_DOWN) {
                        if (code == KeyEvent.KEYCODE_VOLUME_UP) volUpDown = true
                        if (code == KeyEvent.KEYCODE_VOLUME_DOWN) volDownDown = true
                        if (volUpDown && volDownDown) {
                            mainHandler.removeCallbacks(comboRunnable)
                            mainHandler.postDelayed(comboRunnable, 420L)
                            return true
                        }
                    } else if (action == KeyEvent.ACTION_UP) {
                        if (code == KeyEvent.KEYCODE_VOLUME_UP) volUpDown = false
                        if (code == KeyEvent.KEYCODE_VOLUME_DOWN) volDownDown = false
                        mainHandler.removeCallbacks(comboRunnable)
                        if (comboTriggered) {
                            if (!volUpDown && !volDownDown) comboTriggered = false
                            return true
                        }
                    }
                }
                return false
            }

            RemoteShortcutMode.LONG_BACK -> {
                if (code == KeyEvent.KEYCODE_BACK) {
                    if (action == KeyEvent.ACTION_DOWN) {
                        if (event.repeatCount == 0) {
                            backLongTriggered = false
                            mainHandler.removeCallbacks(longBackRunnable)
                            mainHandler.postDelayed(longBackRunnable, 900L)
                        }
                        return true
                    } else if (action == KeyEvent.ACTION_UP) {
                        mainHandler.removeCallbacks(longBackRunnable)
                        if (!backLongTriggered) {
                            performGlobalAction(GLOBAL_ACTION_BACK)
                        }
                        backLongTriggered = false
                        return true
                    }
                }
                return false
            }

            RemoteShortcutMode.MENU_KEY -> {
                if (code in MENU_TRIGGER_KEYS) {
                    if (action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                        fireAutofocus()
                    }
                    return true
                }
                return false
            }

            RemoteShortcutMode.CUSTOM_KEY -> {
                val target = prefs.customKeyCode
                if (target != 0 && code == target) {
                    if (action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                        fireAutofocus()
                    }
                    return true
                }
                return false
            }

            RemoteShortcutMode.OFF -> return false
        }
    }

    private fun isStockHome(pkg: String, cls: String): Boolean {
        if (pkg.isEmpty()) return false
        if (pkg in STOCK_HOME_PACKAGES) return true
        if (pkg == "com.android.tv.settings" && cls.contains("FallbackHome", ignoreCase = true)) return true
        return false
    }

    private fun isStockLauncherInForeground(): Boolean {
        val rootPkg = runCatching { rootInActiveWindow?.packageName?.toString().orEmpty() }.getOrDefault("")
        return rootPkg != packageName && isStockHome(rootPkg, "")
    }

    private fun launchProjoHome(force: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastHomeRedirectTime < 350L) return
        lastHomeRedirectTime = now
        mainHandler.post {
            val intent = Intent(applicationContext, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                )
            }
            val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val sent = runCatching {
                PendingIntent.getActivity(applicationContext, 1001, intent, piFlags).send()
                true
            }.getOrDefault(false)
            if (!sent) {
                runCatching { startActivity(intent) }
            }
        }
    }

    private fun fireAutofocus() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastTriggerTime < 2500L) return
        lastTriggerTime = now
        mainHandler.post {
            ProjectorController.triggerAutoFocus(applicationContext)
        }
    }

    private fun isNavigationKey(code: Int): Boolean {
        return code == KeyEvent.KEYCODE_DPAD_UP ||
            code == KeyEvent.KEYCODE_DPAD_DOWN ||
            code == KeyEvent.KEYCODE_DPAD_LEFT ||
            code == KeyEvent.KEYCODE_DPAD_RIGHT ||
            code == KeyEvent.KEYCODE_DPAD_CENTER ||
            code == KeyEvent.KEYCODE_ENTER ||
            code == KeyEvent.KEYCODE_HOME ||
            code == KeyEvent.KEYCODE_POWER
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false

        @Volatile
        var keyCaptureCallback: ((Int) -> Unit)? = null

        private val STOCK_HOME_PACKAGES = setOf(
            "com.mitv.tvhome.pub",
            "com.mitv.tvhome",
            "com.formovie.launchboard",
            "cn.formovie.fengos.desktop",
            "com.fengmi.launcher",
            "com.google.android.tvlauncher"
        )

        private val MENU_TRIGGER_KEYS = setOf(
            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_INFO,
            KeyEvent.KEYCODE_TV,
            KeyEvent.KEYCODE_GUIDE,
            KeyEvent.KEYCODE_BOOKMARK
        )

        fun formatKeyCodeName(code: Int): String {
            if (code == 0) return "Aucune touche"
            return KeyEvent.keyCodeToString(code)
                .removePrefix("KEYCODE_")
                .replace('_', ' ')
        }
    }
}
