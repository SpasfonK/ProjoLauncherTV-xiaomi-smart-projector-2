# Projo Launcher TV v1.1.4 (English Edition)

Lightweight, ad-free Android TV launcher (`com.projo.launcher`) built specifically for the **Xiaomi Mi Smart Projector 2** (and Formovie / Fengmi MIUI TV / FengOS projectors running Android 9), **no root required**.

## Key Features
- **Full Xiaomi Home override**: automatically launches on boot and intercepts the **Home** button (`com.mitv.tvhome.pub`), bypassing the `cannot be home on user 0` lock.
- **1-click Autofocus + 1080p optical test chart**: triggers native hardware autofocus (`com.fengmi.projector.imaging`) with a Siemens star test pattern and a thermal warm-up reminder (15 min default).
- **In-movie autofocus shortcut**: trigger autofocus without leaving your video (**hold Vol+ and Vol- together for ~0.4s** by default, customizable in settings).
- **Direct projector tools**: HDMI input switcher, Auto/Manual Keystone, Wi-Fi, Bluetooth, and Android Settings shortcuts.
- **Clean UI**: auto-hides Xiaomi/Formovie bloatware, supports pinned Quick Access apps, and includes subtle synthesized UI sounds.

## One-Time Setup Commands (ADB TV Console)
Keep `com.mitv.tvhome.pub` enabled as a safety net, open **Projo Launcher** once, then run these 4 commands in **ADB TV → CONSOLE**:

```bash
appops set com.projo.launcher SYSTEM_ALERT_WINDOW allow
settings put secure enabled_accessibility_services com.projo.launcher/com.projo.launcher.system.FocusShortcutService
settings put secure accessibility_enabled 1
dumpsys deviceidle whitelist +com.projo.launcher
```

Optional — remove the Xiaomi Account sign-in popup on boot:
```bash
pm disable-user --user 0 com.xiaomi.account
```
