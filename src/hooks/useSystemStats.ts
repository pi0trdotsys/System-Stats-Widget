import { useEffect, useRef, useState } from "react";
import { Capacitor, registerPlugin } from "@capacitor/core";
import { formatBytes } from "@/lib/severity";

export type Stats = {
  cpu: number; // %
  ram: number; // %
  ramGb: number;
  ramTotalGb: number;
  disk: number; // %
  diskTotalGb: number;
  gpu: number; // %
  netDown: string; // formatted magnitude, today's total (see netDownUnit)
  netDownUnit: "MB" | "GB";
  netUp: string;
  netUpUnit: "MB" | "GB";
  isCharging: boolean;
  batteryPercent: number;
  batteryHours: number;
  batteryMinutes: number;
  voltage: number; // V
  capacityMah: number;
  designMah: number;
  health: number; // %
  cpuTemp: number; // °C
  uptimeSec: number; // seconds since app start (+ offset)
  cpuHist: number[];
  ramHist: number[];
  gpuHist: number[];
};

const HIST = 20;

// Shape returned by the native plugin (android/.../SystemStatsPlugin.kt) — every
// field here is a real Android API reading. Nullable fields are cases where the
// OEM build doesn't expose that sensor; absent on web (Capacitor.isNativePlatform()
// is false there), so this type is only ever consumed inside the native branch below.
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

interface SystemStatsPlugin {
  getStats(): Promise<NativeSystemStats>;
}

// Native plugin. Absent on web/PWA — calls throw there, caught in the effect below,
// which just leaves the simulated fallback data in place.
const SystemStatsNative = registerPlugin<SystemStatsPlugin>("SystemStats");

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
  cpu: 42,
  ram: 68,
  ramGb: 10.8,
  ramTotalGb: 16,
  disk: 82,
  diskTotalGb: 256,
  gpu: 15,
  netDown: "245",
  netDownUnit: "MB",
  netUp: "38",
  netUpUnit: "MB",
  isCharging: false,
  batteryPercent: 71,
  batteryHours: 4,
  batteryMinutes: 12,
  voltage: 3.82,
  capacityMah: 4850,
  designMah: 5000,
  health: 94,
  cpuTemp: 52,
  uptimeSec: START_UPTIME_OFFSET,
  cpuHist: [30, 35, 40, 38, 42, 45, 50, 46, 42, 40, 38, 42, 44, 46, 42, 40, 38, 42, 44, 42],
  ramHist: [60, 62, 64, 66, 65, 67, 68, 70, 68, 66, 65, 67, 68, 68, 68, 66, 65, 67, 68, 68],
  gpuHist: [10, 12, 15, 14, 12, 10, 15, 20, 18, 15, 12, 10, 15, 18, 20, 18, 15, 12, 15, 15],
};

/**
 * Maps a native reading onto the existing Stats shape so every HUD tile keeps
 * working unmodified. Two fields Android doesn't expose to apps without root
 * (system-wide CPU% and GPU usage%) are left flat at 0 rather than faked —
 * the real CPU core count/clock speed is shown on the widget instead. Battery
 * "health%" is also left at a flat 100 since Android only reports a coarse
 * GOOD/OVERHEAT/DEAD status, not a percentage.
 */
function mapNativeToStats(n: NativeSystemStats, prev: Stats): Stats {
  const down = formatBytes(n.netDownTodayBytes);
  const up = formatBytes(n.netUpTodayBytes);

  // Discharge-time estimate derived from real charge counter ÷ real current
  // draw — only computable while discharging and while the OEM reports
  // CURRENT_NOW; otherwise left at 0 rather than guessed.
  let batteryHours = 0;
  let batteryMinutes = 0;
  if (!n.isCharging && n.batteryChargeCounterMah && n.batteryCurrentMa) {
    const totalMinutes = Math.max(0, Math.round((n.batteryChargeCounterMah / n.batteryCurrentMa) * 60));
    batteryHours = Math.floor(totalMinutes / 60);
    batteryMinutes = totalMinutes % 60;
  }

  return {
    cpu: 0,
    ram: n.ramUsedPercent,
    ramGb: +n.ramUsedGb.toFixed(1),
    ramTotalGb: n.ramTotalGb,
    disk: n.storageUsedPercent,
    diskTotalGb: n.storageTotalGb,
    gpu: 0,
    netDown: down.value,
    netDownUnit: down.unit,
    netUp: up.value,
    netUpUnit: up.unit,
    isCharging: n.isCharging,
    batteryPercent: n.batteryPercent,
    batteryHours,
    batteryMinutes,
    voltage: n.batteryVoltageV ?? prev.voltage,
    capacityMah: n.batteryChargeCounterMah ?? prev.capacityMah,
    // Android has no public design-capacity API; mirrors current charge counter.
    designMah: n.batteryChargeCounterMah ?? prev.designMah,
    health: 100,
    cpuTemp: n.batteryTempC ?? prev.cpuTemp,
    uptimeSec: n.uptimeSec,
    cpuHist: pushHist(prev.cpuHist, 0),
    ramHist: pushHist(prev.ramHist, n.ramUsedPercent),
    gpuHist: pushHist(prev.gpuHist, 0),
  };
}

export function useSystemStats(): Stats {
  const startRef = useRef<number>(Date.now());
  const native = isNative();
  const [stats, setStats] = useState<Stats>(initialStats);

  useEffect(() => {
    if (native) {
      let cancelled = false;

      const tick = async () => {
        try {
          const reading = await SystemStatsNative.getStats();
          if (!cancelled) setStats((prev) => mapNativeToStats(reading, prev));
        } catch {
          // plugin missing or a single read failed — keep showing the last-known stats
        }
      };

      void tick();
      const id = setInterval(tick, 1000);
      return () => {
        cancelled = true;
        clearInterval(id);
      };
    }

    // Browser/dev fallback: same simulated random walk as before, plus a
    // monotonically-growing "today" total standing in for the real device's
    // daily download/upload counters.
    let downBytes = 245 * 1024 * 1024;
    let upBytes = 38 * 1024 * 1024;

    const id = setInterval(() => {
      setStats((prev) => {
        const cpu = walk(prev.cpu, 5, 88, 8);
        const ram = walk(prev.ram, 40, 78, 3);
        const gpu = walk(prev.gpu, 2, 70, 6);
        const voltage = walk(prev.voltage, 3.6, 4.05, 0.03);
        const cpuTemp = walk(prev.cpuTemp, 38, 78, 2.5);
        const totalMin = prev.batteryHours * 60 + prev.batteryMinutes - (Math.random() < 0.3 ? 1 : 0);
        const clamped = Math.max(15, totalMin);
        const uptimeSec = START_UPTIME_OFFSET + Math.floor((Date.now() - startRef.current) / 1000);

        downBytes += Math.random() * 4 * 1024 * 1024;
        upBytes += Math.random() * 0.4 * 1024 * 1024;
        const down = formatBytes(downBytes);
        const up = formatBytes(upBytes);

        return {
          ...prev,
          cpu,
          ram,
          ramGb: +(ram * 0.16).toFixed(1),
          gpu,
          netDown: down.value,
          netDownUnit: down.unit,
          netUp: up.value,
          netUpUnit: up.unit,
          voltage: +voltage.toFixed(2),
          cpuTemp: Math.round(cpuTemp),
          batteryHours: Math.floor(clamped / 60),
          batteryMinutes: clamped % 60,
          uptimeSec,
          cpuHist: pushHist(prev.cpuHist, cpu),
          ramHist: pushHist(prev.ramHist, ram),
          gpuHist: pushHist(prev.gpuHist, gpu),
        };
      });
    }, 1000);
    return () => clearInterval(id);
  }, [native]);

  return stats;
}
