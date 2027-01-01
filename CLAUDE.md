# SkyCtrl

Weather for your places (forecasts, the next 2 hours, air quality and pollen, MeteoAlarm warnings, sun and moon) in the VKNXWorks Ctrl series. The Android port of SkyCtrl-Linux (Rust/GTK, `~/SkyCtrl-Linux` on the dev PC): same features, strings and backup format where Android allows. Kotlin, Jetpack Compose, Material 3, manual DI (`AppContainer`), DataStore for settings, sealed JSON files for places, kept forecasts and the background check's state. Template: DocCtrl.

## Layout

- `data/weather/`: pure Kotlin, tested on the JVM: `Model.kt` (model.rs: conditions, forecast, sanitize, days from hours), `Zone.kt` (time.rs, java.time), `Astro.kt` (astro.rs, SunCalc), `Units.kt` (units.rs; words as indexes, turned into strings by `ui/weather/Format.kt`), `WeatherRepository.kt` (weather.rs: per-place state, 15-minute freshness, fetch, region lookup, kept forecasts).
- `data/api/`: `Http.kt` (HttpsURLConnection GET, HTTPS only, 24 MB cap, gzip; no OkHttp), `OpenMeteo.kt`, `Met.kt`, `MeteoAlarm.kt`, `Geocode.kt` (parsers are pure functions on JsonElement).
- `data/places/`: `Place.kt` (Linux's JSON field names), `PlacesRepository.kt` (sealed), `Locator.kt` (LocationManager, coarse only, no Google location services).
- `data/settings/`: `AppSettings.kt` (Linux's keys and values), `SettingsBackup.kt` (Linux's backup format `{"app":"SkyCtrl","format":1,...}` plus Android-only privacy keys Linux ignores; privacy only gets stricter).
- `data/notify/NotifyLogic.kt` (notify.rs decisions), `background/` (JobScheduler `CheckJobService`, `Notifier` with four channels, `DebugHooks` for debug builds).
- `widget/`: the two home-screen widgets. `WidgetLook.kt` (one widget's options; one file per widget number in `files/widgets`, not in backups), `WidgetFit.kt` (pure: text sizes and which lines fit, tested), `WidgetPen.kt` (draws a RemoteViews for each size the launcher names), `SkyWidgets.kt` (the providers), `WidgetOptionsActivity.kt` (the launcher's way to the options; not exported). Layouts: one body per widget, six wrappers that only differ in their theme (white, dark, card; with and without shadow). The launcher reapplies onto the last drawing, so every view that one state hides must be shown again by the others.
- `ui/weather/`: `Sky.kt` (sky.rs drawing and the animated sky), `Charts.kt` (charts.rs), `WeatherTab.kt` (header, cards, tiles), Today / Hourly / Daily / Day / Air / Alerts screens. `ui/places/` (Places tab, search, the location switch). `ui/settings/`.

## Hard rules

- **Google-free**, telemetry-free, no WebView, no OkHttp. Only the services the README names; coordinates rounded to 4 decimals; current location rounded to ~100 m, coarse permission only, never in the background.
- Every user-facing string in `strings.xml` in en/nl/fr/de. New strings: add them to `~/ctrl-android-tools/skyctrl-strings.py` and run `android-strings.py` (translations from SkyCtrl-Linux's `data/i18n`).
- Settings open only from the profile picture. The backup format stays compatible with SkyCtrl-Linux both ways.
- Background work only with "Run in the background" on.

## Tests

`./gradlew testDebugUnitTest`: JUnit 4 tests for `data/` (the Linux tests and vectors, synthetic service answers and hostile mutations of them). Debug builds take `-e`-style extras for emulator checks: `--ez skyctrl_test_fake_alert true` (a made-up warning) and `--ez skyctrl_test_check_now true` (runs the background check sending every notification once).

## Build, signing, releasing, changelog

As DocCtrl: AGP 9.5.1, Gradle 9.9.2, Kotlin 2.4.21, Compose BOM 2026.09.00, compileSdk 37, minSdk 35, targetSdk 36; dependency verification in `gradle/verification-metadata.xml`; `build.yml` with an unsigned build job (unit tests, Google-free and permission checks) and a separate sign job checking `EXPECTED_CERT_SHA256` (must match README.md and SECURITY.md); a release only when `versionName` is bumped, with a CHANGELOG section for it.
