<div align="center">

# ⚡ SYSTEM HUD

### `> a tactical black/green dashboard for your device's vitals_`

<sub>web app · native Android app · home-screen widget · zero fake numbers on-device</sub>

![status](https://img.shields.io/badge/status-nominal-22c55e?style=flat-square&labelColor=0a0a0a)
![platform](https://img.shields.io/badge/platform-web%20%7C%20android-3b82f6?style=flat-square&labelColor=0a0a0a)
![stack](https://img.shields.io/badge/stack-react%20·%20tanstack%20·%20kotlin-f59e0b?style=flat-square&labelColor=0a0a0a)
![vibes](https://img.shields.io/badge/vibes-immaculate-a1a1aa?style=flat-square&labelColor=0a0a0a)

<img src="docs/screenshots/android-widget.png" width="340" alt="System HUD home-screen widget, real device data, amber severity coloring visible">

<sub>↑ the actual widget, on an actual home screen, showing actual numbers — RAM and today's traffic are running warm, and it says so</sub>

</div>

---

## 🧭 what is this

Most system monitors show you a number. This one shows you a **mood**.

`SYSTEM HUD` is a glanceable vitals panel — CPU, RAM, storage, network, battery, thermals, uptime — rendered like a mission-control readout instead of a spreadsheet row. It sits quietly in black and green until something drifts out of range, at which point the tile in question turns amber, then red, and tells you why. No push notifications, no nagging. Just a home-screen widget that occasionally raises an eyebrow.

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

The web/in-app HUD — 12 cards, sparklines, a scanline overlay because we have taste. Same real numbers as the widget, same severity thresholds, no drift between the two.

<img src="docs/screenshots/in-app-hud.png" width="380" alt="System HUD full in-app dashboard, real device data, amber and green states visible">

</details>

---

## 🎛️ the mood ring

Every tile is quiet by default — no rainbow dashboard, no anxiety-inducing gradients on numbers that are perfectly fine. Color only shows up when it's earned:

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
| Uptime | 3 days | 7 days — go on, reboot it |
| Download / upload (today) | 1GB / 200MB | 3GB / 1GB |
| Voltage | <3.8V | <3.5V |

Same numbers, same code path, on the widget and in the app — defined once in [`SystemStatsWidgetProvider.kt`](android/app/src/main/java/dev/pi0trdotsys/systemhud/widget/SystemStatsWidgetProvider.kt) and mirrored in [`src/lib/severity.ts`](src/lib/severity.ts).

</details>

---

## 🔩 the honesty table

We don't fake numbers we can't actually read. Android has locked down or never exposed some of these to apps — here's exactly what's real vs. what's structurally impossible without root:

<details open>
<summary><b>show me</b> 👀</summary>
<br>

| metric | on native Android | why |
|---|---|---|
| 🔋 battery %, voltage, temp, charge | ✅ real, live | `BatteryManager` — fully public API |
| 🧠 RAM used / total | ✅ real, live | `ActivityManager.MemoryInfo` |
| 💾 storage used / total | ✅ real, live | `StatFs` |
| 📶 download / upload **today** | ✅ real, accumulated | `TrafficStats` deltas, persisted since local midnight |
| ⏱️ uptime | ✅ real, live | `SystemClock.elapsedRealtime()` |
| 🧮 CPU cores / clock | ✅ real, best-effort | `/sys/.../cpufreq`, blocked on some OEMs |
| 🧮 CPU **usage %** | ❌ flat `0` | blocked for apps since Android 8, no root |
| 🎮 GPU usage % | ❌ flat `0` | **no public API at all**, ever |
| 🩺 battery health % | ❌ flat `100` | Android only exposes a coarse `GOOD`/`OVERHEAT`/`DEAD` enum |

<sub>On web/dev mode, all of the above are simulated with a random walk (and a slowly climbing daily-traffic counter) purely for the demo animation — clearly a fallback, never shipped as "real" on a real device.</sub>

</details>

---

## 🚀 quickstart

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

Then long-press your home screen → **Widgets** → **System HUD**. Drag to resize — it swaps between a compact 2×2 and the full 12-card grid depending on how much room you give it.

Prefer not to build it yourself? Grab the latest signed APK from **[Releases](../../releases/latest)**.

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

- **Web**: React 19 + TanStack Start/Router + Tailwind v4, `JetBrains Mono` end to end — web, in-app, and widget all share the exact same typeface (bundled as a native font resource on Android, so it's not the system fallback).
- **Native bridge**: a tiny Capacitor plugin exposes the exact same reading the widget uses, so the in-app screen and the widget never disagree — down to which tiles are glowing amber right now.
- **Widget**: classic `RemoteViews` (not Glance) — `WorkManager` for a 15-min battery-friendly floor, plus a ~30s `AlarmManager` tick since every read here is a cheap local syscall, not a network call. Daily traffic counters live in `SharedPreferences` and survive a process kill or a reboot without losing the day's tally.

<details>
<summary><b>🪲 field notes: the bug that only a launcher could love</b></summary>
<br>

Early on, the redesigned widget built fine, pushed valid `RemoteViews` on every tick, and still rendered as a flat **"Nie można wczytać widżetu"** on-device — no exception anywhere, in either process. Turned out this specific launcher (HyperOS) silently refuses to inflate a `RemoteViews` layout that references a custom `style="@style/…"` resource — framework styles and plain inline attributes both work fine, only *app-defined* styles do not, and nothing logs why. Bisected it down with a minimal test layout, found the one line, inlined every attribute across both widget layouts, and it's rendered clean ever since. Filed here so the next person who hits it doesn't lose an evening to it.

</details>

---

## 🗺️ roadmap

- [x] real battery / RAM / disk / uptime on-device
- [x] resizable native widget matching the web UI pixel-for-pixel
- [x] adaptive app icon
- [x] daily download/upload totals instead of instant throughput
- [x] severity-based coloring, shared between app and widget
- [ ] rooted-device path for real system-wide CPU%
- [ ] iOS widget (WidgetKit) — same honesty rules apply
- [ ] a "why is my GPU tile always 0" FAQ nobody will read

---

<div align="center">

<sub>built with 🖤 and an unreasonable amount of respect for real data by <a href="https://github.com/pi0trdotsys">@pi0trdotsys</a></sub>

`// sigma.forecast() > the dashboard waits for no one_`

</div>
