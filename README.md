# Nourish

A diet tracker for Android built on the Material Glass design language
(from [Rahkeen/MaterialGlass](https://github.com/Rahkeen/MaterialGlass), MIT).
Install `dist/Nourish.apk` on Android 14+.
design from [Rahkeen/MaterialGlass](https://github.com/Rahkeen/MaterialGlass) (MIT).

- `glass/` – `GlassScope`, `glass` modifier, shader (needs API 34+)
- `components/` – GlassMediaControls, GlassHorizontalFloatingToolbar, GlassFabMenu, GlassSplitButton, GlassButtonGroup, GlassIconButton, GlassRadialMenu
- `ui/theme/` – theme + Google Sans Flex / Plex Mono fonts
- `MainActivity.kt` – minimal demo: scrolling content with a glass toolbar and media controls on top

Anything inside `GlassScope { }` is what glass refracts. Build with `./gradlew assembleDebug`
(needs Android SDK 37.1; see `app/build.gradle.kts`).
