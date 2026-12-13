# MimDock

A permanent, Apple-inspired frosted white glass floating multitasking dock for Android built with Kotlin and Jetpack Compose.

MimDock stays anchored on your screen across apps so you can switch between pinned apps, recently active apps, and Google Work Profile apps with smooth spring animations—without leaving what you are doing.

> [!NOTE]
> **Purely Vibe-Coded Project:** MimDock is a 100% vibe-coded personal app built through iterative AI-assisted prompting, experimentation, and real-device tweaking rather than traditional hand-written engineering. It works great for daily use, but it is shared **as-is** with no guarantees—expect the occasional quirk across different Android skins and OEMs. Feel free to fork it, inspect the code, open issues, or submit pull requests!

---

## Screenshots

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/dock-hub.png" alt="MimDock Dock Hub and Bottom Glass Bar" width="260" /><br />
      <strong>Dock Hub &amp; Bottom Bar</strong><br />
      <sub>Quick placement, permissions &amp; frosted glass dock</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/apps-sidebar.png" alt="MimDock Apps Tab and Floating Right Sidebar" width="260" /><br />
      <strong>Apps Picker &amp; Side Rail</strong><br />
      <sub>Search, Work filter, pin/hide controls &amp; draggable sidebar</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/style-controls.png" alt="MimDock Style Tab with Animations and Apple Glass Sliders" width="260" /><br />
      <strong>Style &amp; Glass Controls</strong><br />
      <sub>Landscape modes, spring animations &amp; compact glass sliders</sub>
    </td>
  </tr>
</table>

---

## Features

- **Flexible Dock Placement**
  - **Bottom Bar**: Flush horizontal glass bar along the bottom edge (with adjustable bottom edge gap up to 64 dp for 3-button navigation).
  - **Left & Right Vertical Sidebars**: Compact vertical glass rail displaying 5–6 icons with smooth vertical scrolling, Top / Middle / Bottom quick snaps, a continuous vertical shift slider, and a dedicated live drag grip handle.
- **Google Work Profile Support**
  - Discovers launchable apps across both **Personal** and **Google Work Profile** via Android's `LauncherApps` API.
  - Tracks Personal and Work copies independently so you can pin, reorder, hide, inspect App Info, or launch either directly.
  - Displays Android's work briefcase icon badge, a `Work` pill in app lists and quick actions, a dedicated **Work** filter chip, and dimmed styling when the Work Profile is paused.
- **Pinned, Running & Hidden Apps**
  - Pin up to 8 favorite apps and reorder them anytime.
  - Live **Running & Recent** tray powered by `UsageStatsManager` and in-session launch tracking.
  - Long-press any dock icon for quick actions (**Pin / Unpin**, **Hide**, **App Info**), or manage hidden apps in the **Apps** tab.
- **Ultra-Compact & Customizable Apple Glass Style**
  - Adjust **Icon Size** from **18 dp** (ultra-compact) up to **54 dp**, with container padding, spacing, corners, and indicators scaling proportionally.
  - Customize **Frost Opacity**, **Corner Smoothness**, **Bottom Edge Gap**, **Max Running Slots**, compact app labels, and haptic feedback.
  - Choose between three spring motion presets: **Fluid Wave**, **Spring Bounce**, and **Minimal Glide**.
- **Smart Multitasking Behavior**
  - **Landscape & Widescreen Modes**: `Auto-Hide (Disable)` (default—completely hides the dock and passes all touches through in landscape/widescreen), `Auto-Dim` (ghost glass that brightens on touch), `Auto-Tuck` (slim frosted edge tab), or `Always Full`.
  - **Auto-Hide When Keyboard Opens**: Detects the on-screen keyboard across apps, stays behind the IME layer, fades out smoothly, and passes touches straight through while typing.
  - **Start Automatically After Reboot**: Restores your permanent floating dock automatically after restarting your device when Overlay access is enabled.

---

## Permissions

MimDock stores all preferences locally on your device using Jetpack DataStore and does not collect or transmit personal data.

| Permission | Purpose |
| --- | --- |
| `SYSTEM_ALERT_WINDOW` (Display over other apps) | Required to anchor the permanent floating dock across apps. |
| `PACKAGE_USAGE_STATS` (Usage Access, optional) | Enables automatic detection of recently active / running apps. |
| `POST_NOTIFICATIONS` (Android 13+, optional) | Displays the quiet foreground-service notification with a quick **Stop Dock** action. |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Keeps the persistent multitasking dock overlay running reliably. |
| `RECEIVE_BOOT_COMPLETED` | Optional auto-start of the dock after device reboot. |

---

## Tech Stack

- **Language**: Kotlin
- **UI**: Jetpack Compose + Material 3 (Edge-to-Edge)
- **Architecture**: MVVM (`ViewModel` + `StateFlow` + `collectAsStateWithLifecycle`)
- **Persistence**: Jetpack DataStore Preferences
- **Android Platform APIs**: `WindowManager` (`TYPE_APPLICATION_OVERLAY`), `LauncherApps`, `UserManager`, `UsageStatsManager`, `BroadcastReceiver`
- **Testing**: JUnit 4 + Robolectric

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-edge host activity
├── data/
│   ├── DockPreferencesRepository.kt # DataStore persistence for dock settings, pins & hidden apps
│   ├── InstalledAppsRepository.kt   # Personal & Work Profile discovery, launching, and usage stats
│   └── PermissionHelper.kt          # Runtime & special permission checks / settings intents
├── model/
│   └── DockModels.kt                # Immutable models, enums, and profile-aware app keys
├── service/
│   ├── DockOverlayService.kt        # Persistent foreground overlay service & IME/profile observers
│   ├── DockOverlayState.kt          # Service lifecycle state & safe start/stop helpers
│   ├── DockBootReceiver.kt          # Boot-completed auto-start receiver
│   └── OverlayLifecycleOwner.kt     # Compose lifecycle owner for WindowManager overlay views
└── ui/
    ├── DockStudioScreen.kt          # Main configuration UI & live in-app preview
    ├── DockTabsContent.kt           # Dock Hub, Apps Picker, and Motion & Style tabs
    ├── DockViewModel.kt             # Reactive UI state & LauncherApps observer
    ├── components/
    │   ├── AppleGlassBackground.kt  # Frosted light atmospheric backdrop
    │   └── FloatingDockBar.kt       # Horizontal bar, vertical sidebar, spring animations & quick menu
    └── theme/                       # Material 3 colors, typography, and theme setup
```

---

## Getting Started

### Prerequisites

- **Android Studio** (Meerkat / Narwhal or newer)
- **JDK 21** (required for AGP 9.1+ and Gradle 9.3+)
- **Android SDK 36** (`minSdk = 24`, `targetSdk = 36`)

### Local Setup & Build

1. **Clone the repository**
   ```bash
   git clone <your-repo-url>
   cd MimDock
   ```

2. **Generate the local debug keystore** (first time only, if `debug.keystore` is not present):
   ```bash
   base64 -d debug.keystore.base64 > debug.keystore
   ```

3. **Build the debug APK**
   ```bash
   ./gradlew assembleDebug
   ```
   The APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.

4. **Run local unit & Robolectric tests**
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```

### Release Signing

Release builds read signing credentials from environment variables (never commit keystores or passwords):

```bash
export KEYSTORE_PATH=/path/to/your-upload-key.jks
export STORE_PASSWORD=your_store_password
export KEY_PASSWORD=your_key_password
./gradlew assembleRelease
```

### GitHub Actions & Automatic Releases

The included `.github/workflows/android-ci.yml` workflow automatically builds and packages APKs on GitHub:

- **Automatic on every push**: Push to `main` or `master`, open the **Actions** tab, select the latest **Android CI & Release** run, and download `mimdock-debug-apk` from **Artifacts**.
- **Manual run anytime**: Open the **Actions** tab → **Android CI & Release** → **Run workflow** (optionally check *Also publish a GitHub Release* and enter a tag like `v1.0.0`).
- **Automatic GitHub Releases on version tags**: Push a tag such as `v1.0.0` (`git tag v1.0.0 && git push origin v1.0.0`) to automatically create a GitHub Release with the APK attached.
  - To attach a **signed Release APK** instead of the debug APK, add these repository secrets under **Settings → Secrets and variables → Actions**:
    - `KEYSTORE_BASE64` (base64-encoded `.jks` keystore file)
    - `STORE_PASSWORD`
    - `KEY_PASSWORD`

---

## License

This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.
