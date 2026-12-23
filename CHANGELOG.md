# Changelog

What changed in each SkyCtrl release. Every release on the [Releases page](https://github.com/VoidedKN0X/SkyCtrl/releases) also lists the exact changes in that build.

To publish a new version: bump `versionCode` and `versionName` in `app/build.gradle.kts`, add a section here, and push to `main`. Pushes without a version bump only build; they don't make a release.

## v0.3.1 (2026-12-23)

Checked on a test phone (Galaxy S9, Android 16) with test builds of this version: the update over 0.3.0 keeps the place and the PIN; a reset that was cut off right after confirming is finished at the next start, with the places gone and the lock off; a normal reset; the home-screen widget shows "Add a place in SkyCtrl" after both; 0 ms of processor time in 65 seconds in the background with the weather page open. What happens when something can't be deleted is checked by automatic tests only.

### Security
- **"Forgot PIN?" can no longer be cut off halfway.** The app now first writes down that a reset was started, then starts again, deletes everything and takes the lock off as the very last step. If the app is closed, crashes or the phone goes off in between, the next start finishes the reset before anything is shown. Your places and settings go, and widgets show no old weather. If something can not be deleted, the lock stays on and the app says so.

### Fixed
- The weather page's clock stands still in the background and is right again when you come back.

## v0.3.0 (2026-12-22)

### Added
- **SkyCtrl's weather in the Kvaesitso launcher.** Switch Kvaesitso on in Settings > Share weather, then turn on the SkyCtrl plugin in Kvaesitso's own settings and set it as the weather provider. The launcher gets the weather SkyCtrl last fetched for your place, without its coordinates. It's off until you switch it on, and only that launcher gets an answer.

### Changed
- **The moving sky uses much less battery.** It moves when you open Today or touch the page, comes to rest after a few seconds, and stands still while you scroll. Scrolling through Today is a little smoother too.

## v0.2.0 (2026-12-22)

### Added
- **Two home-screen widgets.** "Weather" shows the temperature, the condition and today's high and low, and the coming hours when you make it taller. "Weather and clock" adds the time and the date, in your phone's language and 12 or 24 hour style. Tap the weather to open SkyCtrl, the time to open ClockCtrl or your phone's own clock app.
- The widgets never wake the phone by themselves: they follow the app and "Run in the background", and the clock is Android's own. The refresh sign on the taller widget fetches the weather right away. "Hide in widgets" (Settings > Privacy and security) leaves only the clock.
- **Share weather.** Pick Gadgetbridge in Settings and your watch shows SkyCtrl's weather, with the coming hours and days, air quality, sun and moon. Off until you pick an app; the app gets the place's name but not its coordinates.
- Tapping the tab you are on scrolls its page back to the top.

### Changed
- Turning the phone keeps the page you were on.

## v0.1.4 (2026-12-18)

### Fixed
- **Daily list with large text:** the chance of rain and the temperatures no longer wrap onto two lines ("100" over "%"), and day names are no longer cut ("Donner…"). The columns grow a little and a value that still doesn't fit gets smaller.
- **Hourly list with large text:** a long "Now" (like "Maintenant") no longer squeezes the weather beside it, which may take two lines.
- The small print in the hourly chart no longer overlaps with large text.
- The current tab always shows its name when there is room for it.
- A switch's explanation is never cut short; tiles next to each other are the same height; sideways, the tab names keep clear of the screen's edge; single-line texts end in an ellipsis or shrink instead of being cut off.

### Security
- The keyboard is asked not to learn from what you type in SkyCtrl. Words it already knows are still suggested.
- Releases are signed with APK Signature Scheme v3 as well as v2, with the same key: updates install as before.

## v0.1.3 (2026-12-15)

### Fixed
- A notification or app shortcut tapped after Android had closed SkyCtrl in the background is no longer ignored.
- **Phone on its side:** screens keep clear of the navigation buttons and the camera cutout at the left or right edge.
- **Large text:** the bottom bar shows the selected tab's name only when it fits whole (no "Vi…"); a switch's explanation in Settings is never cut short.
- **French:** "Mis à jour à l'instant" with a small letter mid-sentence; a date there keeps its capitals in English.
- **Large text:** "Now" in the next 24 hours stays on one line.

## v0.1.2 (2026-12-15)

### Fixed
- An empty screen inside a scrolling page (no forecast or no results yet) could close SkyCtrl in 0.1.1; it shows its message again.

## v0.1.1 (2026-12-15)

### Changed
- The **bottom bar** sits lower, closer to the bottom edge, like the other Ctrl apps.

### Fixed
- **A day's page, air quality or warnings** reopened by Android after it had closed SkyCtrl in the background showed "No daily forecast" until you went back; the kept forecast is now read for every screen.
- **Notifications turned off** (the question declined, or off in Android's settings) now show as a row under Run in the background that opens Android's notification settings, not only as a short message.
- **Large text:** the bottom bar's tabs always fit (the selected tab's name shortens if it must), and long words in the detail tiles break at a hyphen ("NIEDER-SCHLAG") instead of anywhere.
- **Back** tapped twice quickly could close the main screen too and leave an empty screen.
- Empty screens' buttons no longer hide behind the bottom bar at large text sizes.

## v0.1.0 (2026-12-15)

The first Android version of SkyCtrl, the Ctrl series' weather app (until now only on Linux phones). No account, no key, no Google location services.

### New
- **Places:** search any city, town or village in your language, rename, reorder and remove them, each with its weather now; **Current location** from Android's own location service (approximate only, off until you allow it).
- **Today:** warnings, the current weather on an animated sky, the next 2 hours of rain, the next 24 hours, the week, and detail tiles for wind, humidity, UV, pressure, visibility, clouds, precipitation and feels like.
- **Hourly** charts for the next 48 hours (temperature, precipitation, wind, UV, humidity, pressure, clouds) and every hour's details; **Daily** for up to 16 days, with a page per day.
- **Air quality and pollen** from CAMS, with the European and US index, every pollutant, the next days and hours.
- **Sun and moon**, worked out on the phone: sunrise, sunset, the sun's arc, the moon's phase, moonrise and moonset.
- **Official weather warnings** for Europe from MeteoAlarm, in your language where the weather service sends it.
- **Sources:** Open-Meteo or MET Norway. **Units** for temperature, wind, precipitation, pressure, distance and time.
- **Notifications** with Run in the background: new warnings, rain soon, an always up-to-date current weather notification and a morning forecast.
- **Offline:** the last forecast of each place is kept, encrypted, and shown without a connection.
- **App shortcuts:** Places, Add a place, 16-day forecast.
- **Backup and restore** of places and settings in the same format as SkyCtrl for Linux, the **app lock** with PIN and fingerprint, **Hide in screenshots** and **Hide in recent apps**.
- English, Dutch, French and German.
