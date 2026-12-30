package com.projo.launcher.data

import android.content.Context
import org.json.JSONArray

enum class WallpaperTheme(val label: String) {
    OLED_PURE("Pure Black (Projector Contrast)"),
    CINEMA_MIDNIGHT("Cinema Midnight"),
    WARM_CARBON("Studio Carbon")
}

enum class SoundProfile(val label: String, val subtitle: String) {
    WOOD_SOFT("Wood & Velvet", "Warm wooden micro-clicks, very soft"),
    CINEMA_MINIMAL("Cinema Tactile", "Muted low-end pulses for dark rooms"),
    RETRO_SOFT("Soft Retro", "Gentle, subtle synthetic tones"),
    OFF("Silent", "No menu navigation sounds")
}

enum class SoundVolumeLevel(val label: String, val gain: Float) {
    LOW("Low", 0.25f),
    MEDIUM("Medium", 0.50f),
    HIGH("High", 0.80f)
}

enum class RemoteShortcutMode(val label: String, val description: String) {
    VOL_COMBO("Hold Vol+ & Vol- together", "Hold Vol+ and Vol- for ~0.4s (100% Xiaomi remote compatible)"),
    LONG_BACK("Long-press Back", "Hold Back for ~0.9s (short press unchanged)"),
    MENU_KEY("Menu / Info / TV key", "Press the Menu, Guide, or Info key"),
    CUSTOM_KEY("Custom remote key", "Bind any unused button on your remote"),
    OFF("Disabled", "No autofocus trigger during playback")
}

class LauncherPrefs(context: Context) {
    private val sp = context.getSharedPreferences("projo_launcher_prefs", Context.MODE_PRIVATE)

    var pinnedPackages: List<String>
        get() = decodeList(sp.getString("pinned_pkgs", null))
        set(value) = sp.edit().putString("pinned_pkgs", encodeList(value)).apply()

    var hiddenPackages: Set<String>
        get() = decodeList(sp.getString("hidden_pkgs", null)).toSet()
        set(value) = sp.edit().putString("hidden_pkgs", encodeList(value.toList())).apply()

    var hasInitializedDefaults: Boolean
        get() = sp.getBoolean("init_defaults_v1", false)
        set(value) = sp.edit().putBoolean("init_defaults_v1", value).apply()

    var overrideStockLauncher: Boolean
        get() = sp.getBoolean("override_stock_launcher", true)
        set(value) = sp.edit().putBoolean("override_stock_launcher", value).apply()

    var hideXiaomiBloat: Boolean
        get() = sp.getBoolean("hide_bloat", true)
        set(value) = sp.edit().putBoolean("hide_bloat", value).apply()

    var showWarmupIndicator: Boolean
        get() = sp.getBoolean("show_warmup", true)
        set(value) = sp.edit().putBoolean("show_warmup", value).apply()

    var warmupMinutesTarget: Int
        get() = sp.getInt("warmup_minutes", 15)
        set(value) = sp.edit().putInt("warmup_minutes", value.coerceIn(5, 30)).apply()

    var showPatternOnFocus: Boolean
        get() = sp.getBoolean("show_pattern_on_focus", true)
        set(value) = sp.edit().putBoolean("show_pattern_on_focus", value).apply()

    var wallpaperTheme: WallpaperTheme
        get() {
            val saved = sp.getString("theme", WallpaperTheme.OLED_PURE.name)
            return WallpaperTheme.entries.firstOrNull { it.name == saved } ?: WallpaperTheme.OLED_PURE
        }
        set(value) = sp.edit().putString("theme", value.name).apply()

    var soundProfile: SoundProfile
        get() {
            val saved = sp.getString("sound_profile", SoundProfile.WOOD_SOFT.name)
            return SoundProfile.entries.firstOrNull { it.name == saved } ?: SoundProfile.WOOD_SOFT
        }
        set(value) = sp.edit().putString("sound_profile", value.name).apply()

    var soundVolume: SoundVolumeLevel
        get() {
            val saved = sp.getString("sound_volume", SoundVolumeLevel.MEDIUM.name)
            return SoundVolumeLevel.entries.firstOrNull { it.name == saved } ?: SoundVolumeLevel.MEDIUM
        }
        set(value) = sp.edit().putString("sound_volume", value.name).apply()

    var remoteShortcutMode: RemoteShortcutMode
        get() {
            val saved = sp.getString("remote_shortcut_mode", RemoteShortcutMode.VOL_COMBO.name)
            return RemoteShortcutMode.entries.firstOrNull { it.name == saved } ?: RemoteShortcutMode.VOL_COMBO
        }
        set(value) = sp.edit().putString("remote_shortcut_mode", value.name).apply()

    var customKeyCode: Int
        get() = sp.getInt("custom_keycode", 0)
        set(value) = sp.edit().putInt("custom_keycode", value).apply()

    private fun encodeList(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "")
                    if (s.isNotBlank()) add(s)
                }
            }
        }.getOrDefault(emptyList())
    }
}
