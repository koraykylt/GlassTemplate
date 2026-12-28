# Glass Template

Android (Jetpack Compose) starter app using the Material 3 Expressive + liquid-glass
design from [Rahkeen/MaterialGlass](https://github.com/Rahkeen/MaterialGlass) (MIT).

- `glass/` – `GlassScope`, `glass` modifier, shader (needs API 34+)
- `components/` – GlassMediaControls, GlassHorizontalFloatingToolbar, GlassFabMenu, GlassSplitButton, GlassButtonGroup, GlassIconButton, GlassRadialMenu
- `ui/theme/` – theme + Google Sans Flex / Plex Mono fonts
- `MainActivity.kt` – minimal demo: scrolling content with a glass toolbar and media controls on top

Anything inside `GlassScope { }` is what glass refracts. Build with `./gradlew assembleDebug`
(needs Android SDK 37.1; see `app/build.gradle.kts`).
