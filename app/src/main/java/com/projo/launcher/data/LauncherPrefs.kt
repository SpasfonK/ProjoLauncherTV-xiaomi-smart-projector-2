package com.projo.launcher.data

import android.content.Context
import org.json.JSONArray

enum class WallpaperTheme(val label: String) {
    OLED_PURE("Noir Pur (Contraste Projo)"),
    CINEMA_MIDNIGHT("Nuit Cinéma"),
    WARM_CARBON("Carbone Studio")
}

enum class SoundProfile(val label: String, val subtitle: String) {
    WOOD_SOFT("Bois & Velours", "Micro-clics boisés chaleureux, très doux"),
    CINEMA_MINIMAL("Cinéma Tactile", "Impulsions feutrées graves façon salle obscure"),
    RETRO_SOFT("Rétro Feutré", "Notes synthétiques douces et discrètes"),
    OFF("Silencieux", "Aucun bruitage dans les menus")
}

enum class SoundVolumeLevel(val label: String, val gain: Float) {
    LOW("Discret", 0.25f),
    MEDIUM("Normal", 0.50f),
    HIGH("Présent", 0.80f)
}

enum class RemoteShortcutMode(val label: String, val description: String) {
    VOL_COMBO("Volume + et - ensemble", "Maintenir Vol+ et Vol- ~0,4 s (100 % compatible télécommande Xiaomi)"),
    LONG_BACK("Appui long sur Retour", "Maintenir Retour ~0,9 s (appui court inchangé)"),
    MENU_KEY("Touche Menu / Info / TV", "Appui sur la touche Menu, Guide ou Info"),
    CUSTOM_KEY("Touche personnalisée", "Associez n'importe quelle touche inutilisée de la télécommande"),
    OFF("Désactivé", "Aucun déclenchement pendant un film")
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
