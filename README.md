# Nourish

A Material 3 Expressive × Liquid Glass diet tracker for Android, built on the
[Rahkeen/MaterialGlass](https://github.com/Rahkeen/MaterialGlass) design language (MIT).

Install [`dist/Nourish.apk`](dist/Nourish.apk) on Android 14+ (API 34+).

## Features

- **Today** — calorie ring with Material 3 Expressive `Sunny` shape accent, wavy macro progress bars (`LinearWavyProgressIndicator`), hydration tracker, meal sections with long-press glass radial menu (Duplicate, Double portion, Delete), and a floating glass FAB menu (`Scan with AI`, `From photos`, `Search foods`).
- **AI Calorie Scanner (Gemini)** — take a photo or pick from the gallery to detect meal items per 100 g with estimated grams and confidence. Adjust portions with sliders; totals are computed locally and reconciled via Atwater math.
- **AI Coach & Recipes (Gemini)** — multi-turn chat seeded with your exact profile, targets, remaining calories/macros, meal breakdown, 7-day trend, and logged weights for tailored advice and recipe ideas.
- **Insights** — 7-day calorie chart, summary stats, weight trend chart, and weight logging.
- **Goals & Appearance** —
  - Profile-based targets computed with **Mifflin–St Jeor BMR**, activity-scaled TDEE, 7700 kcal/kg goal rate, safe floors (75% TDEE, 1200 kcal F / 1500 kcal M), protein by body weight (capped at 40% kcal), fat floor (≥ 25% kcal and 0.6 g/kg), and carbs as the remainder.
  - **Material You dynamic colors** enabled by default (plus optional seed swatches).
  - **Theme mode** (`System` / `Light` / `Dark`) switching live without restarting the app.
  - Gemini API key and model name configuration (default: `gemini-helium`), stored locally on device.
- **Material 3 Expressive touches** — collapsing **Google Sans Flex** headers that smoothly transition weight (`800 → 220`) and size (`44 → 26`) as you scroll, `MaterialShapes` badges/avatars, wavy progress bars, `LoadingIndicator`, and liquid-glass floating controls (`GlassHorizontalFloatingToolbar`, `GlassFabMenu`, `GlassSplitButton`, `GlassButtonGroup`, `GlassRadialMenu`).

## Gemini API setup

1. Open **Goals → Gemini AI**.
2. Paste your own Gemini API key (stored locally in `SharedPreferences` on your device; never bundled or committed).
3. AI estimates are approximate and may vary by ~20% depending on lighting and portion visibility—use the portion sliders to fine-tune grams before logging.

> **Note:** This build has been compiled cleanly in a headless environment (no emulator attached), and the Gemini REST Interactions API integration has not yet been tested against a live API key.

## Project structure

- `glass/` — `GlassScope`, `glass` modifier, AGSL shader (API 34+)
- `components/` — liquid-glass toolbar, FAB menu, split button, button group, icon button, radial menu
- `ui/theme/` — Material Glass theme and Google Sans Flex / Plex Mono fonts
- `diet/` — `Nutrition.kt`, `Data.kt`, `Gemini.kt`, `Collapsing.kt`, `Components.kt`, `TodayScreen.kt`, `AddScreen.kt`, `ScanScreen.kt`, `CoachScreen.kt`, `InsightsProfile.kt`, `NourishApp.kt`

## Build

Requires Android SDK 37.1 (see `app/build.gradle.kts`).

```bash
./gradlew assembleDebug
./gradlew assembleRelease
```
