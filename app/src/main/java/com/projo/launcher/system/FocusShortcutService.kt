package com.projo.launcher.system

import android.accessibilityservice.AccessibilityService
import android.content.Intent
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
 * 1. Gardien d'accueil : intercepte la touche Home, le démarrage du service et l'apparition
 *    du launcher d'origine (MIUI TV / FallbackHome / LaunchBoard) pour afficher Projo Launcher.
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

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = LauncherPrefs(applicationContext)
        isRunning = true
        if (prefs.overrideStockLauncher) {
            mainHandler.postDelayed({ launchProjoHome(force = true) }, 300L)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!::prefs.isInitialized || !prefs.overrideStockLauncher) return

        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isEmpty() || pkg == packageName) return
        val cls = event.className?.toString().orEmpty()

        val isStockLauncher = pkg in STOCK_HOME_PACKAGES ||
            (pkg == "com.android.tv.settings" && cls.contains("FallbackHome", ignoreCase = true))

        if (isStockLauncher) {
            launchProjoHome(force = false)
        }
    }

    override fun onInterrupt() {
        mainHandler.removeCallbacksAndMessages(null)
    }

    override fun onDestroy() {
        isRunning = false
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

        // Interception directe de la touche HOME (contourne le verrouillage Xiaomi/Fengmi)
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

    private fun launchProjoHome(force: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastHomeRedirectTime < 400L) return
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
            runCatching { startActivity(intent) }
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
