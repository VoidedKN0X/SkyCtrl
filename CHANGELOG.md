# Changelog

What changed in each SkyCtrl release. Every release on the [Releases page](https://github.com/VoidedKN0X/SkyCtrl/releases) also lists the exact changes in that build.

To publish a new version: bump `versionCode` and `versionName` in `app/build.gradle.kts`, add a section here, and push to `main`. Pushes without a version bump only build; they don't make a release.

## v0.4.0 (2027-01-01)

Checked before this release was published, with made-up weather and test builds without network permission, most of them shrunk like the released one; no crash was logged. **On a Samsung Galaxy S9:** updated from 0.3.7 with a PIN set and both widgets on the home screen. Both stayed and lost their card, a wrong PIN was refused, the right one opened the app, and bold clock digits showed on the home screen. Left at rest with both widgets, twice for more than half an hour, SkyCtrl never started by itself; it started once, when the phone's text size was changed. **On an Android emulator:** the same update, then a restart, after which both widgets and their options were still there; every option changed and looked at on the home screen; two widgets with different options; one removed while the other stayed; sizes from the narrowest to a large one, on a dark, a light and a busy wallpaper, in English and German, with normal, larger and the largest text; frost and 100 °F; an old forecast, no place, no weather yet, and the weather hidden in widgets; the phone switched between 12 and 24 hours; the options opened from the home screen with the app lock on, which asked for the PIN first; and the tallest bottom panel, upright and on its side, with up to the largest text. French and Dutch were seen on one widget each. **Not tried:** a real weather service, other launchers than Android's own, and a real finger.

**The widgets already on your home screen lose their card with this update** and show the time and the weather straight on your wallpaper. To get the card back: Settings > Widgets, pick the widget, then Background > Card.

### New
- **Each widget has its own options.** Long-press the widget and open its settings, or go to Settings > Widgets. You choose a card behind it and how see-through it is, white or black text, a shadow, the size, the weight of the clock, coloured or plain weather symbols, and which lines it shows. A preview shows each change over a light and a dark ground.

### Changed
- **"Weather and clock" has the time and the date on the left and the weather on the right**, at every size.
- With the 12-hour clock, the time says AM or PM.
- The text is white, or black on a light wallpaper, with a soft shadow. Where your launcher doesn't say how light the wallpaper is, a new wallpaper counts from the next time the widget is drawn.
- A widget too small for everything leaves whole lines out instead of cutting them: first the high and low, then the place, then the condition.

### Fixed
- A bottom panel almost as tall as the screen no longer stops reacting to taps and Back.

## v0.3.7 (2026-12-31)

Checked before this release was published, with builds shrunk like the released one that could only reach a made-up weather service on a computer, and without a crash. **On a Samsung Galaxy S9,** in light mode and with a made-up place where the weather changed every hour: "Next 24 hours" and "This week", next to 0.3.6, where the moon could hardly be seen; the temperature chart, the 16 days and "Sun and moon"; every weather sign, by day and by night, on a page made for the test, in light and dark; the current weather and "Hourly" in German with the largest text, where 0.3.6 cut them off. Then updated from 0.3.6 with the app lock on: the place was kept, a wrong PIN was refused and the right one opened the app; and the app lock turned off and on again, with a restart after each. **On an Android emulator:** the same pages in light mode in English, and in German with the largest text; and the widget on the home screen with a clear night, showers, a thunderstorm, hail and a mostly clear night in light, and a clear night in dark. **Not tried:** a real weather service, and the phone's location.

### Fixed
- **In light mode, the moon can be seen.** In "Next 24 hours" and "Hourly" it was nearly as pale as the card behind it. The charts, "Sun and moon" and the widget use the darker moon too. Ice and hail are darker there too, and the chance of rain is a deeper blue.
- In the hourly charts, the unit ("°C") stands on a line of its own. It ran into the first chance of rain.
- With large text, the last line of the current weather is whole, and "Hourly" says the weather, the rain and the wind of an hour to the end. Both were cut.
- The raindrop of a thunderstorm falls beside the lightning, not over it.

## v0.3.6 (2026-12-31)

Checked before this release was published, with builds shrunk like the released one that had no network permission, and without a crash. **On a Samsung Galaxy S9:** updated from 0.3.5 with the app lock on, where a wrong PIN was refused, the right one opened the app and the place was kept; "Forgot PIN?" read to its end in German with the largest text, upright and on its side, and left with "Cancel"; and the app lock turned off and on again, with a restart after each. **On an Android emulator:** "Forgot PIN?" in German, English, Dutch and French with the largest text, upright and on its side, to its last word; the menu of a place on its side, to "Remove"; every switch and choice of the settings page changed (22), and all still so after a restart; places and settings saved to a file and restored from it in a new installation; and the search for a place on its side with the keyboard open, in English and in German with the largest text, where the typed word could be read. "Run in the background" isn't in the saved file, so notifications stay off after restoring. **Not tried:** a real weather server, and this phone's location.

### Fixed
- **With the phone on its side, the menu of a place scrolls to its last line.**
- **While you type in a question, the field stays in sight and the buttons come right after it.** Before, they were behind the keyboard, with large text and with the phone on its side.
- A place added and removed again in the moment SkyCtrl starts stays removed. Seldom, the change that came last was carried out first.

## v0.3.5 (2026-12-30)

Checked before this release was published, on a Samsung Galaxy S9 with test builds shrunk like the released ones, a made-up place and a made-up weather server on a computer; no crash was logged. **Update:** from 0.3.4 with the app lock on; the PIN still worked, a wrong one was refused, and the place was still there. Today, Hourly, Daily and Places showed the made-up forecast. **Questions:** renaming and removing a place and the one about your location, at the normal text size (they look as in 0.3.4), with larger and the largest text, and at the largest with the phone on its side, each read to its last word. A new name typed at the largest text with the keyboard open was saved, and a place was removed with the phone on its side. **"Forgot PIN?"** in English and German at the largest text, upright and on its side, read to its last word; it wasn't carried out this time. **Places and settings saved to a file:** a new one, and one that was already there and longer; both were whole. **The icon** in the app list and on the home screen, light, dark and in the wallpaper's colours. **Not tried:** a settings file that really breaks off halfway (found by reading the code, checked only with automatic tests), weather from a real service, your real location, widgets, notifications and a real finger.

### Changed
- The app icon is cleaner: the tip of a sun ray no longer shows beside the cloud, and the kinks in the cloud's edge are gone.

### Fixed
- With large text or the phone on its side, a question's title and words scroll together, so the end can be reached.
- A question's buttons go under each other when they don't fit beside each other.
- A settings file that couldn't be written to its end is deleted, not left half.

**Correction to 0.3.4:** its notes say that a made-up finger opened the app on the emulator. In that test build the app's key wasn't tied to the finger as it is in the released app, so it only showed the steps on the screen, not the key itself.

## v0.3.4 (2026-12-27)

Checked before this release was published, on a Samsung Galaxy S9 with test builds shrunk like the released ones, made-up places and no internet; no crash was logged. **Update:** from 0.3.3 with the app lock on; the PIN still worked and both places were there. **App lock:** turning it off and on again, each with a restart; Cancel and Back tapped while it was being turned off and on; and the PIN page with the phone on its side, in Dutch and German with large text, where digits already typed stayed. **Fingerprint, with a made-up finger:** turning it on asked for the PIN first; a wrong PIN, Back and Cancel left it off, and it went on after the right one. **"Forgot PIN?"** to the end; a place added after that was still there after a restart. **Settings that can't be read** (damaged with a test command): saving them to a file left no file behind, and a file that was already there stayed as it was. **Looks:** all tabs and the settings in the light theme and with large and the largest text, and the first page in Dutch, German and French. **On an Android emulator:** the update, the PIN page and the looks again, and a made-up finger with Android's own question: the finger opened the app, a wrong one didn't, Cancel left the switch off, and a finger that came after the PIN had been asked again turned nothing on; and with the final version, the whole settings page in English at the normal text size and in Dutch and German at twice the size, where every text was there whole and a tapped switch went on and off again. It opened in 0.31 seconds; 0.3.3 needed 0.43 (three starts each). **Only read in the code, not tried:** turning the lock off just when the app locks. **Not tried:** weather from the internet (without it, every page only says that there is no forecast), your location, widgets and notifications, and a real finger.

**Correction (31 December 2026):** in the test copy used for the fingerprint, its key wasn't tied to the finger as in the released app, so the finger that opened the app was only a stand-in for a finger. The same code was tried with the real key in CraftyCtrl and PaperCtrl.

### Changed
- **Turning on fingerprint unlock asks for your PIN first.** That way nobody can add their own finger while the app happens to be open. If it is on already, nothing changes.

### Fixed
- Turning the lock off is refused when the app locks at that same moment.
- Back and Cancel no longer leave a PIN page while your PIN is being checked or saved. The page says "Saving…" meanwhile.
- The PIN keys no longer move when a longer message comes or goes.
- With the phone on its side, the PIN keys are beside the title. Before, some or all of them were below the edge of the screen.
- The message when "Forgot PIN?" couldn't delete everything is short enough to be read whole.
- After a wrong PIN, some of the keys you had pressed lost their background.
- When your settings can't be read, saving them to a file says so and leaves no empty file behind.
- In Settings, the rows with a switch have the same icon tile as the other rows.
- With large text, long texts in the settings are no longer cut off with dots.

## v0.3.3 (2026-12-25)

Checked before this release was published, on a Samsung Galaxy S9 with test builds shrunk like the released ones, made-up places and stand-ins for busy and lost keys, without internet and without a crash. **A list saved unencrypted:** 0.3.1 with a lost key wrote one; 0.3.2 opened it and left it readable; this version encrypted it just by opening it, also after an update with the app lock on, and the place was still there after a restart. While no key could be had, it stayed as it was, and a change was answered with the new "Not saved" text. When the old key worked again, the older places joined it. **Done with taps:** the PIN after the update, turning the lock off and on again, moving a place, removing one, and "Forgot PIN?" to the end, after which only the lock's own switched-off files were left. **Done with a test command, with reading slowed down on purpose:** a change asked for while the places were still being read, which 0.3.2 lost and this version kept. **Not tried:** a full storage, the update straight from 0.3.1, widgets, notifications, weather from the internet, your location, a phone that really lost its keys, and a real fingerprint.

### Fixed
- **A list of places that 0.3.1 saved unencrypted is encrypted as soon as SkyCtrl opens it.** 0.3.2 only did that when you changed something in it. If the phone doesn't give the key at that moment, SkyCtrl tries again at its next start.
- A change made in the first moment after the start, while SkyCtrl is still reading your places, joins them. 0.3.2 lost it, and could even have saved it in their place.
- "Not saved" now also says that the phone's storage may be full, not only that the key is missing.

## v0.3.2 (2026-12-25)

Some phones no longer give apps the keys they keep in the phone's separate security chip after a system update. SkyCtrl then started without your places.

Checked before this release was published, on a Samsung Galaxy S9 with test builds shrunk like the released ones, made-up places, and stand-ins for a busy and a lost key and for the fingerprint, without internet and without a crash: updating from 0.3.1 with the app lock on, where the place stayed, and one that 0.3.1 had put aside while the key was busy came back; turning the lock off and on again; a busy key, which was said, and the places were back once it worked; a lost key, which was said, with "Start empty" as a choice, and the old places joined the new ones when the key worked again; the way back in with a fingerprint when the PIN's key was lost; damaged settings, which 0.3.1 silently replaced by the standard ones and this version says and keeps, with "Try again" and "Start over"; a damaged lock file, where the PIN still worked; and "Forgot PIN?" to the end. **With test commands instead of taps:** adding the made-up places, and damaging the keys and files. **Only in automatic tests:** a full storage, a lock that can't be turned off or reset because nothing can be saved, and both lock files damaged. **Only read in the code:** that a backup waits for your places. **Not tried:** weather from the internet, your location, notifications and widgets, a phone that really lost its keys and a real fingerprint.

### Fixed
- **Your PIN works again after a phone update that broke its key.** Some phones lose the key behind the PIN when the system is updated, and then refuse the right PIN. SkyCtrl now says so, and lets you in with your fingerprint or by resetting the lock with your phone's screen lock. What the app keeps stays.
- **Places that can't be opened are never replaced.** SkyCtrl now says that it can't open them and keeps trying, also in its widgets, instead of starting a new, empty list. "Start empty" is only offered when trying again didn't help, keeps the old list on the phone, and puts it back with the new places if the key ever works again.
- **Your places are never saved unencrypted any more.** 0.3.1 did that when the phone didn't give the key; a list saved that way is encrypted when it is saved again, for example when you add, remove or reorder a place.
- **A weather alert or shortcut always opens the place it is about.** The request could get lost while SkyCtrl was still reading your places. A name you are typing for a place stays.
- **A damaged settings file no longer silently turns your settings back to the standard ones.** SkyCtrl now says that it can't read them, with "Try again" and "Start over", and changes nothing meanwhile. Until then what hides something is on, and sharing, your location and notifications are off.
- **A save that can't be put in its place no longer removes the copy that was there.**
- Turning the app lock off only counts once that is saved. When it can't be, the lock stays on, your PIN keeps working and SkyCtrl says so.
- **A backup never leaves out your places.** When they can't be opened, or Android ended SkyCtrl while you were choosing where to save it, SkyCtrl waits for them, or says why there is no backup.

### Changed
- What can still be opened moves by itself to a new key that isn't in the separate security chip, one step per start, so another system update can't lock it the same way.

### Good to know
- What was encrypted with a key the phone really lost can't be opened by any version of SkyCtrl. It is kept on the phone in case the key comes back.

## v0.3.1 (2026-12-23)

Checked on a test phone (Galaxy S9, Android 16) with test builds of this version: the update over 0.3.0 keeps the place and the PIN; a reset that was cut off right after confirming is finished at the next start, with the places gone and the lock off; a normal reset; the home-screen widget shows "Add a place in SkyCtrl" after both. What happens when something can't be deleted is checked by automatic tests only.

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
