# FotMob MD3E (LSPosed Module)

LSPosed module that overlays **FotMob** (`com.mobilefootie.wc2010`, analyzed on `246.18987.20261214.rc`) with **Material 3 Expressive (MD3E)** styling inspired by **Flux Weather** and **Flux Files**.

## Features
- **Flux Dynamic Wallpaper Colors**: Uses the exact `fluxDynamicPalette` logic from `jackson177/FluxFiles` (`system_accent1/2/3`, `system_neutral1/2`, API 34+ `system_secondary_container_*`, 50/50 RGB blend for `surfaceContainerLow`).
- **Bottom Navigation & Navigation Rail (MD3E + Flux Weather Dock)**:
  - Keeps FotMob's original **Matches**, **News**, **Leagues**, and **Following** icons (using their built-in filled `*_active` / unfilled `*_inactive` state selectors).
  - Replaces the **More** tab icon with **Flux Weather's** `flux_menu.xml` (unselected) and `flux_menu_selected.xml` (selected/filled).
  - Compact M3 Expressive `64dp` navigation content height, with the system navigation inset added once below it.
  - A single `56dp × 32dp` selected indicator that expands horizontally from the tab center (`280ms` emphasized deceleration); framework item-motion is suppressed to avoid a second animation.
  - Stable `24dp` icons, `12sp` labels, and M3 Expressive `6dp` top/bottom item padding.
  - Proper edge-to-edge `navigationBars` inset handling.
- **In-App MD3E Overhaul**:
  - `CardView` / `MaterialCardView` → `24dp` corners, `0dp` elevation, dynamic `surfaceContainer` fill, subtle `outlineVariant` stroke, press scale feedback.
  - Match fixtures → connected segmented groups built from attached list rows, with rounded outer ends, square inner joins, and fine separators (rather than guessing list position from reusable drawable names).
  - Match-date strip → compact text tabs; no oversized segmented pill track or selected chip.
  - `BottomSheet` → `28dp` top rounded corners, `surfaceContainer` fill.
  - `Toolbar` / `AppBarLayout` / `TabLayout` → dynamic `surface` / `primary` / `onSurface`.
  - `Chip` / `MaterialButton` / `FloatingActionButton` / `Switch` → pill shapes, dynamic colors, press-scale spring animations.
  - Safe color remapping for generic dark/light surfaces and FotMob brand greens without touching team crests, photos, or cards.
  - Guarded Jetpack Compose Material 3 `ColorScheme` hook (fails safely if R8 renames Compose classes).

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
