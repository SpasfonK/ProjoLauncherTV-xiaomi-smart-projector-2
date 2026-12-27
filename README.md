# Projo Launcher TV v1.1.3 (Xiaomi Mi Smart Projector 2 / MIUI TV / FengOS)

Launcher Android TV 100 % natif, français et épuré (`com.projo.launcher`), adapté au verrouillage HOME des firmwares Xiaomi / Formovie / Fengmi (Android 9).

## Nouveauté v1.1.3 — Contournement natif du verrou Xiaomi (`cannot be home on user 0`)
- **Démarrage automatique (`BootReceiver`)** : lance Projo Launcher automatiquement à l'allumage du projecteur.
- **Gardien d'accueil (`FocusShortcutService`)** : intercepte la touche **Home** et redirige instantanément toute apparition de `com.mitv.tvhome.pub`, `com.formovie.launchboard` ou `FallbackHome` vers Projo Launcher.
- Fonctionne même en laissant `com.mitv.tvhome.pub` activé en secours (aucun risque d'écran noir).

## Activation rapide via Console ADB TV (si le menu Accessibilité est masqué dans MIUI)
```bash
pm enable com.mitv.tvhome.pub
settings put secure enabled_accessibility_services com.projo.launcher/com.projo.launcher.system.FocusShortcutService
settings put secure accessibility_enabled 1
```
