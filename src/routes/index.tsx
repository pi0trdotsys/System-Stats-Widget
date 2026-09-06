import { createFileRoute } from "@tanstack/react-router";
import { useSystemStats } from "@/hooks/useSystemStats";
import { StatCard } from "@/components/hud/StatCard";
import { Sparkline } from "@/components/hud/Sparkline";
import { BarMeter } from "@/components/hud/BarMeter";
import {
  severityColor,
  severityForBatteryLevel,
  severityForBytesToday,
  severityForPercent,
  severityForTemp,
  severityForUptime,
  severityForVoltage,
} from "@/lib/severity";

export const Route = createFileRoute("/")({
  head: () => ({
    meta: [
      { title: "System HUD — Hardware Monitor" },
      {
        name: "description",
        content:
          "Taktyczny dashboard hardware: CPU, RAM, dysk, sieć, bateria — 12 kafelków live, gotowe do instalacji na ekranie głównym.",
      },
      { property: "og:title", content: "System HUD — Hardware Monitor" },
      {
        property: "og:description",
        content: "Taktyczny dashboard hardware z 12 metrykami live.",
      },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary_large_image" },
    ],
  }),
  component: Index,
});

const GREEN = "#22c55e";
const BLUE = "#3b82f6";
const AMBER = "#f59e0b";
const GRAY = "#a1a1aa";
const ZINC_100 = "#f4f4f5";

function formatUptime(sec: number) {
  const days = Math.floor(sec / 86400);
  const h = Math.floor((sec % 86400) / 3600);
  const m = Math.floor((sec % 3600) / 60);
  const s = sec % 60;
  return {
    short: `${days}d ${String(h).padStart(2, "0")}h`,
    long: `${String(h).padStart(2, "0")}:${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`,
  };
}

function Index() {
  const s = useSystemStats();
  const up = formatUptime(s.uptimeSec);
  const voltSegments = s.voltage >= 3.95 ? 3 : s.voltage >= 3.8 ? 2 : 1;

  // Same thresholds as the widget (SystemStatsWidgetProvider.kt) so a tile
  // means the same thing whether you're looking at the app or the widget.
  const ramSeverity = severityForPercent(s.ram, 70, 90);
  const diskSeverity = severityForPercent(s.disk, 80, 95);
  const tempSeverity = severityForTemp(s.cpuTemp);
  const voltageSeverity = severityForVoltage(s.voltage);
  const batterySeverity = severityForBatteryLevel(s.batteryPercent, s.isCharging);
  const uptimeSeverity = severityForUptime(s.uptimeSec);
  const downBytes = s.netDownUnit === "GB" ? +s.netDown * 1024 ** 3 : +s.netDown * 1024 ** 2;
  const upBytes = s.netUpUnit === "GB" ? +s.netUp * 1024 ** 3 : +s.netUp * 1024 ** 2;
  const downSeverity = severityForBytesToday(downBytes, 1024 ** 3, 3 * 1024 ** 3);
  const upSeverity = severityForBytesToday(upBytes, 200 * 1024 ** 2, 1024 ** 3);

  const uptimeHint =
    uptimeSeverity === "crit" ? "restart advised" : uptimeSeverity === "warn" ? "consider a restart" : "";

  return (
    <main className="min-h-screen bg-[#050505] text-zinc-400 font-sans selection:bg-[#22c55e]/30 relative">
      <div className="mx-auto max-w-[480px] p-4 pb-8">
        {/* Header */}
        <header className="flex items-center gap-2 mb-6 px-1">
          <div className="size-1.5 rounded-full bg-[#22c55e] animate-pulse shrink-0" />
          <h1 className="text-xs font-bold tracking-[0.2em] text-[#22c55e] uppercase font-mono">
            System HUD
          </h1>
        </header>

        {/* Grid 3x4 */}
        <div className="grid grid-cols-3 gap-2">
          {/* CPU — no public system-wide CPU% API without root; left flat, no severity */}
          <StatCard label="CPU">
            <div className="flex flex-col">
              <span className="text-2xl font-mono font-bold text-zinc-100 leading-none">
                {Math.round(s.cpu)}
                <span className="text-xs text-[#22c55e]">%</span>
              </span>
              <div className="mt-2">
                <BarMeter value={s.cpu} color={GREEN} />
              </div>
            </div>
            <Sparkline data={s.cpuHist} color={GREEN} height={18} />
          </StatCard>

          {/* RAM */}
          <StatCard label="RAM">
            <div className="flex flex-col">
              <span
                className="text-2xl font-mono font-bold leading-none"
                style={{ color: severityColor(ramSeverity, ZINC_100) }}
              >
                {Math.round(s.ram)}
                <span className="text-xs text-[#3b82f6]">%</span>
              </span>
              <div className="mt-2">
                <BarMeter value={s.ram} color={severityColor(ramSeverity, BLUE)} />
              </div>
            </div>
            <span className="text-[10px] font-mono text-zinc-500">
              {s.ramGb.toFixed(1)} / {Math.round(s.ramTotalGb)}GB
            </span>
          </StatCard>

          {/* Storage */}
          <StatCard label="Storage">
            <div className="flex flex-col">
              <span
                className="text-2xl font-mono font-bold leading-none"
                style={{ color: severityColor(diskSeverity, ZINC_100) }}
              >
                {s.disk}
                <span className="text-xs text-zinc-500">%</span>
              </span>
              <div className="mt-2">
                <BarMeter value={s.disk} color={severityColor(diskSeverity, GRAY)} glow={diskSeverity !== "ok"} />
              </div>
            </div>
            <span className="text-[10px] font-mono text-zinc-500">{Math.round(s.diskTotalGb)}GB total</span>
          </StatCard>

          {/* GPU — no public GPU-usage API on Android; left flat, no severity */}
          <StatCard label="GPU">
            <div className="flex flex-col">
              <span className="text-2xl font-mono font-bold text-zinc-100 leading-none">
                {Math.round(s.gpu)}
                <span className="text-xs text-[#22c55e]">%</span>
              </span>
              <div className="mt-2">
                <BarMeter value={s.gpu} color={GREEN} />
              </div>
            </div>
            <Sparkline data={s.gpuHist} color={GREEN} height={18} />
          </StatCard>

          {/* Download — today's total, not live throughput (see useSystemStats.ts) */}
          <StatCard label="Download">
            <div>
              <div
                className="text-xl font-mono font-bold tracking-tighter"
                style={{ color: severityColor(downSeverity, ZINC_100) }}
              >
                {s.netDown}
                <span className="text-xs ml-1 text-[#3b82f6]">{s.netDownUnit}</span>
              </div>
            </div>
            <span className="text-[10px] font-mono text-zinc-600">today</span>
          </StatCard>

          {/* Upload — today's total */}
          <StatCard label="Upload">
            <div>
              <div
                className="text-xl font-mono font-bold tracking-tighter"
                style={{ color: severityColor(upSeverity, ZINC_100) }}
              >
                {s.netUp}
                <span className="text-xs ml-1 text-zinc-500">{s.netUpUnit}</span>
              </div>
            </div>
            <span className="text-[10px] font-mono text-zinc-600">today</span>
          </StatCard>

          {/* Battery Remaining */}
          <StatCard label="Remaining">
            <div>
              <div
                className="text-xl font-mono font-bold tracking-tighter"
                style={{ color: severityColor(batterySeverity, ZINC_100) }}
              >
                {String(s.batteryHours).padStart(2, "0")}:
                {String(s.batteryMinutes).padStart(2, "0")}
              </div>
              <div className="text-[10px] font-mono text-zinc-500">hours:min</div>
            </div>
            <span
              className="text-[10px] font-mono"
              style={{ color: s.isCharging ? GREEN : severityColor(batterySeverity, AMBER) }}
            >
              {s.isCharging ? "CHARGING" : "DISCHARGING"}
            </span>
          </StatCard>

          {/* Voltage */}
          <StatCard label="Voltage">
            <div className="flex flex-col">
              <span
                className="text-2xl font-mono font-bold leading-none"
                style={{ color: severityColor(voltageSeverity, ZINC_100) }}
              >
                {s.voltage.toFixed(2)}
                <span className="text-xs text-zinc-500">V</span>
              </span>
            </div>
            <div className="w-full flex gap-1">
              {[0, 1, 2].map((i) => (
                <div
                  key={i}
                  className="h-1 flex-1 transition-colors"
                  style={{
                    background: i < voltSegments ? "#f59e0b66" : "#27272a",
                  }}
                />
              ))}
            </div>
          </StatCard>

          {/* Charge */}
          <StatCard label="Charge">
            <div className="flex flex-col">
              <span className="text-xl font-mono font-bold text-zinc-100 leading-none">
                {s.capacityMah}
              </span>
              <span className="text-[10px] font-mono text-zinc-500 mt-1">mAh</span>
            </div>
          </StatCard>

          {/* Health — Android exposes only a coarse GOOD/OVERHEAT/DEAD status,
              not a %, so this stays a flat nominal value rather than measured. */}
          <StatCard label="Health">
            <div className="flex flex-col">
              <span className="text-2xl font-mono font-bold text-zinc-100 leading-none">
                {s.health}
                <span className="text-xs text-[#22c55e]">%</span>
              </span>
            </div>
            <div className="px-1 py-0.5 border border-[#22c55e]/30 rounded-sm text-center">
              <span className="text-[8px] text-[#22c55e] font-bold uppercase tracking-tighter">
                Optimal
              </span>
            </div>
          </StatCard>

          {/* Temp — battery temperature is the closest real hardware temperature
              Android exposes to apps */}
          <StatCard label="Temp">
            <div className="flex flex-col">
              <span
                className="text-2xl font-mono font-bold leading-none"
                style={{ color: severityColor(tempSeverity, ZINC_100) }}
              >
                {s.cpuTemp}
                <span className="text-xs">°C</span>
              </span>
            </div>
            <BarMeter value={s.cpuTemp} color={severityColor(tempSeverity, GREEN)} />
          </StatCard>

          {/* Uptime — flagged once the device has gone a while without a real
              restart, matching the widget's nudge */}
          <StatCard label="Uptime">
            <div className="flex flex-col">
              <div
                className="text-sm font-mono font-bold"
                style={{ color: severityColor(uptimeSeverity, ZINC_100) }}
              >
                {up.short}
              </div>
              <div className="text-[10px] font-mono text-zinc-500">{up.long}</div>
            </div>
            <span className="text-[9px] font-mono" style={{ color: severityColor(uptimeSeverity, "transparent") }}>
              {uptimeHint}
            </span>
          </StatCard>
        </div>
      </div>

      {/* Scanline overlay */}
      <div className="fixed inset-0 scanline-overlay" aria-hidden />
    </main>
  );
}
