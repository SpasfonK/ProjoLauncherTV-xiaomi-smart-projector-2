# Projo Launcher TV v1.1.4 (Xiaomi Mi Smart Projector 2 / MIUI TV / FengOS)

Launcher Android TV 100 % natif, français et épuré (`com.projo.launcher`), adapté au verrouillage HOME des firmwares Xiaomi / Formovie / Fengmi (Android 9).

## Correctif critique v1.1.4 — Rebond instantané touche Home & MIUI TV
- **Correction du manifeste Accessibilité :** `android:name="android.accessibilityservice"` (permet au système Android de charger les événements fenêtre et le filtrage de touches).
- **Triple interception MIUI TV :**
  1. `ACTION_CLOSE_SYSTEM_DIALOGS` (`reason = homekey`) pour un retour instantané sur Android 9.
  2. Surveillance étendue (`typeWindowStateChanged`, `typeWindowsChanged`, `typeWindowContentChanged` + `rootInActiveWindow`) ciblant `com.mitv.tvhome.pub` (`MainActivityUserMode` / `NewMyAppActivity`).
  3. Interception directe de `KEYCODE_HOME` + lancement via `PendingIntent` avec permission `SYSTEM_ALERT_WINDOW`.
- **Statut fiable :** le badge `SERVICE ACTIF` vérifie désormais la liaison réelle (`FocusShortcutService.isRunning`).

## Commandes ADB TV après installation
```bash
appops set com.projo.launcher SYSTEM_ALERT_WINDOW allow
settings put secure enabled_accessibility_services com.projo.launcher/com.projo.launcher.system.FocusShortcutService
settings put secure accessibility_enabled 1
dumpsys deviceidle whitelist +com.projo.launcher
```
