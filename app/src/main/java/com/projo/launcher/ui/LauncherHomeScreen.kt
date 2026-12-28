package com.projo.launcher.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.projo.launcher.data.*
import com.projo.launcher.system.FocusShortcutService
import com.projo.launcher.system.HdmiInputSource
import com.projo.launcher.system.ProjectorController

@Composable
fun LauncherHomeScreen(vm: LauncherViewModel) {
    val context = LocalContext.current
    val sfx = LocalUiSound.current
    val state by vm.uiState.collectAsState()

    var showSourcesOverlay by remember { mutableStateOf(false) }
    var showProjectorTools by remember { mutableStateOf(false) }
    var showLauncherSettings by remember { mutableStateOf(false) }
    var showFocusPattern by remember { mutableStateOf(false) }
    var autoTriggerOnPatternOpen by remember { mutableStateOf(false) }
    var selectedAppMenu by remember { mutableStateOf<AppItem?>(null) }

    val anyOverlayOpen = showSourcesOverlay || showProjectorTools || showLauncherSettings || showFocusPattern || selectedAppMenu != null

    // La touche Retour ferme proprement l'overlay actif avec un bruitage doux (sans quitter le launcher)
    BackHandler(enabled = anyOverlayOpen) {
        sfx.playBack()
        FocusShortcutService.keyCaptureCallback = null
        when {
            showFocusPattern -> showFocusPattern = false
            selectedAppMenu != null -> selectedAppMenu = null
            showSourcesOverlay -> showSourcesOverlay = false
            showProjectorTools -> showProjectorTools = false
            showLauncherSettings -> showLauncherSettings = false
        }
    }

    val pinnedPkgs = remember(state.pinnedApps) { state.pinnedApps.map { it.packageName }.toSet() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ProjoColors.backgroundBrush(state.theme))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // =================================================================
            // BARRE SUPÉRIEURE : SOURCES HDMI + MISE AU POINT + PROJECTEUR + RÉGLAGES
            // =================================================================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1. Source HDMI directe ou sélecteur
                    if (state.inputs.size == 1) {
                        val src = state.inputs.first()
                        TopBarActionButton(
                            text = src.label,
                            icon = Icons.Rounded.SettingsInputHdmi,
                            accent = true,
                            badgeText = if (src.isConnected) "ACTIF" else null,
                            onClick = { ProjectorController.switchToInput(context, src) }
                        )
                    } else {
                        val activeCount = state.inputs.count { it.isConnected }
                        TopBarActionButton(
                            text = "Sources HDMI",
                            icon = Icons.Rounded.SettingsInputHdmi,
                            accent = true,
                            badgeText = if (activeCount > 0) "$activeCount" else null,
                            onClick = { showSourcesOverlay = true }
                        )
                    }

                    // 2. MISE AU POINT (1 clic : Mire 1080p + Autofocus ; appui long : Mire seule)
                    val focusBadge = when {
                        state.needsPostWarmupRefocus -> "Chauffe OK"
                        state.showWarmupIndicator && state.uptimeMinutes < state.warmupTargetMin -> "${state.uptimeMinutes}/${state.warmupTargetMin}m"
                        else -> null
                    }
                    TopBarActionButton(
                        text = "Mise au point",
                        icon = Icons.Rounded.CenterFocusStrong,
                        highlight = true,
                        playClickSound = false,
                        badgeText = focusBadge,
                        onClick = {
                            sfx.playFocusChime()
                            vm.markRefocusTriggered()
                            if (state.showPatternOnFocus) {
                                autoTriggerOnPatternOpen = true
                                showFocusPattern = true
                            } else {
                                ProjectorController.triggerAutoFocus(context)
                            }
                        },
                        onLongClick = {
                            autoTriggerOnPatternOpen = false
                            showFocusPattern = true
                        }
                    )

                    // 3. Outils Projecteur (Mire 1080p, Trapèze, Wi-Fi, Bluetooth)
                    TopBarActionButton(
                        text = "Projecteur",
                        icon = Icons.Rounded.AspectRatio,
                        onClick = { showProjectorTools = true }
                    )

                    // 4. Paramètres Android directs
                    TopBarActionButton(
                        text = "Réglages",
                        icon = Icons.Rounded.Settings,
                        onClick = { ProjectorController.openAndroidSettings(context) }
                    )

                    // 5. Personnalisation Launcher (Bruitages, Raccourci plein film, Masquage)
                    TopBarActionButton(
                        text = "Launcher",
                        icon = Icons.Rounded.Tune,
                        badgeText = if (state.accessibilityEnabled && state.remoteShortcutMode != RemoteShortcutMode.OFF) "ON" else null,
                        onClick = { showLauncherSettings = true }
                    )
                }

                // Droite : Réseau + Date + Heure
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .background(Color(0x18FFFFFF), RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = if (state.networkOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = if (state.networkOnline) ProjoColors.Emerald else ProjoColors.TextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = state.networkLabel,
                            color = ProjoColors.TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = state.clockText,
                            color = ProjoColors.TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 22.sp
                        )
                        Text(
                            text = state.dateText,
                            color = ProjoColors.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            HorizontalDivider(color = ProjoColors.Hairline)

            // =================================================================
            // CORPS : ACCÈS RAPIDE + GRILLE DE TOUTES LES APPS INSTALLÉES
            // =================================================================
            if (state.loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ProjoColors.Accent)
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (state.pinnedApps.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ACCÈS RAPIDE",
                                    color = ProjoColors.Accent,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                )
                                Text(
                                    text = "Appui long sur OK pour épingler, déplacer ou masquer une app",
                                    color = ProjoColors.TextMuted,
                                    fontSize = 11.sp
                                )
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(state.pinnedApps, key = { "pin_${it.packageName}" }) { app ->
                                    LauncherAppTile(
                                        app = app,
                                        isPinned = true,
                                        large = true,
                                        modifier = Modifier.width(182.dp),
                                        onClick = { launchApp(context, app) },
                                        onLongClick = { selectedAppMenu = app }
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "APPLICATIONS (${state.visibleApps.size})",
                                color = ProjoColors.TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            )
                            if (state.pinnedApps.isEmpty()) {
                                Text(
                                    text = "Appui long sur OK sur une app pour l'épingler en haut",
                                    color = ProjoColors.TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(state.visibleApps, key = { it.packageName }) { app ->
                                LauncherAppTile(
                                    app = app,
                                    isPinned = app.packageName in pinnedPkgs,
                                    large = false,
                                    onClick = { launchApp(context, app) },
                                    onLongClick = { selectedAppMenu = app }
                                )
                            }
                        }
                    }
                }
            }
        }

        // OVERLAYS
        if (showSourcesOverlay) {
            SourcesPickerOverlay(
                inputs = state.inputs,
                onSelect = { src ->
                    showSourcesOverlay = false
                    ProjectorController.switchToInput(context, src)
                },
                onRefresh = { vm.refreshAll() },
                onDismiss = {
                    sfx.playBack()
                    showSourcesOverlay = false
                }
            )
        }

        if (showProjectorTools) {
            ProjectorToolsOverlay(
                uptimeMinutes = state.uptimeMinutes,
                warmupTarget = state.warmupTargetMin,
                accessibilityEnabled = state.accessibilityEnabled,
                shortcutLabel = state.remoteShortcutMode.label,
                onAutoFocus = {
                    showProjectorTools = false
                    sfx.playFocusChime()
                    vm.markRefocusTriggered()
                    ProjectorController.triggerAutoFocus(context)
                },
                onOpenMire = {
                    showProjectorTools = false
                    autoTriggerOnPatternOpen = false
                    showFocusPattern = true
                },
                onAutoKeystone = {
                    showProjectorTools = false
                    ProjectorController.triggerAutoKeystone(context)
                },
                onManualKeystone = {
                    showProjectorTools = false
                    ProjectorController.triggerManualKeystone(context)
                },
                onWifi = {
                    showProjectorTools = false
                    ProjectorController.openWifiSettings(context)
                },
                onBluetooth = {
                    showProjectorTools = false
                    ProjectorController.openBluetoothSettings(context)
                },
                onProjectorSettings = {
                    showProjectorTools = false
                    ProjectorController.openProjectorSettings(context)
                },
                onDismiss = {
                    sfx.playBack()
                    showProjectorTools = false
                }
            )
        }

        selectedAppMenu?.let { app ->
            val isPinned = app.packageName in pinnedPkgs
            AppContextOverlay(
                app = app,
                isPinned = isPinned,
                onLaunch = {
                    selectedAppMenu = null
                    launchApp(context, app)
                },
                onTogglePin = {
                    vm.togglePin(app.packageName)
                    selectedAppMenu = null
                },
                onMoveLeft = { vm.movePinned(app.packageName, -1) },
                onMoveRight = { vm.movePinned(app.packageName, 1) },
                onHide = {
                    vm.toggleHidden(app.packageName)
                    selectedAppMenu = null
                },
                onAppInfo = {
                    selectedAppMenu = null
                    ProjectorController.openAppDetails(context, app.packageName)
                },
                onDismiss = {
                    sfx.playBack()
                    selectedAppMenu = null
                }
            )
        }

        if (showLauncherSettings) {
            LauncherSettingsOverlay(
                state = state,
                vm = vm,
                onDismiss = {
                    sfx.playBack()
                    FocusShortcutService.keyCaptureCallback = null
                    showLauncherSettings = false
                }
            )
        }

        if (showFocusPattern) {
            FocusTestPatternOverlay(
                autoLaunchOnOpen = autoTriggerOnPatternOpen,
                uptimeMinutes = state.uptimeMinutes,
                onTriggerAutofocus = {
                    vm.markRefocusTriggered()
                    ProjectorController.triggerAutoFocus(context)
                },
                onDismiss = { showFocusPattern = false }
            )
        }
    }
}

private fun launchApp(context: android.content.Context, app: AppItem) {
    try {
        context.startActivity(app.launchIntent)
    } catch (_: Exception) {
        Toast.makeText(context, "Impossible de lancer ${app.label}", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun SourcesPickerOverlay(
    inputs: List<HdmiInputSource>,
    onSelect: (HdmiInputSource) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().zIndex(30f).background(Color(0xD9030508)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.width(500.dp),
            shape = RoundedCornerShape(16.dp),
            color = ProjoColors.Surface,
            border = BorderStroke(1.dp, ProjoColors.Hairline),
            shadowElevation = 24.dp
        ) {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Choisir une source", color = ProjoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    TopBarActionButton(text = "Fermer", icon = Icons.Rounded.Close, playClickSound = false, onClick = onDismiss)
                }
                HorizontalDivider(color = ProjoColors.Hairline)

                inputs.forEach { src ->
                    TopBarActionButton(
                        text = src.label,
                        icon = Icons.Rounded.SettingsInputHdmi,
                        accent = src.isConnected,
                        badgeText = if (src.isConnected) "BRANCHÉ" else null,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onSelect(src) }
                    )
                }

                Spacer(Modifier.height(4.dp))
                TopBarActionButton(
                    text = "Rafraîchir les entrées",
                    icon = Icons.Rounded.Refresh,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onRefresh
                )
            }
        }
    }
}

@Composable
private fun ProjectorToolsOverlay(
    uptimeMinutes: Int,
    warmupTarget: Int,
    accessibilityEnabled: Boolean,
    shortcutLabel: String,
    onAutoFocus: () -> Unit,
    onOpenMire: () -> Unit,
    onAutoKeystone: () -> Unit,
    onManualKeystone: () -> Unit,
    onWifi: () -> Unit,
    onBluetooth: () -> Unit,
    onProjectorSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().zIndex(30f).background(Color(0xD9030508)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.width(560.dp),
            shape = RoundedCornerShape(16.dp),
            color = ProjoColors.Surface,
            border = BorderStroke(1.dp, ProjoColors.Hairline),
            shadowElevation = 24.dp
        ) {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Outils Projecteur", color = ProjoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text(
                            text = "Chauffe : $uptimeMinutes / $warmupTarget min · Raccourci film : ${if (accessibilityEnabled) shortcutLabel else "non activé"}",
                            color = ProjoColors.TextMuted,
                            fontSize = 11.5.sp
                        )
                    }
                    TopBarActionButton(text = "Fermer", icon = Icons.Rounded.Close, playClickSound = false, onClick = onDismiss)
                }

                HorizontalDivider(color = ProjoColors.Hairline)

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TopBarActionButton(
                        text = "Mise au point auto",
                        icon = Icons.Rounded.CenterFocusStrong,
                        highlight = true,
                        playClickSound = false,
                        modifier = Modifier.weight(1f),
                        onClick = onAutoFocus
                    )
                    TopBarActionButton(
                        text = "Mire 1080p",
                        icon = Icons.Rounded.GridOn,
                        accent = true,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenMire
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TopBarActionButton(text = "Trapèze auto", icon = Icons.Rounded.AutoFixHigh, modifier = Modifier.weight(1f), onClick = onAutoKeystone)
                    TopBarActionButton(text = "Trapèze manuel", icon = Icons.Rounded.AspectRatio, modifier = Modifier.weight(1f), onClick = onManualKeystone)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TopBarActionButton(text = "Wi-Fi", icon = Icons.Rounded.Wifi, modifier = Modifier.weight(1f), onClick = onWifi)
                    TopBarActionButton(text = "Bluetooth", icon = Icons.Rounded.Bluetooth, modifier = Modifier.weight(1f), onClick = onBluetooth)
                }
                TopBarActionButton(
                    text = "Paramètres d'affichage / Projecteur",
                    icon = Icons.Rounded.DisplaySettings,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onProjectorSettings
                )
            }
        }
    }
}

@Composable
private fun AppContextOverlay(
    app: AppItem,
    isPinned: Boolean,
    onLaunch: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onHide: () -> Unit,
    onAppInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().zIndex(32f).background(Color(0xD9030508)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.width(460.dp),
            shape = RoundedCornerShape(16.dp),
            color = ProjoColors.Surface,
            border = BorderStroke(1.dp, ProjoColors.Hairline)
        ) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(app.label, color = ProjoColors.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Black)
                Text(app.packageName, color = ProjoColors.TextMuted, fontSize = 11.sp)
                HorizontalDivider(color = ProjoColors.Hairline)

                TopBarActionButton(text = "Ouvrir l'application", icon = Icons.Rounded.PlayArrow, accent = true, modifier = Modifier.fillMaxWidth(), onClick = onLaunch)
                TopBarActionButton(
                    text = if (isPinned) "Retirer de l'Accès rapide" else "Épingler dans l'Accès rapide",
                    icon = Icons.Rounded.PushPin,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onTogglePin
                )
                if (isPinned) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        TopBarActionButton(text = "← Gauche", icon = Icons.Rounded.ArrowBack, modifier = Modifier.weight(1f), onClick = onMoveLeft)
                        TopBarActionButton(text = "Droite →", icon = Icons.Rounded.ArrowForward, modifier = Modifier.weight(1f), onClick = onMoveRight)
                    }
                }
                TopBarActionButton(text = "Masquer de la liste", icon = Icons.Rounded.VisibilityOff, modifier = Modifier.fillMaxWidth(), onClick = onHide)
                TopBarActionButton(text = "Infos système / Désinstaller", icon = Icons.Rounded.Info, modifier = Modifier.fillMaxWidth(), onClick = onAppInfo)
                TopBarActionButton(text = "Fermer", icon = Icons.Rounded.Close, playClickSound = false, modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
            }
        }
    }
}

private enum class SettingsTab(val label: String) {
    GENERAL("Affichage & Mire"),
    SOUNDS_REMOTE("Bruitages & Film"),
    HIDDEN_APPS("Apps masquées")
}

@Composable
private fun LauncherSettingsOverlay(
    state: LauncherUiState,
    vm: LauncherViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sfx = LocalUiSound.current
    var activeTab by remember { mutableStateOf(SettingsTab.SOUNDS_REMOTE) }
    var waitingForKey by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { FocusShortcutService.keyCaptureCallback = null }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(32f)
            .background(Color(0xE8030508))
            .padding(horizontal = 44.dp, vertical = 24.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(16.dp),
            color = ProjoColors.Surface,
            border = BorderStroke(1.dp, ProjoColors.Hairline)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Réglages Projo Launcher v1.1.4", color = ProjoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        SettingsTab.entries.forEach { tab ->
                            val lbl = if (tab == SettingsTab.HIDDEN_APPS) "${tab.label} (${state.hiddenApps.size})" else tab.label
                            TopBarActionButton(
                                text = lbl,
                                icon = when (tab) {
                                    SettingsTab.GENERAL -> Icons.Rounded.DisplaySettings
                                    SettingsTab.SOUNDS_REMOTE -> Icons.Rounded.VolumeUp
                                    SettingsTab.HIDDEN_APPS -> Icons.Rounded.VisibilityOff
                                },
                                accent = activeTab == tab,
                                onClick = { activeTab = tab }
                            )
                        }
                    }
                    TopBarActionButton(text = "Fermer", icon = Icons.Rounded.Close, playClickSound = false, onClick = onDismiss)
                }

                HorizontalDivider(color = ProjoColors.Hairline)

                when (activeTab) {
                    SettingsTab.SOUNDS_REMOTE -> {
                        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            // Colonne gauche : Bruitages des menus
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Text("BRUITAGES DES MENUS", color = ProjoColors.Accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Text(
                                    text = "Micro-sons synthétisés doux pour la navigation à la télécommande (sans jamais couper la musique).",
                                    color = ProjoColors.TextMuted,
                                    fontSize = 11.5.sp
                                )

                                SoundProfile.entries.forEach { profile ->
                                    TopBarActionButton(
                                        text = "${profile.label} — ${profile.subtitle}",
                                        icon = if (profile == SoundProfile.OFF) Icons.Rounded.VolumeOff else Icons.Rounded.MusicNote,
                                        accent = state.soundProfile == profile,
                                        playClickSound = false,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { vm.setSoundProfile(profile) }
                                    )
                                }

                                Spacer(Modifier.height(4.dp))
                                Text("VOLUME DES BRUITAGES", color = ProjoColors.Accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    SoundVolumeLevel.entries.forEach { vol ->
                                        TopBarActionButton(
                                            text = vol.label,
                                            icon = Icons.Rounded.VolumeUp,
                                            accent = state.soundVolume == vol,
                                            playClickSound = false,
                                            modifier = Modifier.weight(1f),
                                            onClick = { vm.setSoundVolume(vol) }
                                        )
                                    }
                                }
                                TopBarActionButton(
                                    text = "Tester le carillon de mise au point",
                                    icon = Icons.Rounded.GraphicEq,
                                    playClickSound = false,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { sfx.playFocusChime() }
                                )
                            }

                            // Colonne droite : Raccourci mise au point en plein film (Accessibilité)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("MISE AU POINT EN PLEIN FILM", color = ProjoColors.FocusAmber, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                if (state.accessibilityEnabled) ProjoColors.EmeraldSoft else Color(0x33EF4444),
                                                RoundedCornerShape(6.dp)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (state.accessibilityEnabled) "SERVICE ACTIF" else "À ACTIVER",
                                            color = if (state.accessibilityEnabled) ProjoColors.Emerald else Color(0xFFFCA5A5),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }

                                TopBarActionButton(
                                    text = if (state.accessibilityEnabled) "Service d'accessibilité activé (ouvrir réglages)" else "Activer le service d'accessibilité Android",
                                    icon = Icons.Rounded.AccessibilityNew,
                                    highlight = !state.accessibilityEnabled,
                                    accent = state.accessibilityEnabled,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { ProjectorController.openAccessibilitySettings(context) }
                                )

                                RemoteShortcutMode.entries.forEach { mode ->
                                    val extra = if (mode == RemoteShortcutMode.CUSTOM_KEY && state.customKeyCode != 0) {
                                        " [${FocusShortcutService.formatKeyCodeName(state.customKeyCode)}]"
                                    } else ""
                                    TopBarActionButton(
                                        text = "${mode.label}$extra",
                                        icon = Icons.Rounded.SettingsRemote,
                                        accent = state.remoteShortcutMode == mode,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { vm.setRemoteShortcutMode(mode) }
                                    )
                                }

                                if (state.remoteShortcutMode == RemoteShortcutMode.CUSTOM_KEY) {
                                    TopBarActionButton(
                                        text = if (waitingForKey) "Appuyez maintenant sur une touche de la télécommande..." else "Capturer une touche de la télécommande",
                                        icon = Icons.Rounded.RadioButtonChecked,
                                        highlight = waitingForKey,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            if (!state.accessibilityEnabled) {
                                                Toast.makeText(context, "Activez d'abord le service d'accessibilité ci-dessus", Toast.LENGTH_LONG).show()
                                            } else {
                                                waitingForKey = true
                                                FocusShortcutService.keyCaptureCallback = { code ->
                                                    waitingForKey = false
                                                    vm.setCustomKeyCode(code)
                                                    sfx.playFocusChime()
                                                    Toast.makeText(
                                                        context,
                                                        "Touche enregistrée : ${FocusShortcutService.formatKeyCodeName(code)}",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            }
                                        }
                                    )
                                } else {
                                    Text(
                                        text = state.remoteShortcutMode.description,
                                        color = ProjoColors.TextMuted,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                        }
                    }

                    SettingsTab.GENERAL -> {
                        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("ACCUEIL XIAOMI / MISE AU POINT", color = ProjoColors.Accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)

                                TopBarActionButton(
                                    text = if (state.overrideStockLauncher) "Forcer Projo Launcher sur Home & Démarrage : OUI" else "Forcer Projo Launcher sur Home & Démarrage : NON",
                                    icon = Icons.Rounded.Home,
                                    accent = state.overrideStockLauncher,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { vm.setOverrideStockLauncher(!state.overrideStockLauncher) }
                                )

                                TopBarActionButton(
                                    text = if (state.showPatternOnFocus) "Afficher la mire 1080p lors de la mise au point : OUI" else "Afficher la mire 1080p lors de la mise au point : NON",
                                    icon = Icons.Rounded.GridOn,
                                    accent = state.showPatternOnFocus,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { vm.setShowPatternOnFocus(!state.showPatternOnFocus) }
                                )

                                TopBarActionButton(
                                    text = if (state.showWarmupIndicator) "Rappel chauffe après ${state.warmupTargetMin} min : OUI" else "Rappel chauffe : NON",
                                    icon = Icons.Rounded.Timer,
                                    accent = state.showWarmupIndicator,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { vm.setShowWarmup(!state.showWarmupIndicator) }
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    listOf(10, 15, 20).forEach { mins ->
                                        TopBarActionButton(
                                            text = "$mins min",
                                            icon = Icons.Rounded.Schedule,
                                            accent = state.warmupTargetMin == mins,
                                            modifier = Modifier.weight(1f),
                                            onClick = { vm.setWarmupMinutes(mins) }
                                        )
                                    }
                                }

                                TopBarActionButton(
                                    text = if (state.hideBloat) "Masquer automatiquement le bloatware Xiaomi : OUI" else "Masquer le bloatware Xiaomi : NON",
                                    icon = Icons.Rounded.CleaningServices,
                                    accent = state.hideBloat,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { vm.setHideBloat(!state.hideBloat) }
                                )
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("FOND D'ÉCRAN PROJECTEUR", color = ProjoColors.Accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                WallpaperTheme.entries.forEach { t ->
                                    TopBarActionButton(
                                        text = t.label,
                                        icon = Icons.Rounded.DarkMode,
                                        accent = state.theme == t,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { vm.setTheme(t) }
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                TopBarActionButton(
                                    text = "Recharger les applications & sources HDMI",
                                    icon = Icons.Rounded.Refresh,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { vm.refreshAll() }
                                )
                            }
                        }
                    }

                    SettingsTab.HIDDEN_APPS -> {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("APPLICATIONS MASQUÉES (${state.hiddenApps.size})", color = ProjoColors.Accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                if (state.hiddenApps.isNotEmpty()) {
                                    TopBarActionButton(text = "Tout réafficher", icon = Icons.Rounded.Visibility, onClick = { vm.unhideAll() })
                                }
                            }
                            if (state.hiddenApps.isEmpty()) {
                                Text("Aucune application masquée.", color = ProjoColors.TextMuted, fontSize = 13.sp)
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
                                    items(state.hiddenApps, key = { it.packageName }) { hidden ->
                                        var focused by remember { mutableStateOf(false) }
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .onFocusChanged {
                                                    if (it.isFocused && !focused) sfx.playMove()
                                                    focused = it.isFocused
                                                }
                                                .clickable {
                                                    sfx.playClick()
                                                    vm.toggleHidden(hidden.packageName)
                                                }
                                                .focusable(),
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (focused) ProjoColors.CardFocus else ProjoColors.Card,
                                            border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) ProjoColors.Accent else ProjoColors.Hairline)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(hidden.label, color = ProjoColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(hidden.packageName, color = ProjoColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                Text("Réafficher", color = ProjoColors.Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
