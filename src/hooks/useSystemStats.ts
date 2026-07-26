import { useEffect, useRef, useState } from "react";

export type Stats = {
  cpu: number; // %
  ram: number; // %
  ramGb: number;
  disk: number; // %
  gpu: number; // %
  netDown: number; // MB/s
  netUp: number; // MB/s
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
  netDownHist: number[];
  netUpHist: number[];
};

const HIST = 20;

function walk(prev: number, min: number, max: number, step: number) {
  const next = prev + (Math.random() - 0.5) * step * 2;
  return Math.max(min, Math.min(max, next));
}

function pushHist(arr: number[], v: number) {
  const next = arr.length >= HIST ? arr.slice(1) : arr.slice();
  next.push(v);
  return next;
}

const START_UPTIME_OFFSET = 14 * 86400 + 2 * 3600; // 14d 2h baseline

export function useSystemStats(): Stats {
  const startRef = useRef<number>(Date.now());
  const [stats, setStats] = useState<Stats>(() => ({
    cpu: 42,
    ram: 68,
    ramGb: 10.8,
    disk: 82,
    gpu: 15,
    netDown: 12.4,
    netUp: 1.2,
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
    netDownHist: [8, 10, 12, 14, 10, 8, 12, 15, 12, 10, 8, 12, 14, 12, 10, 12, 14, 12, 12, 12],
    netUpHist: [1, 1.2, 1.4, 1, 0.8, 1.2, 1.5, 1.2, 1, 0.8, 1, 1.2, 1.4, 1.2, 1, 1.2, 1, 0.8, 1.2, 1.2],
  }));

  useEffect(() => {
    const id = setInterval(() => {
      setStats((prev) => {
        const cpu = walk(prev.cpu, 5, 88, 8);
        const ram = walk(prev.ram, 40, 78, 3);
        const gpu = walk(prev.gpu, 2, 70, 6);
        const netDown = walk(prev.netDown, 0.1, 45, 4);
        const netUp = walk(prev.netUp, 0.05, 6, 0.6);
        const voltage = walk(prev.voltage, 3.6, 4.05, 0.03);
        const cpuTemp = walk(prev.cpuTemp, 38, 78, 2.5);
        const totalMin = prev.batteryHours * 60 + prev.batteryMinutes - (Math.random() < 0.3 ? 1 : 0);
        const clamped = Math.max(15, totalMin);
        const uptimeSec = START_UPTIME_OFFSET + Math.floor((Date.now() - startRef.current) / 1000);
        return {
          ...prev,
          cpu,
          ram,
          ramGb: +(ram * 0.16).toFixed(1),
          gpu,
          netDown: +netDown.toFixed(1),
          netUp: +netUp.toFixed(2),
          voltage: +voltage.toFixed(2),
          cpuTemp: Math.round(cpuTemp),
          batteryHours: Math.floor(clamped / 60),
          batteryMinutes: clamped % 60,
          uptimeSec,
          cpuHist: pushHist(prev.cpuHist, cpu),
          ramHist: pushHist(prev.ramHist, ram),
          gpuHist: pushHist(prev.gpuHist, gpu),
          netDownHist: pushHist(prev.netDownHist, netDown),
          netUpHist: pushHist(prev.netUpHist, netUp),
        };
      });
    }, 1000);
    return () => clearInterval(id);
  }, []);

  return stats;
}
