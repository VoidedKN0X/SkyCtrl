# SkyCtrl

**Weather for your places, with forecasts, air quality, pollen and official warnings.**

[![Latest release](https://img.shields.io/github/v/release/VoidedKN0X/SkyCtrl?label=download)](https://github.com/VoidedKN0X/SkyCtrl/releases/latest) ![Android 15+](https://img.shields.io/badge/Android-15%2B-3DDC84?logo=android&logoColor=white) [![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE) ![Telemetry-free](https://img.shields.io/badge/telemetry-none-brightgreen) ![No account](https://img.shields.io/badge/account-none-brightgreen) [![Sponsor](https://img.shields.io/badge/sponsor-GitHub-ea4aaa?logo=githubsponsors&logoColor=white)](https://github.com/sponsors/VoidedKN0X)

SkyCtrl is a weather app that needs no account or key: it talks straight to public weather services (Open-Meteo, MET Norway, MeteoAlarm) and sends them only the places you look at. No Google location services, no ads, no tracking.

Part of the [Ctrl series](#the-ctrl-series) by VKNXWorks. It's the Android version of [SkyCtrl for Linux phones](https://github.com/VoidedKN0X/SkyCtrl-Linux), with the same features where Android allows.

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/VoidedKN0X/SkyCtrl"><img src=".github/assets/badge_obtainium.png" alt="Get it on Obtainium" height="80"></a> <a href="https://voidedkn0x.github.io/CtrlF-Droid/"><img src=".github/assets/badge_ctrlf-droid.png" alt="Get it from our F-Droid repo" height="80"></a>

## Screenshots

<p>
<img src=".github/assets/screenshots/1-today.png" width="200" alt="Today">
<img src=".github/assets/screenshots/2-hourly.png" width="200" alt="Hourly">
<img src=".github/assets/screenshots/3-daily.png" width="200" alt="Daily">
<img src=".github/assets/screenshots/4-today-light.png" width="200" alt="Today light">
</p>

## Features

- **Places:** search any city, town or village (Open-Meteo's geocoding, from GeoNames) in your language; rename ("Home"), reorder and remove places; each shows its weather now in the list. Up to 30 places
- **Current location** (off until you allow it, with a clear question first): Android's own location service, approximate location only, read only when that place is refreshed, rounded to about 100 m and only sent to the weather services
- **Sources:** Open-Meteo by default (the best model for each place, 16 days, every detail), or MET Norway (about 10 days). Belgium's KMI/IRM has no public forecast service; Open-Meteo includes its ALARO model, and its warnings come in through MeteoAlarm
- **Today:** weather warnings on top, then the current weather on an animated sky (temperature, condition, feels like, high and low, chance of rain), the next 2 hours of rain in 15-minute steps, the next 24 hours, the week, and detail tiles: wind with a direction arrow and gusts, humidity and dew point, UV index with its level, pressure with its trend, visibility, cloud cover, today's precipitation and feels like
- **Hourly:** a sideways-scrolling chart of the next 48 hours for temperature (with feels like and condition symbols), precipitation (amount and chance), wind (speed, gusts, direction), UV index, humidity, pressure or cloud cover; then every hour with its details (tap for more)
- **Daily:** up to 16 days with symbols, chance of rain and temperature range bars; tap a day for its page: summary, precipitation, wind, UV, the day's air quality, its hours as a chart and a list, and its sun and moon
- **Air quality and pollen** (CAMS through Open-Meteo): the European and US air quality index with advice, PM2.5, PM10, ozone, nitrogen dioxide, sulphur dioxide and carbon monoxide, the index for the next days and hour by hour, and pollen in Europe (alder, birch, grass, mugwort, olive, ragweed) with levels
- **Sun and moon:** sunrise, sunset, daylight and the sun's arc; the moon's phase (drawn), how much is lit, moonrise and moonset. Worked out on the phone, so they're right for every source and offline
- **Weather warnings** from MeteoAlarm, the official warnings of Europe's national weather services, matched to each place by the warning's area, its region or its name, in your language where the service sends it; each with level, area, times, description, advice and a link
- **Units:** °C or °F; km/h, m/s, mph, knots or Beaufort; mm or inches; hPa, inHg or mmHg; km or miles; 24 or 12 hours (or like the phone)
- **Offline:** the last forecast of each place is kept (encrypted) and shown without a connection, marked "Offline" with when it was updated
- **Notifications** (all off until you turn them on), with **Run in the background**: new weather warnings (from yellow, orange or red up), "rain soon" when rain is about to start in the next 2 hours, one quiet **current weather** notification that stays up to date and shows on the lock screen, and a **morning forecast** at the time you choose. Android's job scheduler runs the check every 30 minutes to 12 hours, only with a connection, batched with other apps' work, so it costs very little battery
- **Animated backgrounds:** a light moving sky per condition (clouds, rain, snow, fog, stars, the sun's glow, lightning), only while it's on screen, resting a few seconds after your last touch; can be turned off
- **Two home-screen widgets**, both resizable and without a background: **Weather** (temperature, condition, high and low, and the coming hours when you make it taller) and **Weather and clock** (the time and the date on the left, the weather on the right). Each has its own options: a card behind it, the colour of the text, a shadow, the size, the weight of the clock, coloured or plain symbols, and which lines it shows. A tap on the weather opens SkyCtrl; a tap on the time opens ClockCtrl or your phone's own clock app. See [the widgets](#the-widgets)
- **Share weather** (off until you pick an app): with your watch through [Gadgetbridge](https://gadgetbridge.org), and with the [Kvaesitso](https://kvaesitso.mm20.de) launcher as its weather provider
- **App shortcuts** (long-press the icon): Places, Add a place, 16-day forecast
- **Backup and restore** of your places and settings as a file, in the same format as SkyCtrl for Linux (never the PIN, the app lock or where you are; privacy settings only get stricter)
- **App lock** with its own PIN and optional fingerprint unlock, and **Hide in screenshots** / **Hide in recent apps** (both off until you turn them on)
- **English, Dutch, French and German**, following your phone's language
- **Ctrl look**, shared by every Ctrl app: dark and light, following your phone's dark theme setting, one accent colour per app (SkyCtrl's is purple, or your wallpaper's), your phone's own fonts; landscape, tablet and foldable layouts
- **Short vibrations** when you switch tabs, flip a switch or type your PIN; a firmer one after a wrong PIN. They are Android's own touch feedback, which has its setting in Android

## Requirements

- Android 15 or newer, on a 64-bit ARM phone (nearly every phone from the last several years)
- An internet connection for new forecasts (the last ones show offline)
- **Google-free and de-Googled:** no Google Play services, Firebase or other Google libraries, and no Google location services: "Current location" uses Android's own location service. It works the same on de-Googled phones (GrapheneOS, CalyxOS, /e/OS, LineageOS without Google apps)

## Install

1. Open the [latest release](https://github.com/VoidedKN0X/SkyCtrl/releases/latest) on your phone, scroll down to **Assets** and tap the file that ends in `.apk` (for example `SkyCtrl-v0.1.0.apk`). The "Source code" zip and tar.gz files are not the app; you don't need them.
2. Open it on your phone. Android may ask you to allow installing apps from your browser or file manager.
3. Updates install over the old version. Your places and settings are kept.

**Automatic updates:** on your phone, tap one of the buttons above.

- **Obtainium:** install [Obtainium](https://github.com/ImranR98/Obtainium) first. The button adds SkyCtrl and installs every new release for you.
- **F-Droid:** adds the [CtrlF-Droid repo](https://voidedkn0x.github.io/CtrlF-Droid/) to F-Droid, Droid-ify or Neo Store, with every Ctrl app and automatic updates.

If the Obtainium button doesn't open the app, add `https://github.com/VoidedKN0X/SkyCtrl` in Obtainium by hand.

## Is it safe to install?

- **Open source.** All of SkyCtrl's code is in this repo, under the GPL-3.0 licence. Anyone can read it.
- **Built by GitHub, not on a personal computer.** Every release on the Releases page is built by [the build workflow](.github/workflows/build.yml) on GitHub Actions, straight from the code in this repo. Each build also runs the unit tests and checks that the app asks for no other permissions than the ones below and has no Google libraries. The signing key is kept away from the build: one job builds the APK without any secrets, and a separate job that runs no code from this repo signs it and checks the signature against the fingerprint below.
- **Always signed with the same key.** Android refuses to install an update signed with a different key over SkyCtrl, and the CtrlF-Droid repo only accepts APKs signed with this key. The SHA-256 fingerprint of SkyCtrl's signing certificate is:

  ```
  B9:0C:5E:78:DA:87:D0:83:1F:4A:19:6E:E4:C6:26:3D:3E:03:52:83:39:98:1F:71:64:2E:42:66:3E:40:6A:BC
  ```

  Advanced users can check it with [AppVerifier](https://github.com/soupslurpr/AppVerifier).

**Check a download.** Every release is built and published by GitHub Actions, never on a personal computer:

- The release notes end with the APK's **SHA-256** checksum. Compare it with `sha256sum SkyCtrl-vX.Y.Z.apk` (or `Get-FileHash` on Windows).
- Each release APK has a signed **build provenance attestation**. With the [GitHub CLI](https://cli.github.com/), `gh attestation verify SkyCtrl-vX.Y.Z.apk -R VoidedKN0X/SkyCtrl` proves it was built by this repo's workflow from the tagged commit.
- The signing-certificate fingerprint above stays the same for every release.

**Permissions.** SkyCtrl asks for only this:

| Permission | What SkyCtrl uses it for |
| --- | --- |
| Full network access | Forecasts, air quality, warnings and place search from Open-Meteo, MET Norway, MeteoAlarm and GISCO, over HTTPS. No other servers. |
| View network connections | The background check only runs when the phone has a connection. |
| Approximate location | Only for **Current location**, off until you turn it on; Android asks you first. Never precise location, never in the background: the background check uses the last known spot. |
| Send notifications | Warnings, rain soon, the current weather and the morning forecast, all off until you turn them on; Android asks you first. |
| Run at startup | The planned background check survives a restart of the phone. Nothing runs unless **Run in the background** is on. |
| Use biometric hardware | Optional fingerprint unlock for the app lock. |
| App-internal broadcasts (`com.vknxworks.skyctrl.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`) | Added by AndroidX so that only SkyCtrl itself can send to its own internal receivers. It isn't something you grant and gives no access to anything. |
| Hide other apps' floating windows over the PIN screen | While the lock or PIN screen is showing, other apps' floating windows are hidden over it, so nothing can cover or imitate it. No prompt. |

No camera, storage, contacts, precise or background location permission.

See [Privacy](#privacy) for what happens to your data.

## Getting started

- **Add a place:** tap **Add a place**, type a city, town or village and pick it from the list. Or turn on **Current location** in the Places tab.
- **Switch places:** tap the place's name at the top of Today, Hourly or Daily. The Places tab shows them all with their weather now; the ⋮ button renames, moves, removes a place or makes it the one notifications are about.
- **Refresh:** forecasts refresh by themselves when they're older than 15 minutes; the refresh button at the top fetches one now.
- **Notifications:** Settings > Notifications > **Run in the background**, then pick what you want. Android asks once whether SkyCtrl may send notifications.
- **Widgets:** long-press an empty spot on your home screen, choose **Widgets** and look for SkyCtrl. Its options: long-press the widget, or **Settings > Widgets**.
- **Weather on your watch:** Settings > **Share weather**, then switch on Gadgetbridge.

Settings and About are behind your profile picture at the top right of every tab.

## The widgets

- **Options, for each widget by itself:** long-press it on the home screen and open its settings (most launchers show a pencil or a gear), or go to **Settings > Widgets** in SkyCtrl, which lists the ones you placed. A preview shows every change over a light and a dark ground.
- **No background** unless you choose a card, which can be more or less see-through.
- **The colour of the text** is white or black, or **Automatic**: white, and black where your launcher says that the wallpaper is light. Some launchers don't say. SkyCtrl then goes by the wallpaper's own colours the next time it draws the widget, so after a new wallpaper the colour can follow a little later. If it isn't to your liking, choose white or black yourself.
- **Small widgets leave lines out instead of cutting them:** first the high and low, then the place (sooner when its name is too long), then the condition. The time and the temperature always stay.
- They show the place your notifications are about: the first in your list, or the one you picked in the Places tab.
- **They never wake the phone by themselves.** They are drawn again when SkyCtrl fetches the weather (while you use the app, or in the background check when **Run in the background** is on, at the interval you choose there), when you change their options or size, and when you switch the phone between 12 and 24 hours. The time and date are Android's own clock text, kept running by your launcher, so they cost SkyCtrl nothing. They follow the phone's language and its 12 or 24 hours, also where you chose something else in SkyCtrl.
- With **Run in the background** off, a widget keeps what it showed when SkyCtrl last fetched the weather. The taller Weather widget always says from when that is, and its refresh sign fetches the weather right away.
- **Settings > Privacy and security > Hide in widgets** leaves only the clock. The app lock doesn't hide the widgets, so use this switch if others shouldn't see your place.

## Share weather

SkyCtrl can hand its weather to other apps on your phone that take it the way [Gadgetbridge](https://gadgetbridge.org) does. **Settings > Share weather** lists the ones you have installed, each with its own switch, all off to begin with. A picked app gets the place's name, its weather now, the coming hours and days, the air quality, and the times of sun and moon, but not the coordinates. It's sent each time SkyCtrl fetches the weather, straight to that app and to no other; nothing extra is fetched for it.

**Kvaesitso.** SkyCtrl is a weather provider plugin for the [Kvaesitso](https://kvaesitso.mm20.de) launcher:

1. In SkyCtrl, open **Settings > Share weather** and switch on Kvaesitso.
2. In Kvaesitso, open **Settings > Plugins > SkyCtrl**, switch on **Enable plugin** and tap **Set as weather provider**.
3. If its weather widget still asks for a location, tap **Set location** there, type anything and pick the place SkyCtrl offers. The launcher doesn't need location access for this.

The launcher asks SkyCtrl now and then and gets the weather SkyCtrl last fetched for the same place, for the next seven days, by the hour. SkyCtrl fetches nothing for it and runs nothing in the background for it, so turn on **Run in the background** to keep it fresh while you don't open the app. Until you switch it on, no app can see this part of SkyCtrl; after that only the launcher you picked gets an answer, recognised by its signing certificate. It gets no coordinates.

## App lock

Turn it on under **Settings > Privacy and security > App lock** (tap your profile picture at the top right, then **Settings**). It's off until you turn it on.

- **Its own app PIN** of at least 6 digits, separate from your phone's screen lock. Very obvious PINs such as 111111 or 123456 are refused.
- **Unlock with fingerprint** (optional) only accepts strong biometrics, checked by the phone's secure hardware. The PIN is still needed after the phone restarts and at least every 72 hours.
- **The PIN is never stored.** It's stretched with 600,000 rounds of PBKDF2 and mixed with a key held in the phone's secure hardware.
- **Wrong PINs:** after 5 tries you wait 30 seconds, doubling up to 15 minutes. Restarting the app or the phone, or changing the clock, doesn't skip the wait.
- **Lock again:** as soon as you leave the app (the default), after 1, 5 or 15 minutes or 1 hour away, or only when the app restarts.
- **Forgot your PIN?** It can't be recovered. The lock screen offers to remove your places and their saved forecasts (what the lock protects), reset the settings and turn the lock off. If your phone has a screen lock, it asks for that first.
- While SkyCtrl is locked nothing is shown, but notifications still come and the widgets keep showing the weather: turn the notifications off, or **Hide in widgets** on, if they shouldn't show your places.

**Hide in screenshots** and **Hide in recent apps** (both off by default): the first keeps SkyCtrl out of screenshots and screen recordings, the second shows a blank card in the recent-apps view while screenshots still work. With the app lock on, the recent-apps view always shows a blank card.

## Privacy

**Telemetry-free.** SkyCtrl has no analytics, crash reporting, usage stats or tracking of any kind, and no account.

- **Who it talks to:** Open-Meteo (forecasts, the next 2 hours, air quality and pollen, place search), MET Norway (only when you pick it as the source), MeteoAlarm (warnings for European places) and the EU's GISCO service (once per place, to find which region it is in for the warnings). It sends them the coordinates of the place being refreshed, rounded to 4 decimals, and nothing about you. Like any website they see your IP address.
- **Current location** is read only when that place is refreshed while you allowed it, rounded to about 100 m before it's kept or sent, and only sent to the services above.
- Your places, the kept forecasts and the background check's notes are stored encrypted on the phone (AES-256-GCM, with a key protected by the phone's secure hardware). Settings are an ordinary file and hold nothing about where you are.
- **Share weather** gives nothing to any app until you switch one on, and then only the weather and the place's name.
- SkyCtrl is left out of Android's cloud backup and its phone-to-phone transfer, so nothing leaves the phone that way.
- Links (a warning's web page, the sources and About links on the You page) open in your browser only when you tap them.

## Security

Found a security problem? Please don't open a public issue: [report it privately](https://github.com/VoidedKN0X/SkyCtrl/security/advisories/new). [SECURITY.md](SECURITY.md) says what counts, which versions get fixes and how releases are built and protected.

## What SkyCtrl can't do on Android

- **Current location in the background:** Android would need the "all the time" location permission for that, which SkyCtrl doesn't ask for. The background check uses the last spot found while the app was open.
- **Exact notification times:** Android's job scheduler decides when the background check runs (only with a connection, batched while the phone sleeps), so a check or the morning forecast can come a few minutes late. SkyCtrl doesn't ask for exact alarms.
- **Theme setting:** like every Ctrl app on Android, SkyCtrl follows the phone's dark theme setting; there's no separate System / Light / Dark / Pure black choice as on Linux. A backup from SkyCtrl for Linux keeps its theme for when it goes back there.
- **No precipitation radar map** (no free, key-less radar tile service that may be used this way) and **no forecast straight from the KMI/IRM**, which has no documented public forecast API.

## How SkyCtrl is made

SkyCtrl is a one-person project by VoidedKN0X (VKNXWorks). Much of the code is written with the help of AI (Claude, by Anthropic). I decide what the app does, review the changes and use the app myself. Every change is listed in the [changelog](CHANGELOG.md), and you can read every line of code here.

Weather data by [Open-Meteo.com](https://open-meteo.com/) (CC BY 4.0) and [MET Norway](https://api.met.no/) (CC BY 4.0); air quality and pollen from the Copernicus Atmosphere Monitoring Service (CAMS) through Open-Meteo; places from GeoNames through Open-Meteo; warnings from [MeteoAlarm](https://meteoalarm.org/); regions from Eurostat's GISCO. SkyCtrl is not made or endorsed by any of them.

## Build from source

You need [Android Studio](https://developer.android.com/studio), or JDK 17 and the Android SDK.

1. Clone the repo:
   ```bash
   git clone https://github.com/VoidedKN0X/SkyCtrl.git
   cd SkyCtrl
   ```
2. Build the app and run the unit tests:
   ```bash
   ./gradlew assembleDebug testDebugUnitTest
   ```
   On Windows, use `gradlew.bat assembleDebug`.
3. The APK is in `app/build/outputs/apk/debug/`. Copy it to your phone and install it.

Or open the folder in Android Studio and press **Run** with your phone connected.

**Dependency verification.** Every library and build plugin download is checked against the sha256 checksums in `gradle/verification-metadata.xml`, and the build fails on any mismatch. When you change a dependency, a plugin or the Gradle version, run the **Dependency verification metadata** workflow (Actions tab, *Run workflow*), check the diff of the file it prints and commit it in the same push.

## Support the project

SkyCtrl is free and open source. If it's useful to you, you can support development on [GitHub Sponsors](https://github.com/sponsors/VoidedKN0X). In the app, tap your profile picture: **About** at the bottom of the You page has **Support SkyCtrl** and **Report a bug**, which opens the [issue tracker](https://github.com/VoidedKN0X/SkyCtrl/issues). Please report bugs and ideas with the [bug report and feature request forms](https://github.com/VoidedKN0X/SkyCtrl/issues/new/choose). Starring the repo helps too.

## The Ctrl series

Native apps for self-hosted services and everyday tools, all with the same design. Most of them exist for Android and for Linux phones (postmarketOS / Phosh). The Android apps install from their Releases page or the [CtrlF-Droid](https://github.com/VoidedKN0X/CtrlF-Droid) F-Droid repo, the Linux apps with apk from the [Ctrl apk repository](https://github.com/VoidedKN0X/ctrl-apk).

| App | What it's for | Android | Linux |
| --- | --- | --- | --- |
| AdCtrl | Control your AdGuard Home DNS server | [AdCtrl](https://github.com/VoidedKN0X/AdCtrl) | [AdCtrl-Linux](https://github.com/VoidedKN0X/AdCtrl-Linux) |
| ArrCtrl | Radarr, Sonarr, Prowlarr, Bazarr, qBittorrent, autobrr and Cleanuparr in one app | [ArrCtrl](https://github.com/VoidedKN0X/ArrCtrl) | [ArrCtrl-Linux](https://github.com/VoidedKN0X/ArrCtrl-Linux) |
| AskCtrl | Chat with Claude, OpenAI and your own AI servers, with your own keys | [AskCtrl](https://github.com/VoidedKN0X/AskCtrl) | [AskCtrl-Linux](https://github.com/VoidedKN0X/AskCtrl-Linux) |
| AuthCtrl | Offline two-factor authenticator with an encrypted vault | [AuthCtrl](https://github.com/VoidedKN0X/AuthCtrl) | [AuthCtrl-Linux](https://github.com/VoidedKN0X/AuthCtrl-Linux) |
| BeamCtrl | TV remote for phones with an IR blaster | [BeamCtrl](https://github.com/VoidedKN0X/BeamCtrl) | – |
| BinCtrl | Waste collection calendar for Belgium, with reminders | [BinCtrl](https://github.com/VoidedKN0X/BinCtrl) | [BinCtrl-Linux](https://github.com/VoidedKN0X/BinCtrl-Linux) |
| CallCtrl | Phone app: dialer, call history and in-call screen | [CallCtrl](https://github.com/VoidedKN0X/CallCtrl) | – |
| CameraCtrl | Private camera with RAW (DNG) on every lens | [CameraCtrl](https://github.com/VoidedKN0X/CameraCtrl) | [CameraCtrl-Linux](https://github.com/VoidedKN0X/CameraCtrl-Linux) |
| ChatCtrl | Matrix chat client for matrix.org and self-hosted Synapse | [ChatCtrl](https://github.com/VoidedKN0X/ChatCtrl) | [ChatCtrl-Linux](https://github.com/VoidedKN0X/ChatCtrl-Linux) |
| ClockCtrl | Alarms, timers, stopwatch and world clock | [ClockCtrl](https://github.com/VoidedKN0X/ClockCtrl) | [ClockCtrl-Linux](https://github.com/VoidedKN0X/ClockCtrl-Linux) |
| ContactCtrl | Contacts: browse, edit, import and export | [ContactCtrl](https://github.com/VoidedKN0X/ContactCtrl) | – |
| CordCtrl | Unofficial, native Discord client | [CordCtrl](https://github.com/VoidedKN0X/CordCtrl) | [CordCtrl-Linux](https://github.com/VoidedKN0X/CordCtrl-Linux) |
| CraftyCtrl | Manage Minecraft servers on Crafty Controller | [CraftyCtrl](https://github.com/VoidedKN0X/CraftyCtrl) | [CraftyCtrl-Linux](https://github.com/VoidedKN0X/CraftyCtrl-Linux) |
| DateCtrl | Calendar for the calendars on your phone and your accounts | [DateCtrl](https://github.com/VoidedKN0X/DateCtrl) | [DateCtrl-Linux](https://github.com/VoidedKN0X/DateCtrl-Linux) |
| DiagCtrl | Offline phone tests and reports | [DiagCtrl](https://github.com/VoidedKN0X/DiagCtrl) | – |
| DocCtrl | Private, offline viewer for PDFs, e-books and comics | [DocCtrl](https://github.com/VoidedKN0X/DocCtrl) | [DocCtrl-Linux](https://github.com/VoidedKN0X/DocCtrl-Linux) |
| FilesCtrl | File manager with NFS, SMB, SFTP, FTP and WebDAV | [FilesCtrl](https://github.com/VoidedKN0X/FilesCtrl) | [FilesCtrl-Linux](https://github.com/VoidedKN0X/FilesCtrl-Linux) |
| FluxCtrl | Native Fluxer chat client with voice and video calls | [FluxCtrl](https://github.com/VoidedKN0X/FluxCtrl) | [FluxCtrl-Linux](https://github.com/VoidedKN0X/FluxCtrl-Linux) |
| FrigateCtrl | Watch and review your Frigate NVR cameras | [FrigateCtrl](https://github.com/VoidedKN0X/FrigateCtrl) | [FrigateCtrl-Linux](https://github.com/VoidedKN0X/FrigateCtrl-Linux) |
| GalleryCtrl | Private, offline gallery with an encrypted vault | [GalleryCtrl](https://github.com/VoidedKN0X/GalleryCtrl) | [GalleryCtrl-Linux](https://github.com/VoidedKN0X/GalleryCtrl-Linux) |
| HomeCtrl | Native app for your Home Assistant | [HomeCtrl](https://github.com/VoidedKN0X/HomeCtrl) | [HomeCtrl-Linux](https://github.com/VoidedKN0X/HomeCtrl-Linux) |
| ImmichCtrl | Photos and backup for your Immich server | [ImmichCtrl](https://github.com/VoidedKN0X/ImmichCtrl) | [ImmichCtrl-Linux](https://github.com/VoidedKN0X/ImmichCtrl-Linux) |
| JellyCtrl | Movies, shows, music and Live TV from Jellyfin | [JellyCtrl](https://github.com/VoidedKN0X/JellyCtrl) | [JellyCtrl-Linux](https://github.com/VoidedKN0X/JellyCtrl-Linux) |
| LijnCtrl | Live De Lijn bus and tram departures | [LijnCtrl](https://github.com/VoidedKN0X/LijnCtrl) | [LijnCtrl-Linux](https://github.com/VoidedKN0X/LijnCtrl-Linux) |
| LinkCtrl | Connect your phone and computer (KDE Connect) | [LinkCtrl](https://github.com/VoidedKN0X/LinkCtrl) | [LinkCtrl-Linux](https://github.com/VoidedKN0X/LinkCtrl-Linux) |
| LumenCtrl | Private, offline photo and video editor | [LumenCtrl](https://github.com/VoidedKN0X/LumenCtrl) | [LumenCtrl-Linux](https://github.com/VoidedKN0X/LumenCtrl-Linux) |
| MailCtrl | Email for Gmail and Proton Mail | [MailCtrl](https://github.com/VoidedKN0X/MailCtrl) | [MailCtrl-Linux](https://github.com/VoidedKN0X/MailCtrl-Linux) |
| MapsCtrl | Private, offline maps and navigation | [MapsCtrl](https://github.com/VoidedKN0X/MapsCtrl) | [MapsCtrl-Linux](https://github.com/VoidedKN0X/MapsCtrl-Linux) |
| MemoCtrl | Notes on your Memos server | [MemoCtrl](https://github.com/VoidedKN0X/MemoCtrl) | [MemoCtrl-Linux](https://github.com/VoidedKN0X/MemoCtrl-Linux) |
| NaviCtrl | Music player for Navidrome servers | [NaviCtrl](https://github.com/VoidedKN0X/NaviCtrl) | [NaviCtrl-Linux](https://github.com/VoidedKN0X/NaviCtrl-Linux) |
| NtfyCtrl | Shared ntfy push service for the Ctrl apps, with topics and history | – | [NtfyCtrl-Linux](https://github.com/VoidedKN0X/NtfyCtrl-Linux) |
| PaperCtrl | Scan and browse documents on Paperless-ngx | [PaperCtrl](https://github.com/VoidedKN0X/PaperCtrl) | [PaperCtrl-Linux](https://github.com/VoidedKN0X/PaperCtrl-Linux) |
| PrintCtrl | Bambu Lab printers through Bambuddy, and Spoolman spools | [PrintCtrl](https://github.com/VoidedKN0X/PrintCtrl) | [PrintCtrl-Linux](https://github.com/VoidedKN0X/PrintCtrl-Linux) |
| ProxCtrl | Manage your Proxmox VE server | [ProxCtrl](https://github.com/VoidedKN0X/ProxCtrl) | [ProxCtrl-Linux](https://github.com/VoidedKN0X/ProxCtrl-Linux) |
| RecorderCtrl | Private, offline voice recorder | [RecorderCtrl](https://github.com/VoidedKN0X/RecorderCtrl) | [RecorderCtrl-Linux](https://github.com/VoidedKN0X/RecorderCtrl-Linux) |
| ReelCtrl | Video and music player for the files on your phone and network streams | [ReelCtrl](https://github.com/VoidedKN0X/ReelCtrl) | [ReelCtrl-Linux](https://github.com/VoidedKN0X/ReelCtrl-Linux) |
| RideCtrl | Offline maintenance, fuel and mod log for your vehicles | [RideCtrl](https://github.com/VoidedKN0X/RideCtrl) | [RideCtrl-Linux](https://github.com/VoidedKN0X/RideCtrl-Linux) |
| SeerrCtrl | Request movies and shows on Seerr / Jellyseerr | [SeerrCtrl](https://github.com/VoidedKN0X/SeerrCtrl) | [SeerrCtrl-Linux](https://github.com/VoidedKN0X/SeerrCtrl-Linux) |
| SendCtrl | Send files and text to nearby devices with LocalSend | [SendCtrl](https://github.com/VoidedKN0X/SendCtrl) | [SendCtrl-Linux](https://github.com/VoidedKN0X/SendCtrl-Linux) |
| ShutterCtrl | Remote control and photo transfer for Canon cameras | [ShutterCtrl](https://github.com/VoidedKN0X/ShutterCtrl) | – |
| **SkyCtrl** (this app) | Weather, air quality, pollen and warnings for your places | [SkyCtrl](https://github.com/VoidedKN0X/SkyCtrl) | [SkyCtrl-Linux](https://github.com/VoidedKN0X/SkyCtrl-Linux) |
| SoundCtrl | JBL headphones and speakers, without the account | [SoundCtrl](https://github.com/VoidedKN0X/SoundCtrl) | – |
| SumCtrl | Offline calculator, unit converter and work tools | [SumCtrl](https://github.com/VoidedKN0X/SumCtrl) | [SumCtrl-Linux](https://github.com/VoidedKN0X/SumCtrl-Linux) |
| SynapseCtrl | Administer your Matrix Synapse server | [SynapseCtrl](https://github.com/VoidedKN0X/SynapseCtrl) | [SynapseCtrl-Linux](https://github.com/VoidedKN0X/SynapseCtrl-Linux) |
| TalkCtrl | Cardo intercom settings, radio and updates | [TalkCtrl](https://github.com/VoidedKN0X/TalkCtrl) | – |
| TapoCtrl | Tapo plugs, bulbs and cameras on your home network | [TapoCtrl](https://github.com/VoidedKN0X/TapoCtrl) | [TapoCtrl-Linux](https://github.com/VoidedKN0X/TapoCtrl-Linux) |
| TextCtrl | Private SMS and MMS messaging | [TextCtrl](https://github.com/VoidedKN0X/TextCtrl) | – |
| TrueCtrl | Monitor and manage your TrueNAS server | [TrueCtrl](https://github.com/VoidedKN0X/TrueCtrl) | [TrueCtrl-Linux](https://github.com/VoidedKN0X/TrueCtrl-Linux) |
| TubeCtrl | YouTube without ads, with SponsorBlock, Return YouTube Dislike and DeArrow | [TubeCtrl](https://github.com/VoidedKN0X/TubeCtrl) | [TubeCtrl-Linux](https://github.com/VoidedKN0X/TubeCtrl-Linux) |
| VaultCtrl | Bitwarden and Vaultwarden password manager | [VaultCtrl](https://github.com/VoidedKN0X/VaultCtrl) | [VaultCtrl-Linux](https://github.com/VoidedKN0X/VaultCtrl-Linux) |
| WakeCtrl | Keep the screen awake, per app or while charging | [WakeCtrl](https://github.com/VoidedKN0X/WakeCtrl) | – |
| WrtCtrl | Manage your OpenWrt router | [WrtCtrl](https://github.com/VoidedKN0X/WrtCtrl) | [WrtCtrl-Linux](https://github.com/VoidedKN0X/WrtCtrl-Linux) |

## License

SkyCtrl is licensed under the [GNU General Public License v3.0](LICENSE). © VKNXWorks

SkyCtrl uses your phone's own fonts; nothing is downloaded.
