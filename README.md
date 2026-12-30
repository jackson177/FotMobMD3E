# FotMob MD3E 1.6.3 (LSPosed Module)

LSPosed module that overlays **FotMob** (`com.mobilefootie.wc2010`, analyzed on `246.18987.20261214.rc`) with **Material 3 Expressive (MD3E)** styling inspired by **Flux Weather** and **Flux Files**.

## Features
- **Flux Dynamic Wallpaper Colors**: Uses the exact `fluxDynamicPalette` logic from `jackson177/FluxFiles` (`system_accent1/2/3`, `system_neutral1/2`, API 34+ `system_secondary_container_*`, 50/50 RGB blend for `surfaceContainerLow`).
- **Bottom Navigation & Navigation Rail (MD3E + Flux Weather Dock)**:
  - Keeps FotMob's native **Matches**, **News**, and **Leagues** destinations, plus **More** as the fourth visible tab.
  - Moves **Following** out of the bottom bar into a dedicated MD3E shortcut inside More, while retaining its native destination.
  - Replaces the **More** tab icon with **Flux Weather's** `flux_menu.xml` / `flux_menu_selected.xml` state selector.
  - Preserves FotMob's native `BottomNavigationView` wrap-content sizing and inset handling.
  - One `56dp × 32dp` selected indicator that expands horizontally from the actual item center (`280ms` emphasized deceleration); no per-frame transform resets or extra item animation.
  - Stable `24dp` icons, `12sp` labels, and compact `4dp` top/bottom item padding.
  - Uses the Flux active treatment: a light primary pill with a dark icon, while the label remains legible below it.
  - Leaves FotMob's native system-bar/inset policy intact to avoid double-applying navigation-bar insets.
- **In-App MD3E Overhaul**:
  - Preserves FotMob's native window-inset and bottom-navigation sizing; no forced bar height or replacement insets listener.
  - `CardView` / `MaterialCardView` → `24dp` corners, `0dp` elevation, dynamic `surfaceContainer` fill, subtle `outlineVariant` stroke, press scale feedback.
  - Match fixtures → connected segmented groups using FotMob's exact `layout_matchLine` / `liveLineWrapper` view IDs, with rounded outer ends, square inner joins, and fine separators.
  - Match-day strip → Flux-style scrollable segmented pills for Yesterday / Today / Tomorrow and adjacent dates.
  - `BottomSheet` → `28dp` top rounded corners, `surfaceContainer` fill.
  - `Toolbar` / `AppBarLayout` → dynamic `surface` / `onSurface` treatment.
  - `RetainableTabLayout` / other `TabLayout` views → a shared rounded track with a single filled selected-date pill and scrollable neighboring dates.
  - `Chip` / `MaterialButton` / `FloatingActionButton` / `Switch` → pill shapes, dynamic colors, press-scale spring animations.
  - Safe color remapping for generic dark/light surfaces and FotMob brand greens without touching team crests, photos, or cards.
  - Guarded Jetpack Compose Material 3 `ColorScheme` hook (fails safely if R8 renames Compose classes).

## 1.6.3 build fix
- Fixes the Kotlin compile error in `Md3eViewStyler.kt`: clipping properties are now set only after checking that the target TabLayout is a `ViewGroup`.
- Release metadata: versionCode 9 / versionName 1.6.3.

## Build
1. **GitHub Actions (easiest)**: Push this folder to a GitHub repo and download `FotMobMD3E-apks` from the **Actions** tab.
2. **Local**: Install JDK 17 + Android SDK 35 + Gradle 8.10+, then run:
   ```bash
   gradle assembleDebug
   ```

## Install (Magisk + Official LSPosed)
1. Install the built `app-debug.apk`.
2. Open **LSPosed Manager** → **Modules** → enable **FotMob MD3E**.
3. Ensure **FotMob** (`com.mobilefootie.wc2010`) is checked in the module scope (auto-declared via `xposedscope`).
4. Force-stop and reopen **FotMob**.
