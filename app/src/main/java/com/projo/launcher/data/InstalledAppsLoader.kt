package com.projo.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppItem(
    val packageName: String,
    val label: String,
    val isTvApp: Boolean,
    val banner: ImageBitmap?,
    val icon: ImageBitmap?,
    val launchIntent: Intent
)

object InstalledAppsLoader {

    // Bloatware Xiaomi / Fengmi / PatchWall / promos chinoises masqués par défaut (réaffichables dans Réglages)
    private val DEFAULT_BLOAT_PACKAGES = setOf(
        "com.mitv.tvhome",
        "com.mitv.tvhome.pub",
        "com.formovie.userguide",
        "com.formovie.launchboard",
        "com.formovie.devicestat",
        "cn.formovie.mitvspartnerdemo",
        "cn.formovie.fengos.usermanual",
        "com.mitv.videoplayer",
        "com.xiaomi.mitv.tvmanager",
        "com.xiaomi.mitv.shop",
        "com.xiaomi.mitv.appstore",
        "com.xiaomi.mitv.pay",
        "com.xiaomi.mitv.payment",
        "com.xiaomi.mitv.calendar",
        "com.xiaomi.mitv.weather",
        "com.xiaomi.mitv.upgrade",
        "com.xiaomi.mitv.systemui",
        "com.xiaomi.mitv.handbook",
        "com.xiaomi.mibox.gamecenter",
        "com.xiaomi.tv.gallery",
        "com.duokan.videodaily",
        "com.fengmi.launcher",
        "com.fengmi.testsuite",
        "com.fengmi.mall",
        "com.fengmi.userguide",
        "com.google.android.tvlauncher",
        "com.google.android.tvrecommendations",
        "com.google.android.videos",
        "com.google.android.music"
    )

    // Applications prioritaires épinglées automatiquement au 1er lancement si installées
    val AUTO_PIN_PRIORITY = listOf(
        "com.cinematch.tv",
        "com.cinematch.kids",
        "com.nasexplorer.tv",
        "com.musicoexplorer.tv",
        "org.videolan.vlc",
        "org.courville.nova",
        "com.google.android.youtube.tv",
        "com.netflix.ninja",
        "com.amazon.amazonvideo.livingroom",
        "com.disney.disneyplus",
        "com.spotify.tv.android",
        "com.plexapp.android",
        "org.xbmc.kodi"
    )

    fun isDefaultBloat(packageName: String): Boolean {
        val low = packageName.lowercase()
        if (low in DEFAULT_BLOAT_PACKAGES) return true
        if (low.startsWith("com.xiaomi.mitv.") && !low.contains("settings")) return true
        if (low.startsWith("com.mitv.") && !low.contains("settings")) return true
        if (low.startsWith("com.duokan.")) return true
        if (low.startsWith("com.miui.tv.")) return true
        return false
    }

    suspend fun loadAllLaunchableApps(context: Context): List<AppItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val map = linkedMapOf<String, AppItem>()

        // 1. Applications Android TV (LEANBACK_LAUNCHER) en priorité
        val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val tvInfos = runCatching { pm.queryIntentActivities(leanbackIntent, 0) }.getOrDefault(emptyList())
        for (ri in tvInfos) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == selfPkg || pkg in map) continue
            buildAppItem(pm, ri, isTvApp = true)?.let { map[pkg] = it }
        }

        // 2. Applications sideloadées / classiques (LAUNCHER)
        val stdIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val stdInfos = runCatching { pm.queryIntentActivities(stdIntent, 0) }.getOrDefault(emptyList())
        for (ri in stdInfos) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == selfPkg || pkg in map) continue
            buildAppItem(pm, ri, isTvApp = false)?.let { map[pkg] = it }
        }

        map.values.sortedBy { it.label.lowercase() }
    }

    private fun buildAppItem(pm: PackageManager, ri: ResolveInfo, isTvApp: Boolean): AppItem? {
        val ai = ri.activityInfo ?: return null
        val pkg = ai.packageName
        val label = runCatching { ri.loadLabel(pm).toString().trim() }.getOrDefault(pkg).ifBlank { pkg }

        val launch = (if (isTvApp) pm.getLeanbackLaunchIntentForPackage(pkg) else null)
            ?: pm.getLaunchIntentForPackage(pkg)
            ?: Intent(Intent.ACTION_MAIN).apply {
                setClassName(pkg, ai.name)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        val bannerDrawable = runCatching {
            ai.loadBanner(pm) ?: pm.getApplicationBanner(pkg)
        }.getOrNull()

        val iconDrawable = runCatching {
            ri.loadIcon(pm) ?: pm.getApplicationIcon(pkg)
        }.getOrNull()

        val bannerBmp = bannerDrawable?.let { drawableToBitmap(it, 320, 180)?.asImageBitmap() }
        val iconBmp = iconDrawable?.let { drawableToBitmap(it, 144, 144)?.asImageBitmap() }

        return AppItem(
            packageName = pkg,
            label = label,
            isTvApp = isTvApp,
            banner = bannerBmp,
            icon = iconBmp,
            launchIntent = launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun drawableToBitmap(drawable: Drawable, maxW: Int, maxH: Int): Bitmap? {
        return try {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                val src = drawable.bitmap
                if (src.width <= maxW && src.height <= maxH) return src
                val ratio = minOf(maxW.toFloat() / src.width, maxH.toFloat() / src.height)
                return Bitmap.createScaledBitmap(
                    src,
                    (src.width * ratio).toInt().coerceAtLeast(1),
                    (src.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            }
            val w = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(maxW) ?: maxW
            val h = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(maxH) ?: maxH
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp
        } catch (_: Exception) {
            null
        }
    }
}
