<div align="center">

<img src="android/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="96" alt="">

# System HUD

**Your phone's vitals as a little terminal window: an Android app, a home-screen widget and a web page.**

🇬🇧 English · [🇵🇱 Polski](README.pl.md)

[![CI](https://github.com/pi0trdotsys/System-Stats-Widget/actions/workflows/ci.yml/badge.svg)](https://github.com/pi0trdotsys/System-Stats-Widget/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/pi0trdotsys/System-Stats-Widget)](https://github.com/pi0trdotsys/System-Stats-Widget/releases/latest)
![Android 7+](https://img.shields.io/badge/Android-7%2B-3DDC84?logo=android&logoColor=white)
[![License](https://img.shields.io/github/license/pi0trdotsys/System-Stats-Widget)](LICENSE)

[**Download**](https://github.com/pi0trdotsys/System-Stats-Widget/releases/latest) · [Changelog](CHANGELOG.md) · [Report a problem](https://github.com/pi0trdotsys/System-Stats-Widget/issues)

</div>

Most system monitors show you a number. This one shows you a **mood**. System HUD draws memory, storage, network, battery, temperature and uptime as a small macOS terminal window with `device_info.sh` in the title bar. It stays quiet in black and green until something drifts out of range. Then that tile turns amber, then red, and tells you why. No push notifications, no nagging, just a widget that occasionally raises an eyebrow.

## Screenshots

| Widget | App |
| --- | --- |
| <img src="docs/screenshots/en/android-widget.png" width="330" alt="Home-screen widget: a terminal window with the Android version, phone model, chip and nine tiles; today's download is amber"> | <img src="docs/screenshots/en/in-app-hud.png" width="330" alt="The app: the same window with two trend charts below the tiles"> |

The numbers in the pictures are samples. On your phone they are real, and the [honesty table](#the-honesty-table) says where each one comes from.

## Features

- **Nine live tiles**: RAM, storage, battery temperature, battery level, time left, voltage, download, upload and uptime. The app adds two trend charts.
- **What this phone actually is**: Android version, model and chip, right under the title bar.
- **Colour only when it is earned**: a tile turns amber, then red, at the same limits in the app and on the widget.
- **Four widget sizes**: from a full window down to a strip one cell tall. Drag to resize.
- **Today's traffic**: download and upload counted since local midnight. A restart does not lose the tally.
- **Ping next to the download**: and a plain `offline` when there is no connection.
- **Security updates**: the Android line says whether your version still gets them, and since when it doesn't.
- **Only real readings**: no tile for anything an app cannot measure without root.
- **Polish and English**: the app and the widget follow the language of the phone, or the one you choose in the app.
- **Updates from inside the app**: it finds a new version, lists everything that changed and installs it once you confirm.

## Getting started

### Install

1. On a phone with Android 7.0 or newer, download the `.apk` file from the [latest release](https://github.com/pi0trdotsys/System-Stats-Widget/releases/latest).
2. Open it and allow installation from this source when Android asks.
3. Long-press your home screen, choose **Widgets**, then **System HUD**, and drag it to any size.

### Update

From version 1.3.0 on, the app takes new versions from this repository's [releases](https://github.com/pi0trdotsys/System-Stats-Widget/releases) itself. It looks for them when you open it, at most every 6 hours. About once a day it also checks in the background, even if you never open it, and sends one notification per version, with the list of changes and an **Update** button. A switch in the **Updates** section turns the notifications off. Before installing, it checks that the file is exactly the one published here, is newer and is signed with the same key. You can also check by hand and read the history of changes under **Updates** at the bottom of the app.

Older versions cannot do this yet: take the next one from the release page yourself. Versions 1.0.0 and 1.1.0 were signed with a different key and have to be uninstalled first.

### Build from source

```bash
bun install
bun run dev                 # web version in a browser

bun run build:capacitor     # static bundle for the phone, in capacitor-www/
bunx cap sync android       # copies it into the Android project
cd android
./gradlew assembleDebug     # APK in app/build/outputs/apk/debug/
```

Android needs **JDK 21 or newer** and an Android SDK with `platforms;android-36` and `build-tools;36.0.0`. Point Gradle at the SDK in `android/local.properties`, with **forward slashes**. In that file `\` is an escape character, so `C:\Users\…` silently becomes `C:Users…`:

```properties
sdk.dir=C:/Android/sdk
```

Xiaomi phones with HyperOS block `adb install` until you turn on **Developer options → Install via USB**. Android also refuses to update an app signed with a different key: run `adb uninstall` first if the installed build comes from another computer.

## Widget sizes

| Size | What you get |
| --- | --- |
| 4×5 and up | the full window: a prompt line, three lines about the phone and all nine tiles |
| about 4×3 to 4×4 | three lines about the phone and six tiles |
| about 2×2 to 3×2 | one line about the phone and the four most important tiles |
| 1 cell tall (2×1 to 4×1) | no window, three big numbers. A title bar would eat a third of the height |

On Android 12 and newer the launcher gets all matching layouts at once, so they switch the moment you resize.

## The mood ring

Every tile is quiet by default. No rainbow dashboard, no anxiety-inducing gradients on numbers that are perfectly fine.

| State | When | Look |
| --- | --- | --- |
| 🟢 nominal | everything within range | white and green, calm border |
| 🟡 elevated | past a soft limit | amber number and border |
| 🔴 critical | past a hard limit | red number and border |

<details>
<summary><b>The actual limits</b></summary>
<br>

| Tile | 🟡 amber | 🔴 red |
| --- | --- | --- |
| RAM | 70% used | 90% used |
| Storage | 80% used | 95% used |
| Battery temperature | 45°C | 65°C |
| Battery level, when not charging | 30% or less | 15% or less |
| Uptime | 3 days | 7 days. Go on, reboot it |
| Download / upload today | 1 GB / 200 MB | 3 GB / 1 GB |
| Voltage | below 3.8 V | below 3.5 V |

They are defined in [`SystemStatsWidgetProvider.kt`](android/app/src/main/java/dev/pi0trdotsys/systemhud/widget/SystemStatsWidgetProvider.kt) and mirrored for the app in [`severity.ts`](src/lib/severity.ts).

</details>

## The honesty table

We don't fake numbers we can't read. Android locked some of them down and never exposed others, so here is what is real and where it comes from:

| Reading | Real on Android | Source |
| --- | --- | --- |
| Battery level, voltage, temperature, current, charge | yes, live | `BatteryManager`, a public API |
| RAM used and total | yes, live | `ActivityManager.MemoryInfo` |
| Storage used and total | yes, live | `StatFs` |
| Download and upload **today** | yes, added up | changes of `TrafficStats`, kept since local midnight |
| Uptime | yes, live | `SystemClock.elapsedRealtime()` |
| Ping | yes, measured | time to open an empty connection to Cloudflare |
| Android version, codename, API | yes | `Build.VERSION` and a table of codenames (`36 → Baklava`) |
| Support of this Android version | yes, once a day | the list from [endoflife.date](https://endoflife.date/android) |
| Name of the phone | yes | `ro.product.marketname`, otherwise manufacturer and model |
| Chip | yes | `Build.SOC_MODEL` and a table of names (`SM8850 → Snapdragon 8 Elite Gen 5`), otherwise the raw part number |
| CPU cores and top clock | yes, if the phone allows it | `availableProcessors()` and `/sys/.../cpufreq`; left out where the maker blocks it, never invented |

**Three tiles were removed rather than fixed.** CPU usage, GPU usage and battery health had been sitting at a hardcoded `0`, `0` and `100` since the beginning, because an app without root cannot read them. Android has given apps no system-wide CPU load since Android 8 and has *never* had a public API for GPU usage, and `BatteryManager` reports only a coarse `GOOD`/`OVERHEAT`/`DEAD` instead of a wear percentage. A tile that can only ever show one number isn't a readout, it's decoration.

In a browser every live value is simulated for the demo, with a random walk and a slowly climbing traffic counter. The app on a phone throws those values away as soon as the first real reading arrives, so its charts never show invented history.

## How it works

```mermaid
flowchart LR
    A[React + TanStack Start] -->|bun run build:capacitor| B[static bundle]
    B -->|Capacitor| C[Android shell]
    C --> D[SystemStatsPlugin]
    E[Kotlin: BatteryManager · StatFs · TrafficStats] --> D
    E --> F[home-screen widget]
    D -->|same data, same limits| A
```

- **One source of readings.** A small Capacitor plugin gives the app the same reading the widget uses, so they never disagree, down to which tiles glow amber right now.
- **App.** It reads everything once a second and measures ping every 10 seconds. Facts about the phone are read once, because they cannot change while the app runs.
- **Widget.** Classic `RemoteViews`, refreshed about every 30 seconds by `AlarmManager`, with `WorkManager` every 15 minutes as a safety net. That is cheap, because every reading is a local system call; only ping and the support list use the network. Traffic counters live in `SharedPreferences`.
- **Meters.** Ten separate cells instead of a `ProgressBar`. `RemoteViews` cannot recolour a progress bar, but a cell's background is one call away, and it reads better as a level meter anyway.
- **Type.** JetBrains Mono for values, so a number ticking from `9` to `10` never nudges its neighbours, and Chakra Petch for labels. Both ship with the app, because phones are often offline.

Two bugs cost an evening each and are written down so that you can keep yours: [field notes](docs/field-notes.md).

## Web version

| Web | Android |
| --- | --- |
| a TanStack Start app you can put anywhere | a native app with Capacitor inside |
| an animated dashboard that is always on, great for a second monitor | a **real** home-screen widget you can resize |
| simulated numbers | real hardware, read in Kotlin |
| the same limits and colours | the same everything, basically |

## Privacy

The app goes online for three things only:

- **GitHub**: the public list of releases and a new version,
- **Cloudflare** (`1.1.1.1`): an empty connection that measures ping,
- **[endoflife.date](https://endoflife.date/android)**: once a day, the list of supported Android versions, compared on the phone.

Nothing about the phone is sent anywhere. Without a connection everything else works as before.

## Tech stack

- Web: React 19, TanStack Start and Router, Tailwind CSS 4, TypeScript, Vite
- Android: Capacitor 8, Kotlin and Java, `RemoteViews`, WorkManager and AlarmManager
- Tools: Bun, Gradle, JDK 21, Android SDK 36

## Development

`bun run lint` and `bun run test` check the web part, `./gradlew testDebugUnitTest lintDebug` in `android/` the native one.

`RemoteViews` cannot use `<include>`, so the four widget layouts are about 4,000 lines of nearly identical XML. Do not edit them by hand: change the description of a tile in [`tools/gen-widget-layouts.sh`](tools/gen-widget-layouts.sh), run it and commit the result.

## Project status

Active. On the list:

- [ ] real system-wide CPU load on rooted phones
- [ ] text drawn as a picture, so that the widget can use the app's own typefaces
- [ ] an iOS widget (WidgetKit), with the same rules of honesty
- [ ] a "why is my GPU tile always 0" FAQ nobody will read. Now truly unanswerable, the tile is gone

<details>
<summary><b>Already done</b></summary>
<br>

- [x] real battery, RAM, storage and uptime
- [x] a resizable native widget that matches the app
- [x] an adaptive app icon
- [x] daily download and upload instead of the speed at one moment
- [x] colours by severity, shared by the app and the widget
- [x] the terminal window, `device_info.sh` and all
- [x] the real identity of the phone in place of the three tiles that could never be real
- [x] four sizes, handed to the launcher together

</details>

## License

MIT, see [LICENSE](LICENSE).

Built with 🖤 and an unreasonable amount of respect for real data by [@pi0trdotsys](https://github.com/pi0trdotsys).

`// sigma.forecast() > the dashboard waits for no one_`
