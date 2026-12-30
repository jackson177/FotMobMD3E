# FotMob MD3E (LSPosed Module)

LSPosed module that overlays **FotMob** (`com.mobilefootie.wc2010`, analyzed on `246.18987.20261214.rc`) with **Material 3 Expressive (MD3E)** styling inspired by **Flux Weather** and **Flux Files**.

## Features
- **Flux Dynamic Wallpaper Colors**: Uses the exact `fluxDynamicPalette` logic from `jackson177/FluxFiles` (`system_accent1/2/3`, `system_neutral1/2`, API 34+ `system_secondary_container_*`, 50/50 RGB blend for `surfaceContainerLow`).
- **Bottom Navigation & Navigation Rail (MD3E + Flux Weather Dock)**:
  - Keeps FotMob's native **Matches**, **News**, and **Leagues** destinations, plus **More** as the fourth visible tab.
  - Moves **Following** out of the bottom bar into a dedicated MD3E shortcut inside More, while retaining its native destination.
  - Replaces the **More** tab icon with **Flux Weather's** `flux_menu.xml` / `flux_menu_selected.xml` state selector.
  - Reserves 74dp for the navigation content at default font size, plus the system navigation or cutout inset. Keyboard padding cannot expand the bar.
  - One `56dp × 32dp` selected indicator that expands horizontally from the actual item center (`280ms` emphasized deceleration); no per-frame transform resets or extra item animation.
  - Stable `25dp` icons, `13sp` labels and a `4dp` label gap.
  - Uses the Flux active treatment: a secondary-container pill with a contrasting icon, while the label remains legible below it.
  - Leaves FotMob's native system-bar/inset policy intact to avoid double-applying navigation-bar insets.
- **In-App MD3E Overhaul**:
  - Matches, News and Leagues use filled icons on selection and outlined icons elsewhere.
  - `CardView` / `MaterialCardView` → `24dp` corners, `0dp` elevation, dynamic `surfaceContainer` fill, subtle `outlineVariant` stroke, press scale feedback.
  - Match fixtures → connected segmented groups using FotMob's exact `layout_matchLine` / `liveLineWrapper` view IDs, with rounded outer ends, soft inner corners, and narrow gaps.
  - Match-day strip → Flux-style scrollable segmented pills for Yesterday / Today / Tomorrow and adjacent dates.
  - `BottomSheet` → `28dp` top rounded corners, `surfaceContainer` fill.
  - `Toolbar` / `AppBarLayout` → dynamic `surface` / `onSurface` treatment.
  - `RetainableTabLayout` / other `TabLayout` views → a shared rounded track with a single filled selected-date pill and scrollable neighboring dates.
  - `Chip` / `MaterialButton` / `FloatingActionButton` / `Switch` → pill shapes, dynamic colors, press-scale spring animations.
  - Safe color remapping for generic dark/light surfaces and FotMob brand greens without touching team crests, photos, or cards.
  - Guarded Jetpack Compose Material 3 `ColorScheme` hook (fails safely if R8 renames Compose classes).

## UI changes
- Vertically center league and Following headers within the visible card, with titles beside the leading icons. Use the device font for FotMob text resources and native labels, preserving weight and italics.
- League headers join their fixtures. Live scores use a clean pill without an underline. Pull to refresh to see a dynamic-color indicator that changes shape while loading. Visiting Following populates a session-only team strip and standings highlights using loaded team names. A team opens its visible fixture or returns to Following.
- Match details use larger crests, a tonal scoreboard, connected event rows, rounded player badges and paired stat bars. Crest colors require readable bitmap pixels. Matched fixture and detail names enable a crest transition. Native predictive back stays enabled.
- Profile headers, career rows, statistics, standings, form indicators and season selectors use Flux styling on supported Android views. News gets rounded feature images, tonal sources and an estimated reading time in the native article reader (220 words per minute). Embedded web pages and custom Compose content keep their own layouts.
- Standard FotMob notifications use the regular Expressive Icons 32 v11 FotMob foreground for the generic status logo and a wallpaper-tinted monochrome badge in the free large-icon slot. Android controls the status tint and may repeat the small icon in the shade. Existing large images, event-specific small icons and custom layouts are preserved.
- Group news stories, league entries, settings and notification preferences into connected cards. Section headers and carousels stay separate.
- Use 26dp crests and 14sp team names in fixture rows. Inset the media icons further on the last row of each section.
- Use Flux Phone Recents geometry across full-width match, search, More and Following segments. Outer corners are 27dp, inner joins are 4dp, and the gutter is 14dp. Each row reserves 76dp for content plus one 3dp gap, and can grow for wrapped text.
- Group More shortcuts into connected sections that adapt to account state and hidden rows.
- Style Following tabs, league rows, team and player cards, edit controls and stat chips.
- Draw a transparent status bar over the same dynamic surface as the app header.
- Use a Flux Phone-style search field with a dedicated search action, connected results and native history, clear and speech controls.
- Add light system haptics for day changes, calendar picks, tab strips and grouped filter chips.
- Style window insets after attachment so opening Search can finish creating its window.
- Give Following a wider, taller pill and align the News strip to its leading edge.
- Theme the date picker grid, weekday header, Today action and date selection states.
- Use Android's haptic feedback setting for one tick on bottom destination changes.
- Match detail tabs start at the leading edge. Match-specific colors and surfaces apply to the score panel, previews, voting, player details, tables and H2H.
- Keep each bottom navigation icon at the same height during Material selection transitions.
- Use the More screen's Lineup Builder and Settings rows to locate the Following shortcut.
- Keep the selected tab label and floating Today shortcut in contrasting palette colors.
- Give league toolbar text actions their own pill geometry and theme News section headers.
- Recheck attached fixture backgrounds after recycling and live refreshes.
- Center the bottom navigation content in a 74dp minimum bar and anchor the expanding indicator to the icon container.
- Clip scrolling dates to the rounded track and follow native tab selection.
- Use rounded calendar, search and overflow icons in 40dp circles with 48dp touch targets. Give Live a wider pill.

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
