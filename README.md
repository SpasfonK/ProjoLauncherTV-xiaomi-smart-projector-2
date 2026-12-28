# Projo Launcher TV (v1.1.4)

> 🇫🇷 **Français** | 🇬🇧 [English version below](#projo-launcher-tv-v114---english)

Launcher Android TV léger, sans publicité et conçu spécifiquement pour le **Xiaomi Mi Smart Projector 2** (et projecteurs Formovie / Fengmi sous MIUI TV / FengOS — Android 9), **sans root**.

Il contourne le verrouillage système Xiaomi (`cannot be home on user 0`) qui bloque habituellement les launchers tiers sur la touche **Home** et au démarrage.

## Fonctionnalités principales

- **Remplacement complet de l'accueil Xiaomi** : démarrage automatique et interception de la touche **Home** (même sur firmware MIUI TV verrouillé).
- **Mise au point en 1 clic + mire optique 1080p** : déclenche l'autofocus matériel du projecteur (`com.fengmi.projector.imaging`) avec mire de netteté et rappel après chauffe (15 min par défaut).
- **Autofocus en plein film** : raccourci télécommande configurable sans quitter la vidéo (**Vol+ et Vol- maintenus ensemble ~0,4 s** par défaut).
- **Accès direct aux outils projecteur** : bascule HDMI, correction trapèze (auto / manuel), Wi-Fi, Bluetooth et paramètres Android.
- **Interface épurée** : masquage automatique du bloatware Xiaomi/Formovie, épinglage des applications favorites et bruitages de navigation discrets personnalisables.

## Prérequis

Aucun root, aucun PC et aucun autre launcher (type Projectivy) ne sont nécessaires. Il te faut simplement :

1. **L'APK de Projo Launcher** (disponible dans l'onglet *Releases* de ce dépôt).
2. **L'application ADB TV** (gratuite sur le Play Store ou en APK) pour activer les autorisations système une seule fois.
3. Une clé USB (ou une app de transfert réseau) pour copier les APK sur le projecteur.

---

## Installation pas à pas (environ 5 minutes)

### 1. Activer le mode développeur et le débogage USB

1. Sur le projecteur, ouvre **Paramètres** → **Préférences relatives à l'appareil** → **À propos**.
2. Descends sur **Build** (ou *Numéro de build*) et appuie **7 fois sur OK** jusqu'au message *« Vous êtes désormais un développeur »*.
3. Reviens en arrière, ouvre **Options pour les développeurs** et active **Débogage USB**.
4. Dans **Paramètres** → **Sécurité et restrictions** → **Sources inconnues**, autorise ton gestionnaire de fichiers à installer des APK.

### 2. Installer Projo Launcher et ADB TV

1. Branche ta clé USB et installe **Projo Launcher** (`app-debug.apk` / `ProjoLauncherTV.apk`) ainsi que **ADB TV**.
2. **Ouvre Projo Launcher une première fois** pour initialiser ses réglages, puis referme-le.

### 3. Activer le service et les autorisations via ADB TV

1. Ouvre **ADB TV**. Si une fenêtre Android demande *« Autoriser le débogage USB ? »*, coche **Toujours autoriser** puis valide sur **OK**.
2. Dans le menu de gauche d'ADB TV, ouvre **CONSOLE**.
   > **Astuce :** clique sur le bouton vert **Remote shell** en haut à droite de la console pour ouvrir l'adresse affichée depuis ton téléphone ou ton PC — tu pourras copier-coller les commandes sans tout taper à la télécommande.
3. Exécute ces **4 commandes** l'une après l'autre :

```bash
appops set com.projo.launcher SYSTEM_ALERT_WINDOW allow
settings put secure enabled_accessibility_services com.projo.launcher/com.projo.launcher.system.FocusShortcutService
settings put secure accessibility_enabled 1
dumpsys deviceidle whitelist +com.projo.launcher
```

Dès la 3e commande, **Projo Launcher** passe automatiquement au premier plan. Dans **Launcher → Bruitages & Film**, le badge **SERVICE ACTIF** doit apparaître en vert.

> **Important :** laisse le launcher d'origine `com.mitv.tvhome.pub` **activé**. Il sert de filet de sécurité pour éviter tout écran noir ; Projo Launcher rebondit automatiquement par-dessus.

### 4. Supprimer la demande de connexion au compte Xiaomi au démarrage (optionnel)

Si le projecteur affiche encore un écran blanc *« Sign in with Xiaomi Account »* à l'allumage, désactive le paquet de compte dans la **CONSOLE** d'ADB TV :

```bash
pm disable-user --user 0 com.xiaomi.account
```

*(Si la fenêtre persiste sur certaines builds, tu peux aussi désactiver `com.xiaomi.account.auth` et `com.xiaomi.smarthome.tv` avec la même commande. Utilise toujours `disable-user`, jamais `uninstall`, et ne touche jamais aux paquets matériels comme `com.fengmi.platform`, `com.droidlogic.ble` ou `com.formovie.fmmediaselect`.)*

### 5. Redémarrer le projecteur

Tape `reboot` dans la console ADB TV (ou fais un arrêt complet puis rallumage). Le projecteur démarre désormais directement sur **Projo Launcher** et la touche **Home** y ramène systématiquement.

## Utilisation & dépannage rapide

- **Organiser les applications :** fais un **appui long sur OK** sur n'importe quelle tuile pour l'épingler en haut, changer son ordre ou la masquer.
- **Mire de netteté seule :** fais un **appui long sur OK** sur le bouton **Mise au point**.
- **Mettre à jour l'APK :** si la signature change entre deux versions, désinstalle l'ancienne version, installe la nouvelle puis relance les 4 commandes de l'étape 3.
- **Revenir en arrière à tout moment :**
  - Désactive l'option **Forcer Projo Launcher sur Home & Démarrage** dans *Launcher → Affichage & Mire*.
  - Pour réactiver le compte Xiaomi si besoin : `pm enable com.xiaomi.account`.
- **Mises à jour MIUI TV :** une mise à jour système Xiaomi peut réinitialiser les services d'accessibilité ; il suffit alors de relancer les 4 commandes de l'étape 3.

---

# Projo Launcher TV (v1.1.4) - English

A lightweight, ad-free Android TV launcher built specifically for the **Xiaomi Mi Smart Projector 2** (and Formovie / Fengmi MIUI TV / FengOS projectors running Android 9), **no root required**.

It bypasses Xiaomi's firmware lock (`cannot be home on user 0`) that normally blocks third-party launchers from taking over boot and the **Home** button.

## Key Features

- **Full Xiaomi Home override**: automatically launches on boot and intercepts the **Home** button even on locked MIUI TV firmwares.
- **1-click Autofocus + 1080p focus chart**: triggers the projector's native hardware autofocus (`com.fengmi.projector.imaging`) with an optical test pattern and a thermal warm-up reminder (15 min default).
- **In-movie autofocus shortcut**: trigger autofocus without leaving your video (**hold Vol+ and Vol- together for ~0.4s** by default, customizable in settings).
- **Direct projector tools**: HDMI input switcher, Auto/Manual Keystone, Wi-Fi, Bluetooth, and Android Settings shortcuts.
- **Clean interface**: automatically hides Xiaomi/Formovie bloatware, supports pinned favorites, and includes subtle customizable UI navigation sounds.

## Requirements

No root, no PC, and no other launcher (such as Projectivy) are required. You only need:

1. **Projo Launcher APK** (available in this repository's *Releases* tab).
2. **ADB TV** (free on Google Play or via APK) to grant system permissions once.
3. A USB drive (or local file transfer app) to sideload the APKs onto the projector.

---

## Step-by-Step Setup (~5 minutes)

### 1. Enable Developer Mode & USB Debugging

1. On the projector, go to **Settings** → **Device Preferences** → **About**.
2. Scroll to **Build** and press **OK 7 times** until you see *"You are now a developer"*.
3. Go back, open **Developer options**, and enable **USB debugging**.
4. In **Settings** → **Security & restrictions** → **Unknown sources**, allow your file manager to install APKs.

### 2. Install Projo Launcher and ADB TV

1. Plug in your USB drive and install both **Projo Launcher** and **ADB TV**.
2. **Open Projo Launcher once** to initialize its preferences, then exit it.

### 3. Enable the Service & Permissions via ADB TV

1. Open **ADB TV**. When Android asks *"Allow USB debugging?"*, check **Always allow** and press **OK**.
2. In the left menu of ADB TV, open **CONSOLE**.
   > **Tip:** click the green **Remote shell** button in the top-right corner to open the web console on your phone or PC—this lets you copy-paste commands instead of typing with the remote.
3. Run these **4 commands** one by one:

```bash
appops set com.projo.launcher SYSTEM_ALERT_WINDOW allow
settings put secure enabled_accessibility_services com.projo.launcher/com.projo.launcher.system.FocusShortcutService
settings put secure accessibility_enabled 1
dumpsys deviceidle whitelist +com.projo.launcher
```

Right after the 3rd command, **Projo Launcher** will automatically jump to the foreground. Under **Launcher → Bruitages & Film**, the **SERVICE ACTIF** badge should turn green.

> **Important:** keep the stock launcher `com.mitv.tvhome.pub` **enabled**. It acts as a safety net against black screens while Projo Launcher automatically redirects over it.

### 4. Remove the Xiaomi Account Sign-In Popup at Boot (Optional)

If your projector keeps showing a white *"Sign in with Xiaomi Account"* prompt on boot, disable the account package from the ADB TV **CONSOLE**:

```bash
pm disable-user --user 0 com.xiaomi.account
```

*(On some firmware builds, you may also need to disable `com.xiaomi.account.auth` and `com.xiaomi.smarthome.tv` using the same command. Always use `disable-user`, never `uninstall`, and never disable hardware packages such as `com.fengmi.platform`, `com.droidlogic.ble`, or `com.formovie.fmmediaselect`.)*

### 5. Reboot the Projector

Run `reboot` in the ADB TV console (or do a full power cycle). Your projector will now boot directly into **Projo Launcher**, and pressing **Home** will consistently bring you back to it.

## Usage & Quick Troubleshooting

- **Manage apps:** **long-press OK** on any app tile to pin it to Quick Access, reorder it, or hide it.
- **Test pattern only:** **long-press OK** on the **Mise au point** (Focus) button.
- **Updating the APK:** if the signing key changes between builds, uninstall the previous version, install the new APK, and re-run the 4 commands from Step 3.
- **Revert anytime:**
  - Toggle off **Forcer Projo Launcher sur Home & Démarrage** inside *Launcher → Affichage & Mire*.
  - To re-enable the Xiaomi account package: `pm enable com.xiaomi.account`.
- **MIUI TV updates:** a system firmware update may reset accessibility services; simply re-run the 4 commands from Step 3 if that happens.
