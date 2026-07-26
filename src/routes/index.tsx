import { createFileRoute } from "@tanstack/react-router";
import { useSystemStats } from "@/hooks/useSystemStats";
import { StatCard } from "@/components/hud/StatCard";
import { Sparkline } from "@/components/hud/Sparkline";
import { BarMeter } from "@/components/hud/BarMeter";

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

  return (
    <main className="min-h-screen bg-[#050505] text-zinc-400 font-sans selection:bg-[#22c55e]/30 relative">
      <div className="mx-auto max-w-[480px] p-4 pb-8">
        {/* Header */}
        <header className="grid grid-cols-[minmax(0,1fr)_auto] items-start gap-4 mb-6 px-1">
          <div className="min-w-0">
            <h1 className="text-[10px] font-bold tracking-[0.2em] text-[#22c55e] uppercase font-mono">
              Core_Link_v.4.0
            </h1>
            <div className="flex items-center gap-2 mt-1">
              <div className="size-1.5 rounded-full bg-[#22c55e] animate-pulse shrink-0" />
              <span className="text-xs font-mono text-zinc-500 tracking-tight truncate">
                SYSTEM_STATUS: NOMINAL
              </span>
            </div>
          </div>
          <div className="text-right shrink-0">
            <div className="text-[10px] uppercase tracking-widest text-zinc-600 font-mono">
              Node_ID
            </div>
            <div className="text-xs font-mono text-zinc-300">PX-990-MK4</div>
          </div>
        </header>

        {/* Grid 3x4 */}
        <div className="grid grid-cols-3 gap-2">
          {/* CPU */}
          <StatCard label="CPU_Load">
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
          <StatCard label="RAM_Used">
            <div className="flex flex-col">
              <span className="text-2xl font-mono font-bold text-zinc-100 leading-none">
                {Math.round(s.ram)}
                <span className="text-xs text-[#3b82f6]">%</span>
              </span>
              <div className="mt-2">
                <BarMeter value={s.ram} color={BLUE} />
              </div>
            </div>
            <span className="text-[10px] font-mono text-zinc-500">
              {s.ramGb.toFixed(1)} / 16GB
            </span>
          </StatCard>

          {/* Disk */}
          <StatCard label="Disk_Vol">
            <div className="flex flex-col">
              <span className="text-2xl font-mono font-bold text-zinc-100 leading-none">
                {s.disk}
                <span className="text-xs text-zinc-500">%</span>
              </span>
              <div className="mt-2">
                <BarMeter value={s.disk} color={GRAY} glow={false} />
              </div>
            </div>
            <span className="text-[10px] font-mono text-zinc-500">NVMe_01</span>
          </StatCard>

          {/* GPU */}
          <StatCard label="GPU_Util">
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

          {/* Net Down */}
          <StatCard label="Net_Down">
            <div>
              <div className="text-xl font-mono font-bold text-zinc-100 tracking-tighter">
                {s.netDown.toFixed(1)}
              </div>
              <div className="text-[10px] font-mono text-[#3b82f6]">MB/s</div>
            </div>
            <Sparkline data={s.netDownHist} color={BLUE} height={22} />
          </StatCard>

          {/* Net Up */}
          <StatCard label="Net_Up">
            <div>
              <div className="text-xl font-mono font-bold text-zinc-100 tracking-tighter">
                {s.netUp.toFixed(2)}
              </div>
              <div className="text-[10px] font-mono text-zinc-500">MB/s</div>
            </div>
            <Sparkline data={s.netUpHist} color={GRAY} height={22} fill={false} />
          </StatCard>

          {/* Battery Remaining */}
          <StatCard label="Remaining">
            <div>
              <div className="text-xl font-mono font-bold text-zinc-100 tracking-tighter">
                {String(s.batteryHours).padStart(2, "0")}:
                {String(s.batteryMinutes).padStart(2, "0")}
              </div>
              <div className="text-[10px] font-mono text-zinc-500">Hours:Min</div>
            </div>
            <span className="text-[10px] font-mono text-[#f59e0b]">DISCHARGING</span>
          </StatCard>

          {/* Voltage */}
          <StatCard label="Voltage">
            <div className="flex flex-col">
              <span className="text-2xl font-mono font-bold text-zinc-100 leading-none">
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

          {/* Capacity */}
          <StatCard label="Capac_">
            <div className="flex flex-col">
              <span className="text-xl font-mono font-bold text-zinc-100 leading-none">
                {s.capacityMah}
              </span>
              <span className="text-[10px] font-mono text-zinc-500 mt-1">mAh</span>
            </div>
            <div className="text-[9px] font-mono text-zinc-600">
              DESIGN: {s.designMah}
            </div>
          </StatCard>

          {/* Health */}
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

          {/* CPU Temp */}
          <StatCard label="Core_Temp">
            <div className="flex flex-col">
              <span
                className="text-2xl font-mono font-bold leading-none"
                style={{ color: s.cpuTemp > 65 ? "#ef4444" : AMBER }}
              >
                {s.cpuTemp}
                <span className="text-xs">°C</span>
              </span>
            </div>
            <BarMeter
              value={s.cpuTemp}
              color={s.cpuTemp > 65 ? "#ef4444" : AMBER}
            />
          </StatCard>

          {/* Uptime */}
          <StatCard label="Uptime">
            <div className="flex flex-col">
              <div className="text-sm font-mono font-bold text-zinc-100">
                {up.short}
              </div>
              <div className="text-[10px] font-mono text-zinc-500">{up.long}</div>
            </div>
            <div className="text-[9px] text-zinc-700 font-mono">PID: 0092-X</div>
          </StatCard>
        </div>

        {/* Footer */}
        <footer className="mt-6 pt-4 border-t border-white/5">
          <div className="grid grid-cols-2 gap-4">
            <div className="space-y-1">
              <div className="text-[8px] uppercase tracking-[0.2em] text-zinc-600 font-mono">
                Hardware_Encryption
              </div>
              <div className="text-[10px] font-mono text-zinc-400">
                AES-256 ACTIVE
              </div>
            </div>
            <div className="text-right space-y-1">
              <div className="text-[8px] uppercase tracking-[0.2em] text-zinc-600 font-mono">
                Local_Sync
              </div>
              <div className="text-[10px] font-mono text-zinc-400">SYNC_STABLE</div>
            </div>
          </div>
        </footer>
      </div>

      {/* Scanline overlay */}
      <div className="fixed inset-0 scanline-overlay" aria-hidden />
    </main>
  );
}
