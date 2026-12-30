package com.projo.launcher.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.projo.launcher.audio.UiSoundEngine
import com.projo.launcher.data.*
import com.projo.launcher.system.HdmiInputSource
import com.projo.launcher.system.ProjectorController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LauncherUiState(
    val loading: Boolean = true,
    val allApps: List<AppItem> = emptyList(),
    val pinnedApps: List<AppItem> = emptyList(),
    val visibleApps: List<AppItem> = emptyList(),
    val hiddenApps: List<AppItem> = emptyList(),
    val inputs: List<HdmiInputSource> = emptyList(),
    val clockText: String = "",
    val dateText: String = "",
    val networkLabel: String = "",
    val networkOnline: Boolean = false,
    val uptimeMinutes: Int = 0,
    val lastRefocusElapsedMin: Int = -1,
    val warmupTargetMin: Int = 15,
    val showWarmupIndicator: Boolean = true,
    val showPatternOnFocus: Boolean = true,
    val overrideStockLauncher: Boolean = true,
    val hideBloat: Boolean = true,
    val theme: WallpaperTheme = WallpaperTheme.OLED_PURE,
    val soundProfile: SoundProfile = SoundProfile.WOOD_SOFT,
    val soundVolume: SoundVolumeLevel = SoundVolumeLevel.MEDIUM,
    val remoteShortcutMode: RemoteShortcutMode = RemoteShortcutMode.VOL_COMBO,
    val customKeyCode: Int = 0,
    val accessibilityEnabled: Boolean = false
) {
    val needsPostWarmupRefocus: Boolean
        get() = showWarmupIndicator &&
            uptimeMinutes >= warmupTargetMin &&
            lastRefocusElapsedMin < warmupTargetMin
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    val prefs = LauncherPrefs(appContext)
    val soundEngine = UiSoundEngine(appContext)

    private val _uiState = MutableStateFlow(
        LauncherUiState(
            warmupTargetMin = prefs.warmupMinutesTarget,
            showWarmupIndicator = prefs.showWarmupIndicator,
            showPatternOnFocus = prefs.showPatternOnFocus,
            overrideStockLauncher = prefs.overrideStockLauncher,
            hideBloat = prefs.hideXiaomiBloat,
            theme = prefs.wallpaperTheme,
            soundProfile = prefs.soundProfile,
            soundVolume = prefs.soundVolume,
            remoteShortcutMode = prefs.remoteShortcutMode,
            customKeyCode = prefs.customKeyCode,
            accessibilityEnabled = ProjectorController.isFocusShortcutServiceEnabled(appContext)
        )
    )
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private var rawApps: List<AppItem> = emptyList()

    init {
        soundEngine.configure(prefs.soundProfile, prefs.soundVolume)
        refreshAll()
        startClockLoop()
    }

    override fun onCleared() {
        soundEngine.release()
        super.onCleared()
    }

    private fun startClockLoop() {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.ENGLISH)
        val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.ENGLISH)
        viewModelScope.launch {
            while (true) {
                val now = Date()
                val (netLabel, online) = ProjectorController.getNetworkLabel(appContext)
                val upMin = (SystemClock.elapsedRealtime() / 60_000L).toInt()
                val accOk = ProjectorController.isFocusShortcutServiceEnabled(appContext)
                _uiState.value = _uiState.value.copy(
                    clockText = timeFmt.format(now),
                    dateText = dateFmt.format(now).replaceFirstChar { it.uppercase() },
                    networkLabel = netLabel,
                    networkOnline = online,
                    uptimeMinutes = upMin,
                    accessibilityEnabled = accOk
                )
                delay(12_000L)
            }
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            val apps = InstalledAppsLoader.loadAllLaunchableApps(appContext)
            val inputs = ProjectorController.loadHardwareInputs(appContext)
            rawApps = apps

            if (!prefs.hasInitializedDefaults) {
                val installedSet = apps.map { it.packageName }.toSet()
                val autoPinned = InstalledAppsLoader.AUTO_PIN_PRIORITY.filter { it in installedSet }.take(8)
                if (autoPinned.isNotEmpty()) {
                    prefs.pinnedPackages = autoPinned
                }
                prefs.hasInitializedDefaults = true
            }

            rebuildLists(inputs)
        }
    }

    private fun rebuildLists(inputs: List<HdmiInputSource> = _uiState.value.inputs) {
        val hiddenSet = prefs.hiddenPackages
        val hideBloat = prefs.hideXiaomiBloat
        val pinnedOrder = prefs.pinnedPackages

        val visible = rawApps.filter { app ->
            if (app.packageName in hiddenSet) return@filter false
            if (hideBloat && InstalledAppsLoader.isDefaultBloat(app.packageName) && app.packageName !in pinnedOrder) {
                return@filter false
            }
            true
        }

        val hidden = rawApps.filter { app -> app !in visible }
        val visibleByPkg = visible.associateBy { it.packageName }
        val pinned = pinnedOrder.mapNotNull { visibleByPkg[it] }

        _uiState.value = _uiState.value.copy(
            loading = false,
            allApps = rawApps,
            pinnedApps = pinned,
            visibleApps = visible,
            hiddenApps = hidden,
            inputs = inputs,
            warmupTargetMin = prefs.warmupMinutesTarget,
            showWarmupIndicator = prefs.showWarmupIndicator,
            showPatternOnFocus = prefs.showPatternOnFocus,
            overrideStockLauncher = prefs.overrideStockLauncher,
            hideBloat = hideBloat,
            theme = prefs.wallpaperTheme,
            soundProfile = prefs.soundProfile,
            soundVolume = prefs.soundVolume,
            remoteShortcutMode = prefs.remoteShortcutMode,
            customKeyCode = prefs.customKeyCode,
            accessibilityEnabled = ProjectorController.isFocusShortcutServiceEnabled(appContext)
        )
    }

    fun markRefocusTriggered() {
        val upMin = (SystemClock.elapsedRealtime() / 60_000L).toInt()
        _uiState.value = _uiState.value.copy(lastRefocusElapsedMin = upMin)
    }

    fun togglePin(packageName: String) {
        val cur = prefs.pinnedPackages.toMutableList()
        if (packageName in cur) {
            cur.remove(packageName)
        } else {
            cur.add(packageName)
            val hid = prefs.hiddenPackages.toMutableSet()
            if (hid.remove(packageName)) prefs.hiddenPackages = hid
        }
        prefs.pinnedPackages = cur
        rebuildLists()
    }

    fun movePinned(packageName: String, delta: Int) {
        val cur = prefs.pinnedPackages.toMutableList()
        val idx = cur.indexOf(packageName)
        if (idx < 0) return
        val next = (idx + delta).coerceIn(0, cur.lastIndex)
        if (next == idx) return
        val item = cur.removeAt(idx)
        cur.add(next, item)
        prefs.pinnedPackages = cur
        rebuildLists()
    }

    fun toggleHidden(packageName: String) {
        val hid = prefs.hiddenPackages.toMutableSet()
        if (packageName in hid) {
            hid.remove(packageName)
        } else {
            hid.add(packageName)
            val pin = prefs.pinnedPackages.toMutableList()
            if (pin.remove(packageName)) prefs.pinnedPackages = pin
        }
        prefs.hiddenPackages = hid
        rebuildLists()
    }

    fun unhideAll() {
        prefs.hiddenPackages = emptySet()
        rebuildLists()
    }

    fun setOverrideStockLauncher(enabled: Boolean) {
        prefs.overrideStockLauncher = enabled
        rebuildLists()
    }

    fun setHideBloat(enabled: Boolean) {
        prefs.hideXiaomiBloat = enabled
        rebuildLists()
    }

    fun setShowWarmup(enabled: Boolean) {
        prefs.showWarmupIndicator = enabled
        rebuildLists()
    }

    fun setWarmupMinutes(minutes: Int) {
        prefs.warmupMinutesTarget = minutes
        rebuildLists()
    }

    fun setShowPatternOnFocus(enabled: Boolean) {
        prefs.showPatternOnFocus = enabled
        rebuildLists()
    }

    fun setTheme(theme: WallpaperTheme) {
        prefs.wallpaperTheme = theme
        rebuildLists()
    }

    fun setSoundProfile(profile: SoundProfile) {
        prefs.soundProfile = profile
        soundEngine.configure(profile, prefs.soundVolume)
        rebuildLists()
        if (profile != SoundProfile.OFF) {
            soundEngine.playClick()
        }
    }

    fun setSoundVolume(vol: SoundVolumeLevel) {
        prefs.soundVolume = vol
        soundEngine.configure(prefs.soundProfile, vol)
        rebuildLists()
        soundEngine.playClick()
    }

    fun setRemoteShortcutMode(mode: RemoteShortcutMode) {
        prefs.remoteShortcutMode = mode
        rebuildLists()
    }

    fun setCustomKeyCode(code: Int) {
        prefs.customKeyCode = code
        prefs.remoteShortcutMode = RemoteShortcutMode.CUSTOM_KEY
        rebuildLists()
    }
}
