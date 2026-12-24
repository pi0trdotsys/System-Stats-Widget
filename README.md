<div align="center">

# System HUD (System-Stats-Widget)

**Tactical HUD for your device's vitals - web app and Android widget · Taktyczny HUD z parametrami urządzenia - aplikacja web i widżet na Androida**

### `> $ ./device_info.sh — your phone, as a terminal window_`

<sub>web app · native Android app · home-screen widget · zero fake numbers on-device</sub>

[![License](https://img.shields.io/github/license/pi0trdotsys/System-Stats-Widget?style=flat-square&labelColor=0a0a0a)](LICENSE)
[![CI](https://github.com/pi0trdotsys/System-Stats-Widget/actions/workflows/ci.yml/badge.svg)](https://github.com/pi0trdotsys/System-Stats-Widget/actions/workflows/ci.yml)
![status](https://img.shields.io/badge/status-nominal-22c55e?style=flat-square&labelColor=0a0a0a)
![platform](https://img.shields.io/badge/platform-web%20%7C%20android-3b82f6?style=flat-square&labelColor=0a0a0a)
![stack](https://img.shields.io/badge/stack-react%20·%20tanstack%20·%20kotlin-f59e0b?style=flat-square&labelColor=0a0a0a)
![vibes](https://img.shields.io/badge/vibes-immaculate-a1a1aa?style=flat-square&labelColor=0a0a0a)

<img src="docs/screenshots/android-widget.png" width="340" alt="System HUD home-screen widget, real device data, amber severity coloring visible">

<sub>↑ the actual widget, on an actual home screen, showing actual numbers. Nine live tiles under three lines of `device_info.sh` output - and yes, the phone really is a POCO F8 Ultra on Android 16.</sub>

</div>

---

## Features

- Glanceable vitals panel: RAM, storage, network, battery, thermals and uptime, drawn as a small macOS terminal window.
- Nine live tiles plus a device identity block (Android build, model, SoC); the full in-app view adds two trend sparklines.
- Quiet by default; a tile turns amber, then red, when a soft or hard threshold is crossed (same severity logic in the app and the widget).
- Resizable native home-screen widget with four layouts (4×5 and up, ~4×3 to 4×4, ~2×2 to 3×2, and 1 cell tall).
- Daily download/upload totals accumulated since local midnight.
- Network latency next to today's download, and `offline` when there is no connection.
- Whether the installed Android version still gets security updates, and since when it doesn't.
- Only real readings on-device: no CPU/GPU/battery-health tiles that could never be measured without root.
- Web version with simulated values for demo purposes (clearly a fallback).
- Updates from inside the Android app: it finds a new version in this repository's releases on GitHub, lists everything that changed and installs it once you confirm.
- Goes online for three things only: new versions on GitHub, latency (an empty connection to Cloudflare's `1.1.1.1`) and, once a day, the list of supported Android versions from [endoflife.date](https://endoflife.date/android). It is compared on the phone; nothing about the phone is sent. Without a connection everything else works as before.

## Tech stack

- Web: React 19, TanStack Start / Router, Tailwind CSS 4, TypeScript, Vite; JetBrains Mono and Chakra Petch self-hosted from `public/fonts`
- Android: Capacitor 8 shell with a Kotlin `SystemStatsPlugin`, `RemoteViews` widget, WorkManager + AlarmManager tick, SharedPreferences
- Build tooling: Bun, Gradle (JDK 21+, Android SDK 36)

## Getting started

```bash
bun install          # 📦 deps
bun run dev           # 🌐 web dev server
```

<details>
<summary><b>📱 building the Android app + widget</b></summary>
<br>

```bash
bun run build:capacitor     # static client-only bundle → capacitor-www/
bunx cap sync android       # copy web assets into the native shell
cd android
./gradlew assembleDebug     # 🤖 APK at app/build/outputs/apk/debug/
```

Needs a **JDK 21+** (the module compiles at language level 21) and an Android SDK with `platforms;android-36` + `build-tools;36.0.0`. Point Gradle at the SDK via `android/local.properties` - and write the path with **forward slashes**, because `.properties` treats `\` as an escape and `C:\Users\…` silently becomes `C:Users…`:

```
sdk.dir=C:/Users/you/path/to/android-sdk
```

Then long-press your home screen → **Widgets** → **System HUD**. Drag to resize: four layouts cover the range, and on Android 12+ all the applicable ones are handed to the launcher at once, so resizing switches between them instantly.

| size | what you get |
|---|---|
| 4×5 and up | full window: prompt line + 3 identity rows + all 9 tiles |
| ~4×3 to 4×4 | 3 identity rows + 6 tiles |
| ~2×2 to 3×2 | one device line + the 4 headline tiles |
| 1 cell tall (2×1 – 4×1) | no chrome, 3 big numbers - a title bar would eat a third of the height |

<sub>Xiaomi/HyperOS blocks `adb install` until **Developer options → Install via USB** is enabled, and refuses to update an app signed with a different key - `adb uninstall` first if you've previously installed a build from another machine.</sub>

Prefer not to build it yourself? Grab the latest signed APK from **[Releases](https://github.com/pi0trdotsys/System-Stats-Widget/releases/latest)**.

</details>

## Project status

Active

## License

MIT - see [LICENSE](LICENSE)

---

## 🧭 what is this

Most system monitors show you a number. This one shows you a **mood**.

`SYSTEM HUD` is a glanceable vitals panel - RAM, storage, network, battery, thermals, uptime - drawn as a small macOS terminal window sitting on your home screen. Traffic lights in the title bar, `device_info.sh` as the window title, and the script's "output" underneath: what this phone actually *is* (Android build, model, SoC), then nine live tiles. It stays quiet in black and green until something drifts out of range, at which point the tile in question turns amber, then red, and tells you why. No push notifications, no nagging. Just a widget that occasionally raises an eyebrow.

Ships two ways:

| 🌐 web | 📱 android |
|---|---|
| TanStack Start SPA, deploy anywhere | Capacitor-wrapped native app |
| animated, always-on dashboard | **real** home-screen widget, resizable |
| great for a second monitor / kiosk | reads actual hardware via native Kotlin |
| identical severity logic to the widget | identical everything, basically |

<details>
<summary><b>🖼️ click for the full in-app view</b></summary>
<br>

The in-app HUD - the same window chrome, the same `device_info.sh` block, the same nine tiles in the same order as the widget's largest layout, plus a pair of trend sparklines the widget can't have (the app polls once a second and stays mounted, so its history is genuinely continuous; the widget's process is torn down between ticks).

<img src="docs/screenshots/in-app-hud.png" width="380" alt="System HUD full in-app dashboard, real device data, amber and green states visible">

</details>

---

## 🎛️ the mood ring

Every tile is quiet by default - no rainbow dashboard, no anxiety-inducing gradients on numbers that are perfectly fine. Color only shows up when it's earned:

| state | trigger | look |
|---|---|---|
| 🟢 nominal | everything's within range | neutral white/green, calm border |
| 🟡 elevated | crossed a soft threshold | amber number, amber card outline |
| 🔴 critical | crossed a hard threshold | red number, red card outline |

<details>
<summary><b>the actual thresholds</b> 🔬</summary>
<br>

| tile | 🟡 amber at | 🔴 red at |
|---|---|---|
| RAM | 70% used | 90% used |
| Storage | 80% used | 95% used |
| Battery temp | 45°C | 65°C |
| Battery level (discharging) | ≤30% | ≤15% |
| Uptime | 3 days | 7 days - go on, reboot it |
| Download / upload (today) | 1GB / 200MB | 3GB / 1GB |
| Voltage | <3.8V | <3.5V |

Same numbers, same code path, on the widget and in the app - defined once in [`SystemStatsWidgetProvider.kt`](android/app/src/main/java/dev/pi0trdotsys/systemhud/widget/SystemStatsWidgetProvider.kt) and mirrored in [`src/lib/severity.ts`](src/lib/severity.ts).

</details>

---

## 🔩 the honesty table

We don't fake numbers we can't actually read. Android has locked down or never exposed some of these to apps - here's exactly what's real vs. what's structurally impossible without root:

<details open>
<summary><b>show me</b> 👀</summary>
<br>

| metric | on native Android | why |
|---|---|---|
| 🔋 battery %, voltage, temp, current, charge | ✅ real, live | `BatteryManager` - fully public API |
| 🧠 RAM used / total | ✅ real, live | `ActivityManager.MemoryInfo` |
| 💾 storage used / total | ✅ real, live | `StatFs` |
| 📶 download / upload **today** | ✅ real, accumulated | `TrafficStats` deltas, persisted since local midnight |
| ⏱️ uptime | ✅ real, live | `SystemClock.elapsedRealtime()` |
| 🤖 Android version + codename + API | ✅ real | `Build.VERSION`, plus an AOSP codename table (`36 → Baklava`) |
| 📱 device marketing name | ✅ real | `ro.product.marketname` via one cached `getprop`, falling back to `Build.MANUFACTURER` + `MODEL` |
| 🔲 SoC name | ✅ real | `Build.SOC_MODEL` + a part-number table (`SM8850 → Snapdragon 8 Elite Gen 5`), falling back to the raw part number |
| 🧮 CPU cores / peak clock | ✅ real, best-effort | `availableProcessors()` + `/sys/.../cpufreq`, the latter blocked on some OEMs → omitted, never faked |

**Three tiles were removed rather than fixed.** CPU usage %, GPU usage % and battery health % had been sitting at a hardcoded `0`, `0` and `100` since the beginning, because there is no way to read them on an unrooted device: Android has exposed no system-wide CPU-load API to apps since Android 8, has *never* had a public GPU-usage API, and `BatteryManager` reports only a coarse `GOOD`/`OVERHEAT`/`DEAD` enum instead of a wear percentage. A tile that can only ever show one number isn't a readout, it's decoration - so that space now carries the device identity above, which the platform does report truthfully.

<sub>On web/dev mode every live value is simulated with a random walk (and a slowly climbing daily-traffic counter) purely for the demo animation - clearly a fallback, never shipped as "real" on a real device. The trend sparklines discard that seed entirely the moment a measured reading arrives, so a real device never plots invented history.</sub>

</details>

---

## 🏗️ how it's built

```mermaid
flowchart LR
    A[🎨 React + TanStack Start] -->|bun run build:capacitor| B[📦 static bundle]
    B -->|Capacitor| C[📱 Android shell]
    C --> D[🧩 SystemStatsPlugin]
    E[🔩 Kotlin: BatteryManager · StatFs · TrafficStats] --> D
    E --> F[🏠 Home-screen widget]
    D -->|same real data, same severity math| A
```

- **Web**: React 19 + TanStack Start/Router + Tailwind v4. Type is `JetBrains Mono` for every value (tabular, so a number ticking `9 → 10` never nudges what's beside it) paired with `Chakra Petch` for labels. Both are **self-hosted** from `public/fonts` rather than pulled from Google Fonts, because the same bundle ships inside the Capacitor WebView, which is frequently offline.
- **Native bridge**: a tiny Capacitor plugin exposes the exact same reading the widget uses, so the in-app screen and the widget never disagree - down to which tiles are glowing amber right now. Device identity comes over a separate `getDeviceInfo()` call, fetched once on mount since none of it can change while the process lives.
- **Widget**: classic `RemoteViews` (not Glance) - `WorkManager` for a 15-min battery-friendly floor, plus a ~30s `AlarmManager` tick since every read here is a cheap local syscall, not a network call. Daily traffic counters live in `SharedPreferences` and survive a process kill or a reboot without losing the day's tally. Meters are ten discrete cells rather than a `ProgressBar`, because `RemoteViews` can't retint a `progressDrawable` but a cell's background colour is one call away - and it reads better anyway, as a level meter rather than a smooth bar.
- **Four layouts, one spec**: `RemoteViews` can't use `<include>` (every targeted view needs a unique id), so the four size variants are ~4,000 lines of near-identical XML. They're emitted from one card spec by [`tools/gen-widget-layouts.sh`](tools/gen-widget-layouts.sh) rather than hand-written, so they can't drift apart - edit the spec, re-run it, commit the result.

<details>
<summary><b>🪲 field notes: the bug that only a launcher could love</b></summary>
<br>

Early on, the redesigned widget built fine, pushed valid `RemoteViews` on every tick, and still rendered as a flat **"Nie można wczytać widżetu"** on-device - no exception anywhere, in either process. Turned out this specific launcher (HyperOS) silently refuses to inflate a `RemoteViews` layout that references a custom `style="@style/…"` resource - framework styles and plain inline attributes both work fine, only *app-defined* styles do not, and nothing logs why. Bisected it down with a minimal test layout, found the one line, inlined every attribute across both widget layouts, and it's rendered clean ever since. Filed here so the next person who hits it doesn't lose an evening to it.

</details>

<details>
<summary><b>🔤 field notes: the widget can't have your font</b></summary>
<br>

The app HUD renders in JetBrains Mono and Chakra Petch. The widget does **not**, and can't.

Both faces are bundled as proper Android font resources (`res/font/*.ttf`, confirmed present in the built APK) and every widget `TextView` carried `android:fontFamily="@font/jetbrains_mono_extrabold"` - compiled correctly, verifiable with `aapt2 dump xmltree`. On-device it rendered in Roboto. No warning, no exception, nothing in `logcat`. Forcing a full re-inflate (kill the launcher, not just `updateAppWidget` - XML attributes only apply at inflation, a widget update merely *reapplies* to the existing view tree) changed nothing. Neither did pointing straight at a `.ttf` instead of at a `<font-family>` xml.

The decisive test was to swap one label to `android:fontFamily="serif"` and the title to `"monospace"`: **both applied instantly.** So the attribute works - the widget host simply won't load *app* font resources, because it inflates the layout in the launcher's own process. Same silent-failure family as the `style="@style/…"` note above.

The only real workaround is rendering every string to a `Bitmap` and shipping it via `setImageViewBitmap`, which fights the sized-`RemoteViews` setup (each size variant would carry its own copy of every glyph run). So the widget keeps the app's type *pairing* instead of its exact faces: system `monospace` for values, `sans-serif-condensed` for labels. Same structure, same rhythm, whatever mono the OEM ships.

</details>

---

## 🗺️ roadmap

- [x] real battery / RAM / disk / uptime on-device
- [x] resizable native widget matching the web UI pixel-for-pixel
- [x] adaptive app icon
- [x] daily download/upload totals instead of instant throughput
- [x] severity-based coloring, shared between app and widget
- [x] macOS terminal-window chrome, `device_info.sh` and all
- [x] real device identity (Android build, model, SoC) in place of the three tiles that could never be real
- [x] four size layouts, handed to the launcher together so resizing is instant
- [ ] rooted-device path for real system-wide CPU%
- [ ] bitmap-rendered text, so the widget can use the app's actual typefaces
- [ ] iOS widget (WidgetKit) - same honesty rules apply
- [ ] a "why is my GPU tile always 0" FAQ nobody will read - now genuinely unanswerable, the tile is gone

---

<div align="center">

<sub>built with 🖤 and an unreasonable amount of respect for real data by <a href="https://github.com/pi0trdotsys">@pi0trdotsys</a></sub>

`// sigma.forecast() > the dashboard waits for no one_`

</div>
