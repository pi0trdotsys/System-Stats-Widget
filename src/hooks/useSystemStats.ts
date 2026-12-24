import { useEffect, useRef, useState } from "react";
import { Capacitor } from "@capacitor/core";
import { useLanguage } from "@/lib/i18n";
import { SystemStatsNative } from "@/lib/native";

/**
 * Live readings. CPU%, GPU% and battery-health% used to be here as hardcoded
 * 0/0/100 values, because Android exposes no public system-wide CPU-load or
 * GPU-usage API to an unrooted app and BatteryManager reports only a coarse
 * GOOD/OVERHEAT/DEAD status instead of a wear percentage. They've been dropped
 * rather than kept as constants — see [DeviceInfo], which now occupies that
 * space with values the platform does report truthfully.
 */
export type Stats = {
  ram: number; // %
  ramGb: number;
  ramTotalGb: number;
  disk: number; // %
  diskUsedGb: number;
  diskTotalGb: number;
  netDownBytes: number; // today's total
  netUpBytes: number;
  isCharging: boolean;
  batteryPercent: number;
  batteryHours: number;
  batteryMinutes: number;
  voltage: number | null; // V
  currentMa: number | null;
  capacityMah: number | null;
  cpuTemp: number | null; // °C, battery sensor — the only one Android exposes
  uptimeSec: number;
  ramHist: number[];
  tempHist: number[];
  /**
   * False while the trend history still holds the simulated seed below, true
   * once a real device reading has replaced it.
   */
  real: boolean;
};

/** Static identity, fetched once — none of it changes while the app runs. */
export type DeviceInfo = {
  osVersion: string;
  osCodename: string | null;
  osLabel: string;
  apiLevel: number;
  deviceName: string;
  deviceModel: string;
  socLabel: string | null;
  cpuCores: number;
  cpuMaxMhz: number | null;
};

/**
 * The two readings that need the network, worded on the native side so that the
 * widget and this screen always say the same. Optional: without them the HUD
 * shows what it showed before.
 */
export type OnlineStatus = {
  connected: boolean;
  /** The line under today's download: "ping 24ms", "offline", or missing until the first measurement. */
  downLine?: string;
  /** Missing while it isn't known whether this Android version is supported. */
  supported?: boolean;
  /** The whole `os` row. */
  os: string;
};

const HIST = 24;

/** How often latency is measured while the screen is open. */
const ONLINE_EVERY_MS = 10_000;

// Shape returned by the native plugin (android/.../SystemStatsPlugin.kt) — every
// field is a real Android API reading. Nullable fields are cases where the OEM
// build doesn't expose that sensor.
interface NativeSystemStats {
  batteryPercent: number;
  batteryVoltageV: number | null;
  batteryTempC: number | null;
  batteryCurrentMa: number | null;
  batteryChargeCounterMah: number | null;
  isCharging: boolean;
  ramUsedPercent: number;
  ramUsedGb: number;
  ramTotalGb: number;
  storageUsedPercent: number;
  storageUsedGb: number;
  storageTotalGb: number;
  netDownTodayBytes: number;
  netUpTodayBytes: number;
  cpuCoreCount: number;
  uptimeSec: number;
}

export interface SystemStatsPlugin {
  getStats(): Promise<NativeSystemStats>;
  getDeviceInfo(): Promise<DeviceInfo>;
  getOnlineStatus(): Promise<OnlineStatus>;
}

function isNative(): boolean {
  return Capacitor.isNativePlatform();
}

function walk(prev: number, min: number, max: number, step: number) {
  const next = prev + (Math.random() - 0.5) * step * 2;
  return Math.max(min, Math.min(max, next));
}

function pushHist(arr: number[], v: number) {
  const next = arr.length >= HIST ? arr.slice(1) : arr.slice();
  next.push(v);
  return next;
}

const START_UPTIME_OFFSET = 14 * 86400 + 2 * 3600; // 14d 2h baseline (simulated fallback only)

const initialStats: Stats = {
  ram: 68,
  ramGb: 10.8,
  ramTotalGb: 16,
  disk: 74,
  diskUsedGb: 190,
  diskTotalGb: 256,
  netDownBytes: 1.24 * 1024 ** 3,
  netUpBytes: 184 * 1024 ** 2,
  isCharging: false,
  batteryPercent: 71,
  batteryHours: 4,
  batteryMinutes: 12,
  voltage: 3.82,
  currentMa: 412,
  capacityMah: 4850,
  cpuTemp: 31.4,
  uptimeSec: START_UPTIME_OFFSET,
  ramHist: [
    60, 62, 64, 66, 65, 67, 68, 70, 68, 66, 65, 67, 68, 68, 68, 66, 65, 67, 68, 68, 67, 68, 69, 68,
  ],
  tempHist: [
    30, 30, 31, 31, 32, 32, 31, 31, 30, 31, 32, 33, 32, 31, 31, 30, 31, 31, 32, 32, 31, 31, 31, 31,
  ],
  real: false,
};

/**
 * Browser/dev fallback identity. The values are plausible rather than real —
 * there's no way to read a phone's SoC from a desktop browser — and the app is
 * only ever in this branch outside the Capacitor shell.
 */
const fallbackDevice: DeviceInfo = {
  osVersion: "16",
  osCodename: "Baklava",
  osLabel: "Android 16 Baklava",
  apiLevel: 36,
  deviceName: "web preview",
  deviceModel: "browser",
  socLabel: null,
  cpuCores: typeof navigator !== "undefined" ? navigator.hardwareConcurrency || 8 : 8,
  cpuMaxMhz: null,
};

function mapNativeToStats(n: NativeSystemStats, prev: Stats): Stats {
  // Discharge-time estimate derived from the real charge counter ÷ real current
  // draw — only computable while discharging and while the OEM reports
  // CURRENT_NOW; otherwise left at 0 rather than guessed.
  let batteryHours = 0;
  let batteryMinutes = 0;
  if (!n.isCharging && n.batteryChargeCounterMah && n.batteryCurrentMa) {
    const totalMinutes = Math.max(
      0,
      Math.round((n.batteryChargeCounterMah / n.batteryCurrentMa) * 60),
    );
    batteryHours = Math.floor(totalMinutes / 60);
    batteryMinutes = totalMinutes % 60;
  }

  return {
    ram: n.ramUsedPercent,
    ramGb: +n.ramUsedGb.toFixed(1),
    ramTotalGb: n.ramTotalGb,
    disk: n.storageUsedPercent,
    diskUsedGb: n.storageUsedGb,
    diskTotalGb: n.storageTotalGb,
    netDownBytes: n.netDownTodayBytes,
    netUpBytes: n.netUpTodayBytes,
    isCharging: n.isCharging,
    batteryPercent: n.batteryPercent,
    batteryHours,
    batteryMinutes,
    voltage: n.batteryVoltageV,
    currentMa: n.batteryCurrentMa,
    capacityMah: n.batteryChargeCounterMah,
    cpuTemp: n.batteryTempC,
    uptimeSec: n.uptimeSec,
    // `real: false` on the seeded history means this is the first native
    // reading, so the simulated seed is discarded rather than plotted: a trend
    // line that starts with invented values and continues with measured ones
    // draws a step that looks like a real event and isn't.
    ramHist: prev.real ? pushHist(prev.ramHist, n.ramUsedPercent) : [n.ramUsedPercent],
    tempHist:
      n.batteryTempC === null
        ? prev.tempHist
        : prev.real
          ? pushHist(prev.tempHist, n.batteryTempC)
          : [n.batteryTempC],
    real: true,
  };
}

export function useSystemStats(): {
  stats: Stats;
  device: DeviceInfo;
  online: OnlineStatus | null;
  syncedAt: string;
} {
  const startRef = useRef<number>(Date.now());
  const native = isNative();
  const { polish } = useLanguage();
  const [stats, setStats] = useState<Stats>(initialStats);
  const [device, setDevice] = useState<DeviceInfo>(fallbackDevice);
  const [online, setOnline] = useState<OnlineStatus | null>(null);
  const [syncedAt, setSyncedAt] = useState<string>("--:--:--");

  // Identity is static, so it's read once on mount rather than every tick.
  useEffect(() => {
    if (!native) return;
    let cancelled = false;
    void SystemStatsNative.getDeviceInfo()
      .then((info) => {
        if (!cancelled) setDevice(info);
      })
      .catch(() => {
        // Plugin missing or the read failed — keep the fallback identity.
      });
    return () => {
      cancelled = true;
    };
  }, [native]);

  // Separate from the one-second tick: an answer may take seconds, or never come.
  // Asked again after a change of language, because the native side words the answer.
  useEffect(() => {
    if (!native) return;
    let cancelled = false;
    let timer: ReturnType<typeof setTimeout>;
    const measure = async () => {
      if (!document.hidden) {
        try {
          const status = await SystemStatsNative.getOnlineStatus();
          if (!cancelled) setOnline(status);
        } catch {
          // Plugin missing: the HUD stays as it was without these readings.
        }
      }
      if (!cancelled) timer = setTimeout(measure, ONLINE_EVERY_MS);
    };
    void measure();
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [native, polish]);

  useEffect(() => {
    const stamp = () =>
      setSyncedAt(
        new Date().toLocaleTimeString("en-GB", {
          hour: "2-digit",
          minute: "2-digit",
          second: "2-digit",
          hour12: false,
        }),
      );

    if (native) {
      let cancelled = false;

      const tick = async () => {
        try {
          const reading = await SystemStatsNative.getStats();
          if (cancelled) return;
          setStats((prev) => mapNativeToStats(reading, prev));
          stamp();
        } catch {
          // Plugin missing or a single read failed — keep the last-known stats,
          // and leave the clock showing when they were actually last good.
        }
      };

      void tick();
      const id = setInterval(tick, 1000);
      return () => {
        cancelled = true;
        clearInterval(id);
      };
    }

    // Browser/dev fallback: a simulated random walk, plus monotonically-growing
    // "today" totals standing in for the device's real daily counters.
    const id = setInterval(() => {
      setStats((prev) => {
        const ram = walk(prev.ram, 40, 78, 3);
        const cpuTemp = walk(prev.cpuTemp ?? 31, 28, 48, 1.2);
        const voltage = walk(prev.voltage ?? 3.8, 3.6, 4.05, 0.03);
        const totalMin =
          prev.batteryHours * 60 + prev.batteryMinutes - (Math.random() < 0.3 ? 1 : 0);
        const clamped = Math.max(15, totalMin);

        return {
          ...prev,
          ram,
          ramGb: +(ram * 0.16).toFixed(1),
          netDownBytes: prev.netDownBytes + Math.random() * 4 * 1024 ** 2,
          netUpBytes: prev.netUpBytes + Math.random() * 0.4 * 1024 ** 2,
          voltage: +voltage.toFixed(2),
          currentMa: Math.round(walk(prev.currentMa ?? 400, 180, 900, 40)),
          cpuTemp: +cpuTemp.toFixed(1),
          batteryHours: Math.floor(clamped / 60),
          batteryMinutes: clamped % 60,
          uptimeSec: START_UPTIME_OFFSET + Math.floor((Date.now() - startRef.current) / 1000),
          ramHist: pushHist(prev.ramHist, ram),
          tempHist: pushHist(prev.tempHist, cpuTemp),
        };
      });
      stamp();
    }, 1000);
    return () => clearInterval(id);
  }, [native]);

  return { stats, device, online, syncedAt };
}
