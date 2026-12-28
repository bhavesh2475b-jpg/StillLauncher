# Still — Material 3 Expressive Dumb Launcher for Android

**Still** is a calm, intentional Android home launcher built with **Kotlin**, **Jetpack Compose**, and **Material 3 Expressive** (`MaterialExpressiveTheme`, `MotionScheme.expressive()`, `MaterialShapes`, and wavy progress indicators).

## What It Includes

- **Intentional Home Screen** — Expressive clock with **6 switchable styles** (*Minimal*, *Stacked*, *Pebble Analog*, *Editorial Serif*, *Tiles*, and *Words* — long-press the clock or pick from a live preview grid in Settings), date, daily screen time wavy progress bar, up to 6 text-first pinned essential apps, adaptive scrollable body with a pinned bottom floating pill dock (Phone, Messages, Camera, Focus, All Apps) that never overflows off-screen, and smooth swipe-up-to-open-drawer gesture.
- **Anti-Distraction App Drawer** — Alphabetical text-first list (with optional subtle monochrome icons), expressive pill search bar, filter chips (*All*, *Essentials*, *Pinned*, *Limited*, *Blocked*), and long-press controls on every app.
- **Hide Distraction Apps (Vault)** — Hidden apps disappear completely from the Home screen and App Drawer. Access them under **Settings → Hidden Apps Vault**, guarded by either a **4-digit PIN** or a **3.5-second hold-to-unlock** gesture.
- **Mindful Launch Pause ("Pause & Breathe")** — Optional breathing countdown overlay with an animated `MaterialShapes.Cookie9Sided` shape, today's open count & usage, and an **Intention Timer** (2 / 5 / 10 min) before entering distracting apps.
- **App Blocking & Daily Time Limits** — Block apps outright, set per-app daily budgets (5–60m), rename distracting apps to calmer aliases, and toggle **Strict Mode** to remove the hold-to-override escape hatch.
- **Daily Focus Block Scheduler** — Plan recurring daily or weekday focus blocks with a 24-hour visual timeline & live "now" marker, quick routine templates, overnight support, overlap warnings, skip-today for non-strict blocks, duplicate/edit/delete, per-block custom allowed app lists, **Strict Lock**, **Night Calm Monochrome**, and optional Pomodoro subject linking. Enforced automatically across both the launcher and `AppBlockerService`.
- **Pomodoro Timer (Subject & Topic-Wise)** — Persisted timer (`Focus` / `Short Break` / `Long Break` / `Paused`), customizable **Subjects** and nested **Topics**, presets (*Classic 25/5*, *Deep 50/10*, *Sprint 15/3*, plus custom saved presets), optional distraction blocking during focus rounds, and a live Home screen card.
- **Detailed Pomodoro Stats** — Today / 7 Days / All Time totals, completion rate, average round length, **current & best day streaks**, 7-day rolling focus pill chart, **Subject-wise** and **Topic-wise** breakdowns, and recent session history.
- **Custom Time Everywhere** — Reusable custom duration dialog across Focus sessions (with saved custom presets), Pomodoro rounds, per-app daily limits (`1–720m`), Mindful Pause intention timers (`1–120m`), daily screen time goal (`15–960m`), and breathing pause length (`3–120s`).
- **Music Widget on Home** — Optional expressive media controller (`NotificationListenerService` + `MediaSessionManager`, zero notification content read or stored) displaying album art, track/artist, animated wavy progress bar, previous/play-pause/next controls, and one-tap jump to the active player. Toggle it or enable **Only show when playing** (auto-hides smoothly when idle) from **Settings** or by **long-pressing the Home background**.
- **Search in Settings** — Live pill search bar filtering appearance, clock styles, Music widget, Pomodoro, friction controls, Vault PIN, and Android setup by title or keyword.
- **Focus Sessions & Bedtime Downtime** — Start timed Focus Sessions with presets, saved custom durations, custom labels, circular wavy countdown, and optional **Strict Lock**, or schedule overnight Bedtime Downtime with automatic **Night Calm Monochrome** dimming.
- **Real Screen Time Tracking** — Uses Android `UsageStatsManager` (`UsageEvents`) on-device for daily totals, open counts, per-app breakdowns, and a 7-day rolling pill bar chart.
- **Optional Focus Guard (`AccessibilityService`)** — Watches *only* the foreground package name (`canRetrieveWindowContent="false"`) so blocked apps, daily limits, Focus Sessions, and Downtime stay enforced even if opened from notifications or recents, while keeping system launchers (including Pixel Launcher and installed `CATEGORY_HOME` launchers) safely unblocked.
- **Material 3 Expressive Themes** — Dynamic wallpaper color (Android 12+), **Sage**, **Clay**, **Slate**, **E-Ink Monochrome**, plus **Light / Dark / System / AMOLED Pure Black**.

## Build & Install

```bash
gradle testDebugUnitTest assembleRelease
```

Install the minified release APK onto a connected Android device or emulator:

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

For permanent private release signing in GitHub Actions, add `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` under **Settings → Secrets and variables → Actions**.

Then set **Still** as your default Home app, and optionally grant **Usage Access** (screen time & daily limits), **Media Access** (Music widget), and **Focus Guard** (global blocking across notifications & recents) from **Settings → Android setup**.

## Project Layout

- `app/src/main/java/com/still/launcher/ui/theme/` — `MaterialExpressiveTheme`, `MotionScheme.expressive()`, palettes, AMOLED variant, and typography.
- `app/src/main/java/com/still/launcher/data/` — `Models.kt`, `PreferencesStore.kt` (DataStore), `AppRepository.kt`, `UsageStatsRepository.kt`.
- `app/src/main/java/com/still/launcher/util/` — Pure deterministic `BlockPolicyEngine.kt` and `TimeFormat.kt`.
- `app/src/main/java/com/still/launcher/service/` — Privacy-first `AppBlockerService.kt`.
- `app/src/main/java/com/still/launcher/ui/components/` — Reusable expressive shapes, wavy bar, floating dock, hold-to-confirm button, and `AppActionSheet`.
- `app/src/main/java/com/still/launcher/ui/screens/` — Home, App Drawer, Wellbeing, Focus & Downtime, Mindful Pause / Block overlays, Hidden Apps Vault, and Settings.
