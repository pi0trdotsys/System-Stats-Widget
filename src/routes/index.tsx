import { createFileRoute } from "@tanstack/react-router";
import { AppUpdateCard, AppUpdateDialog } from "@/components/app-update";
import { StudioBadge } from "@/components/studio-badge";
import { useSystemStats } from "@/hooks/useSystemStats";
import { StatCard } from "@/components/hud/StatCard";
import { SegmentMeter } from "@/components/hud/SegmentMeter";
import { WindowFrame } from "@/components/hud/WindowFrame";
import { DeviceIdentity } from "@/components/hud/DeviceIdentity";
import { StateBadge } from "@/components/hud/StateBadge";
import { Sparkline } from "@/components/hud/Sparkline";
import {
  DOWN_BUDGET_BYTES,
  UP_BUDGET_BYTES,
  UPTIME_BUDGET_SEC,
  VOLT_MAX,
  VOLT_MIN,
  fillColor,
  formatBytes,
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
      { title: "device_info.sh — System HUD" },
      {
        name: "description",
        content:
          "Hardware HUD w stylu terminala: tożsamość urządzenia (Android, model, SoC) plus live RAM, dysk, bateria, temperatura, sieć i uptime — ten sam widok w aplikacji i w widżecie na ekranie głównym.",
      },
      { property: "og:title", content: "device_info.sh — System HUD" },
      {
        property: "og:description",
        content: "Terminalowy hardware HUD: tożsamość urządzenia i dziewięć metryk live.",
      },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary_large_image" },
    ],
  }),
  component: Index,
});

const BLUE = "var(--hud-blue)";
const BLUE_TEXT = "var(--hud-blue-text)";
const GREEN_TEXT = "var(--hud-green-text)";
const GRAY = "var(--hud-gray)";
const GREEN = "var(--hud-green)";

/** Battery temperature is scaled over 0..60 °C — see the widget provider. */
const TEMP_SCALE_MAX = 60;

function pad(n: number) {
  return String(n).padStart(2, "0");
}

function RefreshDot() {
  return (
    <span className="flex items-center gap-[6px]" aria-hidden>
      <span className="size-[6px] animate-pulse rounded-full bg-[var(--hud-green)]" />
      <span className="font-mono text-[10px] text-[var(--hud-text-600)]">live</span>
    </span>
  );
}

function Index() {
  const { stats: s, device, online, syncedAt } = useSystemStats();

  // Same thresholds as the widget (SystemStatsWidgetProvider.kt), so a tile
  // means the same thing whether you're looking at the app or the widget.
  const ramSeverity = severityForPercent(s.ram, 70, 90);
  const diskSeverity = severityForPercent(s.disk, 80, 95);
  const tempSeverity = severityForTemp(s.cpuTemp);
  const voltageSeverity = severityForVoltage(s.voltage);
  const batterySeverity = severityForBatteryLevel(s.batteryPercent, s.isCharging);
  const uptimeSeverity = severityForUptime(s.uptimeSec);
  const downSeverity = severityForBytesToday(s.netDownBytes, 1024 ** 3, DOWN_BUDGET_BYTES);
  const upSeverity = severityForBytesToday(s.netUpBytes, 200 * 1024 ** 2, UP_BUDGET_BYTES);

  const down = formatBytes(s.netDownBytes);
  const up = formatBytes(s.netUpBytes);

  // "00:00" would read as "no time left". The estimate needs a discharge
  // current to divide by, so it's genuinely unavailable while charging and
  // whenever the OEM doesn't report CURRENT_NOW — say so rather than print a
  // zero.
  const runtime =
    s.isCharging || (s.batteryHours === 0 && s.batteryMinutes === 0)
      ? "--:--"
      : `${pad(s.batteryHours)}:${pad(s.batteryMinutes)}`;

  const days = Math.floor(s.uptimeSec / 86400);
  const hours = Math.floor((s.uptimeSec % 86400) / 3600);
  const minutes = Math.floor((s.uptimeSec % 3600) / 60);
  const seconds = s.uptimeSec % 60;
  const uptimeSub =
    uptimeSeverity === "crit"
      ? "reboot now"
      : uptimeSeverity === "warn"
        ? "reboot soon"
        : `${pad(hours)}:${pad(minutes)}:${pad(seconds)}`;

  return (
    <main className="min-h-screen bg-black font-display text-[var(--hud-text-400)] selection:bg-[var(--hud-green)]/30">
      {/* The page asks for the whole screen (viewport-fit=cover), so it may lie under the system bars. */}
      <div className="mx-auto max-w-[480px] px-3 pt-[calc(0.75rem+env(safe-area-inset-top))] pb-[calc(2rem+env(safe-area-inset-bottom))]">
        <WindowFrame title="device_info.sh" action={<RefreshDot />}>
          <div className="flex flex-col gap-3 p-3">
            <DeviceIdentity device={device} online={online} syncedAt={syncedAt} />

            <div className="h-px bg-[var(--hud-card-border)]" />

            {/* Same nine tiles, same order, as the widget's full layout. */}
            <div className="grid grid-cols-3 gap-2">
              <StatCard
                label="RAM"
                value={String(Math.round(s.ram))}
                unit="%"
                unitColor={BLUE_TEXT}
                severity={ramSeverity}
                meter={
                  <SegmentMeter
                    fraction={s.ram / 100}
                    color={fillColor(ramSeverity, BLUE)}
                    label="RAM used"
                  />
                }
                sub={`${s.ramGb.toFixed(1)} / ${Math.round(s.ramTotalGb)}GB`}
              />

              <StatCard
                label="Storage"
                value={String(s.disk)}
                unit="%"
                severity={diskSeverity}
                meter={
                  <SegmentMeter
                    fraction={s.disk / 100}
                    color={fillColor(diskSeverity, GRAY)}
                    label="Storage used"
                  />
                }
                sub={`${Math.round(s.diskUsedGb)} / ${Math.round(s.diskTotalGb)}GB`}
              />

              <StatCard
                label="Temp"
                value={s.cpuTemp === null ? "--" : s.cpuTemp.toFixed(1)}
                unit="°C"
                unitColor={GREEN_TEXT}
                severity={tempSeverity}
                meter={
                  <SegmentMeter
                    fraction={(s.cpuTemp ?? 0) / TEMP_SCALE_MAX}
                    color={fillColor(tempSeverity, GREEN)}
                    label="Battery temperature"
                  />
                }
                sub="battery"
              />

              <StatCard
                label="Battery"
                value={String(s.batteryPercent)}
                unit="%"
                unitColor={GREEN_TEXT}
                severity={batterySeverity}
                meter={
                  <SegmentMeter
                    fraction={s.batteryPercent / 100}
                    color={fillColor(batterySeverity, GREEN)}
                    label="Battery level"
                  />
                }
                sub={s.capacityMah === null ? "charge n/a" : `${Math.round(s.capacityMah)} mAh`}
              />

              <StatCard
                label="Runtime"
                value={runtime}
                valueScale={0.88}
                severity={batterySeverity}
                meter={
                  <StateBadge tone={s.isCharging ? "good" : batterySeverity}>
                    {s.isCharging ? "Charging" : "Discharging"}
                  </StateBadge>
                }
                sub={s.isCharging ? "n/a charging" : "remaining"}
              />

              <StatCard
                label="Voltage"
                value={s.voltage === null ? "--" : s.voltage.toFixed(2)}
                unit="V"
                severity={voltageSeverity}
                meter={
                  <SegmentMeter
                    fraction={((s.voltage ?? VOLT_MIN) - VOLT_MIN) / (VOLT_MAX - VOLT_MIN)}
                    color={fillColor(voltageSeverity, GREEN)}
                    label="Cell voltage"
                  />
                }
                sub={s.currentMa === null ? "current n/a" : `${Math.round(s.currentMa)} mA`}
              />

              <StatCard
                label="Down"
                value={down.value}
                unit={down.unit}
                unitColor={BLUE_TEXT}
                severity={downSeverity}
                meter={
                  <SegmentMeter
                    fraction={s.netDownBytes / DOWN_BUDGET_BYTES}
                    color={fillColor(downSeverity, BLUE)}
                    label="Data received today"
                  />
                }
                sub={online?.downLine ?? "today rx"}
                subColor={online?.connected === false ? "var(--hud-amber-text)" : undefined}
              />

              <StatCard
                label="Up"
                value={up.value}
                unit={up.unit}
                severity={upSeverity}
                meter={
                  <SegmentMeter
                    fraction={s.netUpBytes / UP_BUDGET_BYTES}
                    color={fillColor(upSeverity, GRAY)}
                    label="Data sent today"
                  />
                }
                sub="today tx"
              />

              <StatCard
                label="Uptime"
                value={`${days}d ${pad(hours)}h`}
                valueScale={0.76}
                severity={uptimeSeverity}
                meter={
                  <SegmentMeter
                    fraction={s.uptimeSec / UPTIME_BUDGET_SEC}
                    color={fillColor(uptimeSeverity, GRAY)}
                    label="Time since restart"
                  />
                }
                sub={uptimeSub}
              />
            </div>

            {/*
              Trend strip. The app polls once a second and stays mounted, so it
              has genuine continuous history to plot — the widget doesn't (its
              process is torn down between ~30s ticks), which is why this is the
              one panel with no widget counterpart.
            */}
            <div className="h-px bg-[var(--hud-card-border)]" />

            <div className="grid grid-cols-2 gap-2">
              <div className="min-w-0 rounded-lg border border-[var(--hud-card-border)] bg-[var(--hud-card)] p-3">
                <div className="mb-2 flex items-baseline justify-between gap-2">
                  <span className="font-display text-[10px] font-semibold uppercase tracking-[0.07em] text-[var(--hud-text-500)]">
                    RAM trend
                  </span>
                  <span className="font-mono text-[10px] text-[var(--hud-text-700)]">24s</span>
                </div>
                <Sparkline data={s.ramHist} color={fillColor(ramSeverity, BLUE)} height={26} />
              </div>

              <div className="min-w-0 rounded-lg border border-[var(--hud-card-border)] bg-[var(--hud-card)] p-3">
                <div className="mb-2 flex items-baseline justify-between gap-2">
                  <span className="font-display text-[10px] font-semibold uppercase tracking-[0.07em] text-[var(--hud-text-500)]">
                    Temp trend
                  </span>
                  <span className="font-mono text-[10px] text-[var(--hud-text-700)]">24s</span>
                </div>
                <Sparkline data={s.tempHist} color={fillColor(tempSeverity, GREEN)} height={26} />
              </div>
            </div>
          </div>
        </WindowFrame>

        <p className="mt-3 px-1 font-mono text-[10px] leading-relaxed text-[var(--hud-text-700)]">
          Every value is a real Android reading. CPU load, GPU load and battery wear are absent
          because the platform doesn&apos;t expose them to an unrooted app. Ping is the time it
          takes to open a connection to Cloudflare; Android support comes from endoflife.date.
        </p>

        <div className="mt-3">
          <AppUpdateCard polish={false} />
        </div>
        <AppUpdateDialog polish={false} />
        <StudioBadge className="font-mono" />
      </div>
    </main>
  );
}
