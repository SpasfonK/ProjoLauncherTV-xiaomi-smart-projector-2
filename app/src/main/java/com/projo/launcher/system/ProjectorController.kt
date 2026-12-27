package com.projo.launcher.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast

data class HdmiInputSource(
    val id: String,
    val label: String,
    val type: Int,
    val isConnected: Boolean,
    val fallbackUri: String? = null
)

/**
 * Pont matériel spécifique Xiaomi Mi Smart Projector 2 (Formovie / Fengmi MiProjM05 / eva, Android TV 9)
 * et projecteurs Android TV compatibles :
 * - Mise au point automatique en 1 clic (com.fengmi.projector.imaging)
 * - Correction trapèze (Auto Keystone / Manuel)
 * - Sélection directe des sources HDMI via TvInputManager + repli Amlogic/Droidlogic
 * - Accès direct aux réglages Android / Projecteur / Wi-Fi / Bluetooth
 */
object ProjectorController {

    private const val FENGMI_IMAGING_PKG = "com.fengmi.projector.imaging"

    fun triggerAutoFocus(context: Context): Boolean {
        val attempts = listOf(
            // 1. Alias exporté officiel Xiaomi Mi Smart Projector 2 (MiProjM05 / Fengmi)
            Intent().apply {
                component = ComponentName(FENGMI_IMAGING_PKG, "$FENGMI_IMAGING_PKG.alias.FocusActivity")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // 2. Action explicite Fengmi / Xiaomi Projector (fonctionne sur toutes les builds MiProjM05 / Mijia)
            Intent("com.fengmi.projector.imaging.action.START_FOCUS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // 3. Activité interne directe si alias renommé
            Intent("com.fengmi.projector.imaging.action.START_FOCUS").apply {
                setPackage(FENGMI_IMAGING_PKG)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // 4. Variantes Xiaomi / MiTV / Formovie
            Intent("com.xiaomi.mitv.projector.action.AUTOFOCUS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent("android.settings.PROJECTOR_FOCUS_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )

        for (intent in attempts) {
            if (tryStartActivity(context, intent)) return true
        }

        // 5. Découverte dynamique : cherche toute activité exportée contenant "focus" dans les paquets projecteur
        val dynamic = findExportedProjectorActivity(context, listOf("focus", "autofocus"))
        if (dynamic != null && tryStartActivity(context, dynamic)) return true

        // 6. Dernier recours : ouvre les réglages projecteur ou Android
        Toast.makeText(
            context,
            "Module d'autofocus Xiaomi introuvable — ouverture des réglages",
            Toast.LENGTH_LONG
        ).show()
        openProjectorSettings(context)
        return false
    }

    fun triggerAutoKeystone(context: Context): Boolean {
        val attempts = listOf(
            Intent().apply {
                component = ComponentName(FENGMI_IMAGING_PKG, "$FENGMI_IMAGING_PKG.alias.AutoKeystoneActivity")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent("com.fengmi.projector.imaging.action.START_AUTO_KEYSTONE").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        for (intent in attempts) {
            if (tryStartActivity(context, intent)) return true
        }
        return triggerManualKeystone(context)
    }

    fun triggerManualKeystone(context: Context): Boolean {
        val attempts = listOf(
            Intent().apply {
                component = ComponentName(FENGMI_IMAGING_PKG, "$FENGMI_IMAGING_PKG.alias.KeystoneActivity")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent("com.fengmi.projector.imaging.action.START_KEYSTONE").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        for (intent in attempts) {
            if (tryStartActivity(context, intent)) return true
        }
        val dynamic = findExportedProjectorActivity(context, listOf("keystone"))
        if (dynamic != null && tryStartActivity(context, dynamic)) return true

        Toast.makeText(context, "Correction trapèze non trouvée — ouverture des réglages", Toast.LENGTH_SHORT).show()
        openProjectorSettings(context)
        return false
    }

    /**
     * Liste toutes les entrées matérielles (HDMI, AV, etc.) déclarées par Android TV via TvInputManager.
     */
    fun loadHardwareInputs(context: Context): List<HdmiInputSource> {
        val out = mutableListOf<HdmiInputSource>()
        try {
            val tvManager = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
            val list = tvManager?.tvInputList.orEmpty()
            for (info in list) {
                if (!info.isPassthroughInput && info.type != TvInputInfo.TYPE_HDMI && info.type != TvInputInfo.TYPE_COMPOSITE) {
                    continue
                }
                val customLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    info.loadCustomLabel(context)?.toString()?.trim().orEmpty()
                } else ""
                val baseLabel = info.loadLabel(context)?.toString()?.trim().orEmpty()
                val label = customLabel.ifBlank { baseLabel }.ifBlank {
                    when (info.type) {
                        TvInputInfo.TYPE_HDMI -> "HDMI"
                        TvInputInfo.TYPE_COMPOSITE -> "AV"
                        else -> "Source"
                    }
                }
                val state = runCatching { tvManager?.getInputState(info.id) }.getOrNull()
                val connected = state == TvInputManager.INPUT_STATE_CONNECTED
                out.add(
                    HdmiInputSource(
                        id = info.id,
                        label = label,
                        type = info.type,
                        isConnected = connected
                    )
                )
            }
        } catch (_: Exception) {
        }

        // Si le système n'expose rien (ou sur émulateur/box), propose un raccourci HDMI Amlogic/Droidlogic standard
        if (out.isEmpty()) {
            out.add(
                HdmiInputSource(
                    id = "fallback_hdmi1",
                    label = "HDMI",
                    type = TvInputInfo.TYPE_HDMI,
                    isConnected = false,
                    fallbackUri = "content://android.media.tv/passthrough/com.droidlogic.tvinput%2F.services.Hdmi1InputService%2FHW5"
                )
            )
        }

        return out.sortedWith(compareByDescending<HdmiInputSource> { it.isConnected }.thenBy { it.label.lowercase() })
    }

    fun switchToInput(context: Context, source: HdmiInputSource): Boolean {
        val uri = if (source.fallbackUri != null) {
            Uri.parse(source.fallbackUri)
        } else {
            TvContract.buildChannelUriForPassthroughInput(source.id)
        }

        val viewIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (tryStartActivity(context, viewIntent)) return true

        // Repli : ouvre l'application TV/Source du projecteur (Droidlogic / Xiaomi / Live TV)
        val fallbackPackages = listOf(
            "com.droidlogic.tvinput",
            "com.xiaomi.mitv.tvplayer",
            "com.fengmi.input",
            "com.google.android.tv"
        )
        for (pkg in fallbackPackages) {
            val launch = context.packageManager.getLeanbackLaunchIntentForPackage(pkg)
                ?: context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null && tryStartActivity(context, launch)) return true
        }

        Toast.makeText(context, "Impossible de basculer sur ${source.label}", Toast.LENGTH_SHORT).show()
        return false
    }

    fun openAndroidSettings(context: Context) {
        if (!tryStartActivity(context, Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) {
            Toast.makeText(context, "Impossible d'ouvrir les paramètres Android", Toast.LENGTH_SHORT).show()
        }
    }

    fun openWifiSettings(context: Context) {
        val attempts = listOf(
            Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        for (i in attempts) {
            if (tryStartActivity(context, i)) return
        }
    }

    fun openBluetoothSettings(context: Context) {
        val attempts = listOf(
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        for (i in attempts) {
            if (tryStartActivity(context, i)) return
        }
    }

    fun openProjectorSettings(context: Context) {
        val attempts = listOf(
            Intent("com.fengmi.projector.settings.action.PROJECTOR_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        for (i in attempts) {
            if (tryStartActivity(context, i)) return
        }
    }

    fun openAppDetails(context: Context, packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        tryStartActivity(context, intent)
    }

    fun getNetworkLabel(context: Context): Pair<String, Boolean> {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return "Hors ligne" to false
            val net = cm.activeNetwork ?: return "Hors ligne" to false
            val caps = cm.getNetworkCapabilities(net) ?: return "Hors ligne" to false
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet" to true
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi" to true
                else -> "Connecté" to true
            }
        } catch (_: Exception) {
            "Réseau" to false
        }
    }


    fun openAccessibilitySettings(context: Context) {
        val attempts = listOf(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        for (i in attempts) {
            if (tryStartActivity(context, i)) return
        }
    }

    fun isFocusShortcutServiceEnabled(context: Context): Boolean {
        if (FocusShortcutService.isRunning) return true
        return try {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            enabled.contains("${context.packageName}/${FocusShortcutService::class.java.name}") ||
                enabled.contains("${context.packageName}/.system.FocusShortcutService")
        } catch (_: Exception) {
            false
        }
    }

    private fun findExportedProjectorActivity(context: Context, keywords: List<String>): Intent? {
        return try {
            val pm = context.packageManager
            val packages = pm.getInstalledPackages(PackageManager.GET_ACTIVITIES)
            for (pkg in packages) {
                val pName = pkg.packageName.lowercase()
                if (!pName.contains("fengmi") && !pName.contains("formovie") &&
                    !pName.contains("projector") && !pName.contains("xiaomi") && !pName.contains("mitv")
                ) continue
                val acts = pkg.activities ?: continue
                for (act in acts) {
                    if (!act.exported) continue
                    val aName = act.name.lowercase()
                    if (keywords.any { aName.contains(it) }) {
                        return Intent().apply {
                            component = ComponentName(pkg.packageName, act.name)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
