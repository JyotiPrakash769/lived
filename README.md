# Lived

A bucket-list journal for Android 13+ (API 33+): plan things, live them, keep the memory.
Kotlin + Jetpack Compose, local-first, no account.

<p>
  <img src="docs/board-night.png" width="200" alt="Board at night">
  <img src="docs/notebook-night.png" width="200" alt="Notebook at night">
  <img src="docs/map-day.png" width="200" alt="Memory map by day">
  <img src="docs/map-night.png" width="200" alt="Memory map at night">
</p>

## What it does

- **How it works.** A short hands-on tour on first launch: write an idea, tick it and feel the
  stamp land, favourite the memory, then name your first list. Replay it from Settings.
- **Board.** A cork board home screen: your current list with a tally, a countdown to the
  list's end, a "this weekend" sticky with a shuffle, the year's places stamp, recent
  snapshots, and a quick-add line.
- **Notebooks.** Lists for a season, a year or a lifetime. Tick something off and it gets a
  dated "Lived" stamp, then glides down into the Lived section as a memory.
- **Memories.** Each lived thing can hold a photo, a place, a date and a note. Take a photo
  in the app or pick one, and the place fills in from the photo's location if it has one.
- **Map.** A hand-drawn style map with your memories pinned as photos. Tap one for a
  "Remember this?" postcard, share it as an image, or jump back to its page.
- **On this day.** Optional reminders when something you lived happened on this day in an
  earlier year.
- **Widget.** A "this weekend" sticky for the home screen, with shuffle and "Lived it".
- **Up next, your order.** Long-press and drag to reorder. Search across every notebook.
- **Updates.** Lived checks its GitHub releases and offers new versions in the app: download,
  SHA-256 check, then Android's own "Update this app?" prompt. Can be turned off in Settings.
- **Backup.** Save everything (lists and photos) to one zip and restore it on any phone.
- **Day and night.** System, Day or Night, with a smooth blend between them.
- **Feel.** Every action has its own haptic, tuned for Pixel, and all motion is spring-based.
  A haptics lab in Settings lets you feel each one and set the strength.
- **Accessible.** TalkBack labels for stamps, tallies and hearts, and "Move up/down"
  actions in place of dragging.

Your lists and photos stay on the phone in a small JSON file. No account and no analytics.
The network is only used for map tiles, looking up place names, and checking GitHub for a
newer version of Lived (which sends nothing about you).

## Run it

Open this folder in Android Studio and press Run, or from a terminal:

```
./gradlew :app:installRelease
```

Use the **release** build to judge smoothness. It is R8-optimised and ships baseline
profiles; debug builds of Compose are noticeably slower.

### Signing and releases

Release builds are signed with the key in `keystore.properties` (project root or
`~/lived-signing/`), or from the `LIVED_STORE_FILE`, `LIVED_STORE_PASSWORD`, `LIVED_KEY_ALIAS`
and `LIVED_KEY_PASSWORD` environment variables. With none of those, it falls back to the debug
key. Keystores and `keystore.properties` are git-ignored.

Pushing a `v*` tag runs `.github/workflows/release.yml`: unit tests, a signed release build,
and a GitHub release with the APK and its SHA-256. Notes come from `docs/releases/<tag>.md`.

## Where things live

| Area | File |
|---|---|
| Haptics (Pixel vibration primitives + fallbacks) | `app/src/main/java/app/lived/haptics/Haptics.kt` |
| Motion springs + shared-element helpers | `ui/motion/Motion.kt` |
| Navigation, screen transitions, tab bar wiring | `ui/LivedApp.kt` |
| Board (home) | `ui/board/BoardScreen.kt` |
| Notebook + add/edit sheet | `ui/notebook/` |
| Map + postcard sheet | `ui/map/MapScreen.kt`, `assets/map_style.json` (+ `_dark`) |
| Paper textures, polaroids, stamp, tally, checkbox | `ui/components/` |
| Data (JSON store, starter list, backup, ordering, search) | `data/` (+ tests in `app/src/test/`) |
| Reminders, widget, deep links | `system/` |
| Settings + haptics lab | `ui/settings/SettingsSheet.kt` |
| How-it-works tour | `ui/tour/Tour.kt` |

## Motion and haptics rules

- Everything that moves uses springs (`Motion.gentle / bouncy / snappy`), never fixed
  durations, so motion stays fluid when interrupted and at 90/120 Hz.
- Animated values are read inside `graphicsLayer {}` / `offset {}` lambdas, so animations
  only redraw or relayout and never recompose.
- Every haptic is named by intent (`Haptic.Stamp`, `Haptic.Pin`, …). On Pixel they play as
  vibration-primitive compositions with `USAGE_TOUCH`, so they follow the user's
  touch-feedback setting. Other phones fall back to `HapticFeedbackConstants`.
- Transitions: tabs slide in the direction of travel. The list card grows into the notebook
  (container transform), photos fly between screens (shared elements), and predictive back
  scrubs all of it.
- Day/night: every colour comes from one `Palette` (`ui/theme/Theme.kt`). Switching blends
  the whole palette with a spring, swaps the map style in place and flips the system-bar
  icons, without recreating the activity. Photos, postcards and stickies stay paper-coloured
  at night, so their text uses the fixed `PhotoInk`.

## Credits

- Map data © OpenStreetMap contributors, tiles by OpenFreeMap (attribution shown on the map).
- Fonts: Fraunces, Caveat and Inter (SIL Open Font License).
