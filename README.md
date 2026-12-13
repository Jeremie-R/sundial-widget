# Sundial

A minimalist sun-path clock widget for Android, styled with Material You.

Instead of hands, a 24-hour dial shows today's sun: an arc from sunrise to sunset, a thin bar out to astronomical dawn and dusk, and nothing at night. A small sun moves along it through the day. The colours come from your wallpaper.

The app behind it shows the same dial with today's sun and moon in full, and keeps shortcuts to your clock.

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=com.roberrini.sundial"><img src="https://img.shields.io/badge/Google%20Play-Download-01875f?logo=googleplay&logoColor=white&style=for-the-badge" alt="Get Sundial on Google Play"></a>
</p>

<p align="center">
  <img src="docs/widget-light.png" width="300" alt="Sundial widget, light theme">
  <img src="docs/widget-dark.png" width="300" alt="Sundial widget, dark theme">
</p>

## What it does

- **24-hour dial** — midnight at the bottom, noon at the top. The daylight track runs from today's real sunrise to sunset; the thin bar extends it to astronomical dawn and dusk (−18°), plain by default or, optionally, fading through the civil, nautical and astronomical twilights; the night stays blank. The sun is filled while above the horizon.
- **Real sun and moon times** — computed on-device (NOAA for the sun, Meeus' lunar theory for the moon) from your approximate location, or a city you choose, and recomputed for the current date at every refresh. No network, no accounts.
- **Material You** — reads the system's dynamic colour palette, follows light/dark, and rounds to the launcher's corner radius. Or pick a fixed hue preset.
- **A library of widgets** — settings holds a grid of saved widgets with a + at the end for another. Pick one and the rows below edit it: its look, palette, clock face, city, and whether it is a 2x2 with a clock in the middle or a 1x1 that is nothing but the sun path. Then put it on the home screen, as many times as you like, or leave it in the list for later. The first in the grid is the main one — it is what the app's own screen shows, and the one that cannot be removed.
- **A widget per city** — pin any widget to one of 109 cities and it shows that city's day, in that city's own time zone: its sunrise and sunset, its sun on the dial, its clock.
- **Six clock faces** — digital, city (the place's name where the date would be, in full or as three letters you can override), a stacked 2x2 of big overlapping digits, analog hands, tonight's moon, or just the dial. The digits come in five typefaces: two system families plus Modak, Sour Gummy and Comic Neue, bundled and subset to the glyphs a clock needs.
- **Your style** — five looks (Pillow, Bold, Line, High contrast, Beads), ten background shapes (Material You cookies, clover, sunny, burst, circle, squircle, or none), sun-at-night as outline / moon / hidden, optional night sparkles.
- **A home screen** with the live dial, today's sunrise and sunset in full, the length of the day and all three twilights, plus the moon's phase, how much of it is lit, when it rises and sets, and how long until the next full and new moon — a full moon that has only just happened still reads "3 hours ago" rather than naming next month's.
- **Shortcuts** — tapping the widget opens the app, and the two buttons go straight to your clock app's alarms and timers. All three are configurable, and can point at any app instead, or at nothing.
- **Battery-friendly** — the digital time is a `TextClock` that ticks by itself; the sun only needs a re-render every 15 minutes, done with an inexact, non-wakeup alarm.

<p align="center">
  <img src="docs/landing.png" width="250" alt="The app's home screen">
  <img src="docs/settings.png" width="250" alt="Settings screen">
</p>

<p align="center">
  <img src="docs/styles.png" width="280" alt="Style picker">
  <img src="docs/backgrounds.png" width="280" alt="Background shape picker">
</p>

## Install

**[Get it on Google Play](https://play.google.com/store/apps/details?id=com.roberrini.sundial)** — the easiest route, and it keeps itself updated.

Or build it yourself from this repo, or grab the signed APK below and open it on your
phone; Android will ask you to allow installs from whichever app you opened it with. The
APK is the same build that goes to Play, and it is free either way — the Play listing
charges for the convenience, not the software, which stays MIT-licensed here.

- [`Sundial-0.7.0.apk`](Sundial-0.7.0.apk)

On first launch the app asks for approximate location, so it can work out your sunrise and
sunset. Decline and you can pick a city from a built-in list instead — either way nothing
leaves the phone (see [Privacy](#privacy)).

Then add a widget from your launcher's widget picker — Sundial offers two, a 2x2 clock
and a 1x1 dial — or with the **Add to home screen** button in the app's settings, which
adds whichever size the settings are showing.

## Requirements

- Android 12 or newer (`minSdk 31`, needed for dynamic colour).
- To build: Android Studio 2026.1 or newer (the project uses AGP 9.2 with its built-in Kotlin support) and the Android 17 (API 37) platform.

## Building

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

Gradle needs a JDK 17+; from a terminal without one, point it at Android Studio's:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

For a signed release build, copy `keystore.properties.example` to `keystore.properties`, fill in your keystore, then `./gradlew :app:assembleRelease`. The keystore and properties file are gitignored.

## How it works

Widgets can't host arbitrary drawing, so the face is rendered to a bitmap and shown in an `ImageView` inside the widget's `RemoteViews`:

```
AlarmManager (every 15 min, inexact, non-wakeup)
  └─ SundialWidgetProvider ─▶ SundialWidgetUpdater
        ├─ DayProgress.now()            time of day → 0..1
        ├─ SunTimesProvider.today()     location + today's date → NOAA → daylight / twilight spans
        ├─ AppearanceSettings           look, shape, colours, theme
        └─ SundialRenderer.render(...)  pure Canvas → Bitmap, one per widget size
```

| Piece | Where |
|---|---|
| Drawing (no Android component dependencies, testable on its own) | `render/SundialRenderer.kt`, `render/Shapes.kt`, `render/SundialColors.kt` |
| Sunrise / sunset and the three twilights (NOAA), polar day and night handled | `sun/SunCalculator.kt` |
| Moonrise / moonset, phase and illumination (Meeus ch. 47) | `moon/MoonCalculator.kt` |
| What the widget tap and each button open | `action/LaunchAction.kt` |
| Location: approximate permission with a city-list fallback | `location/` |
| Widget plumbing: one provider per size, per-instance updater, alarm, boot / time-change receiver | `widget/` |
| The library of saved widgets, and which design each placed widget shows | `settings/WidgetLibrary.kt`, `settings/WidgetDesign.kt` |
| Home screen, and settings (also the widget's reconfigure screen) | `MainActivity.kt`, `SettingsActivity.kt`, `settings/` |

Notes worth knowing:

- Android hands no location to a widget running in the background without the "all the time" permission, so the fix is refreshed whenever the settings screen is open and reused in between — city-level accuracy is all sunrise times need.
- Inexact alarms are batched by the system within 75 % of their interval, so a tick can land up to ~11 minutes late. That is invisible on a 24-hour dial; the digital time is unaffected.
- The update interval is a single constant, `SundialUpdateScheduler.UPDATE_INTERVAL_MS`.
- Each size is its own `AppWidgetProvider`, because that is how a launcher's picker lists them, but they share one alarm: the fastest *placed* widget sets its interval, and the tick re-renders every one of them.
- A widget on a home screen *references* a design (`bind_<appWidgetId>` → `d<n>_…`) rather than owning a copy, so one design placed twice gives two widgets that stay in step. `onDeleted` only drops the reference; the design stays in the library. The old per-size keys — unprefixed for the 2x2, `small_` for the 1x1 — are migrated into designs on first run, so nothing anyone set up is lost.
- A design's size can be switched while a widget of the old size is still placed, so the renderer takes the narrower of the two: one launcher cell never gets a clock.
- A `TextClock` can be given another city's zone, but its `setFormat12Hour` takes a `CharSequence`, so `RemoteViews.setCharSequence` is the call that works — and a city's name has to be quoted, or `PARIS` is read as a date pattern.
- The moon maths is checked against [PyEphem](https://rhodesmill.org/pyephem/): rise and set agree to within 15 seconds, illumination to within 0.25 percentage points.
- A `@font/` resource does not survive the launcher inflating our RemoteViews, so the three bundled faces are painted into the bitmap instead. Those faces give up the free TextClock tick and redraw once a minute, on the same non-wakeup alarm.
- Alarms and timers are opened with the platform's own `ACTION_SHOW_ALARMS` and `ACTION_SHOW_TIMERS`, so they work with whichever clock app is installed.

## Privacy

Sundial has no `INTERNET` permission, so Android stops it opening a network connection at
all — your location cannot leave the device even in principle. There are no accounts, no
analytics and no adverts. Coordinates and settings live in the app's private storage and
go away when you uninstall it. The full text is in
[`play/privacy-policy.md`](play/privacy-policy.md).

## Publishing

[`play/`](play/) holds everything a Google Play listing needs: the 512px icon, a 1024×500
feature graphic, six 1080×1920 phone screenshots, the listing copy, and the privacy policy
Play requires for apps that use location. [`play/listing.md`](play/listing.md) lists what
still has to be done by hand in the Play Console.

## Status

Live on Google Play as [0.7.0](https://play.google.com/store/apps/details?id=com.roberrini.sundial). Works well; the visual design is still being tuned.

## License

[MIT](LICENSE)

The three bundled typefaces are not mine. [Modak](https://fonts.google.com/specimen/Modak)
(Ek Type), [Sour Gummy](https://fonts.google.com/specimen/Sour+Gummy) and
[Comic Neue](https://fonts.google.com/specimen/Comic+Neue) are all under the SIL Open Font
License 1.1; the full text ships with the app, in
[`app/src/main/assets/fonts/OFL.txt`](app/src/main/assets/fonts/OFL.txt). Each is subset to
the digits and colon a clock needs, which is why three display faces come to 13 kB.
