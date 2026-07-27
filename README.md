<div align="center">

# ⚡ SYSTEM HUD

### `> a tactical black/green dashboard for your device's vitals_`

<sub>web app · native Android app · home-screen widget · zero fake numbers on-device</sub>

![status](https://img.shields.io/badge/status-nominal-22c55e?style=flat-square&labelColor=0a0a0a)
![platform](https://img.shields.io/badge/platform-web%20%7C%20android-3b82f6?style=flat-square&labelColor=0a0a0a)
![stack](https://img.shields.io/badge/stack-react%20·%20tanstack%20·%20kotlin-f59e0b?style=flat-square&labelColor=0a0a0a)
![vibes](https://img.shields.io/badge/vibes-immaculate-a1a1aa?style=flat-square&labelColor=0a0a0a)

```
┌────────────────────────────┐
│ ◎ SYSTEM HUD                │
│ ● SYSTEM_STATUS: NOMINAL    │
├────────────────────────────┤
│ CPU 0%   RAM 64%   DISK 36% │
│ NET ↓0.1MB/s  ↑0.0MB/s      │
│ BATT 4.31V  32.7°C  71%     │
└────────────────────────────┘
```

</div>

---

## 🧭 what is this

A `12-tile` glanceable HUD for your machine's (or phone's) vital signs — CPU, RAM, disk, network, battery — rendered like a mission-control panel, not a spreadsheet.

Ships two ways:

| 🌐 web | 📱 android |
|---|---|
| TanStack Start SPA, deploy anywhere | Capacitor-wrapped native app |
| animated, always-on dashboard | **real** home-screen widget, resizable |
| great for a second monitor / kiosk | reads actual hardware via native Kotlin |

<details>
<summary><b>🖼️ click for a peek</b></summary>
<br>

The web/in-app view — 12 cards, sparklines, a scanline overlay because we have taste:

```
CORE_LINK_V.4.0                                    NODE_ID: PX-990-MK4
● SYSTEM_STATUS: NOMINAL

┌ CPU_LOAD ┐ ┌ RAM_USED ┐ ┌ DISK_VOL ┐
│    0 %   │ │   64 %   │ │   36 %   │
│ ▁▂▁▂▁▂▁  │ │ ▓▓▓▓▓░░░ │ │ ▓▓▓░░░░░ │
└──────────┘ └──────────┘ └──────────┘
┌ GPU_UTIL ┐ ┌ NET_DOWN ┐ ┌  NET_UP  ┐
│    0 %   │ │   0.1    │ │   0.01   │
└──────────┘ └──────────┘ └──────────┘
┌REMAINING ┐ ┌ VOLTAGE  ┐ ┌  CAPAC_  ┐
│  00:00   │ │  4.31 V  │ │ 5041 mAh │
└──────────┘ └──────────┘ └──────────┘
┌  HEALTH  ┐ ┌CORE_TEMP ┐ ┌  UPTIME  ┐
│  100 %   │ │ 34.2 °C  │ │  0d 15h  │
└──────────┘ └──────────┘ └──────────┘
```

The Android widget mirrors it 1:1 — same cards, same colors, home-screen sized.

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
| 📶 network throughput | ✅ real, live | `TrafficStats`, sampled per tick |
| ⏱️ uptime | ✅ real, live | `SystemClock.elapsedRealtime()` |
| 🧮 CPU cores / clock | ✅ real, best-effort | `/sys/.../cpufreq`, blocked on some OEMs |
| 🧮 CPU **usage %** | ❌ flat `0` | blocked for apps since Android 8, no root |
| 🎮 GPU usage % | ❌ flat `0` | **no public API at all**, ever |
| 🩺 battery health % | ❌ flat `100` | Android only exposes a coarse `GOOD`/`OVERHEAT`/`DEAD` enum |

<sub>On web/dev mode, all of the above are simulated with a random walk purely for the demo animation — clearly a fallback, never shipped as "real" on a real device.</sub>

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
    D -->|same real data| A
```

- **Web**: React 19 + TanStack Start/Router + Tailwind v4, `JetBrains Mono` doing all the heavy lifting on vibes.
- **Native bridge**: a tiny Capacitor plugin exposes the exact same reading the widget uses, so the in-app screen and the widget never disagree.
- **Widget**: classic `RemoteViews` (not Glance) — `WorkManager` for a 15-min battery-friendly floor, plus a ~30s `AlarmManager` tick since every read here is a cheap local syscall, not a network call.

---

## 🗺️ roadmap

- [x] real battery / RAM / disk / network / uptime on-device
- [x] resizable native widget matching the web UI pixel-for-pixel
- [x] adaptive app icon
- [ ] rooted-device path for real system-wide CPU%
- [ ] iOS widget (WidgetKit) — same honesty rules apply
- [ ] a "why is my GPU tile always 0" FAQ nobody will read

---

<div align="center">

<sub>built with 🖤 and an unreasonable amount of respect for real data by <a href="https://github.com/pi0trdotsys">@pi0trdotsys</a></sub>

`// sigma.forecast() > the dashboard waits for no one_`

</div>
